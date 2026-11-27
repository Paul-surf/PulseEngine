package com.pulseengine.heartmonitor.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
import com.pulseengine.heartmonitor.ui.HistoryGraphDisplayMode
import com.pulseengine.heartmonitor.ui.ExerciseViewModel
import com.pulseengine.heartmonitor.ui.TimeStampRule
import com.pulseengine.heartmonitor.ui.VoiceProfile
import com.pulseengine.heartmonitor.ui.parseCountdownPrefixSeconds
import com.pulseengine.heartmonitor.ui.theme.DarkSurface
import com.pulseengine.heartmonitor.ui.theme.LightGray
import com.pulseengine.heartmonitor.ui.theme.PureWhite
import com.pulseengine.heartmonitor.ui.theme.RedAccent
import com.pulseengine.heartmonitor.ui.theme.UiDesign
import com.pulseengine.heartmonitor.ui.theme.silverGlow

@Composable
fun SettingsScreen(
    settingsStore: ExerciseSettingsStore,
    exerciseViewModel: ExerciseViewModel? = null
) {
    val currentExerciseType by exerciseViewModel?.selectedType?.collectAsState()
        ?: remember { mutableStateOf(ExerciseType.STANDARD) }
    var selectedExerciseType by remember(currentExerciseType) { mutableStateOf(currentExerciseType) }

    val profiles by settingsStore.settings.collectAsState()
    val uiDesign by settingsStore.uiDesign.collectAsState()
    var exerciseTypeMenuExpanded by remember { mutableStateOf(false) }
    val exerciseMenuRollProgress by animateFloatAsState(
        targetValue = if (exerciseTypeMenuExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "exerciseTypeMenuRoll"
    )
    val settings = profiles[selectedExerciseType] ?: ExerciseSettings()

    // Gateway expansion states
    var exerciseGatewayExpanded by remember { mutableStateOf(false) }
    var historyGatewayExpanded by remember { mutableStateOf(false) }
    var designGatewayExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text("Settings", color = PureWhite, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Select a category gateway below to configure specific options without clutter.",
                color = LightGray,
                fontSize = 14.sp
            )
        }

        // GATEWAY PANEL 1: EXERCISE SETTINGS
        GatewayPanel(
            badge = "1. Exercise Settings",
            title = "Exercise Mode Settings",
            description = "Timers, countdowns, audio cues, and speech rules for each exercise mode.",
            icon = Icons.Filled.Tune,
            expanded = exerciseGatewayExpanded,
            onToggle = { exerciseGatewayExpanded = !exerciseGatewayExpanded }
        ) {
            // Exercise Type Dropdown Selector
            SettingsSubSection(title = "Exercise Mode Target") {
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

            // Exercise Display
            SettingsSubSection(title = "Exercise Display") {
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

            // Breath-Hold Countdown Prefixes
            if (selectedExerciseType in setOf(ExerciseType.STA, ExerciseType.CO2, ExerciseType.O2)) {
                SettingsSubSection(title = "Breath-Hold Countdown Prefixes") {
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

            // Countdown Sound
            SettingsSubSection(title = "Countdown Sound") {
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

            // Audio Cues
            SettingsSubSection(title = "Audio Cues") {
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

            // Time Stamps
            SettingsSubSection(title = "Time Stamps") {
                Text(
                    "Each rule changes the cue interval from its start time until the next rule. Enter times in seconds; speech includes minutes and leftover seconds. For STA, CO₂, and O₂, timestamps apply only during active breath-holds, not breath-up or recovery.",
                    color = LightGray,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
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

            // Voice Type
            SettingsSubSection(title = "Voice Type") {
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
        }

        // GATEWAY PANEL 2: HISTORY DETAILS SETTINGS
        GatewayPanel(
            badge = "2. History Details Settings",
            title = "History & Session Graph Display",
            description = "Configure how saved workout sessions and graphs are displayed in History.",
            icon = Icons.Filled.BarChart,
            expanded = historyGatewayExpanded,
            onToggle = { historyGatewayExpanded = !historyGatewayExpanded }
        ) {
            SettingsSubSection(title = "STA Details Graph Layout") {
                val staGraphDisplayMode = profiles[ExerciseType.STA]?.historyGraphDisplayMode
                    ?: HistoryGraphDisplayMode.SIMPLIFIED
                Text(
                    "Choose how history graphs are displayed for STA exercises.",
                    color = LightGray,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                SettingsRadioRow(
                    title = "Simplified Toggles",
                    selected = staGraphDisplayMode == HistoryGraphDisplayMode.SIMPLIFIED,
                    onClick = { settingsStore.update(ExerciseType.STA, (profiles[ExerciseType.STA] ?: ExerciseSettings()).copy(historyGraphDisplayMode = HistoryGraphDisplayMode.SIMPLIFIED)) }
                )
                SettingsRadioRow(
                    title = "Complete Graphs",
                    selected = staGraphDisplayMode == HistoryGraphDisplayMode.COMPLEX,
                    onClick = { settingsStore.update(ExerciseType.STA, (profiles[ExerciseType.STA] ?: ExerciseSettings()).copy(historyGraphDisplayMode = HistoryGraphDisplayMode.COMPLEX)) }
                )
                SettingsRadioRow(
                    title = "Multiple Graphs",
                    selected = staGraphDisplayMode == HistoryGraphDisplayMode.FULL,
                    onClick = { settingsStore.update(ExerciseType.STA, (profiles[ExerciseType.STA] ?: ExerciseSettings()).copy(historyGraphDisplayMode = HistoryGraphDisplayMode.FULL)) }
                )
            }
        }

        // GATEWAY PANEL 3: DESIGN SETTINGS
        GatewayPanel(
            badge = "3. Design Settings",
            title = "Visual & Panel Theme",
            description = "Choose the panel colors, outline style, and glow effects used across the app.",
            icon = Icons.Filled.Palette,
            expanded = designGatewayExpanded,
            onToggle = { designGatewayExpanded = !designGatewayExpanded }
        ) {
            SettingsSubSection(title = "App Theme & Accent Style") {
                UiDesign.values().forEach { design ->
                    SettingsRadioRow(
                        title = if (design == UiDesign.ORIGINAL) "Original color palette" else design.label,
                        selected = uiDesign == design,
                        onClick = { settingsStore.updateUiDesign(design) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun GatewayPanel(
    badge: String,
    title: String,
    description: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkSurface, RoundedCornerShape(16.dp))
            .silverGlow()
            .border(
                width = if (expanded) 1.5.dp else 1.dp,
                color = if (expanded) RedAccent else PureWhite.copy(alpha = 0.12f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onToggle)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(if (expanded) RedAccent.copy(alpha = 0.2f) else Color(0xFF222228), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (expanded) RedAccent else PureWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = badge.uppercase(),
                        color = RedAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    Text(title, color = PureWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = PureWhite
            )
        }

        if (!expanded) {
            Text(description, color = LightGray, fontSize = 13.sp)
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsDivider()
                Spacer(modifier = Modifier.height(4.dp))
                content()
            }
        }
    }
}

@Composable
private fun SettingsSubSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF16161A), RoundedCornerShape(12.dp))
            .border(1.dp, PureWhite.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, color = PureWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        content()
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
