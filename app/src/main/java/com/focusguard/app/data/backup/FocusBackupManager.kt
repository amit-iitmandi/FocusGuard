package com.focusguard.app.data.backup

import com.focusguard.app.data.local.AppGroupEntity
import com.focusguard.app.data.local.AppLimitEntity
import com.focusguard.app.data.local.ScheduleEntity
import com.focusguard.app.data.prefs.FocusPreferences
import com.focusguard.app.domain.ChallengeType
import com.focusguard.app.domain.NudgeTone
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupLimit(
    val packageName: String,
    val appLabel: String,
    val dailyLimitMinutes: Int,
    val isEnabled: Boolean = true,
    val maxOpensPerDay: Int = 0,
    val delayToOpenSeconds: Int = 0,
    val intentPromptEnabled: Boolean = false
)

@Serializable
data class BackupGroup(
    val name: String,
    val dailyLimitMinutes: Int,
    val packagesCsv: String,
    val isEnabled: Boolean = true
)

@Serializable
data class BackupSchedule(
    val name: String,
    val daysMask: Int,
    val startMinute: Int,
    val endMinute: Int,
    val packagesCsv: String,
    val isEnabled: Boolean = true,
    val strictMode: Boolean = false
)

@Serializable
data class BackupSettings(
    val dailyGoalMinutes: Int = 180,
    val warningEnabled: Boolean = true,
    val strictCooldownSeconds: Int = 10,
    val longUseNudgeEnabled: Boolean = true,
    val longUseIntervalMinutes: Int = 20,
    val nudgeTone: String = NudgeTone.WITTY.key,
    val customNudgeMessage: String = "",
    val challengeType: String = ChallengeType.MIXED.key,
    val focusRewardEnabled: Boolean = true
)

@Serializable
data class FocusBackup(
    val schemaVersion: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val limits: List<BackupLimit> = emptyList(),
    val groups: List<BackupGroup> = emptyList(),
    val schedules: List<BackupSchedule> = emptyList(),
    val settings: BackupSettings = BackupSettings()
)

data class RestoreSummary(
    val limitsRestored: Int,
    val groupsRestored: Int,
    val schedulesRestored: Int
)

object FocusBackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportToJson(
        limits: List<AppLimitEntity>,
        groups: List<AppGroupEntity>,
        schedules: List<ScheduleEntity>,
        prefs: FocusPreferences
    ): String {
        val payload = FocusBackup(
            schemaVersion = 2,
            exportedAt = System.currentTimeMillis(),
            limits = limits.map {
                BackupLimit(
                    packageName = it.packageName,
                    appLabel = it.appLabel,
                    dailyLimitMinutes = it.dailyLimitMinutes,
                    isEnabled = it.isEnabled,
                    maxOpensPerDay = it.maxOpensPerDay,
                    delayToOpenSeconds = it.delayToOpenSeconds,
                    intentPromptEnabled = it.intentPromptEnabled
                )
            },
            groups = groups.map {
                BackupGroup(
                    name = it.name,
                    dailyLimitMinutes = it.dailyLimitMinutes,
                    packagesCsv = it.packagesCsv,
                    isEnabled = it.isEnabled
                )
            },
            schedules = schedules.map {
                BackupSchedule(
                    name = it.name,
                    daysMask = it.daysMask,
                    startMinute = it.startMinute,
                    endMinute = it.endMinute,
                    packagesCsv = it.packagesCsv,
                    isEnabled = it.isEnabled,
                    strictMode = it.strictMode
                )
            },
            settings = BackupSettings(
                dailyGoalMinutes = prefs.dailyGoalMinutes,
                warningEnabled = prefs.warningEnabled,
                strictCooldownSeconds = prefs.strictCooldownSeconds,
                longUseNudgeEnabled = prefs.longUseNudgeEnabled,
                longUseIntervalMinutes = prefs.longUseIntervalMinutes,
                nudgeTone = prefs.nudgeTone.key,
                customNudgeMessage = prefs.customNudgeMessage,
                challengeType = prefs.challengeType.key,
                focusRewardEnabled = prefs.focusRewardEnabled
            )
        )
        return json.encodeToString(payload)
    }

    fun parseBackup(rawJson: String): FocusBackup = json.decodeFromString<FocusBackup>(rawJson)
}
