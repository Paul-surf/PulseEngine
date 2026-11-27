package com.pulseengine.heartmonitor.ui.screens

import android.content.Intent
import android.os.Build
import android.media.ToneGenerator
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Locale
import com.pulseengine.heartmonitor.data.ExerciseType
import com.pulseengine.heartmonitor.data.ExerciseEntity
import com.pulseengine.heartmonitor.ui.ExerciseViewModel
import com.pulseengine.heartmonitor.ui.BleViewModel
import com.pulseengine.heartmonitor.ui.AudioCue
import com.pulseengine.heartmonitor.ui.ExerciseAudioCuePlayer
import com.pulseengine.heartmonitor.ui.ExerciseSettings
import com.pulseengine.heartmonitor.ui.ExerciseSettingsStore
import com.pulseengine.heartmonitor.ui.HistoryGraphDisplayMode
import com.pulseengine.heartmonitor.ui.activeBreathHoldElapsedSeconds
import com.pulseengine.heartmonitor.ui.breathUpCountdownAnnouncement
import com.pulseengine.heartmonitor.ui.isTimeStampDue
import com.pulseengine.heartmonitor.ui.spokenDuration
import com.pulseengine.heartmonitor.ui.theme.*
import com.pulseengine.heartmonitor.service.TrackingService
import com.pulseengine.heartmonitor.bluetooth.model.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.roundToLong

import com.pulseengine.heartmonitor.ui.ExerciseState
import com.pulseengine.heartmonitor.ui.ApneaTablePhase
import com.pulseengine.heartmonitor.ui.Co2Difficulty
import com.pulseengine.heartmonitor.ui.apneaTableRecoveryDurationSeconds
import com.pulseengine.heartmonitor.ui.recoveryCountdownAnnouncement

fun getPulseZone(bpm: Int): String {
    return when {
        bpm == 0 -> "Pulse"
        bpm < 60 -> "Relaxed"
        bpm < 100 -> "Resting"
        bpm < 120 -> "Zone 1"
        bpm < 140 -> "Zone 2"
        bpm < 160 -> "Zone 3"
        bpm < 180 -> "Zone 4"
        else -> "Zone 5"
    }
}

