package io.github.sureshkrishnab.focusshield.blocking

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sureshkrishnab.focusshield.data.local.BlockedAppEntity
import io.github.sureshkrishnab.focusshield.data.local.FocusShieldDatabase
import io.github.sureshkrishnab.focusshield.data.local.InMemoryFocusRuntimeStateStore
import io.github.sureshkrishnab.focusshield.data.local.TaskEntity
import io.github.sureshkrishnab.focusshield.models.BlockingPermissionsState
import io.github.sureshkrishnab.focusshield.permissions.BlockingPermissionChecker
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class FocusScheduleCoordinatorTest {

    private lateinit var context: Context
    private lateinit var database: FocusShieldDatabase
    private lateinit var runtimeStore: InMemoryFocusRuntimeStateStore
    private lateinit var fakeService: FakeMonitorServiceController
    private lateinit var fakeAlarm: FakeFocusAlarmController

    private val minuteMs = 60_000L
    private val baseNow = 1_700_000_000_000L
    private var permissions = BlockingPermissionsState(
        hasUsageAccess = true,
        hasOverlayPermission = true,
        hasNotificationPermission = true
    )

    private class FakeMonitorServiceController : MonitorServiceController {
        var startCalls = 0
        var stopCalls = 0
        var lastTaskId: Long? = null
        var lastTaskTitle: String? = null

        override fun startOrSyncMonitoring(
            taskId: Long,
            taskTitle: String,
            alreadyRunning: Boolean,
            taskChanged: Boolean
        ): Boolean {
            startCalls += 1
            lastTaskId = taskId
            lastTaskTitle = taskTitle
            FocusScheduleCoordinator.setMonitorServiceRunning(true)
            return true
        }

        override fun stopMonitoring() {
            stopCalls += 1
            FocusScheduleCoordinator.setMonitorServiceRunning(false)
        }
    }

    private class FakeFocusAlarmController : FocusAlarmController {
        var scheduledAlarm: NextAlarmSchedule? = null
        var cancelCalls = 0

        override fun schedule(alarm: NextAlarmSchedule, nowMillis: Long) {
            scheduledAlarm = alarm
        }

        override fun cancel() {
            scheduledAlarm = null
            cancelCalls += 1
        }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FocusShieldDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runtimeStore = InMemoryFocusRuntimeStateStore()
        fakeService = FakeMonitorServiceController()
        fakeAlarm = FakeFocusAlarmController()
        permissions = BlockingPermissionsState(true, true, true)
        FocusScheduleCoordinator.setMonitorServiceRunning(false)
    }

    @After
    fun tearDown() {
        FocusScheduleCoordinator.setMonitorServiceRunning(false)
        database.close()
    }

    private fun createCoordinator(): FocusScheduleCoordinator {
        return FocusScheduleCoordinator(
            context = context,
            taskDao = database.taskDao(),
            blockedAppDao = database.blockedAppDao(),
            runtimeStateStore = runtimeStore,
            permissionChecker = object : BlockingPermissionChecker {
                override fun checkPermissions(): BlockingPermissionsState = permissions
            },
            clock = { baseNow },
            serviceController = fakeService,
            alarmController = fakeAlarm
        )
    }

    @Test
    fun syncSchedule_startsMonitoringAndSchedulesEndAlarmWhenTaskActive() = runBlocking {
        val taskId = database.taskDao().insertTask(
            TaskEntity(
                title = "Deep Work",
                startTimeMillis = baseNow + 5 * minuteMs,
                durationMinutes = 30,
                leadMinutes = 15,
                isFocusEnabled = true,
                isCompleted = false
            )
        )
        database.blockedAppDao().upsert(BlockedAppEntity("com.instagram.android", isBlocked = true))

        val result = createCoordinator().syncSchedule(baseNow)

        assertTrue(result.isMonitorServiceRequested)
        assertFalse(result.serviceStartRestricted)
        assertEquals(1, fakeService.startCalls)
        assertEquals(taskId, fakeService.lastTaskId)
        assertEquals("Deep Work", fakeService.lastTaskTitle)
        assertEquals(AlarmReason.FOCUS_WINDOW_END, fakeAlarm.scheduledAlarm?.reason)
    }

    @Test
    fun syncSchedule_stopsMonitoringAndSchedulesPauseEndAlarmWhenEmergencyPaused() = runBlocking {
        database.taskDao().insertTask(
            TaskEntity(
                title = "Deep Work",
                startTimeMillis = baseNow + 5 * minuteMs,
                durationMinutes = 30,
                leadMinutes = 15,
                isFocusEnabled = true,
                isCompleted = false
            )
        )
        database.blockedAppDao().upsert(BlockedAppEntity("com.instagram.android", isBlocked = true))
        FocusScheduleCoordinator.setMonitorServiceRunning(true)
        runtimeStore.setEmergencyPauseUntilMillis(baseNow + 5 * minuteMs)

        val result = createCoordinator().syncSchedule(baseNow)

        assertFalse(result.isMonitorServiceRequested)
        assertTrue(result.isEmergencyPaused)
        assertEquals(1, fakeService.stopCalls)
        assertEquals(AlarmReason.EMERGENCY_PAUSE_END, fakeAlarm.scheduledAlarm?.reason)
    }

    @Test
    fun syncSchedule_cancelsAlarmWhenNoActiveOrUpcomingTasks() = runBlocking {
        val result = createCoordinator().syncSchedule(baseNow)

        assertFalse(result.isMonitorServiceRequested)
        assertNull(result.nextAlarm)
        assertEquals(1, fakeAlarm.cancelCalls)
    }

    @Test
    fun syncSchedule_schedulesStartAlarmWithoutStartingServiceForUpcomingTask() = runBlocking {
        database.taskDao().insertTask(
            TaskEntity(
                title = "Later Task",
                startTimeMillis = baseNow + 90 * minuteMs,
                durationMinutes = 30,
                leadMinutes = 15,
                isFocusEnabled = true,
                isCompleted = false
            )
        )
        database.blockedAppDao().upsert(BlockedAppEntity("com.instagram.android", isBlocked = true))

        val result = createCoordinator().syncSchedule(baseNow)

        assertFalse(result.isMonitorServiceRequested)
        assertEquals(0, fakeService.startCalls)
        assertNotNull(fakeAlarm.scheduledAlarm)
        assertEquals(AlarmReason.FOCUS_WINDOW_START, fakeAlarm.scheduledAlarm?.reason)
        assertEquals(baseNow + 75 * minuteMs, fakeAlarm.scheduledAlarm?.triggerAtMillis)
    }

    @Test
    fun taskDao_markCompletedAndDeleteCompletedTasksWorkReliably() = runBlocking {
        val activeId = database.taskDao().insertTask(
            TaskEntity(
                title = "Keep me",
                startTimeMillis = baseNow,
                durationMinutes = 30,
                leadMinutes = 15,
                isFocusEnabled = true,
                isCompleted = false
            )
        )
        val doneId = database.taskDao().insertTask(
            TaskEntity(
                title = "Finish me",
                startTimeMillis = baseNow + minuteMs,
                durationMinutes = 30,
                leadMinutes = 15,
                isFocusEnabled = true,
                isCompleted = false
            )
        )

        database.taskDao().markCompleted(doneId)
        database.taskDao().markCompleted(doneId) // idempotent, must NOT flip back to false!
        assertTrue(database.taskDao().getTaskById(doneId)!!.isCompleted)

        val deletedCount = database.taskDao().deleteCompletedTasks()
        assertEquals(1, deletedCount)

        val remaining = database.taskDao().getAllTasks()
        assertEquals(1, remaining.size)
        assertEquals(activeId, remaining.first().id)
    }
}
