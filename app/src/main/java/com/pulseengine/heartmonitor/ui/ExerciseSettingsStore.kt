package com.pulseengine.heartmonitor.ui

import android.content.Context
import android.content.SharedPreferences
import com.pulseengine.heartmonitor.data.ExerciseType
import com.pulseengine.heartmonitor.ui.theme.UiDesign
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CountdownAudioMode {
    VOICE,
    BEEP
}

enum class HistoryGraphDisplayMode {
    SIMPLIFIED,
    FULL,
    COMPLEX
}

enum class VoiceProfile(val label: String, val pitch: Float) {
    SYSTEM("System default", 1.0f),
    HIGH("Higher voice", 1.15f),
    LOW("Lower voice", 0.85f)
}

enum class AudioCue(val label: String) {
    COUNTDOWN("Countdown numbers"),
    SESSION_START("Session start"),
    TIME_MILESTONE("Time stamps"),
    SESSION_END("Session complete")
}

data class TimeStampRule(
    val startAfterSeconds: Long,
    val intervalSeconds: Long
)

data class ExerciseSettings(
    val countdownEnabled: Boolean = true,
    val timeCounterEnabled: Boolean = true,
    val countdownAudioMode: CountdownAudioMode = CountdownAudioMode.VOICE,
    val voiceProfile: VoiceProfile = VoiceProfile.SYSTEM,
    val enabledAudioCues: Set<AudioCue> = AudioCue.values().toSet(),
    val timeStampRules: List<TimeStampRule> = listOf(TimeStampRule(0L, 60L)),
    val breathUpPrefixSeconds: List<Long> = DEFAULT_COUNTDOWN_PREFIX_SECONDS,
    val recoveryPrefixSeconds: List<Long> = DEFAULT_COUNTDOWN_PREFIX_SECONDS,
    val historyGraphDisplayMode: HistoryGraphDisplayMode = HistoryGraphDisplayMode.SIMPLIFIED
)

class ExerciseSettingsStore(context: Context) {
    private val preferences: SharedPreferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<Map<ExerciseType, ExerciseSettings>> = _settings.asStateFlow()
    private val _uiDesign = MutableStateFlow(loadUiDesign())
    val uiDesign: StateFlow<UiDesign> = _uiDesign.asStateFlow()

    fun updateUiDesign(design: UiDesign) {
        preferences.edit().putString(KEY_UI_DESIGN, design.name).apply()
        _uiDesign.value = design
    }

    fun update(type: ExerciseType, settings: ExerciseSettings) {
        val normalizedSettings = settings.copy(
            breathUpPrefixSeconds = normalizeCountdownPrefixSeconds(settings.breathUpPrefixSeconds),
            recoveryPrefixSeconds = normalizeCountdownPrefixSeconds(settings.recoveryPrefixSeconds)
        )
        val prefix = type.name.lowercase() + "_"
        preferences.edit()
            .putBoolean(prefix + KEY_COUNTDOWN_ENABLED, normalizedSettings.countdownEnabled)
            .putBoolean(prefix + KEY_TIME_COUNTER_ENABLED, normalizedSettings.timeCounterEnabled)
            .putString(prefix + KEY_COUNTDOWN_AUDIO_MODE, normalizedSettings.countdownAudioMode.name)
            .putString(prefix + KEY_VOICE_PROFILE, normalizedSettings.voiceProfile.name)
            .putStringSet(prefix + KEY_ENABLED_AUDIO_CUES, normalizedSettings.enabledAudioCues.map { it.name }.toSet())
            .putString(prefix + KEY_TIME_STAMP_RULES, serializeRules(normalizedSettings.timeStampRules))
            .putString(prefix + KEY_BREATH_UP_PREFIX_SECONDS, serializePrefix(normalizedSettings.breathUpPrefixSeconds))
            .putString(prefix + KEY_RECOVERY_PREFIX_SECONDS, serializePrefix(normalizedSettings.recoveryPrefixSeconds))
            .putString(prefix + KEY_HISTORY_GRAPH_DISPLAY_MODE, normalizedSettings.historyGraphDisplayMode.name)
            .apply()
        _settings.value = _settings.value + (type to normalizedSettings)
    }

    private fun loadSettings(): Map<ExerciseType, ExerciseSettings> {
        val legacy = loadProfile("", ExerciseSettings())
        return ExerciseType.values().associateWith { type ->
            loadProfile(type.name.lowercase() + "_", legacy)
        }
    }

