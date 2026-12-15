package io.github.sureshkrishnab.focusshield.data.local

import android.content.Context
import java.util.Calendar

interface FocusRuntimeStateStore {
    fun getEmergencyPauseUntilMillis(): Long
    fun setEmergencyPauseUntilMillis(untilMillis: Long)
    fun clearEmergencyPause()

    fun isEmergencyPauseActive(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return getEmergencyPauseUntilMillis() > nowMillis
    }

    fun remainingEmergencyPauseMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        return (getEmergencyPauseUntilMillis() - nowMillis).coerceAtLeast(0L)
    }

    fun getBlockedTodayCount(nowMillis: Long = System.currentTimeMillis()): Int
    fun recordBlockedAttempt(nowMillis: Long = System.currentTimeMillis()): Int
    fun resetBlockedTodayCount(nowMillis: Long = System.currentTimeMillis())
}

internal fun localDayKey(timeMillis: Long): Long {
    val calendar = Calendar.getInstance().apply { timeInMillis = timeMillis }
    val year = calendar.get(Calendar.YEAR).toLong()
    val month = (calendar.get(Calendar.MONTH) + 1).toLong()
    val day = calendar.get(Calendar.DAY_OF_MONTH).toLong()
    return (year * 10_000L) + (month * 100L) + day
}

class InMemoryFocusRuntimeStateStore(
    private val dayKeyProvider: (Long) -> Long = ::localDayKey
) : FocusRuntimeStateStore {

    private var pauseUntilMillis: Long = 0L
    private var blockedCount: Int = 0
    private var blockedDayKey: Long = -1L

    override fun getEmergencyPauseUntilMillis(): Long = pauseUntilMillis

    override fun setEmergencyPauseUntilMillis(untilMillis: Long) {
        pauseUntilMillis = untilMillis.coerceAtLeast(0L)
    }

    override fun clearEmergencyPause() {
        pauseUntilMillis = 0L
    }

    override fun getBlockedTodayCount(nowMillis: Long): Int {
        val today = dayKeyProvider(nowMillis)
        return if (blockedDayKey == today) blockedCount else 0
    }

    override fun recordBlockedAttempt(nowMillis: Long): Int {
        val today = dayKeyProvider(nowMillis)
        if (blockedDayKey != today) {
            blockedDayKey = today
            blockedCount = 0
        }
        blockedCount += 1
        return blockedCount
    }

    override fun resetBlockedTodayCount(nowMillis: Long) {
        blockedDayKey = dayKeyProvider(nowMillis)
        blockedCount = 0
    }
}

class SharedPreferencesFocusRuntimeStateStore(
    context: Context,
    private val dayKeyProvider: (Long) -> Long = ::localDayKey
) : FocusRuntimeStateStore {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun getEmergencyPauseUntilMillis(): Long {
        return prefs.getLong(KEY_EMERGENCY_PAUSE_UNTIL, 0L)
    }

    override fun setEmergencyPauseUntilMillis(untilMillis: Long) {
        prefs.edit()
            .putLong(KEY_EMERGENCY_PAUSE_UNTIL, untilMillis.coerceAtLeast(0L))
            .apply()
    }

    override fun clearEmergencyPause() {
        prefs.edit()
            .putLong(KEY_EMERGENCY_PAUSE_UNTIL, 0L)
            .apply()
    }

    override fun getBlockedTodayCount(nowMillis: Long): Int {
        val today = dayKeyProvider(nowMillis)
        val savedDay = prefs.getLong(KEY_BLOCKED_DAY_KEY, -1L)
        return if (savedDay == today) {
            prefs.getInt(KEY_BLOCKED_TODAY_COUNT, 0).coerceAtLeast(0)
        } else {
            0
        }
    }

    override fun recordBlockedAttempt(nowMillis: Long): Int {
        val today = dayKeyProvider(nowMillis)
        val current = getBlockedTodayCount(nowMillis)
        val next = current + 1
        prefs.edit()
            .putLong(KEY_BLOCKED_DAY_KEY, today)
            .putInt(KEY_BLOCKED_TODAY_COUNT, next)
            .apply()
        return next
    }

    override fun resetBlockedTodayCount(nowMillis: Long) {
        val today = dayKeyProvider(nowMillis)
        prefs.edit()
            .putLong(KEY_BLOCKED_DAY_KEY, today)
            .putInt(KEY_BLOCKED_TODAY_COUNT, 0)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "focusshield_runtime_state"
        private const val KEY_EMERGENCY_PAUSE_UNTIL = "emergency_pause_until_millis"
        private const val KEY_BLOCKED_DAY_KEY = "blocked_count_day_key"
        private const val KEY_BLOCKED_TODAY_COUNT = "blocked_today_count"
    }
}