@Composable
fun TrackerScreen(
    viewModel: ExerciseViewModel? = null,
    bleViewModel: BleViewModel? = null,
    settingsStore: ExerciseSettingsStore? = null
) {
    val state by viewModel?.exerciseState?.collectAsState(initial = ExerciseState.IDLE) ?: remember { mutableStateOf(ExerciseState.IDLE) }
    val timeElapsed by viewModel?.timeElapsed?.collectAsState(initial = 0L) ?: remember { mutableStateOf(0L) }
    val staBreathHoldElapsed by viewModel?.staBreathHoldElapsed?.collectAsState(initial = 0L) ?: remember { mutableStateOf(0L) }
    val staBreathHoldActive by viewModel?.staBreathHoldActive?.collectAsState(initial = false) ?: remember { mutableStateOf(false) }
    val staRecoveryElapsed by viewModel?.staRecoveryElapsed?.collectAsState(initial = 0L) ?: remember { mutableStateOf(0L) }
    val staRecoveryActive by viewModel?.staRecoveryActive?.collectAsState(initial = false) ?: remember { mutableStateOf(false) }
    val apneaTableRound by viewModel?.apneaTableRound?.collectAsState(initial = 0) ?: remember { mutableStateOf(0) }
    val apneaTablePhase by viewModel?.apneaTablePhase?.collectAsState(initial = ApneaTablePhase.IDLE) ?: remember { mutableStateOf(ApneaTablePhase.IDLE) }
    val apneaTableCountdownRemaining by viewModel?.apneaTableCountdownRemaining?.collectAsState(initial = 0) ?: remember { mutableStateOf(0) }
    val apneaTableHoldSetting by viewModel?.apneaTableBreathHoldSeconds?.collectAsState(initial = 60L) ?: remember { mutableStateOf(60L) }
    val apneaTableBreathUpSetting by viewModel?.apneaTableBreathUpSeconds?.collectAsState(initial = 120L) ?: remember { mutableStateOf(120L) }
    val o2RecoverySetting by viewModel?.o2RecoverySeconds?.collectAsState(initial = 120L) ?: remember { mutableStateOf(120L) }
    val co2DifficultySetting by viewModel?.co2Difficulty?.collectAsState(initial = Co2Difficulty.NORMAL) ?: remember { mutableStateOf(Co2Difficulty.NORMAL) }
    val countdownRemaining by viewModel?.countdownRemaining?.collectAsState(initial = 0) ?: remember { mutableStateOf(0) }
    val currentHeartRate by bleViewModel?.currentHeartRate?.collectAsState(initial = 0) ?: remember { mutableStateOf(0) }
    val currentSpO2 by bleViewModel?.currentSpO2?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val exerciseName by viewModel?.exerciseName?.collectAsState(initial = "") ?: remember { mutableStateOf("") }
    val effortScale by viewModel?.effortScale?.collectAsState(initial = 5f) ?: remember { mutableStateOf(5f) }
    val selectedType by viewModel?.selectedType?.collectAsState(initial = ExerciseType.STANDARD) ?: remember { mutableStateOf(ExerciseType.STANDARD) }
    val settingsByExerciseType by settingsStore?.settings?.collectAsState()
        ?: remember { mutableStateOf(emptyMap<ExerciseType, ExerciseSettings>()) }
    val exerciseSettings = settingsByExerciseType[selectedType] ?: ExerciseSettings()
    val savedExerciseSummary by viewModel?.savedExerciseSummary?.collectAsState(initial = null)
        ?: remember { mutableStateOf<ExerciseEntity?>(null) }
    
    val breathUpTimer by viewModel?.breathUpTimer?.collectAsState(initial = 0L) ?: remember { mutableStateOf(0L) }
    val breathUpSetting by viewModel?.breathUpSettingSeconds?.collectAsState(initial = 120L) ?: remember { mutableStateOf(120L) }
    val staBreathHoldStartPromptVisible by viewModel?.staBreathHoldStartPromptVisible?.collectAsState(initial = false) ?: remember { mutableStateOf(false) }
    val staBreathHoldStopVisible by viewModel?.staBreathHoldStopVisible?.collectAsState(initial = false) ?: remember { mutableStateOf(false) }
    val diveAwaitingPushOff by viewModel?.diveAwaitingPushOff?.collectAsState(initial = false) ?: remember { mutableStateOf(false) }
    val diveLastSplitDurationSeconds by viewModel?.diveLastSplitDurationSeconds?.collectAsState(initial = null) ?: remember { mutableStateOf<Double?>(null) }
    val diveEstimatedSpeed by viewModel?.diveEstimatedSpeedMetersPerSecond?.collectAsState(initial = null) ?: remember { mutableStateOf<Double?>(null) }
    val diveTotalAverageSpeed by viewModel?.diveTotalAverageSpeedMetersPerSecond?.collectAsState(initial = null) ?: remember { mutableStateOf<Double?>(null) }
    val diveLastWallRotationSeconds by viewModel?.diveLastWallRotationSeconds?.collectAsState(initial = null) ?: remember { mutableStateOf<Double?>(null) }
    val diveLengthMeters by viewModel?.diveLengthMeters?.collectAsState(initial = 0) ?: remember { mutableStateOf(0) }
    val divePoolLengthMeters by viewModel?.divePoolLengthMeters?.collectAsState(initial = 25) ?: remember { mutableStateOf(25) }
    val estimatedDiveLengthMeters by viewModel?.estimatedDiveLengthMeters?.collectAsState(initial = 0) ?: remember { mutableStateOf(0) }
    var diveLengthInput by remember(diveLengthMeters) { mutableStateOf(diveLengthMeters.toString()) }

    val totalWorkouts by viewModel?.totalWorkouts?.collectAsState(initial = 0) ?: remember { mutableStateOf(0) }
    val avgHr by viewModel?.avgHr?.collectAsState(initial = 0) ?: remember { mutableStateOf(0) }
    val avgEffort by viewModel?.avgEffort?.collectAsState(initial = 0f) ?: remember { mutableStateOf(0f) }
    val avgLengthSeconds by viewModel?.avgLengthSeconds?.collectAsState(initial = 0L) ?: remember { mutableStateOf(0L) }
    val avgLengthMinutes = avgLengthSeconds / 60
    val averageDiveSwimSpeed by viewModel?.averageDiveSwimSpeedMetersPerSecond?.collectAsState(initial = null)
        ?: remember { mutableStateOf<Double?>(null) }
    val averageDiveWallRotation by viewModel?.averageDiveWallRotationSeconds?.collectAsState(initial = null)
        ?: remember { mutableStateOf<Double?>(null) }
    val averageDiveLength by viewModel?.averageDiveLengthMeters?.collectAsState(initial = null)
        ?: remember { mutableStateOf<Double?>(null) }

    val connectionState by bleViewModel?.connectionState?.collectAsState(initial = BleConnectionState.DISCONNECTED) ?: remember { mutableStateOf(BleConnectionState.DISCONNECTED) }
    val deviceMetrics by bleViewModel?.deviceMetrics?.collectAsState(initial = DeviceMetrics()) ?: remember { mutableStateOf(DeviceMetrics()) }
    val isConnected = connectionState == BleConnectionState.CONNECTED

    val deviceDisplayName = remember(deviceMetrics) {
        val name = when {
            !deviceMetrics.model.isNullOrBlank() -> deviceMetrics.model
            !deviceMetrics.manufacturer.isNullOrBlank() -> deviceMetrics.manufacturer
            else -> "Heart Rate Monitor"
        }
        if (name!!.length > 20) name.take(17) + "..." else name
    }

    val context = LocalContext.current
    val view = LocalView.current
    val audioCuePlayer = remember(context) { ExerciseAudioCuePlayer(context.applicationContext) }
    val latestExerciseSettings by rememberUpdatedState(exerciseSettings)
    val latestHeartRate by rememberUpdatedState(currentHeartRate)
    val latestSpO2 by rememberUpdatedState(currentSpO2)

    DisposableEffect(audioCuePlayer) {
        onDispose { audioCuePlayer.release() }
    }

    DisposableEffect(state) {
        val shouldKeepScreenOn = state == ExerciseState.RUNNING || state == ExerciseState.BREATH_UP || state == ExerciseState.COUNTDOWN
        view.keepScreenOn = shouldKeepScreenOn
        onDispose {
            view.keepScreenOn = false
        }
    }

    LaunchedEffect(currentHeartRate) {
        viewModel?.addHeartRate(currentHeartRate)
    }

    LaunchedEffect(state, currentSpO2) {
        if (state == ExerciseState.RUNNING) currentSpO2?.let { viewModel?.addSpO2(it) }
    }

    LaunchedEffect(state, selectedType) {
        if (selectedType == ExerciseType.STA && state in setOf(ExerciseState.BREATH_UP, ExerciseState.RUNNING)) {
            while (true) {
                viewModel?.recordStaSample(latestHeartRate, latestSpO2)
                kotlinx.coroutines.delay(1000L)
            }
        }
    }

    LaunchedEffect(state, selectedType, staBreathHoldStartPromptVisible, staBreathHoldStopVisible) {
        if (state == ExerciseState.RUNNING && selectedType == ExerciseType.STA) {
            viewModel?.addHeartRate(currentHeartRate)
            currentSpO2?.let { viewModel?.addSpO2(it) }
        }
    }

    LaunchedEffect(state) {
        val intent = Intent(context, TrackingService::class.java)
        if (state == ExerciseState.RUNNING) {
            intent.action = TrackingService.ACTION_START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } else if (state == ExerciseState.FINISHED || state == ExerciseState.IDLE) {
            intent.action = TrackingService.ACTION_STOP
            context.startService(intent)
        }
    }

    LaunchedEffect(state, countdownRemaining, timeElapsed) {
        val audioSettings = latestExerciseSettings
        when {
            state == ExerciseState.COUNTDOWN &&
                countdownRemaining > 0 &&
                AudioCue.COUNTDOWN in audioSettings.enabledAudioCues -> {
                audioCuePlayer.play(
                    audioSettings.countdownAudioMode,
                    audioSettings.voiceProfile,
                    countdownRemaining.toString(),
                    ToneGenerator.TONE_PROP_BEEP
                )
            }
            state == ExerciseState.RUNNING &&
                timeElapsed == 0L &&
                selectedType !in setOf(ExerciseType.CO2, ExerciseType.O2) &&
                AudioCue.SESSION_START in audioSettings.enabledAudioCues -> {
                audioCuePlayer.play(
                    audioSettings.countdownAudioMode,
                    audioSettings.voiceProfile,
                    if (selectedType == ExerciseType.STA) "Start breath hold" else "Start",
                    ToneGenerator.TONE_PROP_ACK
                )
            }
            state == ExerciseState.RUNNING &&
                selectedType !in setOf(ExerciseType.STA, ExerciseType.CO2, ExerciseType.O2) &&
                timeElapsed > 0L &&
                isTimeStampDue(timeElapsed, audioSettings.timeStampRules) &&
                AudioCue.TIME_MILESTONE in audioSettings.enabledAudioCues -> {
                audioCuePlayer.play(
                    audioSettings.countdownAudioMode,
                    audioSettings.voiceProfile,
                    spokenDuration(timeElapsed),
                    ToneGenerator.TONE_PROP_BEEP
                )
            }
            state == ExerciseState.FINISHED &&
                AudioCue.SESSION_END in audioSettings.enabledAudioCues -> {
                audioCuePlayer.play(
                    audioSettings.countdownAudioMode,
                    audioSettings.voiceProfile,
                    "Session complete",
                    ToneGenerator.TONE_PROP_NACK
                )
            }
        }
    }

    LaunchedEffect(state, selectedType, staBreathHoldActive, staBreathHoldElapsed, apneaTablePhase, exerciseSettings) {
        val audioSettings = latestExerciseSettings
        val activeHoldElapsed = activeBreathHoldElapsedSeconds(
            type = selectedType,
            state = state,
            staBreathHoldActive = staBreathHoldActive,
            staBreathHoldElapsedSeconds = staBreathHoldElapsed,
            apneaTablePhase = apneaTablePhase,
            apneaTableBreathHoldElapsedSeconds = staBreathHoldElapsed
        ) ?: return@LaunchedEffect
        if (activeHoldElapsed > 0L &&
            isTimeStampDue(activeHoldElapsed, audioSettings.timeStampRules) &&
            AudioCue.TIME_MILESTONE in audioSettings.enabledAudioCues
        ) {
            audioCuePlayer.play(
                audioSettings.countdownAudioMode,
                audioSettings.voiceProfile,
                spokenDuration(activeHoldElapsed),
                ToneGenerator.TONE_PROP_BEEP
            )
        }
    }

    LaunchedEffect(state, breathUpTimer) {
        if (state != ExerciseState.BREATH_UP) return@LaunchedEffect
        val audioSettings = latestExerciseSettings
        val configuredBreathUpSeconds = if (selectedType == ExerciseType.STA) breathUpSetting else apneaTableBreathUpSetting
        val announcement = breathUpCountdownAnnouncement(
            configuredBreathUpSeconds,
            breathUpTimer,
            exerciseSettings.breathUpPrefixSeconds
        )
        if (announcement != null && AudioCue.COUNTDOWN in audioSettings.enabledAudioCues) {
            audioCuePlayer.play(
                audioSettings.countdownAudioMode,
                audioSettings.voiceProfile,
                announcement,
                if (breathUpTimer in 1L..5L) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_PROP_ACK
            )
        }
    }

    LaunchedEffect(state, selectedType, apneaTablePhase, apneaTableRound, staRecoveryElapsed, exerciseSettings) {
        if (state != ExerciseState.RUNNING || selectedType !in setOf(ExerciseType.CO2, ExerciseType.O2)) return@LaunchedEffect
        val audioSettings = latestExerciseSettings
        val recoveryDurationSeconds = apneaTableRecoveryDurationSeconds(
            type = selectedType,
            round = apneaTableRound,
            o2RecoverySeconds = o2RecoverySetting,
            co2Difficulty = co2DifficultySetting
        )
        if (apneaTablePhase == ApneaTablePhase.RECOVERY) {
            val announcement = recoveryDurationSeconds?.let {
                recoveryCountdownAnnouncement(it, staRecoveryElapsed, audioSettings.recoveryPrefixSeconds)
            } ?: return@LaunchedEffect
            if (AudioCue.COUNTDOWN in audioSettings.enabledAudioCues) {
                audioCuePlayer.play(
                    audioSettings.countdownAudioMode,
                    audioSettings.voiceProfile,
                    announcement,
                    if (staRecoveryElapsed == 0L) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP
                )
            }
            return@LaunchedEffect
        }
        if (apneaTablePhase == ApneaTablePhase.BREATH_HOLD &&
            AudioCue.SESSION_START in audioSettings.enabledAudioCues
        ) {
            audioCuePlayer.play(
                audioSettings.countdownAudioMode,
                audioSettings.voiceProfile,
                "Start breath hold",
                ToneGenerator.TONE_PROP_ACK
            )
        }
    }

    LaunchedEffect(state, selectedType, apneaTablePhase, apneaTableCountdownRemaining, staBreathHoldElapsed) {
        if (state != ExerciseState.RUNNING || selectedType !in setOf(ExerciseType.CO2, ExerciseType.O2)) return@LaunchedEffect
        val audioSettings = latestExerciseSettings
        when (apneaTablePhase) {
            ApneaTablePhase.START_COUNTDOWN -> {
                if (apneaTableCountdownRemaining > 0 && AudioCue.COUNTDOWN in audioSettings.enabledAudioCues) {
                    audioCuePlayer.play(
                        audioSettings.countdownAudioMode,
                        audioSettings.voiceProfile,
                        apneaTableCountdownRemaining.toString(),
                        ToneGenerator.TONE_PROP_BEEP
                    )
                }
            }
            ApneaTablePhase.BREATH_HOLD -> {
                val secondsRemaining = (apneaTableHoldSetting - staBreathHoldElapsed).coerceAtLeast(0L)
                if (secondsRemaining in 1L..5L && AudioCue.COUNTDOWN in audioSettings.enabledAudioCues) {
                    audioCuePlayer.play(
                        audioSettings.countdownAudioMode,
                        audioSettings.voiceProfile,
                        secondsRemaining.toString(),
                        ToneGenerator.TONE_PROP_BEEP
                    )
                }
            }
            else -> Unit
        }
    }

    val scrollState = rememberScrollState()
    val scrollModifier = if (state == ExerciseState.IDLE || state == ExerciseState.FINISHED) Modifier.verticalScroll(scrollState) else Modifier

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(scrollModifier)
                .padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state == ExerciseState.IDLE) {
                SegmentedToggle(
                    selectedType = selectedType,
                    onTypeSelected = { viewModel?.setSelectedType(it) }
                )

                AnimatedVisibility(visible = selectedType == ExerciseType.DIVE) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 0.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(25, 50).forEach { lengthMeters ->
                            val selected = divePoolLengthMeters == lengthMeters
                            OutlinedButton(
                                onClick = { viewModel?.setDivePoolLengthMeters(lengthMeters) },
                                modifier = Modifier.weight(1f).height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) PureWhite else PureWhite.copy(alpha = 0.35f)
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) PureWhite.copy(alpha = 0.16f) else DarkSurface,
                                    contentColor = if (selected) PureWhite else LightGray
                                )
                            ) {
                                Text(
                                    "${lengthMeters}m",
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }

                val animationExploded by bleViewModel?.connectionExploded?.collectAsState() ?: remember { mutableStateOf(false) }
                val statusText = if (isConnected && !animationExploded) "Connecting..." else if (isConnected) "Connected" else "No Device Connected"
                val indicatorColor = if (isConnected) Color(0xFF00BFFF) else RedAccent

                Box(
                    modifier = Modifier
                        .background(DarkSurface, RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(10.dp).background(indicatorColor, CircleShape))
                        Spacer(modifier = Modifier.width(8.dp))
                        if (isConnected) {
                            Text("$deviceDisplayName: ", color = LightGray, fontSize = 14.sp)
                        }
                        Text(statusText, color = PureWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(48.dp))

                val heartInfiniteTransition = rememberInfiniteTransition(label = "HeartPulse")
                val heartPulseScale by heartInfiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = if (isConnected) 1.15f else 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(800, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "HeartPulseScale"
                )

                Text(
                    text = if (isConnected) "$currentHeartRate" else "0",
                    fontSize = 100.sp,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite,
                    modifier = Modifier.padding(bottom = 0.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    Icon(
                        imageVector = if (isConnected) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        tint = RedAccent,
                        contentDescription = null,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer {
                                scaleX = heartPulseScale
                                scaleY = heartPulseScale
                            }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val zoneLabel = if (isConnected) getPulseZone(currentHeartRate) else "Pulse"
                    Text(zoneLabel, color = RedAccent, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
                
                Spacer(modifier = Modifier.height(48.dp))

                var showStartWarning by remember { mutableStateOf(false) }
                var showBreathUpDialog by remember { mutableStateOf(false) }
                var breathUpDialogSeconds by remember { mutableStateOf(breathUpSetting) }
                var showApneaTableSetupDialog by remember { mutableStateOf(false) }
                var tableBreathUpDialogSeconds by remember { mutableStateOf(apneaTableBreathUpSetting) }
                var tableHoldDialogSeconds by remember { mutableStateOf(apneaTableHoldSetting) }
                var tableRecoveryDialogSeconds by remember { mutableStateOf(o2RecoverySetting) }
                var tableCo2Difficulty by remember { mutableStateOf(co2DifficultySetting) }

                if (showBreathUpDialog) {
                    AlertDialog(
                        onDismissRequest = { showBreathUpDialog = false },
                        modifier = Modifier
                            .silverGlow()
                            .border(
                                width = 1.dp,
                                color = PureWhite.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        shape = RoundedCornerShape(12.dp),
                        title = { Text("STA Breath-Up", color = PureWhite) },
                        text = {
                            Column {
                                Text(
                                    "Choose how long to breathe up before your breath hold starts.",
                                    color = LightGray
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                BreathUpConfigRow(
                                    currentSeconds = breathUpDialogSeconds,
                                    onDurationSelected = { breathUpDialogSeconds = it }
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                viewModel?.setBreathUpDuration(breathUpDialogSeconds)
                                showBreathUpDialog = false
                                if (isConnected) {
                                    viewModel?.startExercise(exerciseSettings.countdownEnabled)
                                } else {
                                    showStartWarning = true
                                }
                            }) {
                                Text(
                                    if (breathUpDialogSeconds == 0L) "START NOW" else "START BREATH-UP",
                                    color = RedAccent
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showBreathUpDialog = false }) {
                                Text("CANCEL", color = PureWhite)
                            }
                        },
                        containerColor = DarkSurface,
                        tonalElevation = 0.dp
                    )
                }

                if (showApneaTableSetupDialog) {
                    val isO2Table = selectedType == ExerciseType.O2
                    AlertDialog(
                        onDismissRequest = { showApneaTableSetupDialog = false },
                        modifier = Modifier
                            .silverGlow()
                            .border(1.dp, PureWhite.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                        shape = RoundedCornerShape(12.dp),
                        title = { Text(if (isO2Table) "O₂ Table Setup" else "CO₂ Table Setup", color = PureWhite) },
                        text = {
                            Column(modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                                Text("7 rounds · STA-style breath-up before the table", color = LightGray)
                                Spacer(modifier = Modifier.height(12.dp))
                                DurationSliderRow(
                                    title = "Breath-up",
                                    currentSeconds = tableBreathUpDialogSeconds,
                                    minimumSeconds = 0L,
                                    onDurationSelected = { tableBreathUpDialogSeconds = it }
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                DurationSliderRow(
                                    title = "Breath-hold per round",
                                    currentSeconds = tableHoldDialogSeconds,
                                    minimumSeconds = 15L,
                                    onDurationSelected = { tableHoldDialogSeconds = it }
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                if (isO2Table) {
                                    DurationSliderRow(
                                        title = "Recovery between rounds",
                                        currentSeconds = tableRecoveryDialogSeconds,
                                        minimumSeconds = 15L,
                                        onDurationSelected = { tableRecoveryDialogSeconds = it }
                                    )
                                    Text(
                                        "The same recovery time is used after each of the first six holds.",
                                        color = LightGray,
                                        fontSize = 12.sp
                                    )
                                } else {
                                    Text("CO₂ recovery profile", color = PureWhite, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Co2Difficulty.values().forEach { difficulty ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().clickable { tableCo2Difficulty = difficulty },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = tableCo2Difficulty == difficulty,
                                                onClick = { tableCo2Difficulty = difficulty },
                                                colors = RadioButtonDefaults.colors(selectedColor = RedAccent, unselectedColor = LightGray)
                                            )
                                            Column {
                                                Text(difficulty.label, color = PureWhite, fontWeight = FontWeight.Medium)
                                                Text(
                                                    "Starts with ${formatShortDuration(difficulty.startingRecoverySeconds)}, then drops 10s per round",
                                                    color = LightGray,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                viewModel?.configureApneaTable(
                                    breathUpSeconds = tableBreathUpDialogSeconds,
                                    breathHoldSeconds = tableHoldDialogSeconds,
                                    o2RecoveryDurationSeconds = tableRecoveryDialogSeconds,
                                    difficulty = tableCo2Difficulty
                                )
                                showApneaTableSetupDialog = false
                                if (isConnected) {
                                    viewModel?.startExercise(exerciseSettings.countdownEnabled)
                                } else {
                                    showStartWarning = true
                                }
                            }) {
                                Text("START TABLE", color = RedAccent)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showApneaTableSetupDialog = false }) {
                                Text("CANCEL", color = PureWhite)
                            }
                        },
                        containerColor = DarkSurface,
                        tonalElevation = 0.dp
                    )
                }

                if (showStartWarning && selectedType != ExerciseType.DIVE) {
                    AlertDialog(
                        onDismissRequest = { showStartWarning = false },
                        title = { Text("No Device Connected", color = PureWhite) },
                        text = { Text("Bluetooth is not connected. Do you want to start anyway?", color = LightGray) },
                        confirmButton = {
                            TextButton(onClick = {
                                showStartWarning = false
                                viewModel?.startExercise(exerciseSettings.countdownEnabled)
                            }) {
                                Text("START", color = RedAccent)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showStartWarning = false }) {
                                Text("CANCEL", color = PureWhite)
                            }
                        },
                        containerColor = DarkSurface
                    )
                }

                Button(
                    onClick = { 
                        if (selectedType == ExerciseType.STA) {
                            breathUpDialogSeconds = breathUpSetting
                            showBreathUpDialog = true
                        } else if (selectedType == ExerciseType.CO2 || selectedType == ExerciseType.O2) {
                            tableBreathUpDialogSeconds = apneaTableBreathUpSetting
                            tableHoldDialogSeconds = apneaTableHoldSetting
                            tableRecoveryDialogSeconds = o2RecoverySetting
                            tableCo2Difficulty = co2DifficultySetting
                            showApneaTableSetupDialog = true
                        } else if (isConnected || selectedType == ExerciseType.DIVE) {
                            viewModel?.startExercise(exerciseSettings.countdownEnabled)
                        } else {
                            showStartWarning = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PureWhite,
                    ),
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    val btnText = when (selectedType) {
                        ExerciseType.STA -> "START BREATH-UP"
                        ExerciseType.CO2 -> "START CO₂ TABLE"
                        ExerciseType.O2 -> "START O₂ TABLE"
                        ExerciseType.DIVE -> "START DIVE"
                        else -> "START EXERCISE"
                    }
                    Text(btnText, color = Color(0xFF1A1A1A), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }

                Spacer(modifier = Modifier.height(if (selectedType == ExerciseType.DIVE) 12.dp else 32.dp))

                if (selectedType == ExerciseType.DIVE) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashboardBlock(
                            averageDiveSwimSpeed?.let { String.format(Locale.US, "%.2f m/s", it) } ?: "—",
                            "AVG SWIM SPEED",
                            Icons.Filled.Speed,
                            modifier = Modifier.fillMaxWidth(),
                            compact = true
                        )
                        DashboardBlock(
                            averageDiveWallRotation?.let { String.format(Locale.US, "%.1f s", it) } ?: "—",
                            "AVG WALL ROTATION",
                            Icons.Filled.Refresh,
                            modifier = Modifier.fillMaxWidth(),
                            compact = true
                        )
                        DashboardBlock(
                            averageDiveLength?.let { String.format(Locale.US, "%.0f m", it) } ?: "—",
                            "AVG DIVE LENGTH",
                            Icons.Filled.Pool,
                            modifier = Modifier.fillMaxWidth(),
                            compact = true
                        )
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        DashboardBlock("${avgLengthMinutes}m", "AVG LENGTH", Icons.Filled.Timer, modifier = Modifier.weight(1f))
                        DashboardBlock("$avgHr bpm", "AVG HR", Icons.Filled.FavoriteBorder, modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        DashboardBlock(String.format("%.1f / 10", avgEffort), "AVG EFFORT", Icons.Filled.FitnessCenter, modifier = Modifier.weight(1f))
                        DashboardBlock("$totalWorkouts", "TOTAL WORKOUTS", Icons.Filled.FormatListNumbered, modifier = Modifier.weight(1f))
                    }
                }
            } else if (state == ExerciseState.COUNTDOWN) {
                PreExerciseCountdownScreen(
                    remainingSeconds = countdownRemaining,
                    onCancel = { viewModel?.cancelCountdown() }
                )
            } else if (state == ExerciseState.BREATH_UP) {
                PreExerciseCountdownScreen(
                    remainingSeconds = breathUpTimer.toInt(),
                    title = "BREATH-UP",
                    subtitle = "Breath hold starts in",
                    onCancel = { viewModel?.cancelCountdown() }
                )
            } else if (state == ExerciseState.RUNNING) {
                if (selectedType == ExerciseType.DIVE) {
                    DiveActiveScreen(
                        timeElapsed = timeElapsed,
                        showTimeCounter = exerciseSettings.timeCounterEnabled,
                        awaitingPushOff = diveAwaitingPushOff,
                        splitLengthMeters = divePoolLengthMeters,
                        lastSplitDurationSeconds = diveLastSplitDurationSeconds,
                        estimatedSpeedMetersPerSecond = diveEstimatedSpeed,
                        totalAverageSpeedMetersPerSecond = diveTotalAverageSpeed,
                        lastWallRotationSeconds = diveLastWallRotationSeconds,
                        onWallAction = { viewModel?.markDiveWallAction() },
                        onStop = { viewModel?.stopExercise() }
                    )
                } else if (selectedType == ExerciseType.STA || selectedType == ExerciseType.CO2 || selectedType == ExerciseType.O2) {
                    val isApneaTable = selectedType == ExerciseType.CO2 || selectedType == ExerciseType.O2
                    val tableRemainingSeconds = apneaTableRecoveryDurationSeconds(
                        type = selectedType,
                        round = apneaTableRound,
                        o2RecoverySeconds = o2RecoverySetting,
                        co2Difficulty = co2DifficultySetting
                    ) ?: 0L
                    val roundStatusLabel = if (isApneaTable && apneaTableRound > 0) {
                        when (apneaTablePhase) {
                            ApneaTablePhase.START_COUNTDOWN -> "ROUND $apneaTableRound OF 7 · GET READY"
                            ApneaTablePhase.BREATH_HOLD -> "ROUND $apneaTableRound OF 7 · BREATH HOLD"
                            ApneaTablePhase.RECOVERY -> "ROUND $apneaTableRound OF 7 · RECOVERY"
                            ApneaTablePhase.COMPLETE -> "TABLE COMPLETE"
                            ApneaTablePhase.IDLE -> null
                        }
                    } else null
                    StaticApneaActiveScreen(
                        timeElapsed = if (isApneaTable) {
                            when (apneaTablePhase) {
                                ApneaTablePhase.START_COUNTDOWN -> apneaTableCountdownRemaining.toLong()
                                ApneaTablePhase.BREATH_HOLD -> (apneaTableHoldSetting - staBreathHoldElapsed).coerceAtLeast(0L)
                                ApneaTablePhase.RECOVERY -> (tableRemainingSeconds - staRecoveryElapsed).coerceAtLeast(0L)
                                else -> 0L
                            }
                        } else {
                            staBreathHoldElapsed
                        },
                        recoveryElapsed = staRecoveryElapsed,
                        isRecoveryActive = if (isApneaTable) apneaTablePhase == ApneaTablePhase.RECOVERY else staRecoveryActive,
                        roundStatusLabel = roundStatusLabel,
                        heartRate = currentHeartRate,
                        spo2 = currentSpO2,
                        isConnected = isConnected,
                        showTimeCounter = exerciseSettings.timeCounterEnabled ||
                            (isApneaTable && apneaTablePhase == ApneaTablePhase.START_COUNTDOWN),
                        showBreathHoldControls = selectedType == ExerciseType.STA,
                        showBreathHoldStart = staBreathHoldStartPromptVisible,
                        showBreathHoldStop = staBreathHoldStopVisible,
                        onBreathHoldStart = { viewModel?.markStaBreathHoldStart(currentHeartRate, currentSpO2) },
                        onBreathHoldStop = {
                            audioCuePlayer.stopSpeech()
                            viewModel?.stopStaBreathHold(currentHeartRate, currentSpO2)
                        },
                        onStop = { viewModel?.stopExercise() }
                    )
                } else {
                    StandardActiveScreen(
                        timeElapsed = timeElapsed,
                        heartRate = currentHeartRate,
                        isConnected = isConnected,
                        showTimeCounter = exerciseSettings.timeCounterEnabled,
                        onStop = { viewModel?.stopExercise() }
                    )
                }
            } else if (state == ExerciseState.FINISHED) {
                Text("Workout Summary", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = exerciseName,
                    onValueChange = { viewModel?.setExerciseName(it) },
                    label = { Text("Exercise Name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RedAccent, unfocusedBorderColor = LightGray,
                        focusedTextColor = PureWhite, unfocusedTextColor = PureWhite,
                        focusedLabelColor = RedAccent, unfocusedLabelColor = LightGray
                    ),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                )

                if (selectedType == ExerciseType.DIVE) {
                    Text(
                        "Estimated length: $estimatedDiveLengthMeters m from swim pace and wall turns. Edit the length if needed.",
                        color = LightGray,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    OutlinedTextField(
                        value = diveLengthInput,
                        onValueChange = { value ->
                            if (value.all(Char::isDigit)) {
                                diveLengthInput = value
                                value.toIntOrNull()?.let { viewModel?.setDiveLengthMeters(it) }
                            }
                        },
                        label = { Text("Dive length (m)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RedAccent,
                            unfocusedBorderColor = LightGray,
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                            focusedLabelColor = RedAccent,
                            unfocusedLabelColor = LightGray
                        ),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                    )
                }

                Text("Effort: ${effortScale.toInt()} / 10", color = PureWhite, modifier = Modifier.align(Alignment.Start).padding(bottom = 8.dp))
                Slider(
                    value = effortScale,
                    onValueChange = { viewModel?.setEffortScale(it) },
                    valueRange = 1f..10f,
                    steps = 8,
                    colors = SliderDefaults.colors(
                        thumbColor = PureWhite,
                        activeTrackColor = RedAccent,
                        inactiveTrackColor = LightGray.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.padding(bottom = 32.dp)
                )

                Button(
                    onClick = { viewModel?.finalizeExercise(currentHeartRate, currentSpO2) },
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("SAVE EXERCISE", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, letterSpacing = 1.sp)
                }
                Spacer(modifier = Modifier.height(200.dp))
            }
        }
        savedExerciseSummary?.let { savedExercise ->
            val summaryGraphMode = settingsByExerciseType[savedExercise.exerciseType]?.historyGraphDisplayMode
                ?: ExerciseSettings().historyGraphDisplayMode
            ExerciseSummaryOverlay(
                exercise = savedExercise,
                graphMode = summaryGraphMode,
                onDismiss = { viewModel?.dismissExerciseSummary() }
            )
        }
    }
}

@Composable
fun ExerciseSummaryOverlay(
    exercise: ExerciseEntity,
    graphMode: HistoryGraphDisplayMode,
    onDismiss: () -> Unit
) {
    val durationSeconds = when {
        exercise.exerciseType == ExerciseType.STA && exercise.actualBreathHoldSeconds > 0L -> exercise.actualBreathHoldSeconds
        else -> exercise.durationSeconds
    }.coerceAtLeast(0L)
    val diveRotationCount = if (exercise.exerciseType == ExerciseType.DIVE) {
        exercise.diveSplits.count { it.endedAtWallTouch }
    } else 0
    val animationDurationMillis = if (exercise.exerciseType == ExerciseType.DIVE) {
        diveRotationCount * 1000
    } else 2000
    var entered by remember(exercise.id) { mutableStateOf(false) }
    LaunchedEffect(exercise.id) {
        entered = true
    }
    val animationProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = animationDurationMillis, easing = FastOutSlowInEasing),
        label = "exerciseSummaryProgress"
    )
    val displayedDurationSeconds = if (animationProgress >= 1f) {
        durationSeconds
    } else {
        (durationSeconds.toDouble() * animationProgress).roundToLong().coerceAtLeast(0L)
    }
    val durationText = remember(displayedDurationSeconds) {
        val seconds = displayedDurationSeconds
        val hours = seconds / 3600L
        val minutes = (seconds % 3600L) / 60L
        val remainingSeconds = seconds % 60L
        if (hours > 0L) String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, remainingSeconds)
        else String.format(Locale.getDefault(), "%02d:%02d", minutes, remainingSeconds)
    }
    val exerciseTypeName = when (exercise.exerciseType) {
        ExerciseType.STANDARD -> "Workout"
        ExerciseType.SLEEP -> "Sleep"
        ExerciseType.STA -> "STA"
        ExerciseType.CO2 -> "CO₂ Table"
        ExerciseType.O2 -> "O₂ Table"
        ExerciseType.DIVE -> "Dive"
    }
    val heartRateData = exercise.hrData.filter { it > 0 }
    val spo2Data = exercise.spo2Data.filter { it in 50..100 }
    val hasHeartRateGraph = durationSeconds >= 5L && heartRateData.size >= 2
    val hasSpo2Graph = durationSeconds >= 5L && spo2Data.size >= 2
    val complexGraph = graphMode == HistoryGraphDisplayMode.COMPLEX

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visible = entered,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = tween(260, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(150))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .heightIn(max = 760.dp)
                    .background(DarkSurface, RoundedCornerShape(24.dp))
                    .silverGlow()
                    .border(1.dp, PureWhite.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("EXERCISE COMPLETE", color = RedAccent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                        Text(
                            "$exerciseTypeName · ${exercise.name}",
                            color = PureWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close exercise summary", tint = LightGray)
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text(durationText, color = PureWhite, fontSize = 46.sp, fontWeight = FontWeight.ExtraBold)
                Text("DURATION", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(14.dp))
                Text("EFFORT  ${exercise.effort.coerceIn(1, 10)} / 10", color = LightGray, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)

                if (exercise.exerciseType == ExerciseType.DIVE && exercise.diveSplits.any { it.endedAtWallTouch }) {
                    Spacer(Modifier.height(18.dp))
                    DiveDurationTimeline(
                        splits = exercise.diveSplits,
                        poolLengthMeters = exercise.divePoolLengthMeters,
                        durationLabel = durationText,
                        durationSeconds = exercise.durationSeconds,
                        animationProgress = animationProgress,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (hasHeartRateGraph) {
                    Spacer(Modifier.height(22.dp))
                    Text("HEART RATE", color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start))
                    MetricGraphBox(
                        data = exercise.hrData,
                        durationSeconds = durationSeconds,
                        accentColor = RedAccent,
                        showSummary = complexGraph,
                        graphHeight = 190.dp,
                        complexGraph = complexGraph,
                        revealProgress = animationProgress,
                        showAxisLabels = false
                    )
                }
                if (hasSpo2Graph) {
                    Spacer(Modifier.height(10.dp))
                    Text("SpO₂", color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start))
                    MetricGraphBox(
                        data = exercise.spo2Data,
                        durationSeconds = durationSeconds,
                        accentColor = Color(0xFF00BFFF),
                        minRange = 50f,
                        showSummary = complexGraph,
                        graphHeight = 190.dp,
                        complexGraph = complexGraph,
                        revealProgress = animationProgress,
                        showAxisLabels = false
                    )
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss) { Text("DONE", color = PureWhite, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun DiveDurationTimeline(
    splits: List<com.pulseengine.heartmonitor.data.DiveSplitRecord>,
    poolLengthMeters: Int,
    durationLabel: String,
    durationSeconds: Long,
    animationProgress: Float,
    modifier: Modifier = Modifier
) {
    val totalDurationMillis = durationSeconds.coerceAtLeast(0L) * 1000L
    var elapsedMillis = 0L
    var rotationNumber = 0
    val rotationThresholds = splits.mapNotNull { split ->
        val lengthStartsAt = elapsedMillis
        val lengthReachedAt = elapsedMillis + split.swimDurationMillis.coerceAtLeast(0L)
        elapsedMillis = lengthReachedAt + (split.wallRotationMillis ?: 0L).coerceAtLeast(0L)
        if (split.endedAtWallTouch) {
            rotationNumber += 1
            val startFraction = if (totalDurationMillis > 0L) {
                (lengthStartsAt.toFloat() / totalDurationMillis).coerceIn(0f, 1f)
            } else 0f
            val endFraction = if (totalDurationMillis > 0L) {
                (lengthReachedAt.toFloat() / totalDurationMillis).coerceIn(0f, 1f)
            } else 1f
            Triple(rotationNumber, startFraction, endFraction)
        } else null
    }

    Column(
        modifier = modifier
            .padding(vertical = 4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("DIVE ROTATIONS", color = LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Text("${poolLengthMeters} m · $durationLabel", color = PureWhite, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(7.dp))
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            rotationThresholds.forEach { (rotationNumber, startFraction, endFraction) ->
                AnimatedVisibility(
                    visible = animationProgress >= startFraction,
                    enter = fadeIn(tween(100)) + expandVertically(expandFrom = Alignment.Top, animationSpec = tween(130))
                ) {
                    val segmentStartMillis = (startFraction * totalDurationMillis).toLong()
                    val segmentEndMillis = (endFraction * totalDurationMillis).toLong()
                    val lineProgress = if (segmentEndMillis <= segmentStartMillis) {
                        1f
                    } else {
                        ((animationProgress * totalDurationMillis - segmentStartMillis) /
                            (segmentEndMillis - segmentStartMillis).toFloat()).coerceIn(0f, 1f)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DarkSurface, RoundedCornerShape(8.dp))
                            .silverGlow()
                            .border(1.dp, PureWhite.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("ROTATION $rotationNumber", color = LightGray, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                            Text("${poolLengthMeters}m", color = PureWhite, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(LightGray.copy(alpha = 0.18f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(lineProgress)
                                    .fillMaxHeight()
                                    .background(RedAccent)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BreathUpConfigRow(currentSeconds: Long, onDurationSelected: (Long) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Breath-Up Duration", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            val durationLabel = when {
                currentSeconds == 0L -> "0s"
                currentSeconds % 60L == 0L -> "${currentSeconds / 60L}m"
                currentSeconds < 60L -> "${currentSeconds}s"
                else -> "${currentSeconds / 60L}m ${currentSeconds % 60L}s"
            }
            Text(durationLabel, color = PureWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }

        Slider(
            value = currentSeconds.coerceIn(0L, 300L).toFloat(),
            onValueChange = { onDurationSelected(it.roundToInt().toLong()) },
            valueRange = 0f..300f,
            steps = 9,
            colors = SliderDefaults.colors(
                thumbColor = RedAccent,
                activeTrackColor = RedAccent,
                inactiveTrackColor = LightGray.copy(alpha = 0.35f),
                activeTickColor = PureWhite,
                inactiveTickColor = LightGray
            )
        )
    }
}

@Composable
private fun DurationSliderRow(
    title: String,
    currentSeconds: Long,
    minimumSeconds: Long,
    onDurationSelected: (Long) -> Unit
) {
    val maximumSeconds = 300L
    val stepSeconds = 15L
    val intervalCount = ((maximumSeconds - minimumSeconds) / stepSeconds).toInt().coerceAtLeast(1)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(formatShortDuration(currentSeconds), color = PureWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = currentSeconds.coerceIn(minimumSeconds, maximumSeconds).toFloat(),
            onValueChange = { value ->
                val snapped = ((value - minimumSeconds.toFloat()) / stepSeconds).roundToInt()
                onDurationSelected((minimumSeconds + snapped * stepSeconds).coerceIn(minimumSeconds, maximumSeconds))
            },
            valueRange = minimumSeconds.toFloat()..maximumSeconds.toFloat(),
            steps = (intervalCount - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = RedAccent,
                activeTrackColor = RedAccent,
                inactiveTrackColor = LightGray.copy(alpha = 0.35f),
                activeTickColor = PureWhite,
                inactiveTickColor = LightGray
            )
        )
    }
}

private fun formatShortDuration(seconds: Long): String = when {
    seconds < 60L -> "${seconds}s"
    seconds % 60L == 0L -> "${seconds / 60L}m"
    else -> "${seconds / 60L}m ${seconds % 60L}s"
}

@Composable
fun PreExerciseCountdownScreen(
    remainingSeconds: Int,
    title: String = "GET READY",
    subtitle: String = "Exercise starts in",
    onCancel: () -> Unit
) {
    val formattedTime = if (remainingSeconds >= 60) {
        String.format(Locale.getDefault(), "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)
    } else {
        remainingSeconds.toString()
    }
    val fontSize = if (formattedTime.length > 2) 72.sp else 104.sp

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(1f))
        Text(title, color = RedAccent, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            formattedTime,
            color = PureWhite,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(subtitle, color = LightGray, fontSize = 14.sp)
        Spacer(modifier = Modifier.weight(1f))
        OutlinedButton(
            onClick = onCancel,
            border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(24.dp)
        ) {
            Text("CANCEL", color = PureWhite)
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun DiveActiveScreen(
    timeElapsed: Long,
    showTimeCounter: Boolean,
    awaitingPushOff: Boolean,
    splitLengthMeters: Int,
    lastSplitDurationSeconds: Double?,
    estimatedSpeedMetersPerSecond: Double?,
    totalAverageSpeedMetersPerSecond: Double?,
    lastWallRotationSeconds: Double?,
    onWallAction: () -> Unit,
    onStop: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showTimeCounter) {
            Text(
                "DIVE TIMER",
                color = LightGray,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Text(
                String.format(Locale.US, "%02d:%02d", timeElapsed / 60L, timeElapsed % 60L),
                color = PureWhite,
                fontSize = 64.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkSurface, RoundedCornerShape(16.dp))
                .silverGlow()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "WALL TOUCH / PUSH",
                color = PureWhite,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                if (awaitingPushOff) "Tap when you push away from the wall." else "Tap when you touch the wall.",
                color = LightGray,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onWallAction,
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureWhite,
                    contentColor = Color(0xFF1A1A1A)
                )
            ) {
                Text(
                    if (awaitingPushOff) "PUSH OFF" else "TOUCH",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp,
                    letterSpacing = 1.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkSurface, RoundedCornerShape(16.dp))
                .silverGlow()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            DiveMetricRow(
                label = "$splitLengthMeters m duration",
                value = lastSplitDurationSeconds?.let { String.format(Locale.US, "%.2f", it) } ?: "--.--",
                unit = "seconds"
            )
            DiveMetricRow(
                label = "Swim speed estimate",
                value = estimatedSpeedMetersPerSecond?.let { String.format(Locale.US, "%.2f", it) } ?: "--.--",
                unit = "m/s"
            )
            DiveMetricRow(
                label = "Total speed average",
                value = totalAverageSpeedMetersPerSecond?.let { String.format(Locale.US, "%.2f", it) } ?: "--.--",
                unit = "m/s"
            )
            DiveMetricRow(
                label = "Wall rotation duration",
                value = lastWallRotationSeconds?.let { String.format(Locale.US, "%.2f", it) } ?: "--.--",
                unit = "seconds"
            )
        }
        Text(
            "Swim speed excludes turns; total speed includes measured wall rotations.",
            color = LightGray,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 8.dp)
        )

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = onStop,
            modifier = Modifier.fillMaxWidth().height(60.dp),
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.buttonColors(containerColor = RedAccent)
        ) {
            Text("STOP DIVE", color = PureWhite, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        }
    }
}

@Composable
private fun DiveMetricRow(label: String, value: String, unit: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = LightGray, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text("$value $unit", color = PureWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StandardActiveScreen(
    timeElapsed: Long,
    heartRate: Int,
    isConnected: Boolean,
    showTimeCounter: Boolean = true,
    onStop: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))
        
        val minutes = timeElapsed / 60
        val seconds = timeElapsed % 60
        if (showTimeCounter) {
            Text(
                text = String.format("%02d:%02d", minutes, seconds),
                fontSize = 96.sp,
                fontWeight = FontWeight.Bold,
                color = PureWhite,
                modifier = Modifier.padding(bottom = 32.dp)
            )
        }

        val infiniteTransition = rememberInfiniteTransition(label = "beating")
        val heartScale by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(500),
                repeatMode = RepeatMode.Reverse
            ),
            label = "HeartBeating"
        )

        Spacer(modifier = Modifier.weight(1f))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Text(
                text = if (isConnected) "$heartRate" else "0",
                fontSize = 100.sp,
                fontWeight = FontWeight.Bold,
                color = RedAccent,
                lineHeight = 100.sp
            )
            
            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = "Beating Heart",
                    tint = RedAccent,
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            scaleX = heartScale
                            scaleY = heartScale
                        }
                )
                Spacer(modifier = Modifier.width(8.dp))
                val zoneLabel = if (isConnected) getPulseZone(heartRate) else "Pulse"
                Text(zoneLabel, color = RedAccent, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            }

            Spacer(modifier = Modifier.height(24.dp))

            LiveHeartRateCard(
                bpm = heartRate,
                isConnected = isConnected,
                timeElapsed = timeElapsed,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 1.5f)
            )
        }

        Spacer(modifier = Modifier.weight(1.5f))

        SwipeToStopSlider {
            onStop()
        }
        
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun StaticApneaActiveScreen(
    timeElapsed: Long,
    recoveryElapsed: Long = 0L,
    isRecoveryActive: Boolean = false,
    roundStatusLabel: String? = null,
    heartRate: Int,
    spo2: Int?,
    isConnected: Boolean,
    showTimeCounter: Boolean = true,
    showBreathHoldControls: Boolean = true,
    showBreathHoldStart: Boolean = false,
    showBreathHoldStop: Boolean = false,
    onBreathHoldStart: () -> Unit = {},
    onBreathHoldStop: () -> Unit = {},
    onStop: () -> Unit
) {
    val targetSpO2Fill = if (isConnected && spo2 != null) {
        spo2.coerceIn(0, 100) / 100f
    } else {
        0f
    }
    val spO2Fill by animateFloatAsState(
        targetValue = targetSpO2Fill,
        animationSpec = tween(durationMillis = 500),
        label = "spO2CircleFill"
    )

    val heartBeatPeriodMillis = 60_000 / (heartRate.takeIf { isConnected && it > 0 } ?: 60)
    val heartBeatTransition = rememberInfiniteTransition(label = "staHeartBeat")
    val heartScale by heartBeatTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isConnected && heartRate > 0) 1.3f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (heartBeatPeriodMillis / 2).coerceAtLeast(1),
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "staHeartScale"
    )
    val startButtonAlpha by animateFloatAsState(
        targetValue = if (showBreathHoldStart) 1f else 0f,
        animationSpec = tween(280),
        label = "staStartButtonFade"
    )
    val stopButtonAlpha by animateFloatAsState(
        targetValue = if (showBreathHoldStop) 1f else 0f,
        animationSpec = tween(280),
        label = "staStopButtonFade"
    )
    val recoveryTimerAlpha by animateFloatAsState(
        targetValue = if (showTimeCounter && isRecoveryActive && roundStatusLabel == null) 1f else 0f,
        animationSpec = tween(180),
        label = "staRecoveryTimerFade"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Large Centered Timer
            val minutes = timeElapsed / 60
            val seconds = timeElapsed % 60
            if (showTimeCounter) {
                Text(
                    text = String.format("%02d:%02d", minutes, seconds),
                    fontSize = 80.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PureWhite,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 48.dp)
                )
            }

            Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                val recoveryMinutes = recoveryElapsed / 60
                val recoverySeconds = recoveryElapsed % 60
                Text(
                    text = roundStatusLabel ?: "RECOVERY  ${String.format("%02d:%02d", recoveryMinutes, recoverySeconds)}",
                    color = LightGray,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp,
                    modifier = Modifier.graphicsLayer { alpha = if (roundStatusLabel != null) 1f else recoveryTimerAlpha }
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Animated Circular Gauge
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                val strokeWidth = 10.dp
                val panelColor = DarkSurface

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val innerRadius = (size.minDimension / 2) - strokeWidth.toPx()
                    
                    // Inner Fill
                    drawCircle(
                        color = panelColor,
                        radius = innerRadius
                    )

                    // Full red ring around the SpO2 circle.
                    drawArc(
                        color = RedAccent,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth.toPx()),
                        size = Size(innerRadius * 2, innerRadius * 2),
                        topLeft = Offset(center.x - innerRadius, center.y - innerRadius)
                    )

                    // Blue SpO2 outline behaves like a progress ring: a lower reading leaves a gap.
                    if (spO2Fill > 0f) {
                        val spO2RingRadius = innerRadius - strokeWidth.toPx() - 3.dp.toPx()
                        drawArc(
                            color = Color(0xFF00BFFF),
                            startAngle = -90f + (360f * (1f - spO2Fill)),
                            sweepAngle = 360f * spO2Fill,
                            useCenter = false,
                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                            size = Size(spO2RingRadius * 2, spO2RingRadius * 2),
                            topLeft = Offset(
                                center.x - spO2RingRadius,
                                center.y - spO2RingRadius
                            )
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Heart Rate
                    Text(
                        text = if (isConnected) "$heartRate" else "0",
                        fontSize = 72.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PureWhite
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = RedAccent,
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer {
                                    scaleX = heartScale
                                    scaleY = heartScale
                                }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "BPM",
                            color = LightGray,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // SpO2
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = if (isConnected && spo2 != null) "$spo2" else "--",
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00BFFF)
                        )
                        Text(
                            text = "%",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00BFFF),
                            modifier = Modifier.padding(bottom = 8.dp, start = 2.dp)
                        )
                    }
                    Text(
                        "SPO2",
                        color = LightGray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.35f))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (showBreathHoldControls) {
                    Box(modifier = Modifier.fillMaxWidth().height(54.dp), contentAlignment = Alignment.Center) {
                        OutlinedButton(
                            onClick = onBreathHoldStart,
                            enabled = showBreathHoldStart,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp).graphicsLayer { alpha = startButtonAlpha },
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, Color(0xFF00BFFF)),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = DarkSurface)
                        ) {
                            Text("START BREATH HOLD", color = Color(0xFF00BFFF), fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
                        OutlinedButton(
                            onClick = onBreathHoldStop,
                            enabled = showBreathHoldStop,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp).graphicsLayer { alpha = stopButtonAlpha },
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, RedAccent.copy(alpha = 0.8f)),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = DarkSurface)
                        ) {
                            Text("STOP BREATH HOLD", color = RedAccent, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    }
                }

                SwipeToStopSlider(onStop = onStop)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

    }
}

@Composable
fun SegmentedToggle(selectedType: ExerciseType, onTypeSelected: (ExerciseType) -> Unit) {
    var menuExpanded by remember { mutableStateOf(false) }

    val selectedFromMenu = selectedType == ExerciseType.CO2 ||
        selectedType == ExerciseType.O2 ||
        selectedType == ExerciseType.SLEEP ||
        selectedType == ExerciseType.DIVE

    val menuLabel = when (selectedType) {
        ExerciseType.CO2 -> "CO₂"
        ExerciseType.O2 -> "O₂"
        ExerciseType.SLEEP -> "Sleep"
        ExerciseType.DIVE -> "Dive"
        else -> null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp)
            .zIndex(10f)
    ) {
        // Main Navbar Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val segmentWidth = maxWidth / 3

                // The white selector indicator shifts to 0.dp when menuExpanded OR when an option is selected from menu
                val offset by animateDpAsState(
                    targetValue = when {
                        menuExpanded || selectedFromMenu -> 0.dp
                        selectedType == ExerciseType.STANDARD -> segmentWidth
                        else -> segmentWidth * 2
                    },
                    animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing),
                    label = "thumbOffset"
                )

                // Background Pill Container
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DarkSurface, RoundedCornerShape(28.dp))
                        .padding(4.dp)
                ) {
                    // White Selection Indicator
                    Box(
                        modifier = Modifier
                            .offset(x = offset)
                            .width(segmentWidth)
                            .fillMaxHeight()
                            .background(PureWhite, RoundedCornerShape(24.dp))
                    )

                    Row(modifier = Modifier.fillMaxSize()) {
                        // Far Left Tab: Menu Icon ☰ or selected dropdown exercise name
                        ToggleOption(
                            modifier = Modifier.weight(1f),
                            text = menuLabel,
                            icon = Icons.Filled.Menu,
                            iconDescription = "More exercise types",
                            selected = menuExpanded || selectedFromMenu,
                            onClick = { menuExpanded = !menuExpanded }
                        )

                        // Center Tab: Standard
                        ToggleOption(
                            modifier = Modifier.weight(1f),
                            text = "Standard",
                            icon = Icons.Filled.FitnessCenter,
                            selected = !menuExpanded && selectedType == ExerciseType.STANDARD,
                            onClick = {
                                menuExpanded = false
                                onTypeSelected(ExerciseType.STANDARD)
                            }
                        )

                        // Right Tab: STA
                        ToggleOption(
                            modifier = Modifier.weight(1f),
                            text = "STA",
                            icon = Icons.Filled.Timer,
                            selected = !menuExpanded && selectedType == ExerciseType.STA,
                            onClick = {
                                menuExpanded = false
                                onTypeSelected(ExerciseType.STA)
                            }
                        )
                    }
                }
            }
        }

        // Dropdown options row overlay (Higher Z-index, floats below navbar with a slow fade-in animation)
        AnimatedVisibility(
            visible = menuExpanded,
            enter = fadeIn(animationSpec = tween(durationMillis = 400, easing = LinearOutSlowInEasing)),
            exit = fadeOut(animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing)),
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = 62.dp)
                .zIndex(10f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val menuOptions = listOf(
                    ExerciseType.CO2 to "CO₂",
                    ExerciseType.O2 to "O₂",
                    ExerciseType.SLEEP to "Sleep",
                    ExerciseType.DIVE to "Dive"
                )

                menuOptions.forEach { (type, label) ->
                    val isSelected = selectedType == type
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .background(
                                color = if (isSelected) PureWhite.copy(alpha = 0.16f) else DarkSurface,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) PureWhite else PureWhite.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                onTypeSelected(type)
                                menuExpanded = false
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = PureWhite,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ToggleOption(
    modifier: Modifier = Modifier,
    text: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconDescription: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) DarkBackground else LightGray,
        label = "color"
    )
    
    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = iconDescription, tint = contentColor, modifier = Modifier.size(20.dp))
            if (text != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = text, color = contentColor, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

@Composable
fun DashboardBlock(
    value: String,
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Box(
        modifier = modifier
            .then(if (compact) Modifier.height(62.dp) else Modifier)
            .background(DarkSurface, RoundedCornerShape(12.dp))
            .silverGlow()
    ) {
        if (compact) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = LightGray, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    title,
                    color = LightGray,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                Text(value, color = PureWhite, fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Icon(icon, contentDescription = null, tint = LightGray, modifier = Modifier.size(24.dp).align(Alignment.CenterHorizontally))
                Spacer(modifier = Modifier.height(12.dp))
                Text(value, color = PureWhite, fontSize = 24.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    title,
                    color = LightGray,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    minLines = 1
                )
            }
        }
    }
}




@Composable
fun LiveHeartRateCard(bpm: Int, isConnected: Boolean, timeElapsed: Long, modifier: Modifier = Modifier) {
    val hrHistory = remember { mutableStateListOf<Pair<Float, Float>>() }
    val rollingWindowSeconds = 20f // 20 seconds of live history
    val maxHistoryPoints = 250 // Sufficient for 20s @ 10Hz sampling
    
    // Smooth the BPM value for the line graph to prevent vertical jumps
    val smoothBpm by animateFloatAsState(
        targetValue = bpm.toFloat(),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "smoothBpm"
    )

    // Capture parameters to avoid stale values in long-running LaunchedEffects
    val currentTimeState = rememberUpdatedState(timeElapsed)
    val currentBpmState = rememberUpdatedState(bpm)

    // High-resolution "current time" for smooth horizontal scrolling
    var smoothNow by remember { mutableFloatStateOf(timeElapsed.toFloat()) }
    
    // Synchronized clock to prevent "twitching" when timeElapsed increments
    LaunchedEffect(isConnected) {
        if (!isConnected) {
            hrHistory.clear()
            return@LaunchedEffect
        }

        var lastBaseTime = currentTimeState.value
        var lastUpdateNano = System.nanoTime()

        while (true) {
            withFrameNanos { frameNano ->
                val currentBase = currentTimeState.value
                
                // If the second has ticked, reset our reference point
                if (currentBase != lastBaseTime) {
                    lastBaseTime = currentBase
                    lastUpdateNano = frameNano
                }
                
                val elapsedNano = frameNano - lastUpdateNano
                val offset = (elapsedNano / 1_000_000_000f).coerceIn(0f, 1f)
                smoothNow = currentBase + offset
            }
        }
    }

    // Sample data at 100ms for a denser, smoother line
    LaunchedEffect(isConnected) {
        if (isConnected) {
            while (true) {
                if (currentBpmState.value > 0) {
                    // Use the perfectly synchronized smoothNow for data points
                    hrHistory.add(smoothNow to smoothBpm)
                    if (hrHistory.size > maxHistoryPoints) {
                        hrHistory.removeAt(0)
                    }
                }
                kotlinx.coroutines.delay(100)
            }
        }
    }

    val textMeasurer = rememberTextMeasurer()

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF111114))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Live Feed Header
            Row(
                modifier = Modifier
                    .padding(12.dp)
                    .align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                val dotAlpha by infiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 0.2f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(800, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "dotAlpha"
                )
                
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer { alpha = dotAlpha }
                        .background(Color.Red, CircleShape)
                )
                
                Spacer(modifier = Modifier.width(6.dp))
                
                Text(
                    text = "Live Feed",
                    color = LightGray,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            }

            // Graph Canvas
            Canvas(
                modifier = Modifier.fillMaxSize()
            ) {
                val paddingStart = 36.dp.toPx()
                val paddingEnd = 16.dp.toPx()
                val paddingTop = 36.dp.toPx()
                val paddingBottom = 24.dp.toPx()

                val width = size.width - paddingStart - paddingEnd
                val height = size.height - paddingBottom - paddingTop
                
                if (width <= 0f || height <= 0f) return@Canvas

                translate(left = paddingStart, top = paddingTop) {
                    val currentTime = smoothNow
                    val startTime = currentTime - rollingWindowSeconds
                    
                    // Filter for points currently within our rolling window
                    val visiblePoints = hrHistory.filter { it.first >= startTime - 1f }

                    if (visiblePoints.size < 2) {
                        drawLine(
                            color = LightGray.copy(alpha = 0.1f),
                            start = Offset(0f, height / 2f),
                            end = Offset(width, height / 2f),
                            strokeWidth = 1.dp.toPx()
                        )
                        return@translate
                    }

                    val hrValues = visiblePoints.map { it.second }
                    val rawMinHr = (hrValues.minOrNull() ?: 60f)
                    val rawMaxHr = (hrValues.maxOrNull() ?: 100f)
                    
                    val minHr = (kotlin.math.floor(rawMinHr / 5f) * 5f) - 5f
                    val maxHr = (kotlin.math.ceil(rawMaxHr / 5f) * 5f) + 5f
                    val range = (maxHr - minHr).coerceAtLeast(10f)

                    // 1. Draw Horizontal Grid Lines and Y-Axis Labels
                    val stepSize = 5f
                    val numberOfSteps = (range / stepSize).toInt()
                    for (i in 0..numberOfSteps) {
                        val value = minHr + (i * stepSize)
                        if (value > maxHr) continue
                        val y = height - (height * ((value - minHr) / range))
                        
                        drawLine(
                            color = Color.White.copy(alpha = 0.05f),
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                        )

                        drawText(
                            textMeasurer = textMeasurer,
                            text = value.toInt().toString(),
                            style = TextStyle(color = Color.White.copy(alpha = 0.4f), fontSize = 9.sp),
                            topLeft = Offset(-28.dp.toPx(), y - 6.dp.toPx())
                        )
                    }

                    // 2. Draw X-Axis Labels (Time) - Stable 5s intervals
                    val labelInterval = 5f
                    val firstLabelTime = (kotlin.math.ceil(startTime / labelInterval) * labelInterval).toInt()
                    for (t in firstLabelTime..(currentTime.toInt()) step labelInterval.toInt()) {
                        if (t < 0) continue
                        val x = width * (t - startTime) / rollingWindowSeconds
                        if (x < 0 || x > width) continue
                        
                        val timeText = if (t >= 60) {
                            "${t / 60}m ${t % 60}s"
                        } else {
                            "${t}s"
                        }
                        
                        drawText(
                            textMeasurer = textMeasurer,
                            text = timeText,
                            style = TextStyle(color = Color.White.copy(alpha = 0.4f), fontSize = 9.sp),
                            topLeft = Offset(x - 12.dp.toPx(), height + 8.dp.toPx())
                        )
                    }

                    // 3. Draw Waveform
                    val points = visiblePoints.map { (timestamp, value) ->
                        Offset(
                            x = width * (timestamp - startTime) / rollingWindowSeconds,
                            y = (1f - ((value - minHr) / range)) * height
                        )
                    }

                    val path = Path()
                    val fillPath = Path()
                    
                    if (points.isNotEmpty()) {
                        path.moveTo(points[0].x, points[0].y)
                        fillPath.moveTo(points[0].x, height)
                        fillPath.lineTo(points[0].x, points[0].y)
                        
                        for (i in 0 until points.size - 1) {
                            val p0 = points[i]
                            val p1 = points[i + 1]
                            val cp1 = Offset(p0.x + (p1.x - p0.x) / 2f, p0.y)
                            val cp2 = Offset(p0.x + (p1.x - p0.x) / 2f, p1.y)

                            path.cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, p1.x, p1.y)
                            fillPath.cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, p1.x, p1.y)
                        }
                        fillPath.lineTo(points.last().x, height)
                        fillPath.close()
                    }

                    // Draw Gradient Fill
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFFB40000).copy(alpha = 0.35f), Color.Transparent),
                            startY = 0f,
                            endY = height
                        )
                    )

                    // Draw Shadow Glow
                    drawIntoCanvas { canvas ->
                        val paint = android.graphics.Paint().apply {
                            isAntiAlias = true
                            style = android.graphics.Paint.Style.STROKE
                            strokeWidth = 3.dp.toPx()
                            color = Color(0xFFFF2020).toArgb()
                            setShadowLayer(12.dp.toPx(), 0f, 0f, Color(0xFFFF1E1E).copy(alpha = 0.6f).toArgb())
                        }
                        canvas.nativeCanvas.drawPath(path.asAndroidPath(), paint)
                    }

                    // Draw Main Line
                    drawPath(
                        path = path,
                        color = Color(0xFFFF2020),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

@Composable
fun SwipeToStopSlider(onStop: () -> Unit) {
    val offsetAnim = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val thumbSize = 56.dp
    
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(vertical = 0.dp)
    ) {
        val maxWidthPx = with(LocalDensity.current) { (maxWidth - thumbSize).toPx() }
        
        // Calculate progress (0.0 to 1.0)
        val progress = if (maxWidthPx > 0) offsetAnim.value / maxWidthPx else 0f
        
        // The "Cylinder" (Track) with dynamic red glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    color = androidx.compose.ui.graphics.lerp(
                        DarkSurface, 
                        RedAccent.copy(alpha = 0.25f), 
                        progress
                    ), 
                    shape = RoundedCornerShape(32.dp)
                )
                .padding(4.dp)
        ) {
            Text(
                "SLIDE TO STOP",
                color = if (progress > 0.5f) PureWhite.copy(alpha = 0.7f) else LightGray,
                modifier = Modifier.align(Alignment.Center),
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )

            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetAnim.value.roundToInt(), 0) }
                    .size(thumbSize)
                    .background(RedAccent, RoundedCornerShape(28.dp))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (offsetAnim.value >= maxWidthPx * 0.9f) {
                                    coroutineScope.launch {
                                        offsetAnim.animateTo(maxWidthPx)
                                        onStop()
                                        offsetAnim.snapTo(0f)
                                    }
                                } else {
                                    coroutineScope.launch {
                                        offsetAnim.animateTo(0f)
                                    }
                                }
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            val newOffset = (offsetAnim.value + dragAmount).coerceIn(0f, maxWidthPx)
                            coroutineScope.launch {
                                offsetAnim.snapTo(newOffset)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.ArrowForward, contentDescription = "Slide to stop", tint = PureWhite)
            }
        }
    }
}
