package com.pulseengine.heartmonitor.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pulseengine.heartmonitor.data.ExerciseType
import com.pulseengine.heartmonitor.bluetooth.model.MeasurementType
import com.pulseengine.heartmonitor.ui.theme.*
import com.pulseengine.heartmonitor.ui.ExerciseViewModel
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.foundation.shape.CircleShape
import android.util.Log
import java.util.*

enum class HistoryFilter {
    ALL, WORKOUT, SLEEP, STA, FAVORITES
}

data class ExerciseRecord(
    val id: Int,
    val name: String,
    val date: String,
    val duration: String,
    val durationSeconds: Long,
    val avgHr: Int,
    val effort: Int,
    val hrData: List<Int> = emptyList(),
    val spo2Data: List<Int> = emptyList(),
    val type: ExerciseType = ExerciseType.STANDARD,
    val isFavorite: Boolean = false,
    val favoriteOrder: Int = 0,
    
    // STA Metadata
    val breathUpDurationSeconds: Long = 0,
    val actualBreathHoldSeconds: Long = 0,
    val sessionStartTimestamp: Long = 0,
    val sessionEndTimestamp: Long = 0
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(viewModel: ExerciseViewModel? = null) {
    var selectedExercise by remember { mutableStateOf<ExerciseRecord?>(null) }
    val allExercises by viewModel?.allExercises?.collectAsState(initial = emptyList()) ?: remember { mutableStateOf(emptyList()) }
    val favoriteExercises by viewModel?.favoriteExercises?.collectAsState(initial = emptyList()) ?: remember { mutableStateOf(emptyList()) }
    
    var currentFilter by remember { mutableStateOf(HistoryFilter.ALL) }

    val filteredExercises = when (currentFilter) {
        HistoryFilter.ALL -> allExercises
        HistoryFilter.WORKOUT -> allExercises.filter { it.type == ExerciseType.STANDARD }
        HistoryFilter.SLEEP -> allExercises.filter { it.type == ExerciseType.SLEEP }
        HistoryFilter.STA -> allExercises.filter { it.type == ExerciseType.STA }
        HistoryFilter.FAVORITES -> favoriteExercises
    }

    LaunchedEffect(allExercises, favoriteExercises) {
        if (selectedExercise != null) {
            val updated = allExercises.find { it.id == selectedExercise?.id }
            selectedExercise = updated
        }
    }

    if (selectedExercise == null) {
        HistoryList(
            exercises = filteredExercises,
            currentFilter = currentFilter,
            onFilterChange = { currentFilter = it },
            onExerciseClick = { selectedExercise = it },
            onDeleteExercise = { viewModel?.deleteExercise(it.id) },
            onUpdateOrder = { id, order -> viewModel?.updateFavoriteOrder(id, order) }
        )
    } else {
        ExerciseDetail(
            exercise = selectedExercise!!,
            onBack = { selectedExercise = null },
            onUpdate = { name, effort, type -> viewModel?.updateExercise(selectedExercise!!.id, name, effort, type) },
            onToggleFavorite = { id, isFav -> viewModel?.toggleFavorite(id, isFav) }
        )
    }
}

@Composable
fun HistorySegmentedToggle(
    currentFilter: HistoryFilter,
    onFilterChange: (HistoryFilter) -> Unit
) {
    val selectedIndex = currentFilter.ordinal

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 20.dp)
            .height(52.dp)
            .background(DarkSurface, RoundedCornerShape(26.dp))
            .padding(4.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val thumbWidth = maxWidth / 5
            val offset by animateDpAsState(
                targetValue = thumbWidth * selectedIndex,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "historyThumbOffset"
            )

            Box(
                modifier = Modifier
                    .offset(x = offset)
                    .width(thumbWidth)
                    .fillMaxHeight()
                    .background(PureWhite, RoundedCornerShape(22.dp))
            )

            Row(modifier = Modifier.fillMaxSize()) {
                HistoryFilter.values().forEach { filter ->
                    val icon = when(filter) {
                        HistoryFilter.ALL -> Icons.Filled.FormatListBulleted
                        HistoryFilter.WORKOUT -> Icons.Filled.FitnessCenter
                        HistoryFilter.SLEEP -> Icons.Filled.Hotel
                        HistoryFilter.STA -> Icons.Filled.Timer
                        HistoryFilter.FAVORITES -> Icons.Filled.Star
                    }
                    val label = when(filter) {
                        HistoryFilter.ALL -> "All"
                        HistoryFilter.WORKOUT -> "Work"
                        HistoryFilter.SLEEP -> "Sleep"
                        HistoryFilter.STA -> "STA"
                        HistoryFilter.FAVORITES -> "Fav"
                    }
                    HistoryToggleOption(
                        modifier = Modifier.weight(1f),
                        text = label,
                        icon = icon,
                        selected = currentFilter == filter,
                        onClick = { onFilterChange(filter) }
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryToggleOption(
    modifier: Modifier = Modifier,
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) DarkBackground else LightGray,
        label = "historyToggleColor"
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
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                color = contentColor,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryList(
    exercises: List<ExerciseRecord>,
    currentFilter: HistoryFilter,
    onFilterChange: (HistoryFilter) -> Unit,
    onExerciseClick: (ExerciseRecord) -> Unit,
    onDeleteExercise: (ExerciseRecord) -> Unit,
    onUpdateOrder: (Int, Int) -> Unit = { _, _ -> }
) {
    val isFavoritesMode = currentFilter == HistoryFilter.FAVORITES
    val localExercises = remember(exercises) { exercises.toMutableStateList() }
    val density = LocalDensity.current
    
    var draggingItemId by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    var initialDraggingIndex by remember { mutableStateOf<Int?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Previous Exercises",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = PureWhite,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
        )

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            HistorySegmentedToggle(currentFilter = currentFilter, onFilterChange = onFilterChange)
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(localExercises, key = { _, it -> it.id }) { index, exercise ->
                if (isFavoritesMode) {
                    HistoryItem(
                        exercise = exercise,
                        isDragging = draggingItemId == exercise.id,
                        dragOffset = dragOffset,
                        isFavoritesMode = true,
                        onExerciseClick = { onExerciseClick(exercise) },
                        onDragStart = {
                            draggingItemId = exercise.id
                            initialDraggingIndex = localExercises.indexOfFirst { it.id == exercise.id }
                            dragOffset = 0f
                        },
                        onDrag = { offsetChange -> dragOffset += offsetChange },
                        onDragEnd = {
                            val startIndex = initialDraggingIndex ?: return@HistoryItem
                            val itemHeightPx = with(density) { 110.dp.toPx() }
                            val offsetSteps = Math.round(dragOffset / itemHeightPx).toInt()
                            val targetIndex = (startIndex + offsetSteps).coerceIn(0, localExercises.size - 1)
                            if (targetIndex != startIndex) {
                                val item = localExercises.removeAt(startIndex)
                                localExercises.add(targetIndex, item)
                            }
                            draggingItemId = null
                            dragOffset = 0f
                            initialDraggingIndex = null
                            localExercises.forEachIndexed { i, fav -> onUpdateOrder(fav.id, i) }
                        },
                        modifier = Modifier.animateItemPlacement()
                    )
                } else {
                    val dismissState = rememberDismissState(
                        confirmValueChange = {
                            if (it == DismissValue.DismissedToStart) {
                                onDeleteExercise(exercise)
                                true
                            } else false
                        }
                    )
                    
                    SwipeToDismiss(
                        state = dismissState,
                        directions = setOf(DismissDirection.EndToStart),
                        background = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Red, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color.White)
                            }
                        },
                        dismissContent = {
                            HistoryItem(
                                exercise = exercise,
                                isDragging = false,
                                dragOffset = 0f,
                                isFavoritesMode = false,
                                onExerciseClick = { onExerciseClick(exercise) },
                                modifier = Modifier.animateItemPlacement()
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryItem(
    exercise: ExerciseRecord,
    isDragging: Boolean,
    dragOffset: Float,
    isFavoritesMode: Boolean,
    onExerciseClick: () -> Unit,
    onDragStart: () -> Unit = {},
    onDrag: (Float) -> Unit = {},
    onDragEnd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isDragging) 1.1f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "dragScale"
    )
    
    Box(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 10f else 1f)
            .graphicsLayer {
                translationY = if (isDragging) dragOffset else 0f
                scaleX = scale
                scaleY = scale
                shadowElevation = if (isDragging) 20f else 0f
            }
            .background(DarkSurface, RoundedCornerShape(12.dp))
            .then(if (exercise.isFavorite) Modifier.goldGlow() else Modifier.silverGlow())
            .clickable { onExerciseClick() }
            .padding(16.dp)
            .then(if (isFavoritesMode) {
                Modifier.pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { onDragStart() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDrag(dragAmount.y)
                        },
                        onDragEnd = { onDragEnd() },
                        onDragCancel = { onDragEnd() }
                    )
                }
            } else Modifier)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val icon = when (exercise.type) {
                ExerciseType.STANDARD -> Icons.Filled.FitnessCenter
                ExerciseType.SLEEP -> Icons.Filled.Hotel
                ExerciseType.STA -> Icons.Filled.Timer
            }
            
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(DarkBackground, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = RedAccent, modifier = Modifier.size(20.dp))
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column {
                Text(text = exercise.name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = PureWhite)
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = exercise.date, color = LightGray, fontSize = 14.sp)
                    Text(text = exercise.duration, color = LightGray, fontSize = 14.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetail(
    exercise: ExerciseRecord,
    onBack: () -> Unit,
    onUpdate: (String, Int, ExerciseType) -> Unit,
    onToggleFavorite: (Int, Boolean) -> Unit = { _, _ -> }
) {
    var isEditing by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf(exercise.name) }
    var editEffort by remember { mutableStateOf(exercise.effort.toFloat()) }
    var editType by remember { mutableStateOf(exercise.type) }
    var showDetailedGraph by remember { mutableStateOf(false) }
    var detailedMetricType by remember { mutableStateOf<MeasurementType>(MeasurementType.HEART_RATE) }

    if (showDetailedGraph) {
        val title = if (detailedMetricType == MeasurementType.HEART_RATE) "Heart Rate Details" else "SpO₂ Details"
        val label = if (detailedMetricType == MeasurementType.HEART_RATE) "Pulse (BPM)" else "Oxygen (%)"
        val data = if (detailedMetricType == MeasurementType.HEART_RATE) exercise.hrData else exercise.spo2Data
        val color = if (detailedMetricType == MeasurementType.HEART_RATE) RedAccent else Color(0xFF00BFFF)
        val min = if (detailedMetricType == MeasurementType.HEART_RATE) 0f else 50f
        
        DetailedMetricGraph(
            title = title,
            label = label,
            data = data,
            durationSeconds = exercise.durationSeconds,
            accentColor = color,
            minRange = min,
            onDismiss = { showDetailedGraph = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(if (isEditing) "Edit Workout" else exercise.name, color = PureWhite) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
                }
            },
            actions = {
                if (!isEditing) {
                    IconButton(onClick = { isEditing = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = PureWhite)
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )
        
        Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
            if (isEditing) {
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    label = { Text("Exercise Name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RedAccent, unfocusedBorderColor = LightGray,
                        focusedTextColor = PureWhite, unfocusedTextColor = PureWhite,
                        focusedLabelColor = RedAccent, unfocusedLabelColor = LightGray
                    ),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                )

                Text(text = "Type", color = PureWhite, modifier = Modifier.padding(bottom = 8.dp))
                SegmentedToggle(selectedType = editType, onTypeSelected = { editType = it })

                Text(text = "Effort: ${editEffort.toInt()} / 10", color = PureWhite, modifier = Modifier.padding(bottom = 8.dp))
                Slider(
                    value = editEffort,
                    onValueChange = { editEffort = it },
                    valueRange = 1f..10f,
                    steps = 8,
                    colors = SliderDefaults.colors(thumbColor = PureWhite, activeTrackColor = RedAccent, inactiveTrackColor = LightGray.copy(alpha = 0.5f))
                )
                
                Button(
                    onClick = {
                        onUpdate(editName, editEffort.toInt(), editType)
                        isEditing = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("SAVE CHANGES", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, letterSpacing = 1.sp)
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(text = "Date: ${exercise.date}", color = LightGray, fontSize = 16.sp)
                        Text(text = "Time: ${exercise.duration}", color = LightGray, fontSize = 16.sp)
                    }
                    IconButton(onClick = { onToggleFavorite(exercise.id, !exercise.isFavorite) }) {
                        Icon(imageVector = if (exercise.isFavorite) Icons.Filled.Star else Icons.Filled.StarOutline, contentDescription = "Favorite", tint = GoldAccent, modifier = Modifier.size(32.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "Avg HR: ${exercise.avgHr} bpm", color = RedAccent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(text = "Effort: ${exercise.effort}/10", color = PureWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                
                // Breath-Up Duration for STA
                if (exercise.type == ExerciseType.STA && exercise.breathUpDurationSeconds > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val buMins = exercise.breathUpDurationSeconds / 60
                    val buSecs = exercise.breathUpDurationSeconds % 60
                    Text(
                        text = "Breath-Up: ${String.format("%02d:%02d", buMins, buSecs)}",
                        color = LightGray,
                        fontSize = 16.sp
                    )
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                if (exercise.hrData.isNotEmpty()) {
                    Text("Pulse (BPM)", color = LightGray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                    Box(modifier = Modifier.clickable { 
                        detailedMetricType = MeasurementType.HEART_RATE
                        showDetailedGraph = true 
                    }) {
                        MetricGraphBox(data = exercise.hrData, durationSeconds = exercise.durationSeconds, accentColor = RedAccent)
                    }
                }

                if (exercise.type == ExerciseType.STA) {
                    Spacer(modifier = Modifier.height(24.dp))
                    if (exercise.spo2Data.isNotEmpty()) {
                        Text("SpO₂ (%)", color = LightGray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                        Box(modifier = Modifier.clickable {
                            detailedMetricType = MeasurementType.SPO2
                            showDetailedGraph = true
                        }) {
                            MetricGraphBox(data = exercise.spo2Data, durationSeconds = exercise.durationSeconds, accentColor = Color(0xFF00BFFF), minRange = 50f)
                        }
                    } else {
                        Text("No SpO₂ data recorded for this session.", color = LightGray, fontSize = 14.sp)
                    }
                }
                
                if (exercise.type == ExerciseType.SLEEP && exercise.hrData.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    SleepScoreBlock(exercise = exercise)
                }

                if (exercise.hrData.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp).background(DarkSurface, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Text("No data recorded", color = LightGray)
                    }
                }
            }
        }
    }
}

@Composable
fun MetricGraphBox(data: List<Int>, durationSeconds: Long, accentColor: Color, minRange: Float = 0f) {
    Column(modifier = Modifier.fillMaxWidth().height(260.dp).padding(vertical = 8.dp)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth().background(DarkSurface, RoundedCornerShape(12.dp)).silverGlow()) {
            MetricGraphContent(data = data, durationSeconds = durationSeconds, accentColor = accentColor, minRange = minRange)
        }
    }
}

@Composable
fun DetailedMetricGraph(title: String, label: String, data: List<Int>, durationSeconds: Long, accentColor: Color, minRange: Float = 0f, onDismiss: () -> Unit) {
    val stats = remember(data) {
        if (data.isEmpty()) null
        else object {
            val min = data.minOrNull() ?: 0
            val max = data.maxOrNull() ?: 0
            val avg = data.average().toInt()
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.7f).padding(16.dp), shape = RoundedCornerShape(16.dp), color = DarkBackground) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = PureWhite, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = LightGray) }
                }
                
                stats?.let {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        StatItem(label = "MIN", value = "${it.min}", color = accentColor)
                        StatItem(label = "MAX", value = "${it.max}", color = accentColor)
                        StatItem(label = "AVG", value = "${it.avg}", color = PureWhite)
                    }
                }

                Text(label, color = LightGray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                
                Box(modifier = Modifier.weight(1f).fillMaxWidth().background(DarkSurface, RoundedCornerShape(12.dp)).silverGlow()) {
                    Box(modifier = Modifier.fillMaxSize().padding(start = 48.dp).horizontalScroll(rememberScrollState())) {
                        val maxAllowedWidth = 30000.dp
                        val graphWidth = maxOf(800.dp, minOf(maxAllowedWidth, (data.size * 10).dp))
                        Box(modifier = Modifier.width(graphWidth).fillMaxHeight()) {
                            MetricGraphContent(data = data, durationSeconds = durationSeconds, accentColor = accentColor, drawYText = false, isDetailed = true, minRange = minRange)
                        }
                    }
                    Box(modifier = Modifier.align(Alignment.CenterStart).width(48.dp).fillMaxHeight()) {
                        MetricYAxis(data = data, accentColor = accentColor, minRange = minRange, isDetailed = true)
                    }
                }
                Text(text = "Time", color = LightGray, fontSize = 12.sp, modifier = Modifier.align(Alignment.End).padding(top = 8.dp, end = 8.dp))
                Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = RedAccent), modifier = Modifier.align(Alignment.End).padding(top = 16.dp)) {
                    Text("CLOSE", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun StatItem(label: String, value: String, color: Color) {
    Column {
        Text(label, color = LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(value, color = color, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun MetricYAxis(data: List<Int>, accentColor: Color, minRange: Float = 0f, isDetailed: Boolean = false) {
    val isSpo2 = accentColor == Color(0xFF00BFFF)
    val validatedData = data.filter { if (isSpo2) it in 50..100 else it > 0 }
    if (validatedData.size < 2) return
    
    val rawMax = validatedData.maxOrNull()?.toFloat() ?: 100f
    val rawMin = validatedData.minOrNull()?.toFloat() ?: 60f
    
    val min = if (isDetailed) {
        val padding = (rawMax - rawMin) * 0.15f
        (kotlin.math.floor((rawMin - padding) / 5f) * 5f).coerceAtLeast(minRange)
    } else if (isSpo2) {
        (kotlin.math.floor(rawMin / 5f) * 5f).coerceAtLeast(minRange).coerceAtMost(90f)
    } else {
        (kotlin.math.floor((rawMin - (rawMax - rawMin) * 0.15f) / 10f) * 10f).coerceAtLeast(minRange)
    }
    
    val max = if (isDetailed) {
        val padding = (rawMax - rawMin) * 0.15f
        (kotlin.math.ceil((rawMax + padding) / 5f) * 5f).coerceAtMost(if (isSpo2) 100f else 250f)
    } else if (isSpo2) {
        100f
    } else {
        (kotlin.math.ceil((rawMax + (rawMax - rawMin) * 0.15f) / 10f) * 10f)
    }
    
    val range = (max - min).coerceAtLeast(5f)
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier = Modifier.fillMaxSize()) {
        val paddingTop = 16.dp.toPx(); val paddingBottom = 40.dp.toPx()
        val height = size.height - paddingBottom - paddingTop
        val stepSize = if (isDetailed) {
            val ideal = range / 5f
            when { ideal <= 2f -> 2f; ideal <= 5f -> 5f; ideal <= 10f -> 10f; else -> 20f }
        } else if (isSpo2) 5f else 10f
        
        val numberOfSteps = (range / stepSize).toInt()
        for (i in 0..numberOfSteps) {
            val value = min + (i * stepSize)
            if (value > max) continue
            val y = paddingTop + height - (height * ((value - min) / range))
            drawText(textMeasurer = textMeasurer, text = value.toInt().toString(), style = TextStyle(color = LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold), topLeft = Offset(8.dp.toPx(), y - 8.dp.toPx()))
        }
        drawLine(color = LightGray, start = Offset(size.width, paddingTop), end = Offset(size.width, paddingTop + height), strokeWidth = 2.dp.toPx())
    }
}

@Composable
fun MetricGraphContent(data: List<Int>, durationSeconds: Long, accentColor: Color, drawYText: Boolean = true, isDetailed: Boolean = false, minRange: Float = 0f) {
    val isSpo2 = accentColor == Color(0xFF00BFFF)
    val validatedData = data.filter { if (isSpo2) it in 50..100 else it > 0 }

    if (validatedData.size < 2 || durationSeconds < 5) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Insufficient data", color = LightGray) }
        return
    }
    
    if (isSpo2) {
        Log.d("HistoryScreen", "SPO2_GRAPH_RENDER: Total=${data.size}, Valid=${validatedData.size}, Min=${validatedData.minOrNull()}, Max=${validatedData.maxOrNull()}")
    }

    val rawMax = validatedData.maxOrNull()?.toFloat() ?: 100f
    val rawMin = validatedData.minOrNull()?.toFloat() ?: 60f
    
    val min = if (isDetailed) {
        val padding = (rawMax - rawMin) * 0.15f
        (kotlin.math.floor((rawMin - padding) / 5f) * 5f).coerceAtLeast(minRange)
    } else if (isSpo2) {
        (kotlin.math.floor(rawMin / 5f) * 5f).coerceAtLeast(minRange).coerceAtMost(90f)
    } else {
        (kotlin.math.floor((rawMin - (rawMax - rawMin) * 0.15f) / 10f) * 10f).coerceAtLeast(minRange)
    }
    
    val max = if (isDetailed) {
        val padding = (rawMax - rawMin) * 0.15f
        (kotlin.math.ceil((rawMax + padding) / 5f) * 5f).coerceAtMost(if (isSpo2) 100f else 250f)
    } else if (isSpo2) {
        100f
    } else {
        (kotlin.math.ceil((rawMax + (rawMax - rawMin) * 0.15f) / 10f) * 10f)
    }
    
    val range = (max - min).coerceAtLeast(5f)
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier = Modifier.fillMaxSize()) {
        val paddingStart = if (isDetailed) 0f else if (drawYText) 48.dp.toPx() else 16.dp.toPx()
        val paddingEnd = 16.dp.toPx(); val paddingTop = 16.dp.toPx(); val paddingBottom = 40.dp.toPx()
        val width = size.width - paddingStart - paddingEnd; val height = size.height - paddingBottom - paddingTop
        if (width <= 0f || height <= 0f) return@Canvas
        translate(left = paddingStart, top = paddingTop) {
            val stepSize = if (isDetailed) {
                val ideal = range / 5f
                when { ideal <= 2f -> 2f; ideal <= 5f -> 5f; ideal <= 10f -> 10f; else -> 20f }
            } else if (isSpo2) 5f else { 
                val ideal = range / 4f
                when { ideal <= 7.5f -> 5f; ideal <= 15f -> 10f; ideal <= 30f -> 20f; else -> 40f }
            }
            val numberOfSteps = (range / stepSize).toInt()
            for (i in 0..numberOfSteps) {
                val value = min + (i * stepSize); if (value > max) continue
                val y = height - (height * ((value - min) / range))
                drawLine(color = LightGray.copy(alpha = 0.5f), start = Offset(0f, y), end = Offset(width, y), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
                if (drawYText) drawText(textMeasurer = textMeasurer, text = value.toInt().toString(), style = TextStyle(color = LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold), topLeft = Offset(-paddingStart + 4.dp.toPx(), y - 8.dp.toPx()))
            }
            drawLine(color = LightGray, start = Offset(0f, height), end = Offset(width, height), strokeWidth = 2.dp.toPx())
            if (durationSeconds > 0) {
                val targetTicks = 5; val stepSeconds = (durationSeconds / (targetTicks - 1)).coerceAtLeast(1)
                for (i in 0 until targetTicks) {
                    val tickSeconds = i * stepSeconds; if (tickSeconds > durationSeconds) break
                    val x = width * (tickSeconds.toFloat() / durationSeconds)
                    val label = if (tickSeconds < 60) "${tickSeconds}s" else "${tickSeconds / 60}m"
                    val textLayoutResult = textMeasurer.measure(label, TextStyle(color = LightGray, fontSize = 10.sp))
                    drawText(textLayoutResult, topLeft = Offset(x - textLayoutResult.size.width / 2f, height + 8.dp.toPx()))
                }
            }
            val displayData = if (!isDetailed && validatedData.size > 200) { val factor = (validatedData.size / 200).coerceAtLeast(1); validatedData.filterIndexed { i, _ -> i % factor == 0 } } else validatedData
            val xStep = if (displayData.size > 1) width / (displayData.size - 1) else width
            val points = displayData.mapIndexed { index, valInt -> Offset(index * xStep, (1f - ((valInt.toFloat() - min) / range)) * height) }
            val path = Path(); val fillPath = Path()
            if (points.isNotEmpty()) {
                path.moveTo(points[0].x, points[0].y); fillPath.moveTo(points[0].x, height); fillPath.lineTo(points[0].x, points[0].y)
                for (i in 0 until points.size - 1) {
                    val p0 = points[i]; val p1 = points[i + 1]; val cp1 = Offset(p0.x + (p1.x - p0.x) / 2f, p0.y); val cp2 = Offset(p0.x + (p1.x - p0.x) / 2f, p1.y)
                    path.cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, p1.x, p1.y); fillPath.cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, p1.x, p1.y)
                }
                fillPath.lineTo(points.last().x, height); fillPath.close()
            }
            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint().apply { isAntiAlias = true; style = android.graphics.Paint.Style.STROKE; strokeWidth = 4.dp.toPx(); color = accentColor.toArgb(); setShadowLayer(20f, 0f, 0f, accentColor.copy(alpha = 0.8f).toArgb()) }
                canvas.nativeCanvas.drawPath(path.asAndroidPath(), paint)
            }
            drawPath(path = fillPath, brush = Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.4f), Color.Transparent), 0f, height))
            drawPath(path = path, color = accentColor, style = Stroke(width = 3.dp.toPx()))

            // Min/Max Markers for detailed view
            if (isDetailed && points.isNotEmpty()) {
                val minVal = validatedData.minOrNull() ?: 0
                val maxVal = validatedData.maxOrNull() ?: 0
                val minPointIndex = displayData.indexOfFirst { it == minVal }.coerceAtLeast(0)
                val maxPointIndex = displayData.indexOfLast { it == maxVal }.coerceAtLeast(0)
                
                listOf(minPointIndex to "MIN", maxPointIndex to "MAX").forEach { (index, label) ->
                    val point = points[index]
                    val value = displayData[index]
                    
                    drawCircle(color = PureWhite, radius = 6.dp.toPx(), center = point)
                    drawCircle(color = accentColor, radius = 4.dp.toPx(), center = point)
                    
                    val markerLabel = "$label: $value${if (isSpo2) "%" else " bpm"}"
                    val textResult = textMeasurer.measure(markerLabel, TextStyle(color = PureWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold))
                    val labelBgWidth = textResult.size.width + 16.dp.toPx()
                    val labelBgHeight = textResult.size.height + 8.dp.toPx()
                    
                    val labelOffset = Offset(
                        x = (point.x - labelBgWidth / 2).coerceIn(0f, width - labelBgWidth),
                        y = if (point.y > labelBgHeight + 20.dp.toPx()) point.y - labelBgHeight - 10.dp.toPx() else point.y + 10.dp.toPx()
                    )
                    
                    drawRoundRect(
                        color = DarkBackground.copy(alpha = 0.8f),
                        topLeft = labelOffset,
                        size = Size(labelBgWidth, labelBgHeight),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.4f),
                        topLeft = labelOffset,
                        size = Size(labelBgWidth, labelBgHeight),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                    drawText(textResult, topLeft = labelOffset + Offset(8.dp.toPx(), 4.dp.toPx()))
                }
            }
        }
    }
}

@Composable
fun SleepScoreBlock(exercise: ExerciseRecord) {
    val scoreData = remember(exercise) { calculateSleepScore(exercise) }
    var startAnimation by remember { mutableStateOf(false) }
    val animatedScore by animateIntAsState(targetValue = if (startAnimation) scoreData.score else 0, animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing), label = "sleepScoreAnim")
    LaunchedEffect(Unit) { startAnimation = true }
    val scoreColor = remember(animatedScore) { when { animatedScore >= 85 -> Color(0xFF4CAF50); animatedScore >= 70 -> Color(0xFFFFC107); else -> Color(0xFFE53935) } }
    val subtitle = when { scoreData.score >= 90 -> "Optimal Recovery"; scoreData.score >= 80 -> "Excellent Sleep"; scoreData.score >= 70 -> "Good Rest"; scoreData.score >= 60 -> "Fair Recovery"; else -> "Needs Recovery" }
    AnimatedVisibility(visible = startAnimation, enter = fadeIn(animationSpec = tween(800)) + expandVertically(animationSpec = tween(800))) {
        Column(modifier = Modifier.fillMaxWidth().background(DarkSurface, RoundedCornerShape(16.dp)).silverGlow().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "Sleep Score", color = LightGray, fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = "$animatedScore", color = scoreColor, fontSize = 72.sp, fontWeight = FontWeight.ExtraBold)
            Text(text = subtitle, color = PureWhite, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                SleepMetricItem("RHR", "${scoreData.rhr} bpm")
                SleepMetricItem("Stability", "${scoreData.stability}%")
                SleepMetricItem("Duration", "${exercise.durationSeconds / 3600}h")
            }
        }
    }
}

@Composable
fun SleepMetricItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = LightGray, fontSize = 12.sp)
        Text(text = value, color = PureWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

data class SleepScoreResult(val score: Int, val rhr: Int, val stability: Int)

fun calculateSleepScore(exercise: ExerciseRecord): SleepScoreResult {
    val hrData = exercise.hrData
    if (hrData.isEmpty()) return SleepScoreResult(0, 0, 0)
    val durationHours = exercise.durationSeconds / 3600f
    val rhr = hrData.minOrNull() ?: 60; val avgHr = exercise.avgHr
    val durationScore = (durationHours / 8f).coerceAtMost(1.1f) * 40
    val rhrScore = (1f - ((rhr - 40).coerceAtLeast(0) / 40f)).coerceIn(0f, 1f) * 20
    val variance = hrData.map { (it - avgHr) * (it - avgHr) }.average()
    val stdDev = Math.sqrt(variance).toFloat()
    val stabilityScore = (1f - (stdDev / 15f)).coerceIn(0f, 1f) * 20
    val stabilityPercent = (stabilityScore / 20f * 100).toInt()
    val spikes = hrData.count { it > avgHr + 12 }
    val spikePenalty = (spikes.toFloat() / (hrData.size * 0.05f)).coerceAtMost(1f)
    val efficiencyScore = (1f - spikePenalty) * 20
    val finalScore = (durationScore + rhrScore + stabilityScore + efficiencyScore).toInt().coerceIn(0, 100)
    return SleepScoreResult(finalScore, rhr, stabilityPercent)
}
