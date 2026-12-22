package io.github.sureshkrishnab.focusshield.blocking

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import io.github.sureshkrishnab.focusshield.MainActivity
import io.github.sureshkrishnab.focusshield.R
import io.github.sureshkrishnab.focusshield.data.local.FocusRuntimeStateStore
import io.github.sureshkrishnab.focusshield.data.local.FocusShieldDatabase
import io.github.sureshkrishnab.focusshield.data.local.SharedPreferencesFocusRuntimeStateStore
import io.github.sureshkrishnab.focusshield.data.local.toModel
import io.github.sureshkrishnab.focusshield.models.FocusTask
import io.github.sureshkrishnab.focusshield.permissions.AndroidBlockingPermissionChecker
import io.github.sureshkrishnab.focusshield.permissions.BlockingPermissionChecker
import io.github.sureshkrishnab.focusshield.permissions.SystemProtectedPackagesResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FocusMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var database: FocusShieldDatabase
    private lateinit var runtimeStateStore: FocusRuntimeStateStore
    private lateinit var permissionChecker: BlockingPermissionChecker
    private lateinit var foregroundAppDetector: ForegroundAppDetector
    private lateinit var notificationManager: NotificationManager

    @Volatile
    private var protectedSystemPackages: Set<String> = emptySet()

    @Volatile
    private var cachedTasks: List<FocusTask> = emptyList()

    @Volatile
    private var cachedBlockedPackages: Set<String> = emptySet()

    @Volatile
    private var lastNotificationTaskId: Long? = null

    @Volatile
    private var lastNotificationMinutes: Int = -1

    @Volatile
    private var lastTriggeredPackage: String? = null

    @Volatile
    private var lastTriggeredAtMillis: Long = Long.MIN_VALUE

    private var monitorJob: Job? = null
    private var observersStarted = false

    override fun onCreate() {
        super.onCreate()
        database = FocusShieldDatabase.getInstance(applicationContext)
        runtimeStateStore = SharedPreferencesFocusRuntimeStateStore(applicationContext)
        permissionChecker = AndroidBlockingPermissionChecker(applicationContext)
        foregroundAppDetector = UsageStatsForegroundAppDetector(applicationContext)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        protectedSystemPackages = SystemProtectedPackagesResolver.resolve(applicationContext)

        ensureNotificationChannel()
        FocusScheduleCoordinator.setMonitorServiceRunning(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val initialTitle = intent?.getStringExtra(FocusScheduleCoordinator.EXTRA_TASK_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: getString(R.string.notification_focus_active_title)

        val notification = buildNotification(
            taskTitle = initialTitle,
            remainingMinutes = null
        )

        val startedForeground = runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
            true
        }.getOrElse {
            false
        }

        if (!startedForeground) {
            stopSelf()
            return START_NOT_STICKY
        }

        startRoomObserversIfNeeded()
        startMonitorLoopIfNeeded()

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        FocusScheduleCoordinator.setMonitorServiceRunning(false)
        monitorJob?.cancel()
        monitorJob = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startRoomObserversIfNeeded() {
        if (observersStarted) return
        observersStarted = true

        serviceScope.launch {
            database.taskDao().observeAllTasks().collect { entities ->
                cachedTasks = entities.map { it.toModel() }
            }
        }
        serviceScope.launch {
            database.blockedAppDao().observeAll().collect { entries ->
                cachedBlockedPackages = entries
                    .asSequence()
                    .filter { it.isBlocked }
                    .map { it.packageName }
                    .toSet()
            }
        }
    }

    private fun startMonitorLoopIfNeeded() {
        if (monitorJob?.isActive == true) return

        monitorJob = serviceScope.launch {
            // Seed initial snapshot synchronously so the very first check is accurate.
            cachedTasks = runCatching {
                database.taskDao().getAllTasks().map { it.toModel() }
            }.getOrDefault(emptyList())
            cachedBlockedPackages = runCatching {
                database.blockedAppDao().getBlockedPackageNames().toSet()
            }.getOrDefault(emptySet())

            while (isActive) {
                evaluateTick()
                delay(POLL_INTERVAL_MILLIS)
            }
        }
    }

    private fun evaluateTick() {
        val nowMillis = System.currentTimeMillis()
        val permissionsState = permissionChecker.checkPermissions()
        val pauseUntilMillis = runtimeStateStore.getEmergencyPauseUntilMillis()
        val tasks = cachedTasks
        val blockedPackages = cachedBlockedPackages

        if (
            !FocusBlockerDecisionEngine.shouldMonitor(
                tasks = tasks,
                nowMillis = nowMillis,
                permissionsState = permissionsState,
                blockedPackages = blockedPackages,
                emergencyPauseUntilMillis = pauseUntilMillis
            )
        ) {
            stopAndReschedule()
            return
        }

        val activeTask = FocusBlockerDecisionEngine.findActiveTask(tasks, nowMillis)
        if (activeTask != null) {
            val remainingMs = activeTask.remainingActiveMillisAt(nowMillis)
            val remainingMinutes = ((remainingMs + MINUTE_MS - 1L) / MINUTE_MS)
                .toInt()
                .coerceAtLeast(1)
            if (
                lastNotificationTaskId != activeTask.id ||
                lastNotificationMinutes != remainingMinutes
            ) {
                lastNotificationTaskId = activeTask.id
                lastNotificationMinutes = remainingMinutes
                runCatching {
                    notificationManager.notify(
                        NOTIFICATION_ID,
                        buildNotification(activeTask.title, remainingMinutes)
                    )
                }
            }
        }

        val foregroundPackage = foregroundAppDetector.getForegroundPackageName(nowMillis)
        val decision = FocusBlockerDecisionEngine.shouldBlockApp(
            foregroundPackage = foregroundPackage,
            tasks = tasks,
            blockedPackages = blockedPackages,
            nowMillis = nowMillis,
            permissionsState = permissionsState,
            ownPackageName = packageName,
            additionalExcludedPackages = protectedSystemPackages,
            emergencyPauseUntilMillis = pauseUntilMillis,
            lastTriggeredPackage = lastTriggeredPackage,
            lastTriggeredAtMillis = lastTriggeredAtMillis,
            cooldownMillis = FocusBlockerDecisionEngine.DEFAULT_COOLDOWN_MILLIS
        )

        if (decision is BlockingDecision.Block) {
            lastTriggeredPackage = decision.blockedPackageName
            lastTriggeredAtMillis = nowMillis
            runtimeStateStore.recordBlockedAttempt(nowMillis)
            launchBlockerActivity(decision)
        }
    }

    private fun launchBlockerActivity(decision: BlockingDecision.Block) {
        val blockerIntent = Intent(this, FocusBlockerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            putExtra(EXTRA_BLOCKED_PACKAGE, decision.blockedPackageName)
            putExtra(EXTRA_TASK_ID, decision.task.id)
            putExtra(EXTRA_TASK_TITLE, decision.task.title)
            putExtra(EXTRA_REMAINING_FOCUS_MILLIS, decision.remainingFocusMillis)
        }
        runCatching {
            startActivity(blockerIntent)
        }
    }

    private fun stopAndReschedule() {
        FocusScheduleCoordinator.setMonitorServiceRunning(false)
        FocusScheduleCoordinator.getInstance(applicationContext).syncScheduleAsync()
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
            enableVibration(false)
            enableLights(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun buildNotification(
        taskTitle: String,
        remainingMinutes: Int?
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            NOTIFICATION_CONTENT_REQUEST_CODE,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (remainingMinutes != null) {
            getString(R.string.notification_focus_active_body_minutes, remainingMinutes)
        } else {
            getString(R.string.notification_focus_active_body)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle(taskTitle)
            .setContentText(contentText)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "focus_shield_protection"
        const val NOTIFICATION_ID = 7001
        private const val NOTIFICATION_CONTENT_REQUEST_CODE = 7002

        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_REMAINING_FOCUS_MILLIS = "extra_remaining_focus_millis"

        const val POLL_INTERVAL_MILLIS = 1_000L
        private const val MINUTE_MS = 60_000L
    }
}
