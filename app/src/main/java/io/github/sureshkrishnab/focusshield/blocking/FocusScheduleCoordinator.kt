package io.github.sureshkrishnab.focusshield.blocking

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import io.github.sureshkrishnab.focusshield.data.local.BlockedAppDao
import io.github.sureshkrishnab.focusshield.data.local.FocusRuntimeStateStore
import io.github.sureshkrishnab.focusshield.data.local.FocusShieldDatabase
import io.github.sureshkrishnab.focusshield.data.local.SharedPreferencesFocusRuntimeStateStore
import io.github.sureshkrishnab.focusshield.data.local.TaskDao
import io.github.sureshkrishnab.focusshield.data.local.toModel
import io.github.sureshkrishnab.focusshield.models.FocusTask
import io.github.sureshkrishnab.focusshield.permissions.AndroidBlockingPermissionChecker
import io.github.sureshkrishnab.focusshield.permissions.BlockingPermissionChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class FocusScheduleSyncResult(
    val activeTask: FocusTask?,
    val blockedAppsCount: Int,
    val isEmergencyPaused: Boolean,
    val hasBlockingPermissions: Boolean,
    val isMonitorServiceRequested: Boolean,
    val serviceStartRestricted: Boolean,
    val nextAlarm: NextAlarmSchedule?
)

class FocusScheduleCoordinator(
    context: Context,
    private val taskDao: TaskDao = FocusShieldDatabase.getInstance(context).taskDao(),
    private val blockedAppDao: BlockedAppDao = FocusShieldDatabase.getInstance(context).blockedAppDao(),
    private val runtimeStateStore: FocusRuntimeStateStore = SharedPreferencesFocusRuntimeStateStore(context),
    private val permissionChecker: BlockingPermissionChecker = AndroidBlockingPermissionChecker(context),
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val ioScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val serviceController: MonitorServiceController = AndroidMonitorServiceController(context),
    private val alarmController: FocusAlarmController = AndroidFocusAlarmController(context)
) {
    private val syncMutex = Mutex()

    @Volatile
    private var lastStartedTaskId: Long? = null

    @Volatile
    private var lastStartedTaskTitle: String? = null

    fun syncScheduleAsync() {
        ioScope.launch {
            syncSchedule()
        }
    }

    suspend fun syncSchedule(nowMillis: Long = clock()): FocusScheduleSyncResult {
        return syncMutex.withLock {
            val tasks = runCatching {
                taskDao.getAllTasks().map { it.toModel() }
            }.getOrDefault(emptyList())

            val blockedPackages = runCatching {
                blockedAppDao.getBlockedPackageNames().toSet()
            }.getOrDefault(emptySet())

            applySchedule(
                tasks = tasks,
                blockedPackages = blockedPackages,
                nowMillis = nowMillis
            )
        }
    }

    private fun applySchedule(
        tasks: List<FocusTask>,
        blockedPackages: Set<String>,
        nowMillis: Long
    ): FocusScheduleSyncResult {
        val permissionsState = permissionChecker.checkPermissions()
        val pauseUntilMillis = runtimeStateStore.getEmergencyPauseUntilMillis()
        val isEmergencyPaused = pauseUntilMillis > nowMillis
        val activeTask = FocusBlockerDecisionEngine.findActiveTask(tasks, nowMillis)

        val shouldRunService = FocusBlockerDecisionEngine.shouldMonitor(
            tasks = tasks,
            nowMillis = nowMillis,
            permissionsState = permissionsState,
            blockedPackages = blockedPackages,
            emergencyPauseUntilMillis = pauseUntilMillis
        )

        var serviceStartRestricted = false
        if (shouldRunService && activeTask != null) {
            val started = serviceController.startOrSyncMonitoring(
                taskId = activeTask.id,
                taskTitle = activeTask.title,
                alreadyRunning = isMonitorServiceRunning,
                taskChanged = lastStartedTaskId != activeTask.id ||
                    lastStartedTaskTitle != activeTask.title
            )
            if (started) {
                lastStartedTaskId = activeTask.id
                lastStartedTaskTitle = activeTask.title
            } else {
                serviceStartRestricted = true
            }
        } else {
            lastStartedTaskId = null
            lastStartedTaskTitle = null
            if (isMonitorServiceRunning) {
                serviceController.stopMonitoring()
            }
        }

        val nextAlarm = FocusBlockerDecisionEngine.calculateNextAlarm(
            tasks = tasks,
            nowMillis = nowMillis,
            emergencyPauseUntilMillis = pauseUntilMillis
        )

        if (nextAlarm != null) {
            alarmController.schedule(nextAlarm, nowMillis)
        } else {
            alarmController.cancel()
        }

        return FocusScheduleSyncResult(
            activeTask = activeTask,
            blockedAppsCount = blockedPackages.size,
            isEmergencyPaused = isEmergencyPaused,
            hasBlockingPermissions = permissionsState.isReady,
            isMonitorServiceRequested = shouldRunService && !serviceStartRestricted,
            serviceStartRestricted = serviceStartRestricted,
            nextAlarm = nextAlarm
        )
    }

    companion object {
        const val ACTION_FOCUS_SCHEDULE_ALARM =
            "io.github.sureshkrishnab.focusshield.action.FOCUS_SCHEDULE_ALARM"
        const val ACTION_START_MONITORING =
            "io.github.sureshkrishnab.focusshield.action.START_MONITORING"
        const val ACTION_SYNC_MONITORING =
            "io.github.sureshkrishnab.focusshield.action.SYNC_MONITORING"

        const val EXTRA_ALARM_REASON = "extra_alarm_reason"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val NO_TASK_ID = -1L

        const val ALARM_REQUEST_CODE = 5001
        const val MIN_ALARM_DELAY_MILLIS = 1_000L

        private const val PREFS_NAME = "focusshield_alarm_schedule"
        private const val KEY_ALARM_TRIGGER_AT = "next_alarm_trigger_at"
        private const val KEY_ALARM_REASON = "next_alarm_reason"
        private const val KEY_ALARM_TASK_ID = "next_alarm_task_id"

        @Volatile
        private var isMonitorServiceRunning: Boolean = false

        @Volatile
        private var instance: FocusScheduleCoordinator? = null

        @Volatile
        private var cachedContext: Context? = null

        fun setMonitorServiceRunning(running: Boolean) {
            isMonitorServiceRunning = running
        }

        fun isMonitorServiceActive(): Boolean = isMonitorServiceRunning

        fun getInstance(context: Context): FocusScheduleCoordinator {
            val appContext = context.applicationContext
            val existing = instance
            if (existing != null && cachedContext === appContext) {
                return existing
            }
            return synchronized(this) {
                val doubleChecked = instance
                if (doubleChecked != null && cachedContext === appContext) {
                    doubleChecked
                } else {
                    FocusScheduleCoordinator(appContext).also { created ->
                        instance = created
                        cachedContext = appContext
                    }
                }
            }
        }

        internal fun saveScheduledAlarmMetadata(context: Context, schedule: NextAlarmSchedule?) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (schedule == null) {
                prefs.edit().clear().apply()
            } else {
                prefs.edit()
                    .putLong(KEY_ALARM_TRIGGER_AT, schedule.triggerAtMillis)
                    .putString(KEY_ALARM_REASON, schedule.reason.name)
                    .putLong(KEY_ALARM_TASK_ID, schedule.taskId ?: NO_TASK_ID)
                    .apply()
            }
        }
    }
}