    private fun loadUiDesign(): UiDesign = preferences.getString(KEY_UI_DESIGN, null)
        ?.let { saved -> UiDesign.values().firstOrNull { it.name == saved } }
        ?: UiDesign.ORIGINAL

    private fun loadProfile(prefix: String, fallback: ExerciseSettings): ExerciseSettings {
        val cueKey = prefix + KEY_ENABLED_AUDIO_CUES
        val storedCueNames = preferences.getStringSet(cueKey, null)
        val ruleKey = prefix + KEY_TIME_STAMP_RULES
        val storedRules = preferences.getString(ruleKey, null)
        return ExerciseSettings(
            countdownEnabled = preferences.getBoolean(prefix + KEY_COUNTDOWN_ENABLED, fallback.countdownEnabled),
            timeCounterEnabled = preferences.getBoolean(prefix + KEY_TIME_COUNTER_ENABLED, fallback.timeCounterEnabled),
            countdownAudioMode = preferences.getString(prefix + KEY_COUNTDOWN_AUDIO_MODE, null)
                ?.let { stored -> CountdownAudioMode.values().firstOrNull { it.name == stored } }
                ?: fallback.countdownAudioMode,
            voiceProfile = preferences.getString(prefix + KEY_VOICE_PROFILE, null)
                ?.let { stored -> VoiceProfile.values().firstOrNull { it.name == stored } }
                ?: fallback.voiceProfile,
            enabledAudioCues = if (preferences.contains(cueKey)) {
                storedCueNames.orEmpty().mapNotNull { stored -> AudioCue.values().firstOrNull { it.name == stored } }.toSet()
            } else {
                fallback.enabledAudioCues
            },
            timeStampRules = if (storedRules != null) parseRules(storedRules) else fallback.timeStampRules,
            breathUpPrefixSeconds = preferences.getString(prefix + KEY_BREATH_UP_PREFIX_SECONDS, null)
                ?.let(::parseCountdownPrefixSeconds)
                ?: fallback.breathUpPrefixSeconds,
            recoveryPrefixSeconds = preferences.getString(prefix + KEY_RECOVERY_PREFIX_SECONDS, null)
                ?.let(::parseCountdownPrefixSeconds)
                ?: fallback.recoveryPrefixSeconds,
            historyGraphDisplayMode = preferences.getString(prefix + KEY_HISTORY_GRAPH_DISPLAY_MODE, null)
                ?.let { stored -> HistoryGraphDisplayMode.values().firstOrNull { it.name == stored } }
                ?: if (preferences.getBoolean(prefix + KEY_SIMPLIFIED_STA_GRAPH_ENABLED, fallback.historyGraphDisplayMode == HistoryGraphDisplayMode.SIMPLIFIED)) {
                    HistoryGraphDisplayMode.SIMPLIFIED
                } else {
                    HistoryGraphDisplayMode.FULL
                }
        )
    }

    private fun serializeRules(rules: List<TimeStampRule>): String = rules.joinToString(";") {
        "${it.startAfterSeconds.coerceAtLeast(0L)},${it.intervalSeconds.coerceAtLeast(1L)}"
    }

    private fun parseRules(value: String): List<TimeStampRule> = value.split(';').mapNotNull { entry ->
        val values = entry.split(',')
        val start = values.getOrNull(0)?.toLongOrNull()?.coerceAtLeast(0L)
        val interval = values.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
        if (start != null && interval != null) TimeStampRule(start, interval) else null
    }

    private fun serializePrefix(seconds: List<Long>): String = seconds.joinToString(",")

    private companion object {
        const val PREFERENCES_NAME = "exercise_settings"
        const val KEY_COUNTDOWN_ENABLED = "countdown_enabled"
        const val KEY_TIME_COUNTER_ENABLED = "time_counter_enabled"
        const val KEY_HISTORY_GRAPH_DISPLAY_MODE = "history_graph_display_mode"
        const val KEY_COUNTDOWN_AUDIO_MODE = "countdown_audio_mode"
        const val KEY_VOICE_PROFILE = "voice_profile"
        const val KEY_ENABLED_AUDIO_CUES = "enabled_audio_cues"
        const val KEY_TIME_STAMP_RULES = "timestamp_rules"
        const val KEY_BREATH_UP_PREFIX_SECONDS = "breath_up_prefix_seconds"
        const val KEY_RECOVERY_PREFIX_SECONDS = "recovery_prefix_seconds"
        const val KEY_SIMPLIFIED_STA_GRAPH_ENABLED = "simplified_sta_graph_enabled"
        const val KEY_UI_DESIGN = "ui_design"
    }
}
