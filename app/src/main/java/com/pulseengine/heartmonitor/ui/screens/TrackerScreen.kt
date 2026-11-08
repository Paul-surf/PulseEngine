package com.pulseengine.heartmonitor.ui.screens

import android.content.Intent
import android.os.Build
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.PathEffect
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
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseengine.heartmonitor.data.ExerciseType
import com.pulseengine.heartmonitor.ui.ExerciseViewModel
import com.pulseengine.heartmonitor.ui.BleViewModel
import com.pulseengine.heartmonitor.ui.theme.*
import com.pulseengine.heartmonitor.service.TrackingService
import com.pulseengine.heartmonitor.bluetooth.model.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

import com.pulseengine.heartmonitor.ui.ExerciseState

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
fun TrackerScreen(viewModel: ExerciseViewModel? = null, bleViewModel: BleViewModel? = null) {
    val state by viewModel?.exerciseState?.collectAsState(initial = ExerciseState.IDLE) ?: remember { mutableStateOf(ExerciseState.IDLE) }
    val timeElapsed by viewModel?.timeElapsed?.collectAsState(initial = 0L) ?: remember { mutableStateOf(0L) }
    val currentHeartRate by bleViewModel?.currentHeartRate?.collectAsState(initial = 0) ?: remember { mutableStateOf(0) }
    val currentSpO2 by bleViewModel?.currentSpO2?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val exerciseName by viewModel?.exerciseName?.collectAsState(initial = "") ?: remember { mutableStateOf("") }
    val effortScale by viewModel?.effortScale?.collectAsState(initial = 5f) ?: remember { mutableStateOf(5f) }
    val selectedType by viewModel?.selectedType?.collectAsState(initial = ExerciseType.STANDARD) ?: remember { mutableStateOf(ExerciseType.STANDARD) }
    
    val breathUpTimer by viewModel?.breathUpTimer?.collectAsState(initial = 0L) ?: remember { mutableStateOf(0L) }
    val breathUpSetting by viewModel?.breathUpSettingSeconds?.collectAsState(initial = 120L) ?: remember { mutableStateOf(120L) }

    val totalWorkouts by viewModel?.totalWorkouts?.collectAsState(initial = 0) ?: remember { mutableStateOf(0) }
    val avgHr by viewModel?.avgHr?.collectAsState(initial = 0) ?: remember { mutableStateOf(0) }
    val avgEffort by viewModel?.avgEffort?.collectAsState(initial = 0f) ?: remember { mutableStateOf(0f) }
    val avgLengthSeconds by viewModel?.avgLengthSeconds?.collectAsState(initial = 0L) ?: remember { mutableStateOf(0L) }
    val avgLengthMinutes = avgLengthSeconds / 60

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

    DisposableEffect(state) {
        val shouldKeepScreenOn = state == ExerciseState.RUNNING || state == ExerciseState.BREATH_UP
        view.keepScreenOn = shouldKeepScreenOn
        onDispose {
            view.keepScreenOn = false
        }
    }

    LaunchedEffect(currentHeartRate) {
        viewModel?.addHeartRate(currentHeartRate)
    }

    LaunchedEffect(currentSpO2) {
        currentSpO2?.let { viewModel?.addSpO2(it) }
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

                if (selectedType == ExerciseType.STA) {
                    BreathUpConfigRow(
                        currentSeconds = breathUpSetting,
                        onDurationSelected = { viewModel?.setBreathUpDuration(it) }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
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

                if (showStartWarning) {
                    AlertDialog(
                        onDismissRequest = { showStartWarning = false },
                        title = { Text("No Device Connected", color = PureWhite) },
                        text = { Text("Bluetooth is not connected. Do you want to start anyway?", color = LightGray) },
                        confirmButton = {
                            TextButton(onClick = {
                                showStartWarning = false
                                viewModel?.startExercise()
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
                        if (isConnected) {
                            viewModel?.startExercise()
                        } else {
                            showStartWarning = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite),
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    val btnText = if (selectedType == ExerciseType.STA) "START BREATH-UP" else "START EXERCISE"
                    Text(btnText, color = Color(0xFF1A1A1A), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }

                Spacer(modifier = Modifier.height(32.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    DashboardBlock("${avgLengthMinutes}m", "AVG LENGTH", Icons.Filled.Timer, modifier = Modifier.weight(1f))
                    DashboardBlock("$avgHr bpm", "AVG HR", Icons.Filled.FavoriteBorder, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    DashboardBlock(String.format("%.1f / 10", avgEffort), "AVG EFFORT", Icons.Filled.FitnessCenter, modifier = Modifier.weight(1f))
                    DashboardBlock("$totalWorkouts", "TOTAL WORKOUTS", Icons.Filled.FormatListNumbered, modifier = Modifier.weight(1f))
                }
            } else if (state == ExerciseState.BREATH_UP || state == ExerciseState.RUNNING) {
                if (selectedType == ExerciseType.STA) {
                    StaticApneaActiveScreen(
                        timeElapsed = if (state == ExerciseState.BREATH_UP) breathUpTimer else timeElapsed,
                        heartRate = currentHeartRate,
                        spo2 = currentSpO2,
                        isConnected = isConnected,
                        isBreathUp = state == ExerciseState.BREATH_UP,
                        onStop = { viewModel?.stopExercise() }
                    )
                } else {
                    StandardActiveScreen(
                        timeElapsed = timeElapsed,
                        heartRate = currentHeartRate,
                        isConnected = isConnected,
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
    }
}

@Composable
fun BreathUpConfigRow(currentSeconds: Long, onDurationSelected: (Long) -> Unit) {
    val options = listOf(30L, 60L, 120L, 180L, 300L)
    val labels = listOf("30s", "1m", "2m", "3m", "5m")
    
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Breath-Up Duration", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEachIndexed { index, seconds ->
                val selected = currentSeconds == seconds
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .background(
                            if (selected) RedAccent else DarkSurface,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { onDurationSelected(seconds) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        labels[index],
                        color = if (selected) PureWhite else LightGray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun StandardActiveScreen(
    timeElapsed: Long,
    heartRate: Int,
    isConnected: Boolean,
    onStop: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))
        
        val minutes = timeElapsed / 60
        val seconds = timeElapsed % 60
        Text(
            text = String.format("%02d:%02d", minutes, seconds),
            fontSize = 96.sp,
            fontWeight = FontWeight.Bold,
            color = PureWhite,
            modifier = Modifier.padding(bottom = 32.dp)
        )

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
    heartRate: Int,
    spo2: Int?,
    isConnected: Boolean,
    isBreathUp: Boolean,
    onStop: () -> Unit
) {
    val rotationTransition = rememberInfiniteTransition(label = "gaugeRotation")
    val rotation by rotationTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(25000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Large Centered Timer
            val minutes = timeElapsed / 60
            val seconds = timeElapsed % 60
            Text(
                text = String.format("%02d:%02d", minutes, seconds),
                fontSize = 80.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PureWhite,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(top = 48.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            // Animated Circular Gauge
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                val strokeWidth = 10.dp
                val sweepAngle = 210f
                val startAngle = 90f + (360f - sweepAngle) / 2f

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(rotation)
                ) {
                    val innerRadius = (size.minDimension / 2) - strokeWidth.toPx()
                    
                    // Decorative Outer Dashed Ring (slowly rotating)
                    drawArc(
                        color = RedAccent.copy(alpha = 0.2f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 20f))
                        ),
                        size = Size(innerRadius * 2 + 40.dp.toPx(), innerRadius * 2 + 40.dp.toPx()),
                        topLeft = Offset(center.x - innerRadius - 20.dp.toPx(), center.y - innerRadius - 20.dp.toPx())
                    )
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val innerRadius = (size.minDimension / 2) - strokeWidth.toPx()
                    
                    // Inner Fill
                    drawCircle(
                        color = DarkSurface,
                        radius = innerRadius
                    )

                    // Main Progress Arc (Static relative to screen)
                    drawArc(
                        brush = Brush.horizontalGradient(listOf(RedAccent, RedAccent.copy(alpha = 0.8f))),
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round),
                        size = Size(innerRadius * 2, innerRadius * 2),
                        topLeft = Offset(center.x - innerRadius, center.y - innerRadius)
                    )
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
                            tint = LightGray,
                            modifier = Modifier.size(14.dp)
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

            Spacer(modifier = Modifier.weight(1.2f))

            // STOP SESSION Button
            Button(
                onClick = onStop,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(60.dp),
                shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RedAccent)
            ) {
                Text(
                    "STOP SESSION",
                    color = PureWhite,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    letterSpacing = 1.sp
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }

        // Breath-Up Overlay
        AnimatedVisibility(
            visible = isBreathUp,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Breath-Up",
                        color = RedAccent,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(16.dp))
                    val min = timeElapsed / 60
                    val sec = timeElapsed % 60
                    Text(
                        text = String.format("%02d:%02d", min, sec),
                        color = PureWhite,
                        fontSize = 100.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(24.dp))
                    Text(
                        "Session starts when countdown reaches zero",
                        color = LightGray,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 48.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    
                    Spacer(Modifier.height(64.dp))
                    
                    OutlinedButton(
                        onClick = onStop,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text("CANCEL", color = PureWhite)
                    }
                }
            }
        }
    }
}

@Composable
fun SegmentedToggle(selectedType: ExerciseType, onTypeSelected: (ExerciseType) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp)
            .height(56.dp)
            .background(DarkSurface, RoundedCornerShape(28.dp))
            .padding(4.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val thumbWidth = maxWidth / 3
            val offset by animateDpAsState(
                targetValue = when(selectedType) {
                    ExerciseType.STANDARD -> 0.dp
                    ExerciseType.SLEEP -> thumbWidth
                    ExerciseType.STA -> thumbWidth * 2
                },
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "thumbOffset"
            )

            // Selection indicator
            Box(
                modifier = Modifier
                    .offset(x = offset)
                    .width(thumbWidth)
                    .fillMaxHeight()
                    .background(PureWhite, RoundedCornerShape(24.dp))
            )

            Row(modifier = Modifier.fillMaxSize()) {
                ToggleOption(
                    modifier = Modifier.weight(1f),
                    text = "Standard",
                    icon = Icons.Filled.FitnessCenter,
                    selected = selectedType == ExerciseType.STANDARD,
                    onClick = { onTypeSelected(ExerciseType.STANDARD) }
                )
                ToggleOption(
                    modifier = Modifier.weight(1f),
                    text = "Sleep",
                    icon = Icons.Filled.Hotel,
                    selected = selectedType == ExerciseType.SLEEP,
                    onClick = { onTypeSelected(ExerciseType.SLEEP) }
                )
                ToggleOption(
                    modifier = Modifier.weight(1f),
                    text = "STA",
                    icon = Icons.Filled.Timer,
                    selected = selectedType == ExerciseType.STA,
                    onClick = { onTypeSelected(ExerciseType.STA) }
                )
            }
        }
    }
}

@Composable
fun ToggleOption(
    modifier: Modifier = Modifier,
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = text, color = contentColor, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun DashboardBlock(value: String, title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(DarkSurface, RoundedCornerShape(12.dp))
            .silverGlow()
            .padding(16.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Icon(icon, contentDescription = null, tint = LightGray, modifier = Modifier.size(24.dp).align(Alignment.CenterHorizontally))
            Spacer(modifier = Modifier.height(12.dp))
            Text(value, color = PureWhite, fontSize = 24.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(title, color = LightGray, fontSize = 10.sp, letterSpacing = 1.sp)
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