interface MonitorServiceController {
    fun startOrSyncMonitoring(
        taskId: Long,
        taskTitle: String,
        alreadyRunning: Boolean,
        taskChanged: Boolean
    ): Boolean

    fun stopMonitoring()
}

interface FocusAlarmController {
    fun schedule(alarm: NextAlarmSchedule, nowMillis: Long)
    fun cancel()
}

private class AndroidMonitorServiceController(
    context: Context
) : MonitorServiceController {
    private val appContext = context.applicationContext

    override fun startOrSyncMonitoring(
        taskId: Long,
        taskTitle: String,
        alreadyRunning: Boolean,
        taskChanged: Boolean
    ): Boolean {
        val action = if (alreadyRunning && !taskChanged) {
            FocusScheduleCoordinator.ACTION_SYNC_MONITORING
        } else {
            FocusScheduleCoordinator.ACTION_START_MONITORING
        }
        val intent = Intent(appContext, FocusMonitorService::class.java).apply {
            this.action = action
            putExtra(FocusScheduleCoordinator.EXTRA_TASK_ID, taskId)
            putExtra(FocusScheduleCoordinator.EXTRA_TASK_TITLE, taskTitle)
        }
        return runCatching {
            if (alreadyRunning) {
                appContext.startService(intent)
            } else {
                ContextCompat.startForegroundService(appContext, intent)
            }
            true
        }.getOrElse {
            false
        }
    }

    override fun stopMonitoring() {
        runCatching {
            appContext.stopService(Intent(appContext, FocusMonitorService::class.java))
        }
        FocusScheduleCoordinator.setMonitorServiceRunning(false)
    }
}

private class AndroidFocusAlarmController(
    context: Context
) : FocusAlarmController {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    override fun schedule(alarm: NextAlarmSchedule, nowMillis: Long) {
        val manager = alarmManager ?: return
        val triggerAt = maxOf(
            alarm.triggerAtMillis,
            nowMillis + FocusScheduleCoordinator.MIN_ALARM_DELAY_MILLIS
        )
        val pendingIntent = buildPendingIntent(createIfMissing = true, alarm = alarm) ?: return
        runCatching {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent
            )
            FocusScheduleCoordinator.saveScheduledAlarmMetadata(appContext, alarm.copy(triggerAtMillis = triggerAt))
        }
    }

    override fun cancel() {
        val manager = alarmManager ?: return
        val existing = buildPendingIntent(createIfMissing = false, alarm = null)
        if (existing != null) {
            runCatching {
                manager.cancel(existing)
                existing.cancel()
            }
        }
        FocusScheduleCoordinator.saveScheduledAlarmMetadata(appContext, null)
    }

    private fun buildPendingIntent(
        createIfMissing: Boolean,
        alarm: NextAlarmSchedule?
    ): PendingIntent? {
        val intent = Intent(appContext, FocusAlarmReceiver::class.java).apply {
            action = FocusScheduleCoordinator.ACTION_FOCUS_SCHEDULE_ALARM
            if (alarm != null) {
                putExtra(FocusScheduleCoordinator.EXTRA_ALARM_REASON, alarm.reason.name)
                putExtra(
                    FocusScheduleCoordinator.EXTRA_TASK_ID,
                    alarm.taskId ?: FocusScheduleCoordinator.NO_TASK_ID
                )
            }
        }
        val flags = if (createIfMissing) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        }
        return PendingIntent.getBroadcast(
            appContext,
            FocusScheduleCoordinator.ALARM_REQUEST_CODE,
            intent,
            flags
        )
    }
}
