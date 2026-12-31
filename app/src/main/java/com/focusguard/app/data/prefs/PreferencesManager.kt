package com.focusguard.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.focusguard.app.domain.ChallengeType
import com.focusguard.app.domain.NudgeTone
import com.focusguard.app.security.PinHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "focus_guard_settings")

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("SYSTEM", "Follow system"),
    LIGHT("LIGHT", "Light"),
    DARK("DARK", "Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

data class FocusPreferences(
    val monitoringEnabled: Boolean = true,
    val dailyGoalMinutes: Int = 180,
    val warningEnabled: Boolean = true,
    val strictCooldownSeconds: Int = 10,
    val longUseNudgeEnabled: Boolean = true,
    val longUseIntervalMinutes: Int = 20,
    val nudgeTone: NudgeTone = NudgeTone.WITTY,
    val customNudgeMessage: String = "",
    val challengeType: ChallengeType = ChallengeType.MIXED,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val useDynamicColor: Boolean = false,
    val pinLockEnabled: Boolean = false,
    val hasSeeded: Boolean = false,
    val focusRewardEnabled: Boolean = true,
    val earnedPer25Min: Int = 10,
    val earnedMinutesBalance: Int = 0,
    val dailyUnlockCount: Int = 0,
    val dailyUnlockDate: String = ""
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val WARNING_ENABLED = booleanPreferencesKey("warning_enabled")
        val STRICT_COOLDOWN = intPreferencesKey("strict_cooldown")
        val LONG_USE_NUDGE_ENABLED = booleanPreferencesKey("long_use_nudge_enabled")
        val LONG_USE_INTERVAL = intPreferencesKey("long_use_interval_minutes")
        val NUDGE_TONE = stringPreferencesKey("nudge_tone")
        val CUSTOM_NUDGE_MESSAGE = stringPreferencesKey("custom_nudge_message")
        val CHALLENGE_TYPE = stringPreferencesKey("challenge_type")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val HAS_SEEDED = booleanPreferencesKey("has_seeded")
        val FOCUS_REWARD_ENABLED = booleanPreferencesKey("focus_reward_enabled")
        val EARNED_PER_25_MIN = intPreferencesKey("earned_per_25_min")
        val EARNED_MINUTES_BALANCE = intPreferencesKey("earned_minutes_balance")
        val DAILY_UNLOCK_COUNT = intPreferencesKey("daily_unlock_count")
        val DAILY_UNLOCK_DATE = stringPreferencesKey("daily_unlock_date")
    }

    val preferencesFlow: Flow<FocusPreferences> = context.dataStore.data.map { p ->
        FocusPreferences(
            monitoringEnabled = p[Keys.MONITORING_ENABLED] ?: true,
            dailyGoalMinutes = p[Keys.DAILY_GOAL_MINUTES] ?: 180,
            warningEnabled = p[Keys.WARNING_ENABLED] ?: true,
            strictCooldownSeconds = p[Keys.STRICT_COOLDOWN] ?: 10,
            longUseNudgeEnabled = p[Keys.LONG_USE_NUDGE_ENABLED] ?: true,
            longUseIntervalMinutes = p[Keys.LONG_USE_INTERVAL] ?: 20,
            nudgeTone = NudgeTone.fromKey(p[Keys.NUDGE_TONE]),
            customNudgeMessage = p[Keys.CUSTOM_NUDGE_MESSAGE].orEmpty(),
            challengeType = ChallengeType.fromKey(p[Keys.CHALLENGE_TYPE]),
            themeMode = p[Keys.THEME_MODE]?.let { ThemeMode.fromKey(it) } ?: ThemeMode.DARK,
            useDynamicColor = p[Keys.DYNAMIC_COLOR] ?: false,
            pinLockEnabled = (p[Keys.PIN_ENABLED] ?: false) && !p[Keys.PIN_HASH].isNullOrBlank(),
            hasSeeded = p[Keys.HAS_SEEDED] ?: false,
            focusRewardEnabled = p[Keys.FOCUS_REWARD_ENABLED] ?: true,
            earnedPer25Min = p[Keys.EARNED_PER_25_MIN] ?: 10,
            earnedMinutesBalance = p[Keys.EARNED_MINUTES_BALANCE] ?: 0,
            dailyUnlockCount = p[Keys.DAILY_UNLOCK_COUNT] ?: 0,
            dailyUnlockDate = p[Keys.DAILY_UNLOCK_DATE].orEmpty()
        )
    }

    suspend fun getOnce(): FocusPreferences = preferencesFlow.first()

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(30, 720) }
    }

    suspend fun setWarningEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WARNING_ENABLED] = enabled }
    }

    suspend fun setStrictCooldownSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.STRICT_COOLDOWN] = seconds.coerceIn(0, 60) }
    }

    suspend fun setLongUseNudgeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LONG_USE_NUDGE_ENABLED] = enabled }
    }

    suspend fun setLongUseIntervalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.LONG_USE_INTERVAL] = minutes.coerceIn(1, 180) }
    }

    suspend fun setNudgeTone(tone: NudgeTone) {
        context.dataStore.edit { it[Keys.NUDGE_TONE] = tone.key }
    }

    suspend fun setCustomNudgeMessage(message: String) {
        context.dataStore.edit { it[Keys.CUSTOM_NUDGE_MESSAGE] = message.take(220) }
    }

    suspend fun setChallengeType(type: ChallengeType) {
        context.dataStore.edit { it[Keys.CHALLENGE_TYPE] = type.key }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setHasSeeded(seeded: Boolean) {
        context.dataStore.edit { it[Keys.HAS_SEEDED] = seeded }
    }

    suspend fun setFocusRewardEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FOCUS_REWARD_ENABLED] = enabled }
    }

    suspend fun addEarnedMinutes(minutes: Int) {
        if (minutes <= 0) return
        context.dataStore.edit {
            val current = it[Keys.EARNED_MINUTES_BALANCE] ?: 0
            it[Keys.EARNED_MINUTES_BALANCE] = (current + minutes).coerceAtMost(600)
        }
    }

    suspend fun spendEarnedMinutes(minutes: Int): Boolean {
        var success = false
        context.dataStore.edit {
            val current = it[Keys.EARNED_MINUTES_BALANCE] ?: 0
            if (current >= minutes && minutes > 0) {
                it[Keys.EARNED_MINUTES_BALANCE] = current - minutes
                success = true
            }
        }
        return success
    }

    /** Returns 1, 2, or 3 based on how many puzzle unlocks were already used today. */
    fun unlockDifficultyFor(prefs: FocusPreferences, todayKey: String): Int {
        val countToday = if (prefs.dailyUnlockDate == todayKey) prefs.dailyUnlockCount else 0
        return (countToday + 1).coerceIn(1, 3)
    }

    suspend fun incrementDailyUnlockCount(todayKey: String) {
        context.dataStore.edit {
            val prevDate = it[Keys.DAILY_UNLOCK_DATE].orEmpty()
            val prevCount = if (prevDate == todayKey) (it[Keys.DAILY_UNLOCK_COUNT] ?: 0) else 0
            it[Keys.DAILY_UNLOCK_DATE] = todayKey
            it[Keys.DAILY_UNLOCK_COUNT] = prevCount + 1
        }
    }

    suspend fun setPin(pin: String) {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hashPin(pin, salt)
        context.dataStore.edit {
            it[Keys.PIN_SALT] = salt
            it[Keys.PIN_HASH] = hash
            it[Keys.PIN_ENABLED] = true
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = context.dataStore.data.first()
        val salt = prefs[Keys.PIN_SALT] ?: return false
        val hash = prefs[Keys.PIN_HASH] ?: return false
        return PinHasher.verifyPin(pin, salt, hash)
    }

    suspend fun disablePin() {
        context.dataStore.edit {
            it[Keys.PIN_ENABLED] = false
            it.remove(Keys.PIN_HASH)
            it.remove(Keys.PIN_SALT)
        }
    }
}
