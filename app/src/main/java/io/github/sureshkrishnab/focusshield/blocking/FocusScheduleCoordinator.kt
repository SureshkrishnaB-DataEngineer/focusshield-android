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
import io.github.sureshkrishnab.focusshield.repositories.FocusAppsRepository
import io.github.sureshkrishnab.focusshield.repositories.TaskRepository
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
    private val ioScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    private val appContext = context.applicationContext
    private val alarmPrefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val syncMutex = Mutex()
    private val stateLock = Any()

    @Volatile
    private var lastStartedTaskId: Long? = null

    @Volatile
    private var lastStartedTaskTitle: String? = null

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

    fun syncScheduleAsync() {
        ioScope.launch {
            syncSchedule()
        }
    }

    fun syncWithRepositories(
        taskRepository: TaskRepository,
        focusAppsRepository: FocusAppsRepository,
        nowMillis: Long = clock()
    ): FocusScheduleSyncResult {
        val tasks = taskRepository.tasks.value
        val blockedPackages = focusAppsRepository.apps.value
            .asSequence()
            .filter { it.isBlocked }
            .map { it.packageName }
            .toSet()

        return applySchedule(
            tasks = tasks,
            blockedPackages = blockedPackages,
            nowMillis = nowMillis
        )
    }

    fun onTasksChanged() {
        syncScheduleAsync()
    }

    fun onBlockedAppsChanged() {
        syncScheduleAsync()
    }

    fun onEmergencyPauseChanged() {
        syncScheduleAsync()
    }

    fun cancelScheduledAlarm() {
        synchronized(stateLock) {
            cancelAlarmInternal()
        }
    }

    private fun applySchedule(
        tasks: List<FocusTask>,
        blockedPackages: Set<String>,
        nowMillis: Long
    ): FocusScheduleSyncResult {
        return synchronized(stateLock) {
            val rawPauseUntil = runtimeStateStore.getEmergencyPauseUntilMillis()
            val effectivePauseUntil = if (
                FocusBlockerDecisionEngine.isEmergencyPauseActive(nowMillis, rawPauseUntil)
            ) {
                rawPauseUntil
            } else {
                if (rawPauseUntil > 0L) {
                    runtimeStateStore.clearEmergencyPause()
                }
                0L
            }

            val isEmergencyPaused = effectivePauseUntil > nowMillis
            val activeTask = FocusBlockerDecisionEngine.findActiveFocusTask(tasks, nowMillis)
            val hasBlockingPermissions = runCatching {
                permissionChecker.checkPermissions().isReady
            }.getOrDefault(false)

            val shouldRunService = activeTask != null &&
                !isEmergencyPaused &&
                blockedPackages.isNotEmpty() &&
                hasBlockingPermissions

            var serviceStartRestricted = false
            if (shouldRunService && activeTask != null) {
                val started = startOrUpdateMonitorService(activeTask)
                serviceStartRestricted = !started
            } else {
                stopMonitorService()
            }

            val nextAlarm = if (blockedPackages.isNotEmpty()) {
                FocusBlockerDecisionEngine.calculateNextAlarm(
                    tasks = tasks,
                    nowMillis = nowMillis,
                    emergencyPauseUntilMillis = effectivePauseUntil
                )
            } else {
                null
            }

            if (nextAlarm != null) {
                scheduleNextAlarmIfNeeded(nextAlarm, nowMillis)
            } else {
                cancelAlarmInternal()
            }

            FocusScheduleSyncResult(
                activeTask = activeTask,
                blockedAppsCount = blockedPackages.size,
                isEmergencyPaused = isEmergencyPaused,
                hasBlockingPermissions = hasBlockingPermissions,
                isMonitorServiceRequested = shouldRunService,
                serviceStartRestricted = serviceStartRestricted,
                nextAlarm = nextAlarm
            )
        }
    }

    private fun startOrUpdateMonitorService(activeTask: FocusTask): Boolean {
        val alreadyRunningForSameTask = isMonitorServiceRunning &&
            lastStartedTaskId == activeTask.id &&
            lastStartedTaskTitle == activeTask.title

        if (alreadyRunningForSameTask) {
            return true
        }

        val serviceIntent = Intent(appContext, FocusMonitorService::class.java).apply {
            action = if (isMonitorServiceRunning) {
                ACTION_SYNC_MONITORING
            } else {
                ACTION_START_MONITORING
            }
            putExtra(EXTRA_TASK_ID, activeTask.id)
            putExtra(EXTRA_TASK_TITLE, activeTask.title)
        }

        val started = runCatching {
            if (isMonitorServiceRunning) {
                appContext.startService(serviceIntent)
            } else {
                ContextCompat.startForegroundService(appContext, serviceIntent)
            }
            true
        }.getOrElse { error ->
            if (error is IllegalStateException || error is SecurityException) {
                false
            } else {
                false
            }
        }

        if (started) {
            lastStartedTaskId = activeTask.id
            lastStartedTaskTitle = activeTask.title
        }

        return started
    }

    private fun stopMonitorService() {
        lastStartedTaskId = null
        lastStartedTaskTitle = null

        val stopIntent = Intent(appContext, FocusMonitorService::class.java)
        runCatching {
            appContext.stopService(stopIntent)
        }
        isMonitorServiceRunning = false
    }

    private fun scheduleNextAlarmIfNeeded(
        schedule: NextAlarmSchedule,
        nowMillis: Long
    ) {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return

        val safeTriggerAt = schedule.triggerAtMillis.coerceAtLeast(nowMillis + MIN_ALARM_DELAY_MILLIS)
        val taskIdValue = schedule.taskId ?: NO_TASK_ID

        val existingPendingIntent = getAlarmPendingIntent(createIfMissing = false)
        val isDuplicateAlarm = existingPendingIntent != null &&
            alarmPrefs.getLong(KEY_ALARM_TRIGGER_AT, 0L) == safeTriggerAt &&
            alarmPrefs.getString(KEY_ALARM_REASON, null) == schedule.reason.name &&
            alarmPrefs.getLong(KEY_ALARM_TASK_ID, NO_TASK_ID) == taskIdValue

        if (isDuplicateAlarm) {
            return
        }

        val alarmIntent = buildAlarmIntent(schedule)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE,
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val scheduled = runCatching {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                safeTriggerAt,
                pendingIntent
            )
            true
        }.getOrDefault(false)

        if (scheduled) {
            alarmPrefs.edit()
                .putLong(KEY_ALARM_TRIGGER_AT, safeTriggerAt)
                .putString(KEY_ALARM_REASON, schedule.reason.name)
                .putLong(KEY_ALARM_TASK_ID, taskIdValue)
                .apply()
        }
    }

    private fun cancelAlarmInternal() {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val existingPendingIntent = getAlarmPendingIntent(createIfMissing = false)

        if (existingPendingIntent != null) {
            runCatching {
                alarmManager?.cancel(existingPendingIntent)
                existingPendingIntent.cancel()
            }
        }

        alarmPrefs.edit()
            .remove(KEY_ALARM_TRIGGER_AT)
            .remove(KEY_ALARM_REASON)
            .remove(KEY_ALARM_TASK_ID)
            .apply()
    }

    private fun buildAlarmIntent(schedule: NextAlarmSchedule? = null): Intent {
        return Intent(appContext, FocusAlarmReceiver::class.java).apply {
            action = ACTION_FOCUS_SCHEDULE_ALARM
            if (schedule != null) {
                putExtra(EXTRA_ALARM_REASON, schedule.reason.name)
                putExtra(EXTRA_TASK_ID, schedule.taskId ?: NO_TASK_ID)
            }
        }
    }

    private fun getAlarmPendingIntent(createIfMissing: Boolean): PendingIntent? {
        val flags = if (createIfMissing) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        }
        return PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE,
            buildAlarmIntent(),
            flags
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

        private const val ALARM_REQUEST_CODE = 5001
        private const val MIN_ALARM_DELAY_MILLIS = 1_000L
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
    }
}