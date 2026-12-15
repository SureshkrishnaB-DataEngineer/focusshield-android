package io.github.sureshkrishnab.focusshield.blocking

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.PowerManager
import io.github.sureshkrishnab.focusshield.permissions.AndroidBlockingPermissionChecker
import io.github.sureshkrishnab.focusshield.permissions.BlockingPermissionChecker

interface ForegroundAppDetector {
    fun getForegroundPackageName(nowMillis: Long = System.currentTimeMillis()): String?
}

class UsageStatsForegroundAppDetector(
    context: Context,
    private val permissionChecker: BlockingPermissionChecker = AndroidBlockingPermissionChecker(context),
    private val eventLookbackMillis: Long = DEFAULT_EVENT_LOOKBACK_MILLIS,
    private val statsFallbackLookbackMillis: Long = DEFAULT_STATS_FALLBACK_LOOKBACK_MILLIS
) : ForegroundAppDetector {

    private sealed interface EventQueryResult {
        data class Found(val packageName: String) : EventQueryResult
        data object ScreenInactive : EventQueryResult
        data object NotFound : EventQueryResult
    }

    private val appContext = context.applicationContext

    override fun getForegroundPackageName(nowMillis: Long): String? {
        if (nowMillis <= 0L) return null
        if (!hasUsageAccessPermission()) return null
        if (!isDeviceInteractive()) return null

        val usageStatsManager = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return null

        return when (val eventResult = queryRecentResumedPackage(usageStatsManager, nowMillis)) {
            is EventQueryResult.Found -> eventResult.packageName
            EventQueryResult.ScreenInactive -> null
            EventQueryResult.NotFound -> queryMostRecentUsageStatsPackage(usageStatsManager, nowMillis)
        }
    }

    private fun hasUsageAccessPermission(): Boolean {
        return runCatching {
            permissionChecker.checkPermissions().hasUsageAccess
        }.getOrDefault(false)
    }

    private fun isDeviceInteractive(): Boolean {
        return runCatching {
            val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            powerManager?.isInteractive ?: true
        }.getOrDefault(true)
    }

    private fun queryRecentResumedPackage(
        usageStatsManager: UsageStatsManager,
        nowMillis: Long
    ): EventQueryResult {
        val safeLookback = eventLookbackMillis.coerceAtLeast(MIN_LOOKBACK_MILLIS)
        val startMillis = (nowMillis - safeLookback).coerceAtLeast(0L)

        return runCatching {
            val usageEvents = usageStatsManager.queryEvents(startMillis, nowMillis)
                ?: return@runCatching EventQueryResult.NotFound

            val event = UsageEvents.Event()
            var latestResumedPackage: String? = null
            var latestResumedTime = -1L
            var screenInactiveAfterResume = false

            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        val pkg = event.packageName?.trim().orEmpty()
                        if (pkg.isNotEmpty() && event.timeStamp >= latestResumedTime) {
                            latestResumedPackage = pkg
                            latestResumedTime = event.timeStamp
                            screenInactiveAfterResume = false
                        }
                    }

                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                        if (event.timeStamp >= latestResumedTime) {
                            screenInactiveAfterResume = true
                        }
                    }
                }
            }

            when {
                screenInactiveAfterResume -> EventQueryResult.ScreenInactive
                latestResumedPackage != null -> EventQueryResult.Found(latestResumedPackage)
                else -> EventQueryResult.NotFound
            }
        }.getOrDefault(EventQueryResult.NotFound)
    }

    private fun queryMostRecentUsageStatsPackage(
        usageStatsManager: UsageStatsManager,
        nowMillis: Long
    ): String? {
        val safeLookback = statsFallbackLookbackMillis.coerceAtLeast(MIN_LOOKBACK_MILLIS)
        val startMillis = (nowMillis - safeLookback).coerceAtLeast(0L)

        return runCatching {
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startMillis,
                nowMillis
            ).orEmpty()

            stats
                .asSequence()
                .filter { entry ->
                    entry.lastTimeUsed > 0L && !entry.packageName.isNullOrBlank()
                }
                .maxByOrNull { entry -> entry.lastTimeUsed }
                ?.packageName
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    companion object {
        const val DEFAULT_EVENT_LOOKBACK_MILLIS = 120_000L
        const val DEFAULT_STATS_FALLBACK_LOOKBACK_MILLIS = 60 * 60_000L
        private const val MIN_LOOKBACK_MILLIS = 1_000L
    }
}