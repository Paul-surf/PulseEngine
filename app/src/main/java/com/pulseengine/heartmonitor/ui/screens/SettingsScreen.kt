package com.pulseengine.heartmonitor.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.pulseengine.heartmonitor.data.ExerciseType
import com.pulseengine.heartmonitor.ui.AudioCue
import com.pulseengine.heartmonitor.ui.CountdownAudioMode
import com.pulseengine.heartmonitor.ui.ExerciseSettings
import com.pulseengine.heartmonitor.ui.ExerciseSettingsStore
import com.pulseengine.heartmonitor.ui.TimeStampRule
import com.pulseengine.heartmonitor.ui.theme.UiDesign
import com.pulseengine.heartmonitor.ui.VoiceProfile
import com.pulseengine.heartmonitor.ui.parseCountdownPrefixSeconds
import com.pulseengine.heartmonitor.ui.theme.DarkSurface
import com.pulseengine.heartmonitor.ui.theme.LightGray
import com.pulseengine.heartmonitor.ui.theme.PureWhite
import com.pulseengine.heartmonitor.ui.theme.RedAccent
import com.pulseengine.heartmonitor.ui.theme.silverGlow

@Composable
fun SettingsScreen(settingsStore: ExerciseSettingsStore) {
    val profiles by settingsStore.settings.collectAsState()
    val uiDesign by settingsStore.uiDesign.collectAsState()
    var selectedExerciseType by remember { mutableStateOf(ExerciseType.STANDARD) }
    var exerciseTypeMenuExpanded by remember { mutableStateOf(false) }
    val exerciseMenuRollProgress by animateFloatAsState(
        targetValue = if (exerciseTypeMenuExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "exerciseTypeMenuRoll"
    )
    val settings = profiles[selectedExerciseType] ?: ExerciseSettings()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", color = PureWhite, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(
            "Personalize timers and audio for each exercise type.",
            color = LightGray,
            fontSize = 14.sp
        )

        SettingsSection(title = "Exercise type") {
            Text("Editing settings for", color = LightGray, fontSize = 12.sp)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val menuPositionProvider = remember {
                    object : PopupPositionProvider {
                        override fun calculatePosition(
                            anchorBounds: IntRect,
                            windowSize: IntSize,
                            layoutDirection: LayoutDirection,
                            popupContentSize: IntSize
                        ): IntOffset {
                            val desiredLeft = if (layoutDirection == LayoutDirection.Ltr) {
                                anchorBounds.left
                            } else {
                                anchorBounds.right - popupContentSize.width
                            }
                            val maxLeft = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
                            val maxTop = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
                            return IntOffset(
                                x = desiredLeft.coerceIn(0, maxLeft),
                                y = anchorBounds.bottom.coerceIn(0, maxTop)
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { exerciseTypeMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite)
                ) {
                    Text(exerciseTypeLabel(selectedExerciseType), modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose exercise type")
                }
                if (exerciseTypeMenuExpanded) {
                    Popup(
                        popupPositionProvider = menuPositionProvider,
                        onDismissRequest = { exerciseTypeMenuExpanded = false },
                        properties = PopupProperties(focusable = true)
                    ) {
                        Column(
                            modifier = Modifier
                                .width(maxWidth)
                                .clip(RoundedCornerShape(12.dp))
                                .background(DarkSurface)
                                .silverGlow()
                                .border(1.dp, PureWhite.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                                .graphicsLayer {
                                    scaleY = exerciseMenuRollProgress
                                    transformOrigin = TransformOrigin(0.5f, 0f)
                                }
                        ) {
                            ExerciseType.values().forEach { type ->
                                DropdownMenuItem(
                                    text = { Text(exerciseTypeLabel(type)) },
                                    onClick = {
                                        selectedExerciseType = type
                                        exerciseTypeMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        SettingsSection(title = "Exercise display") {
            SettingsSwitchRow(
                title = "Countdown",
                description = if (selectedExerciseType in setOf(ExerciseType.STA, ExerciseType.CO2, ExerciseType.O2)) {
                    "Run the configured breath-up before the breath-hold exercise."
                } else {
                    "Show a 3–2–1 count before this exercise starts."
                },
                checked = settings.countdownEnabled,
                onCheckedChange = { settingsStore.update(selectedExerciseType, settings.copy(countdownEnabled = it)) }
            )
            SettingsDivider()
            SettingsSwitchRow(
                title = "Time counter",
                description = "Show elapsed time during this exercise.",
                checked = settings.timeCounterEnabled,
                onCheckedChange = { settingsStore.update(selectedExerciseType, settings.copy(timeCounterEnabled = it)) }
            )
        }

        if (selectedExerciseType in setOf(ExerciseType.STA, ExerciseType.CO2, ExerciseType.O2)) {
            SettingsSection(title = "Breath-hold countdown prefixes") {
                Text(
                    "Enter comma-separated seconds remaining, such as 60, 30, 20, 10. The starting duration is always announced; 5–1 stays fixed.",
                    color = LightGray,
                    fontSize = 12.sp
                )
                key(selectedExerciseType) {
                    CountdownPrefixEditor(
                        title = "Breath-up prefixes",
                        seconds = settings.breathUpPrefixSeconds,
                        onSave = { settingsStore.update(selectedExerciseType, settings.copy(breathUpPrefixSeconds = it)) }
                    )
                    if (selectedExerciseType == ExerciseType.CO2 || selectedExerciseType == ExerciseType.O2) {
                        CountdownPrefixEditor(
                            title = "Recovery prefixes",
                            seconds = settings.recoveryPrefixSeconds,
                            onSave = { settingsStore.update(selectedExerciseType, settings.copy(recoveryPrefixSeconds = it)) }
                        )
                    }
                }
            }
        }

        SettingsSection(title = "Countdown sound") {
            SettingsRadioRow(
                title = "Voice countdown",
                selected = settings.countdownAudioMode == CountdownAudioMode.VOICE,
                onClick = {
                    settingsStore.update(selectedExerciseType, settings.copy(countdownAudioMode = CountdownAudioMode.VOICE))
                }
            )
            SettingsRadioRow(
                title = "Beep countdown",
                selected = settings.countdownAudioMode == CountdownAudioMode.BEEP,
                onClick = {
                    settingsStore.update(selectedExerciseType, settings.copy(countdownAudioMode = CountdownAudioMode.BEEP))
                }
            )
        }

        SettingsSection(title = "Audio cues") {
            AudioCue.values().forEach { cue ->
                val enabled = cue in settings.enabledAudioCues
                SettingsSwitchRow(
                    title = cue.label,
                    description = null,
                    checked = enabled,
                    onCheckedChange = { checked ->
                        val updatedCues = if (checked) {
                            settings.enabledAudioCues + cue
                        } else {
                            settings.enabledAudioCues - cue
                        }
                        settingsStore.update(
                            selectedExerciseType,
                            settings.copy(enabledAudioCues = updatedCues)
                        )
                    }
                )
            }
        }

        SettingsSection(title = "Time stamps") {
            Text(
                "Each rule changes the cue interval from its start time until the next rule. Enter times in seconds; speech includes minutes and leftover seconds. For STA, CO₂, and O₂, timestamps apply only during active breath-holds, not breath-up or recovery.",
                color = LightGray,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (AudioCue.TIME_MILESTONE !in settings.enabledAudioCues) {
                Text("Enable Time stamps in Audio cues to use these rules.", color = LightGray, fontSize = 12.sp)
            } else {
                settings.timeStampRules.forEachIndexed { index, rule ->
                    key(selectedExerciseType, index) {
                        TimeStampRuleEditor(
                            rule = rule,
                            onChange = { updatedRule ->
                                val updatedRules = settings.timeStampRules.toMutableList()
                                updatedRules[index] = updatedRule
                                settingsStore.update(selectedExerciseType, settings.copy(timeStampRules = updatedRules))
                            },
                            onRemove = {
                                val updatedRules = settings.timeStampRules.toMutableList().apply { removeAt(index) }
                                settingsStore.update(selectedExerciseType, settings.copy(timeStampRules = updatedRules))
                            }
                        )
                    }
                }
                Text(
                    "Example: 0 / 60, then 600 / 30, then 900 / 15 (start time / interval, in seconds).",
                    color = LightGray,
                    fontSize = 11.sp
                )
                TextButton(onClick = {
                    val lastRule = settings.timeStampRules.lastOrNull() ?: TimeStampRule(0L, 60L)
                    val nextRule = TimeStampRule(
                        startAfterSeconds = lastRule.startAfterSeconds + maxOf(lastRule.intervalSeconds * 5L, 60L),
                        intervalSeconds = (lastRule.intervalSeconds / 2L).coerceAtLeast(1L)
                    )
                    settingsStore.update(
                        selectedExerciseType,
                        settings.copy(timeStampRules = settings.timeStampRules + nextRule)
                    )
                }) {
                    Text("+ ADD TIME STAMP RULE", color = RedAccent)
                }
            }
        }

        SettingsSection(title = "Voice type") {
            Text(
                "Voice profiles change the spoken countdown pitch. Speech is set to English.",
                color = LightGray,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            VoiceProfile.values().forEach { profile ->
                SettingsRadioRow(
                    title = profile.label,
                    selected = settings.voiceProfile == profile,
                    enabled = settings.countdownAudioMode == CountdownAudioMode.VOICE,
                    onClick = { settingsStore.update(selectedExerciseType, settings.copy(voiceProfile = profile)) }
                )
            }
        }

        if (selectedExerciseType == ExerciseType.STA) {
            SettingsSection(title = "Details graph") {
                Text(
                    "Choose how history graphs are displayed for STA exercises.",
                    color = LightGray,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                SettingsRadioRow(
                    title = "Simplified version (toggle breath-hold / recovery)",
                    selected = settings.simplifiedStaGraphEnabled,
                    onClick = { settingsStore.update(selectedExerciseType, settings.copy(simplifiedStaGraphEnabled = true)) }
                )
                SettingsRadioRow(
                    title = "Old version (4 graphs for STA)",
                    selected = !settings.simplifiedStaGraphEnabled,
                    onClick = { settingsStore.update(selectedExerciseType, settings.copy(simplifiedStaGraphEnabled = false)) }
                )
            }
        }

        SettingsSection(title = "Design") {
            Text(
                "Choose the panel colors and outline style used across the app.",
                color = LightGray,
                fontSize = 12.sp
            )
            UiDesign.values().forEach { design ->
                SettingsRadioRow(
                    title = if (design == UiDesign.ORIGINAL) "Original color palette" else design.label,
                    selected = uiDesign == design,
                    onClick = { settingsStore.updateUiDesign(design) }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun TimeStampRuleEditor(
    rule: TimeStampRule,
    onChange: (TimeStampRule) -> Unit,
    onRemove: () -> Unit
) {
    var startSeconds by remember(rule.startAfterSeconds) { mutableStateOf(rule.startAfterSeconds.toString()) }
    var intervalSeconds by remember(rule.intervalSeconds) { mutableStateOf(rule.intervalSeconds.toString()) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = startSeconds,
            onValueChange = { value ->
                if (value.all(Char::isDigit)) {
                    startSeconds = value
                    value.toLongOrNull()?.let { start ->
                        intervalSeconds.toLongOrNull()?.takeIf { it > 0L }?.let { interval ->
                            onChange(TimeStampRule(start.coerceAtMost(86_400L), interval.coerceAtMost(86_400L)))
                        }
                    }
                }
            },
            label = { Text("Start after (sec)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = settingsTextFieldColors(),
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedTextField(
            value = intervalSeconds,
            onValueChange = { value ->
                if (value.all(Char::isDigit)) {
                    intervalSeconds = value
                    value.toLongOrNull()?.takeIf { it > 0L }?.let { interval ->
                        startSeconds.toLongOrNull()?.let { start ->
                            onChange(TimeStampRule(start.coerceAtMost(86_400L), interval.coerceAtMost(86_400L)))
                        }
                    }
                }
            },
            label = { Text("Every (sec)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = settingsTextFieldColors(),
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Delete, contentDescription = "Remove time stamp rule", tint = LightGray)
        }
    }
}

@Composable
private fun CountdownPrefixEditor(
    title: String,
    seconds: List<Long>,
    onSave: (List<Long>) -> Unit
) {
    var draft by remember(seconds) { mutableStateOf(seconds.joinToString(", ")) }
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = draft,
            onValueChange = { value ->
                if (value.all { it.isDigit() || it == ',' || it.isWhitespace() }) draft = value
            },
            label = { Text(title) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            colors = settingsTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = { onSave(parseCountdownPrefixSeconds(draft)) }) {
            Text("SAVE $title", color = RedAccent)
        }
    }
}

@Composable
private fun settingsTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RedAccent,
    unfocusedBorderColor = LightGray,
    focusedTextColor = PureWhite,
    unfocusedTextColor = PureWhite,
    focusedLabelColor = RedAccent,
    unfocusedLabelColor = LightGray,
    cursorColor = RedAccent
)

@Composable
private fun exerciseTypeLabel(type: ExerciseType): String = when (type) {
    ExerciseType.STANDARD -> "Standard"
    ExerciseType.STA -> "STA"
    ExerciseType.CO2 -> "CO₂"
    ExerciseType.O2 -> "O₂"
    ExerciseType.SLEEP -> "Sleep"
    ExerciseType.DIVE -> "Dive"
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkSurface, RoundedCornerShape(12.dp))
            .silverGlow()
            .padding(16.dp)
    ) {
        Text(title, color = PureWhite, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    description: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = 8.dp)
        ) {
            Text(title, color = PureWhite, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            description?.let { Text(it, color = LightGray, fontSize = 12.sp) }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = RedAccent,
                uncheckedThumbColor = LightGray,
                uncheckedTrackColor = Color(0xFF454545)
            )
        )
    }
}

@Composable
private fun SettingsRadioRow(
    title: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = if (enabled) PureWhite else LightGray.copy(alpha = 0.55f),
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        RadioButton(
            selected = selected,
            onClick = if (enabled) onClick else null,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(
                selectedColor = RedAccent,
                unselectedColor = LightGray,
                disabledSelectedColor = RedAccent.copy(alpha = 0.45f),
                disabledUnselectedColor = LightGray.copy(alpha = 0.4f)
            )
        )
    }
}

@Composable
private fun SettingsDivider() {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(PureWhite.copy(alpha = 0.08f))
    )
}
