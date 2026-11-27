package com.pulseengine.heartmonitor.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pulseengine.heartmonitor.data.ExerciseType
import com.pulseengine.heartmonitor.data.ExerciseEntity
import com.pulseengine.heartmonitor.data.DiveSplitRecord
import com.pulseengine.heartmonitor.bluetooth.model.MeasurementType
import com.pulseengine.heartmonitor.ui.theme.*
import com.pulseengine.heartmonitor.ui.ExerciseViewModel
import com.pulseengine.heartmonitor.ui.ExerciseSettingsStore
import com.pulseengine.heartmonitor.ui.HistoryGraphDisplayMode
import com.pulseengine.heartmonitor.ui.apneaTableSplitLineFractions
import com.pulseengine.heartmonitor.ui.formatGraphElapsedTime
import com.pulseengine.heartmonitor.ui.formatGraphYAxisValue
import com.pulseengine.heartmonitor.ui.graphYAxisStepSize
import com.pulseengine.heartmonitor.data.ExportFormat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.foundation.shape.CircleShape
import android.util.Log
import java.util.*

enum class HistoryFilter {
    ALL, WORKOUT, SLEEP, STA, FAVORITES, CO2, O2, DIVE
}

data class ExerciseRecord(
    val id: Int,
    val name: String,
    val date: String,
    val dateMillis: Long = 0L,
    val duration: String,
    val durationSeconds: Long,
    val avgHr: Int,
    val effort: Int,
    val hrData: List<Int> = emptyList(),
    val spo2Data: List<Int> = emptyList(),
    val recoveryHrData: List<Int> = emptyList(),
    val recoverySpo2Data: List<Int> = emptyList(),
    val recoveryDurationSeconds: Long = 0,
    val breathUpHrData: List<Int> = emptyList(),
    val breathUpSpo2Data: List<Int> = emptyList(),
    val apneaTableBreathHoldSplitsSeconds: List<Long> = emptyList(),
    val type: ExerciseType = ExerciseType.STANDARD,
    val isFavorite: Boolean = false,
    val favoriteOrder: Int = 0,
    
    // STA Metadata
    val breathUpDurationSeconds: Long = 0,
    val actualBreathHoldSeconds: Long = 0,
    val sessionStartTimestamp: Long = 0,
    val sessionEndTimestamp: Long = 0,
    val diveLengthMeters: Int = 0,
    val estimatedDiveLengthMeters: Int = 0,
    val divePoolLengthMeters: Int = 25,
    val diveSplits: List<DiveSplitRecord> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: ExerciseViewModel? = null,
    settingsStore: ExerciseSettingsStore? = null,
    onExport: (ExportFormat) -> Unit = {}
) {
    var selectedExercise by remember { mutableStateOf<ExerciseRecord?>(null) }
    val allExercises by viewModel?.allExercises?.collectAsState(initial = emptyList()) ?: remember { mutableStateOf(emptyList()) }
    val favoriteExercises by viewModel?.favoriteExercises?.collectAsState(initial = emptyList()) ?: remember { mutableStateOf(emptyList()) }
    val settings by settingsStore?.settings?.collectAsState() ?: remember { mutableStateOf(emptyMap()) }
    
    var currentFilter by remember { mutableStateOf(HistoryFilter.ALL) }

    val filteredExercises = when (currentFilter) {
        HistoryFilter.ALL -> allExercises
        HistoryFilter.WORKOUT -> allExercises.filter { it.type == ExerciseType.STANDARD }
        HistoryFilter.SLEEP -> allExercises.filter { it.type == ExerciseType.SLEEP }
        HistoryFilter.STA -> allExercises.filter { it.type == ExerciseType.STA }
        HistoryFilter.FAVORITES -> favoriteExercises
        HistoryFilter.CO2 -> allExercises.filter { it.type == ExerciseType.CO2 }
        HistoryFilter.O2 -> allExercises.filter { it.type == ExerciseType.O2 }
        HistoryFilter.DIVE -> allExercises.filter { it.type == ExerciseType.DIVE }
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
            onUpdateOrder = { id, order -> viewModel?.updateFavoriteOrder(id, order) },
            onExport = onExport
        )
    } else {
        ExerciseDetail(
            exercise = selectedExercise!!,
            historyGraphDisplayMode = settings[selectedExercise!!.type]?.historyGraphDisplayMode ?: HistoryGraphDisplayMode.SIMPLIFIED,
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
    var menuExpanded by remember { mutableStateOf(false) }
    val selectedFromMenu = currentFilter == HistoryFilter.ALL ||
        currentFilter == HistoryFilter.CO2 ||
        currentFilter == HistoryFilter.O2 ||
        currentFilter == HistoryFilter.SLEEP ||
        currentFilter == HistoryFilter.DIVE
    val menuLabel = when (currentFilter) {
        HistoryFilter.ALL -> "All"
        HistoryFilter.CO2 -> "CO₂"
        HistoryFilter.O2 -> "O₂"
        HistoryFilter.SLEEP -> "Sleep"
        HistoryFilter.DIVE -> "Dive"
        else -> null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 20.dp)
            .height(52.dp)
            .background(DarkSurface, RoundedCornerShape(26.dp))
            .padding(4.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val thumbWidth = maxWidth / 4
            val offset by animateDpAsState(
                targetValue = when {
                    selectedFromMenu -> 0.dp
                    currentFilter == HistoryFilter.WORKOUT -> thumbWidth
                    currentFilter == HistoryFilter.STA -> thumbWidth * 2
                    else -> thumbWidth * 3
                },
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
                HistoryToggleOption(
                    modifier = Modifier.weight(1f),
                    text = menuLabel,
                    icon = Icons.Filled.Menu,
                    iconDescription = "More history filters",
                    selected = selectedFromMenu,
                    onClick = { menuExpanded = true }
                )
                HistoryToggleOption(
                    modifier = Modifier.weight(1f),
                    text = "Standard",
                    icon = Icons.Filled.FitnessCenter,
                    selected = currentFilter == HistoryFilter.WORKOUT,
                    onClick = { onFilterChange(HistoryFilter.WORKOUT) }
                )
                HistoryToggleOption(
                    modifier = Modifier.weight(1f),
                    text = "STA",
                    icon = Icons.Filled.Timer,
                    selected = currentFilter == HistoryFilter.STA,
                    onClick = { onFilterChange(HistoryFilter.STA) }
                )
                HistoryToggleOption(
                    modifier = Modifier.weight(1f),
                    text = "Fav",
                    icon = Icons.Filled.Star,
                    selected = currentFilter == HistoryFilter.FAVORITES,
                    onClick = { onFilterChange(HistoryFilter.FAVORITES) }
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier
                    .background(DarkSurface, RoundedCornerShape(12.dp))
                    .silverGlow()
                    .border(1.dp, PureWhite.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
            ) {
                DropdownMenuItem(
                    text = { Text("All exercises") },
                    leadingIcon = { Icon(Icons.Filled.FormatListBulleted, contentDescription = null) },
                    onClick = {
                        onFilterChange(HistoryFilter.ALL)
                        menuExpanded = false
                    }
                )
                DropdownMenuItem(
                    text = { Text("CO₂") },
                    leadingIcon = { Icon(Icons.Filled.BubbleChart, contentDescription = null) },
                    onClick = {
                        onFilterChange(HistoryFilter.CO2)
                        menuExpanded = false
                    }
                )
                DropdownMenuItem(
                    text = { Text("O₂") },
                    leadingIcon = { Icon(Icons.Filled.WaterDrop, contentDescription = null) },
                    onClick = {
                        onFilterChange(HistoryFilter.O2)
                        menuExpanded = false
                    }
                )
                DropdownMenuItem(
                    text = { Text("Sleep") },
                    leadingIcon = { Icon(Icons.Filled.Hotel, contentDescription = null) },
                    onClick = {
                        onFilterChange(HistoryFilter.SLEEP)
                        menuExpanded = false
                    }
                )
                DropdownMenuItem(
                    text = { Text("Dive") },
                    leadingIcon = { Icon(Icons.Filled.Pool, contentDescription = null) },
                    onClick = {
                        onFilterChange(HistoryFilter.DIVE)
                        menuExpanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun HistoryToggleOption(
    modifier: Modifier = Modifier,
    text: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconDescription: String? = null,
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
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = iconDescription,
                tint = contentColor,
                modifier = Modifier.size(if (text == null) 20.dp else 16.dp)
            )
            if (text != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = text, color = contentColor, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }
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
    onUpdateOrder: (Int, Int) -> Unit = { _, _ -> },
    onExport: (ExportFormat) -> Unit = {}
) {
    val isFavoritesMode = currentFilter == HistoryFilter.FAVORITES
    val localExercises = remember(exercises) { exercises.toMutableStateList() }
    val density = LocalDensity.current
    
    var draggingItemId by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    var initialDraggingIndex by remember { mutableStateOf<Int?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Previous Exercises",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = PureWhite
            )
            IconButton(onClick = { showExportDialog = true }) {
                Icon(Icons.Filled.FileDownload, contentDescription = "Export data", tint = PureWhite)
            }
        }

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

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Export your data", color = PureWhite) },
            text = { Text("Choose a format. The export includes all saved exercise sessions, sensor samples, and body metrics.", color = LightGray) },
            confirmButton = {
                TextButton(onClick = {
                    showExportDialog = false
                    onExport(ExportFormat.CSV)
                }) { Text("CSV for Excel", color = RedAccent) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showExportDialog = false }) { Text("Cancel", color = LightGray) }
                    TextButton(onClick = {
                        showExportDialog = false
                        onExport(ExportFormat.JSON)
                    }) { Text("JSON", color = RedAccent) }
                }
            },
            containerColor = DarkSurface
        )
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
                ExerciseType.CO2 -> Icons.Filled.BubbleChart
                ExerciseType.O2 -> Icons.Filled.WaterDrop
                ExerciseType.DIVE -> Icons.Filled.Pool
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
    historyGraphDisplayMode: HistoryGraphDisplayMode = HistoryGraphDisplayMode.SIMPLIFIED,
    onBack: () -> Unit,
    onUpdate: (String, Int, ExerciseType) -> Unit,
    onToggleFavorite: (Int, Boolean) -> Unit = { _, _ -> }
) {
    var isEditing by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf(exercise.name) }
    var editEffort by remember { mutableStateOf(exercise.effort.toFloat()) }
    var editType by remember { mutableStateOf(exercise.type) }
    var showDetailedGraph by remember { mutableStateOf(false) }
    var detailedGraphIsRecovery by remember { mutableStateOf(false) }
    var detailedGraphIsBreathUp by remember { mutableStateOf(false) }
    var detailedGraphIsTimeline by remember { mutableStateOf(false) }
    var showDiveSplitDetails by remember { mutableStateOf(false) }
    var showExerciseSummary by remember(exercise.id) { mutableStateOf(false) }
    var detailedMetricType by remember { mutableStateOf<MeasurementType>(MeasurementType.HEART_RATE) }
    val apneaTableSplitSeconds = if (exercise.type in setOf(ExerciseType.CO2, ExerciseType.O2)) {
        exercise.apneaTableBreathHoldSplitsSeconds
    } else {
        emptyList()
    }

    if (showDetailedGraph) {
        val timelineHoldSeconds = exercise.actualBreathHoldSeconds.takeIf { it > 0L } ?: exercise.durationSeconds
        val timelineDurationSeconds = exercise.breathUpDurationSeconds + timelineHoldSeconds + exercise.recoveryDurationSeconds
        val timelineBoundaries = buildList {
            if (exercise.breathUpDurationSeconds > 0L) add(exercise.breathUpDurationSeconds to "BREATH-HOLD")
            if (exercise.recoveryDurationSeconds > 0L) add((exercise.breathUpDurationSeconds + timelineHoldSeconds) to "RECOVERY")
        }
        val timelineData = when (detailedMetricType) {
            MeasurementType.HEART_RATE -> exercise.breathUpHrData + exercise.hrData + exercise.recoveryHrData
            MeasurementType.SPO2 -> exercise.breathUpSpo2Data + exercise.spo2Data + exercise.recoverySpo2Data
            else -> emptyList()
        }
        val hasRecoveryForMetric = when (detailedMetricType) {
            MeasurementType.HEART_RATE -> exercise.recoveryHrData.isNotEmpty()
            MeasurementType.SPO2 -> exercise.recoverySpo2Data.isNotEmpty()
            else -> false
        }
        val hasBreathUpForMetric = when (detailedMetricType) {
            MeasurementType.HEART_RATE -> exercise.breathUpHrData.isNotEmpty()
            MeasurementType.SPO2 -> exercise.breathUpSpo2Data.isNotEmpty()
            else -> false
        }
        val metricTitle = if (detailedMetricType == MeasurementType.HEART_RATE) "Heart Rate" else "SpO₂"
        val phaseTitle = when {
            detailedGraphIsBreathUp -> "Breath-Up "
            detailedGraphIsRecovery -> "Recovery "
            else -> "Breath-Hold "
        }
        val title = if (detailedGraphIsTimeline) "Full STA Timeline · $metricTitle" else phaseTitle + metricTitle
        val label = if (detailedMetricType == MeasurementType.HEART_RATE) "Pulse (BPM)" else "Oxygen (%)"
        val data = if (detailedGraphIsTimeline) timelineData else when {
            detailedGraphIsBreathUp && detailedMetricType == MeasurementType.HEART_RATE -> exercise.breathUpHrData
            detailedGraphIsBreathUp -> exercise.breathUpSpo2Data
            detailedGraphIsRecovery && detailedMetricType == MeasurementType.HEART_RATE -> exercise.recoveryHrData
            detailedGraphIsRecovery -> exercise.recoverySpo2Data
            detailedMetricType == MeasurementType.HEART_RATE -> exercise.hrData
            else -> exercise.spo2Data
        }
        val color = if (detailedMetricType == MeasurementType.HEART_RATE) RedAccent else Color(0xFF00BFFF)
        val min = if (detailedMetricType == MeasurementType.HEART_RATE) 0f else 50f
        val graphDuration = if (detailedGraphIsTimeline) timelineDurationSeconds else when {
            detailedGraphIsBreathUp -> exercise.breathUpDurationSeconds
            detailedGraphIsRecovery -> exercise.recoveryDurationSeconds
            exercise.type == ExerciseType.STA && exercise.actualBreathHoldSeconds > 0 -> exercise.actualBreathHoldSeconds
            else -> exercise.durationSeconds
        }
        
        DetailedMetricGraph(
            title = title,
            label = label,
            data = data,
            durationSeconds = graphDuration,
            accentColor = color,
            minRange = min,
            splitSeconds = if (detailedGraphIsTimeline) emptyList() else apneaTableSplitSeconds,
            phaseBoundaries = if (detailedGraphIsTimeline) timelineBoundaries else emptyList(),
            hasRecoveryOption = !detailedGraphIsTimeline && historyGraphDisplayMode == HistoryGraphDisplayMode.SIMPLIFIED && exercise.type == ExerciseType.STA && hasRecoveryForMetric,
            hasBreathUpOption = !detailedGraphIsTimeline && historyGraphDisplayMode == HistoryGraphDisplayMode.SIMPLIFIED && exercise.type == ExerciseType.STA && hasBreathUpForMetric,
            isRecovery = detailedGraphIsRecovery,
            isBreathUp = detailedGraphIsBreathUp,
            onToggleRecovery = { detailedGraphIsRecovery = it; detailedGraphIsBreathUp = false },
            onToggleBreathUp = { selected -> detailedGraphIsBreathUp = selected; if (selected) detailedGraphIsRecovery = false },
            onDismiss = { showDetailedGraph = false }
        )
    }

    if (showDiveSplitDetails) {
        DiveSplitsDialog(exercise = exercise, onDismiss = { showDiveSplitDetails = false })
    }
    if (showExerciseSummary) {
        ExerciseSummaryOverlay(
            exercise = ExerciseEntity(
                id = exercise.id,
                name = exercise.name,
                dateMillis = exercise.dateMillis,
                durationSeconds = exercise.durationSeconds,
                avgHr = exercise.avgHr,
                effort = exercise.effort,
                hrData = exercise.hrData,
                spo2Data = exercise.spo2Data,
                exerciseType = exercise.type,
                actualBreathHoldSeconds = exercise.actualBreathHoldSeconds,
                divePoolLengthMeters = exercise.divePoolLengthMeters,
                diveSplits = exercise.diveSplits
            ),
            graphMode = historyGraphDisplayMode,
            onDismiss = { showExerciseSummary = false }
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
                val breathHoldDurationSeconds = exercise.actualBreathHoldSeconds.takeIf { it > 0L }
                    ?: exercise.durationSeconds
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
                    if (exercise.type != ExerciseType.DIVE) {
                        Text(text = "Avg HR: ${exercise.avgHr} bpm", color = RedAccent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    Text(text = "Effort: ${exercise.effort}/10", color = PureWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                if (exercise.type == ExerciseType.DIVE) {
                    Spacer(modifier = Modifier.height(20.dp))
                    val poolLengthMeters = exercise.divePoolLengthMeters.takeIf { it == 25 || it == 50 } ?: 25
                    DiveSessionStatsBlock(
                        diveLengthMeters = exercise.diveLengthMeters,
                        poolLengthMeters = poolLengthMeters
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DiveHistorySummary(exercise = exercise, onOpenSplits = { showDiveSplitDetails = true })
                    Spacer(modifier = Modifier.height(12.dp))
                    DiveVisualizationPanel(exercise = exercise)
                }
                
                if (exercise.type == ExerciseType.STA && exercise.breathUpDurationSeconds > 0 && exercise.recoveryDurationSeconds > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val buMins = exercise.breathUpDurationSeconds / 60
                    val buSecs = exercise.breathUpDurationSeconds % 60
                    Text(
                        text = "Breath-Up: ${String.format("%02d:%02d", buMins, buSecs)}",
                        color = LightGray,
                        fontSize = 16.sp
                    )
                }

                if (exercise.type == ExerciseType.STA) {
                    Spacer(modifier = Modifier.height(20.dp))
                    val holdSecs = exercise.actualBreathHoldSeconds.takeIf { it > 0L } ?: exercise.durationSeconds
                    val holdStr = String.format("%02d:%02d", holdSecs / 60, holdSecs % 60)
                    
                    val (rightLabel, rightValue) = if (exercise.recoveryDurationSeconds > 0L) {
                        val recSecs = exercise.recoveryDurationSeconds
                        "RECOVERY" to String.format("%02d:%02d", recSecs / 60, recSecs % 60)
                    } else {
                        val buSecs = exercise.breathUpDurationSeconds
                        "BREATH-UP" to String.format("%02d:%02d", buSecs / 60, buSecs % 60)
                    }

                    SessionStatsBlock(
                        leftLabel = "BREATH HOLD",
                        leftValue = holdStr,
                        rightLabel = rightLabel,
                        rightValue = rightValue
                    )
                }

                if (exercise.type in setOf(ExerciseType.CO2, ExerciseType.O2)) {
                    Spacer(modifier = Modifier.height(20.dp))
                    val holdSecs = exercise.actualBreathHoldSeconds.takeIf { it > 0L }
                        ?: exercise.apneaTableBreathHoldSplitsSeconds.firstOrNull()
                        ?: 60L
                    val holdStr = String.format("%02d:%02d", holdSecs / 60, holdSecs % 60)
                    val difficultyLabel = when {
                        exercise.effort <= 3 -> "Easy"
                        exercise.effort <= 6 -> "Normal"
                        else -> "Hard"
                    }
                    SessionStatsBlock(
                        leftLabel = "ROUND SIZE",
                        leftValue = holdStr,
                        rightLabel = "DIFFICULTY",
                        rightValue = difficultyLabel
                    )
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                if (exercise.type != ExerciseType.STA && exercise.hrData.isNotEmpty()) {
                    Text(
                        "Pulse (BPM)",
                        color = LightGray,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Box(modifier = Modifier.clickable { 
                        detailedMetricType = MeasurementType.HEART_RATE
                        detailedGraphIsRecovery = false
                        showDetailedGraph = true 
                    }) {
                        MetricGraphBox(
                            data = exercise.hrData,
                            durationSeconds = breathHoldDurationSeconds,
                            accentColor = RedAccent,
                            splitSeconds = apneaTableSplitSeconds
                        )
                    }
                }

                if (exercise.type in setOf(ExerciseType.CO2, ExerciseType.O2)) {
                    Spacer(modifier = Modifier.height(24.dp))
                    if (exercise.spo2Data.isNotEmpty()) {
                        Text("Breath-Hold SpO₂ (%)", color = LightGray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                        Box(modifier = Modifier.clickable {
                            detailedMetricType = MeasurementType.SPO2
                            detailedGraphIsRecovery = false
                            showDetailedGraph = true
                        }) {
                            MetricGraphBox(
                                data = exercise.spo2Data,
                                durationSeconds = breathHoldDurationSeconds,
                                accentColor = Color(0xFF00BFFF),
                                minRange = 50f,
                                splitSeconds = apneaTableSplitSeconds
                            )
                        }
                    } else {
                        Text("No SpO₂ data recorded for this table.", color = LightGray, fontSize = 14.sp)
                    }
                    if (apneaTableSplitSeconds.isEmpty()) {
                        Text(
                            "Breath-hold round markers were not recorded for this session.",
                            color = LightGray,
                            fontSize = 12.sp
                        )
                    }
                }

                if (exercise.type == ExerciseType.STA) {
                    if (historyGraphDisplayMode == HistoryGraphDisplayMode.COMPLEX) {
                        val holdSeconds = exercise.actualBreathHoldSeconds.takeIf { it > 0L } ?: exercise.durationSeconds
                        val timelineDuration = (exercise.breathUpDurationSeconds + holdSeconds + exercise.recoveryDurationSeconds).coerceAtLeast(0L)
                        val phaseBoundaries = buildList {
                            if (exercise.breathUpDurationSeconds > 0L) add(exercise.breathUpDurationSeconds to "BREATH-HOLD")
                            if (exercise.recoveryDurationSeconds > 0L) add((exercise.breathUpDurationSeconds + holdSeconds) to "RECOVERY")
                        }
                        val heartRateTimeline = exercise.breathUpHrData + exercise.hrData + exercise.recoveryHrData
                        val spo2Timeline = exercise.breathUpSpo2Data + exercise.spo2Data + exercise.recoverySpo2Data

                        if (heartRateTimeline.isNotEmpty()) {
                            Text("Full STA Pulse Timeline (BPM)", color = LightGray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                            Box(modifier = Modifier.clickable {
                                detailedMetricType = MeasurementType.HEART_RATE
                                detailedGraphIsRecovery = false
                                detailedGraphIsTimeline = true
                                showDetailedGraph = true
                            }) {
                                MetricGraphBox(
                                    data = heartRateTimeline,
                                    durationSeconds = timelineDuration,
                                    accentColor = RedAccent,
                                    phaseBoundaries = phaseBoundaries,
                                    showSummary = true,
                                    graphHeight = 360.dp
                                )
                            }
                        }
                        if (spo2Timeline.isNotEmpty()) {
                            if (heartRateTimeline.isNotEmpty()) Spacer(modifier = Modifier.height(24.dp))
                            Text("Full STA SpO₂ Timeline (%)", color = LightGray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                            Box(modifier = Modifier.clickable {
                                detailedMetricType = MeasurementType.SPO2
                                detailedGraphIsRecovery = false
                                detailedGraphIsTimeline = true
                                showDetailedGraph = true
                            }) {
                                MetricGraphBox(
                                    data = spo2Timeline,
                                    durationSeconds = timelineDuration,
                                    accentColor = Color(0xFF00BFFF),
                                    minRange = 50f,
                                    phaseBoundaries = phaseBoundaries,
                                    showSummary = true,
                                    graphHeight = 360.dp
                                )
                            }
                        }
                        if (heartRateTimeline.isEmpty() && spo2Timeline.isEmpty()) {
                            Text("No STA pulse or SpO₂ data recorded for this session.", color = LightGray, fontSize = 14.sp)
                        }
                    } else if (historyGraphDisplayMode == HistoryGraphDisplayMode.SIMPLIFIED) {
                        if (exercise.hrData.isNotEmpty()) {
                            Text(
                                "Breath-Hold Pulse (BPM)",
                                color = LightGray,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Box(modifier = Modifier.clickable { 
                                detailedMetricType = MeasurementType.HEART_RATE
                                detailedGraphIsRecovery = false
                                detailedGraphIsBreathUp = false
                                detailedGraphIsTimeline = false
                                showDetailedGraph = true 
                            }) {
                                MetricGraphBox(
                                    data = exercise.hrData,
                                    durationSeconds = breathHoldDurationSeconds,
                                    accentColor = RedAccent
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        if (exercise.spo2Data.isNotEmpty()) {
                            Text("Breath-Hold SpO₂ (%)", color = LightGray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                            Box(modifier = Modifier.clickable {
                                detailedMetricType = MeasurementType.SPO2
                                detailedGraphIsRecovery = false
                                detailedGraphIsBreathUp = false
                                detailedGraphIsTimeline = false
                                showDetailedGraph = true
                            }) {
                                MetricGraphBox(data = exercise.spo2Data, durationSeconds = breathHoldDurationSeconds, accentColor = Color(0xFF00BFFF), minRange = 50f)
                            }
                        } else {
                            Text("No SpO₂ data recorded for this session.", color = LightGray, fontSize = 14.sp)
                        }
                    } else {
                        // Full layout: separate Breath-Up, Breath-Hold, and Recovery graphs for each metric.
                        var hasRenderedAnyStaGraph = false

                        if (exercise.breathUpHrData.isNotEmpty()) {
                            hasRenderedAnyStaGraph = true
                            Text("Breath-Up Pulse (BPM)", color = LightGray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                            Box(modifier = Modifier.clickable {
                                detailedMetricType = MeasurementType.HEART_RATE
                                detailedGraphIsBreathUp = true
                                detailedGraphIsRecovery = false
                                detailedGraphIsTimeline = false
                                showDetailedGraph = true
                            }) {
                                MetricGraphBox(data = exercise.breathUpHrData, durationSeconds = exercise.breathUpDurationSeconds, accentColor = RedAccent)
                            }
                        }
                        
                        if (exercise.hrData.isNotEmpty()) {
                            hasRenderedAnyStaGraph = true
                            Text(
                                "Breath-Hold Pulse (BPM)",
                                color = LightGray,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Box(modifier = Modifier.clickable { 
                                detailedMetricType = MeasurementType.HEART_RATE
                                detailedGraphIsRecovery = false
                                detailedGraphIsBreathUp = false
                                detailedGraphIsTimeline = false
                                showDetailedGraph = true 
                            }) {
                                MetricGraphBox(
                                    data = exercise.hrData,
                                    durationSeconds = breathHoldDurationSeconds,
                                    accentColor = RedAccent,
                                    showSummary = historyGraphDisplayMode == HistoryGraphDisplayMode.COMPLEX
                                )
                            }
                        }

                        if (exercise.recoveryHrData.isNotEmpty()) {
                            if (hasRenderedAnyStaGraph) Spacer(modifier = Modifier.height(24.dp))
                            hasRenderedAnyStaGraph = true
                            Text(
                                "Recovery Pulse (BPM)",
                                color = LightGray,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Box(modifier = Modifier.clickable { 
                                detailedMetricType = MeasurementType.HEART_RATE
                                detailedGraphIsRecovery = true
                                detailedGraphIsBreathUp = false
                                detailedGraphIsTimeline = false
                                showDetailedGraph = true 
                            }) {
                                MetricGraphBox(
                                    data = exercise.recoveryHrData,
                                    durationSeconds = exercise.recoveryDurationSeconds,
                                    accentColor = RedAccent,
                                    showSummary = historyGraphDisplayMode == HistoryGraphDisplayMode.COMPLEX
                                )
                            }
                        }

                        if (exercise.breathUpSpo2Data.isNotEmpty()) {
                            if (hasRenderedAnyStaGraph) Spacer(modifier = Modifier.height(24.dp))
                            hasRenderedAnyStaGraph = true
                            Text("Breath-Up SpO₂ (%)", color = LightGray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                            Box(modifier = Modifier.clickable {
                                detailedMetricType = MeasurementType.SPO2
                                detailedGraphIsBreathUp = true
                                detailedGraphIsRecovery = false
                                detailedGraphIsTimeline = false
                                showDetailedGraph = true
                            }) {
                                MetricGraphBox(data = exercise.breathUpSpo2Data, durationSeconds = exercise.breathUpDurationSeconds, accentColor = Color(0xFF00BFFF), minRange = 50f)
                            }
                        }

                        if (exercise.spo2Data.isNotEmpty()) {
                            if (hasRenderedAnyStaGraph) Spacer(modifier = Modifier.height(24.dp))
                            hasRenderedAnyStaGraph = true
                            Text(
                                "Breath-Hold SpO₂ (%)",
                                color = LightGray,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Box(modifier = Modifier.clickable {
                                detailedMetricType = MeasurementType.SPO2
                                detailedGraphIsRecovery = false
                                detailedGraphIsBreathUp = false
                                detailedGraphIsTimeline = false
                                showDetailedGraph = true
                            }) {
                                MetricGraphBox(
                                    data = exercise.spo2Data,
                                    durationSeconds = breathHoldDurationSeconds,
                                    accentColor = Color(0xFF00BFFF),
                                    minRange = 50f,
                                    showSummary = historyGraphDisplayMode == HistoryGraphDisplayMode.COMPLEX
                                )
                            }
                        }

                        if (exercise.recoverySpo2Data.isNotEmpty()) {
                            if (hasRenderedAnyStaGraph) Spacer(modifier = Modifier.height(24.dp))
                            hasRenderedAnyStaGraph = true
                            Text(
                                "Recovery SpO₂ (%)",
                                color = LightGray,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Box(modifier = Modifier.clickable {
                                detailedMetricType = MeasurementType.SPO2
                                detailedGraphIsRecovery = true
                                detailedGraphIsBreathUp = false
                                detailedGraphIsTimeline = false
                                showDetailedGraph = true
                            }) {
                                MetricGraphBox(
                                    data = exercise.recoverySpo2Data,
                                    durationSeconds = exercise.recoveryDurationSeconds,
                                    accentColor = Color(0xFF00BFFF),
                                    minRange = 50f,
                                    showSummary = historyGraphDisplayMode == HistoryGraphDisplayMode.COMPLEX
                                )
                            }
                        }

                        if (exercise.breathUpSpo2Data.isEmpty() && exercise.spo2Data.isEmpty() && exercise.recoverySpo2Data.isEmpty()) {
                            if (hasRenderedAnyStaGraph) Spacer(modifier = Modifier.height(24.dp))
                            Text("No SpO₂ data recorded for this session.", color = LightGray, fontSize = 14.sp)
                        }
                    }
                }
                
                if (exercise.type == ExerciseType.SLEEP && exercise.hrData.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    SleepScoreBlock(exercise = exercise)
                }

                val hasStaData = exercise.breathUpHrData.isNotEmpty() || exercise.breathUpSpo2Data.isNotEmpty() ||
                    exercise.recoveryHrData.isNotEmpty() || exercise.recoverySpo2Data.isNotEmpty()
                if (exercise.hrData.isEmpty() && exercise.spo2Data.isEmpty() &&
                    (exercise.type != ExerciseType.STA || !hasStaData) && exercise.type != ExerciseType.DIVE) {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp).background(DarkSurface, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Text("No data recorded", color = LightGray)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { showExerciseSummary = true },
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("REPLAY EXERCISE SUMMARY", fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SessionStatsBlock(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkSurface, RoundedCornerShape(12.dp))
            .silverGlow()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(leftLabel, color = LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(leftValue, color = PureWhite, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(modifier = Modifier.width(1.dp).height(34.dp).background(LightGray.copy(alpha = 0.3f)))
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(rightLabel, color = LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(rightValue, color = PureWhite, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun DiveSessionStatsBlock(diveLengthMeters: Int, poolLengthMeters: Int) {
    SessionStatsBlock(
        leftLabel = "DIVE LENGTH",
        leftValue = "$diveLengthMeters m",
        rightLabel = "POOL LENGTH",
        rightValue = "$poolLengthMeters m"
    )
}

@Composable
private fun DiveHistorySummary(exercise: ExerciseRecord, onOpenSplits: () -> Unit) {
    val splitLengthMeters = exercise.divePoolLengthMeters.takeIf { it == 25 || it == 50 } ?: 25
    val completedSplits = exercise.diveSplits.filter { it.endedAtWallTouch }
    val averageSplitSeconds = completedSplits
        .takeIf { it.isNotEmpty() }
        ?.map { it.swimDurationMillis / 1000.0 }
        ?.average()
    val averageSpeedMetersPerSecond = averageSplitSeconds?.takeIf { it > 0.0 }?.let { splitLengthMeters / it }
    val wallRotations = exercise.diveSplits.mapNotNull { it.wallRotationMillis }
    val averageWallRotationSeconds = wallRotations.takeIf { it.isNotEmpty() }?.map { it / 1000.0 }?.average()
    val totalAverageSpeedMetersPerSecond = if (averageSplitSeconds != null && averageWallRotationSeconds != null) {
        splitLengthMeters / (averageSplitSeconds + averageWallRotationSeconds)
    } else {
        null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenSplits)
            .background(DarkSurface, RoundedCornerShape(12.dp))
            .silverGlow()
            .padding(16.dp)
    ) {
        Text("DIVE METRICS", color = PureWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        if (exercise.estimatedDiveLengthMeters > 0 && exercise.estimatedDiveLengthMeters != exercise.diveLengthMeters) {
            DiveHistoryMetricRow("Initial estimate", "${exercise.estimatedDiveLengthMeters} m")
        }
        DiveHistoryMetricRow(
            "Average $splitLengthMeters m split",
            averageSplitSeconds?.let { "${String.format(Locale.US, "%.2f", it)} seconds" } ?: "No wall touches"
        )
        DiveHistoryMetricRow(
            "Estimated swim speed",
            averageSpeedMetersPerSecond?.let { "${String.format(Locale.US, "%.2f", it)} m/s" } ?: "No split estimate"
        )
        DiveHistoryMetricRow(
            "Total speed average",
            totalAverageSpeedMetersPerSecond?.let { "${String.format(Locale.US, "%.2f", it)} m/s" }
                ?: "No wall rotation recorded"
        )
        DiveHistoryMetricRow(
            "Average wall rotation",
            averageWallRotationSeconds?.let { "${String.format(Locale.US, "%.2f", it)} seconds" } ?: "No push-off recorded"
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("VIEW DIVE SPLITS", color = RedAccent, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${exercise.diveSplits.size}  ›", color = PureWhite, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DiveHistoryMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = LightGray, fontSize = 13.sp)
        Text(value, color = PureWhite, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

private data class DiveLengthSegment(
    val startDistanceMeters: Int,
    val endDistanceMeters: Int,
    val swimDurationSeconds: Double,
    val wallRotationSeconds: Double?,
    val isPartialLength: Boolean
)

private data class WallRotationDatum(
    val segmentIndex: Int,
    val distanceMeters: Int,
    val durationSeconds: Double
)

private fun diveLengthSegments(exercise: ExerciseRecord): List<DiveLengthSegment> {
    val poolLength = exercise.divePoolLengthMeters.takeIf { it == 25 || it == 50 } ?: 25
    val totalDistance = exercise.diveLengthMeters.coerceAtLeast(0)
    var distance = 0

    return exercise.diveSplits.mapNotNull { split ->
        val remainingDistance = (totalDistance - distance).coerceAtLeast(0)
        val segmentDistance = if (split.endedAtWallTouch) minOf(poolLength, remainingDistance) else remainingDistance
        val swimSeconds = split.swimDurationMillis.coerceAtLeast(0L) / 1000.0
        val rotationSeconds = split.wallRotationMillis
            ?.takeIf { split.endedAtWallTouch && it > 0L }
            ?.div(1000.0)
        val segment = if (segmentDistance > 0 && swimSeconds > 0.0) {
            DiveLengthSegment(
                startDistanceMeters = distance,
                endDistanceMeters = distance + segmentDistance,
                swimDurationSeconds = swimSeconds,
                wallRotationSeconds = rotationSeconds,
                isPartialLength = segmentDistance < poolLength
            )
        } else {
            null
        }
        distance += segmentDistance
        segment
    }
}

@Composable
private fun DiveVisualizationPanel(exercise: ExerciseRecord) {
    val segments = remember(exercise.id, exercise.diveSplits, exercise.diveLengthMeters, exercise.divePoolLengthMeters) {
        diveLengthSegments(exercise)
    }
    var showGraphDialog by remember(exercise.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DarkSurface, RoundedCornerShape(12.dp))
            .silverGlow()
            .clickable { showGraphDialog = true }
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("DIVE TIMES", color = PureWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Tap to explore your swim", color = LightGray, fontSize = 12.sp)
            }
            Text("EXPLORE  ›", color = RedAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        if (segments.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(145.dp), contentAlignment = Alignment.Center) {
                Text("No swimming split data is available for this session.", color = LightGray, fontSize = 13.sp)
            }
        } else {
            DiveLengthPerformanceChart(
                segments = segments,
                width = null,
                height = 145.dp,
                selectedSegmentIndex = -1,
                onSelectSegment = null
            )
        }
    }

    if (showGraphDialog) {
        DiveVisualizationDialog(exercise = exercise, segments = segments, onDismiss = { showGraphDialog = false })
    }
}

@Composable
private fun DiveVisualizationDialog(
    exercise: ExerciseRecord,
    segments: List<DiveLengthSegment>,
    onDismiss: () -> Unit
) {
    var selectedGraph by remember(exercise.id) { mutableIntStateOf(0) }
    var selectedSegment by remember(exercise.id) { mutableIntStateOf(-1) }

    LaunchedEffect(selectedGraph) {
        selectedSegment = -1
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.7f).padding(16.dp),
            shape = RoundedCornerShape(12.dp),
            color = DarkBackground
        ) {
          Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).silverGlow()) {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (selectedGraph == 0) "Dive Times" else "Wall Rotations",
                        color = PureWhite,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close graph", tint = LightGray)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .background(DarkSurface, RoundedCornerShape(21.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Dive Times", "Wall Rotations").forEachIndexed { index, title ->
                        val selected = selectedGraph == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (selected) RedAccent else Color.Transparent)
                                .clickable {
                                    selectedGraph = index
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                title,
                                color = if (selected) PureWhite else LightGray,
                                fontSize = 9.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                if (segments.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                        Text("No swimming split data is available for this session.", color = LightGray, fontSize = 13.sp)
                    }
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    ) {
                        val graphWidth = maxWidth
                        if (selectedGraph == 0) {
                                DiveLengthPerformanceChart(
                                    segments = segments,
                                    width = graphWidth,
                                    height = 305.dp,
                                    selectedSegmentIndex = selectedSegment,
                                    onSelectSegment = { selectedSegment = it }
                                )
                        } else {
                            DiveWallRotationChart(
                                segments = segments,
                                width = graphWidth,
                                height = 305.dp,
                                selectedSegmentIndex = selectedSegment,
                                onSelectSegment = { selectedSegment = it }
                            )
                        }
                    }

                    val selected = segments.getOrNull(selectedSegment)
                    if (selected != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val selectedDetail = if (selectedGraph == 0) {
                            "${if (selected.isPartialLength) "Partial length " else "Length "}${selected.startDistanceMeters}–${selected.endDistanceMeters} m · " +
                                "${String.format(Locale.US, "%.1f", selected.swimDurationSeconds)} s swim"
                        } else {
                            "Wall rotation after ${selected.endDistanceMeters} m · " +
                                (selected.wallRotationSeconds?.let { "${String.format(Locale.US, "%.2f", it)} s" } ?: "not recorded")
                        }
                        Text(selectedDetail, color = PureWhite, fontSize = 12.sp)
                    }
                }
            }
          }
        }
    }
}

@Composable
private fun DiveLengthPerformanceChart(
    segments: List<DiveLengthSegment>,
    width: Dp?,
    height: Dp,
    selectedSegmentIndex: Int,
    onSelectSegment: ((Int) -> Unit)?
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val completeLengthIndices = segments.indices.filterNot { segments[it].isPartialLength }
    val fastestIndex = completeLengthIndices.minByOrNull { segments[it].swimDurationSeconds }
    val slowestIndex = completeLengthIndices.maxByOrNull { segments[it].swimDurationSeconds }
    val maxDuration = (segments.maxOfOrNull { it.swimDurationSeconds } ?: 1.0).let { (it * 1.2).coerceAtLeast(1.0) }
    val canvasModifier = width?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth()

    Column(modifier = canvasModifier) {
      Canvas(
          modifier = Modifier
              .fillMaxWidth()
              .height(height)
              .then(
                  if (onSelectSegment == null) Modifier else Modifier.pointerInput(segments) {
                      detectTapGestures { tap ->
                          val left = with(density) { 48.dp.toPx() }
                          val right = with(density) { 8.dp.toPx() }
                          val plotWidth = (size.width - left - right).coerceAtLeast(1f)
                          val position = ((tap.x - left) / plotWidth).coerceIn(0f, 0.9999f)
                          onSelectSegment?.invoke((position * segments.size).toInt().coerceIn(0, segments.lastIndex))
                      }
                  }
              )
      ) {
        val left = 48.dp.toPx()
        val right = 8.dp.toPx()
        val top = 16.dp.toPx()
        val bottom = 36.dp.toPx()
        val plotWidth = size.width - left - right
        val plotHeight = size.height - top - bottom
        if (plotWidth <= 0f || plotHeight <= 0f) return@Canvas

        for (tick in 0..3) {
            val fraction = tick / 3f
            val y = top + plotHeight * (1f - fraction)
            drawLine(LightGray.copy(alpha = 0.22f), Offset(left, y), Offset(left + plotWidth, y), 1.dp.toPx())
            drawText(
                textMeasurer,
                String.format(Locale.US, "%.0f", maxDuration * fraction),
                topLeft = Offset(4.dp.toPx(), y - 7.dp.toPx()),
                style = TextStyle(color = LightGray, fontSize = 10.sp)
            )
        }
        val slotWidth = plotWidth / segments.size
        segments.forEachIndexed { index, segment ->
            val barWidth = (slotWidth * 0.56f).coerceAtLeast(5.dp.toPx())
            val barHeight = plotHeight * (segment.swimDurationSeconds / maxDuration).toFloat()
            val x = left + slotWidth * index + (slotWidth - barWidth) / 2f
            val y = top + plotHeight - barHeight
            val color = when (index) {
                fastestIndex -> PurpleAccent
                slowestIndex -> RedAccent
                else -> RedAccent.copy(alpha = 0.62f)
            }
            drawRoundRect(
                color = if (selectedSegmentIndex == index) PureWhite else color,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight.coerceAtLeast(2.dp.toPx())),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            )
            val label = "${segment.endDistanceMeters}m${if (segment.isPartialLength) "*" else ""}"
            val layout = textMeasurer.measure(label, TextStyle(color = LightGray, fontSize = if (segments.size > 8) 8.sp else 9.sp))
            drawText(layout, topLeft = Offset(x + barWidth / 2f - layout.size.width / 2f, top + plotHeight + 7.dp.toPx()))
        }
    }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          fastestIndex?.let { index ->
              Text("Fastest · ${segments[index].endDistanceMeters} m · ${String.format(Locale.US, "%.1f", segments[index].swimDurationSeconds)} s", color = PurpleAccent, fontSize = 10.sp)
          }
          slowestIndex?.let { index ->
              Text("Slowest · ${segments[index].endDistanceMeters} m · ${String.format(Locale.US, "%.1f", segments[index].swimDurationSeconds)} s", color = RedAccent, fontSize = 10.sp)
          }
      }
      Text("Time taken (seconds) · * partial length · fastest/slowest compare full lengths", color = LightGray, fontSize = 10.sp)
  }
}

@Composable
private fun DiveWallRotationChart(
    segments: List<DiveLengthSegment>,
    width: Dp?,
    height: Dp,
    selectedSegmentIndex: Int,
    onSelectSegment: ((Int) -> Unit)?
) {
    val rotations = segments.mapIndexedNotNull { index, segment ->
        segment.wallRotationSeconds?.let { duration ->
            WallRotationDatum(index, segment.endDistanceMeters, duration)
        }
    }
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val shortest = rotations.minByOrNull { it.durationSeconds }
    val longest = rotations.maxByOrNull { it.durationSeconds }
    val maxDuration = (rotations.maxOfOrNull { it.durationSeconds } ?: 1.0).let { (it * 1.2).coerceAtLeast(1.0) }
    val chartModifier = width?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth()

    Column(modifier = chartModifier) {
        if (rotations.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
                Text("No wall rotation durations were recorded.", color = LightGray, fontSize = 13.sp)
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .then(
                        if (onSelectSegment == null) Modifier else Modifier.pointerInput(rotations) {
                            detectTapGestures { tap ->
                                val left = with(density) { 48.dp.toPx() }
                                val right = with(density) { 8.dp.toPx() }
                                val plotWidth = (size.width - left - right).coerceAtLeast(1f)
                                val position = ((tap.x - left) / plotWidth).coerceIn(0f, 0.9999f)
                                val rotation = rotations[(position * rotations.size).toInt()]
                                onSelectSegment?.invoke(rotation.segmentIndex)
                            }
                        }
                    )
            ) {
                val left = 48.dp.toPx()
                val right = 8.dp.toPx()
                val top = 16.dp.toPx()
                val bottom = 36.dp.toPx()
                val plotWidth = size.width - left - right
                val plotHeight = size.height - top - bottom
                if (plotWidth <= 0f || plotHeight <= 0f) return@Canvas

                for (tick in 0..3) {
                    val fraction = tick / 3f
                    val y = top + plotHeight * (1f - fraction)
                    drawLine(LightGray.copy(alpha = 0.22f), Offset(left, y), Offset(left + plotWidth, y), 1.dp.toPx())
                    drawText(
                        textMeasurer,
                        String.format(Locale.US, "%.1f", maxDuration * fraction),
                        topLeft = Offset(4.dp.toPx(), y - 7.dp.toPx()),
                        style = TextStyle(color = LightGray, fontSize = 10.sp)
                    )
                }

                val slotWidth = plotWidth / rotations.size
                rotations.forEachIndexed { index, rotation ->
                    val barWidth = (slotWidth * 0.56f).coerceAtLeast(5.dp.toPx())
                    val barHeight = plotHeight * (rotation.durationSeconds / maxDuration).toFloat()
                    val x = left + slotWidth * index + (slotWidth - barWidth) / 2f
                    val y = top + plotHeight - barHeight
                    val color = when (rotation) {
                        shortest -> PurpleAccent
                        longest -> RedAccent
                        else -> RedAccent.copy(alpha = 0.62f)
                    }
                    drawRoundRect(
                        color = if (selectedSegmentIndex == rotation.segmentIndex) PureWhite else color,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight.coerceAtLeast(2.dp.toPx())),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                    val label = "${rotation.distanceMeters}m"
                    val layout = textMeasurer.measure(label, TextStyle(color = LightGray, fontSize = if (rotations.size > 8) 8.sp else 9.sp))
                    drawText(layout, topLeft = Offset(x + barWidth / 2f - layout.size.width / 2f, top + plotHeight + 7.dp.toPx()))
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                shortest?.let {
                    Text("Shortest · ${it.distanceMeters} m · ${String.format(Locale.US, "%.2f", it.durationSeconds)} s", color = PurpleAccent, fontSize = 10.sp)
                }
                longest?.let {
                    Text("Longest · ${it.distanceMeters} m · ${String.format(Locale.US, "%.2f", it.durationSeconds)} s", color = RedAccent, fontSize = 10.sp)
                }
            }
            Text("Wall rotation time (seconds) · each bar follows the length marker", color = LightGray, fontSize = 10.sp)
        }
    }
}

@Composable
private fun DiveSplitsDialog(exercise: ExerciseRecord, onDismiss: () -> Unit) {
    val splitLengthMeters = exercise.divePoolLengthMeters.takeIf { it == 25 || it == 50 } ?: 25
    val completeWallSplits = exercise.diveSplits.count { it.endedAtWallTouch }
    val finalPartialDistance = (exercise.diveLengthMeters - completeWallSplits * splitLengthMeters).coerceAtLeast(0)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.78f).padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = DarkBackground
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dive splits", color = PureWhite, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = LightGray)
                    }
                }
                Text(
                    "Each split runs from exercise start or push-off to the next wall touch or dive end.",
                    color = LightGray,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                if (exercise.diveSplits.isEmpty()) {
                    Text("No split data was recorded for this dive.", color = LightGray)
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        exercise.diveSplits.forEachIndexed { index, split ->
                            val splitDistanceMeters = if (split.endedAtWallTouch) {
                                splitLengthMeters
                            } else {
                                finalPartialDistance
                            }
                            val durationSeconds = split.swimDurationMillis / 1000.0
                            val speed = if (durationSeconds > 0.0 && splitDistanceMeters > 0) {
                                splitDistanceMeters / durationSeconds
                            } else {
                                null
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(DarkSurface, RoundedCornerShape(12.dp))
                                    .silverGlow()
                                    .padding(14.dp)
                            ) {
                                Text(
                                    if (split.endedAtWallTouch) "Split ${index + 1} · ${splitLengthMeters} m" else "Final split · ${splitDistanceMeters} m estimated",
                                    color = PureWhite,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                DiveHistoryMetricRow("Swim duration", "${String.format(Locale.US, "%.2f", durationSeconds)} seconds")
                                DiveHistoryMetricRow(
                                    "Speed estimate",
                                    speed?.let { "${String.format(Locale.US, "%.2f", it)} m/s" } ?: "Unavailable"
                                )
                                DiveHistoryMetricRow(
                                    "Wall rotation",
                                    split.wallRotationMillis?.let { "${String.format(Locale.US, "%.2f", it / 1000.0)} seconds" }
                                        ?: if (split.endedAtWallTouch) "Not recorded" else "Dive ended during split"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetricGraphBox(
    data: List<Int>,
    durationSeconds: Long,
    accentColor: Color,
    minRange: Float = 0f,
    splitSeconds: List<Long> = emptyList(),
    showSummary: Boolean = false,
    phaseBoundaries: List<Pair<Long, String>> = emptyList(),
    graphHeight: Dp = 260.dp,
    complexGraph: Boolean = false,
    revealProgress: Float = 1f,
    showAxisLabels: Boolean = true
) {
    Column(modifier = Modifier.fillMaxWidth().height(graphHeight).padding(vertical = 8.dp)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth().background(DarkSurface, RoundedCornerShape(12.dp)).silverGlow()) {
            MetricGraphContent(data = data, durationSeconds = durationSeconds, accentColor = accentColor, minRange = minRange, splitSeconds = splitSeconds, phaseBoundaries = phaseBoundaries, isDetailed = complexGraph, revealProgress = revealProgress, showAxisLabels = showAxisLabels)
        }
        if ((showSummary || complexGraph) && data.isNotEmpty()) {
            Text("Min ${data.minOrNull()} · Avg ${data.average().toInt()} · Max ${data.maxOrNull()}", color = LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, start = 4.dp))
        }
    }
}

@Composable
fun DetailedMetricGraph(
    title: String,
    label: String,
    data: List<Int>,
    durationSeconds: Long,
    accentColor: Color,
    minRange: Float = 0f,
    splitSeconds: List<Long> = emptyList(),
    phaseBoundaries: List<Pair<Long, String>> = emptyList(),
    hasRecoveryOption: Boolean = false,
    hasBreathUpOption: Boolean = false,
    isRecovery: Boolean = false,
    isBreathUp: Boolean = false,
    onToggleRecovery: (Boolean) -> Unit = {},
    onToggleBreathUp: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    var graphZoom by remember(data, title) { mutableFloatStateOf(1f) }
    val graphScrollState = rememberScrollState()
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
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = PureWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = LightGray) }
                }

                if (hasRecoveryOption && hasBreathUpOption) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .height(38.dp)
                            .background(DarkSurface, RoundedCornerShape(19.dp))
                            .silverGlow()
                            .padding(3.dp)
                    ) {
                        listOf("Breath-Up", "Breath-Hold", "Recovery").forEach { phase ->
                            val selected = when (phase) {
                                "Breath-Up" -> isBreathUp
                                "Recovery" -> isRecovery
                                else -> !isBreathUp && !isRecovery
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) accentColor else Color.Transparent)
                                    .clickable {
                                        when (phase) {
                                            "Breath-Up" -> onToggleBreathUp(true)
                                            "Recovery" -> onToggleRecovery(true)
                                            else -> { onToggleBreathUp(false); onToggleRecovery(false) }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(phase, color = if (selected) PureWhite else LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else if (hasBreathUpOption) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .height(38.dp)
                            .background(DarkSurface, RoundedCornerShape(19.dp))
                            .silverGlow()
                            .padding(3.dp)
                    ) {
                        listOf("Active STA", "Breath-Up").forEach { phase ->
                            val isUp = phase == "Breath-Up"
                            val selected = if (isUp) isBreathUp else !isBreathUp && !isRecovery
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) accentColor else Color.Transparent)
                                    .clickable {
                                        if (isUp) onToggleBreathUp(true)
                                        else { onToggleBreathUp(false); onToggleRecovery(false) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(phase, color = if (selected) PureWhite else LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else if (hasRecoveryOption) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .height(38.dp)
                            .background(DarkSurface, RoundedCornerShape(19.dp))
                            .silverGlow()
                            .padding(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (!isRecovery) accentColor else Color.Transparent)
                                .clickable { onToggleRecovery(false) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Active STA", color = if (!isRecovery) PureWhite else LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isRecovery) accentColor else Color.Transparent)
                                .clickable { onToggleRecovery(true) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Recovery", color = if (isRecovery) PureWhite else LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                
                stats?.let {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        StatItem(label = "MIN", value = "${it.min}", color = accentColor)
                        StatItem(label = "MAX", value = "${it.max}", color = accentColor)
                        StatItem(label = "AVG", value = "${it.avg}", color = PureWhite)
                    }
                }

                Text(label, color = LightGray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(DarkSurface, RoundedCornerShape(12.dp))
                        .silverGlow()
                        .pointerInput(data, title) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    if (event.changes.count { it.pressed } >= 2) {
                                        val zoomChange = event.calculateZoom()
                                        if (zoomChange.isFinite() && kotlin.math.abs(zoomChange - 1f) > 0.001f) {
                                            graphZoom = (graphZoom * zoomChange).coerceIn(0.5f, 4f)
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                ) {
                    val chartViewportWidth = (maxWidth - 48.dp).coerceAtLeast(1.dp)
                    val baseGraphWidth = maxOf(chartViewportWidth, (data.size * 6).dp).coerceAtMost(30000.dp)
                    val graphWidth = (baseGraphWidth * graphZoom).coerceIn(chartViewportWidth, 60000.dp)
                    Box(modifier = Modifier.fillMaxSize().padding(start = 48.dp).horizontalScroll(graphScrollState)) {
                        Box(modifier = Modifier.width(graphWidth).fillMaxHeight()) {
                            MetricGraphContent(
                                data = data,
                                durationSeconds = durationSeconds,
                                accentColor = accentColor,
                                drawYText = false,
                                isDetailed = true,
                                minRange = minRange,
                                splitSeconds = splitSeconds,
                                phaseBoundaries = phaseBoundaries,
                                zoomLevel = graphZoom,
                                showExactSeconds = graphZoom > 1f
                            )
                        }
                    }
                    Box(modifier = Modifier.align(Alignment.CenterStart).width(48.dp).fillMaxHeight()) {
                        MetricYAxis(data = data, accentColor = accentColor, minRange = minRange, isDetailed = true, zoomLevel = graphZoom)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, end = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Time (elapsed seconds)", color = LightGray, fontSize = 12.sp)
                    Text(text = "Pinch to zoom · ${(graphZoom * 100).toInt()}%", color = LightGray, fontSize = 11.sp)
                }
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
fun MetricYAxis(
    data: List<Int>,
    accentColor: Color,
    minRange: Float = 0f,
    isDetailed: Boolean = false,
    zoomLevel: Float = 1f
) {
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
        val stepSize = graphYAxisStepSize(range, isDetailed, isSpo2, zoomLevel)
        
        val numberOfSteps = (range / stepSize).toInt()
        for (i in 0..numberOfSteps) {
            val value = min + (i * stepSize)
            if (value > max) continue
            val y = paddingTop + height - (height * ((value - min) / range))
            drawText(textMeasurer = textMeasurer, text = formatGraphYAxisValue(value), style = TextStyle(color = LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold), topLeft = Offset(8.dp.toPx(), y - 8.dp.toPx()))
        }
        drawLine(color = LightGray, start = Offset(size.width, paddingTop), end = Offset(size.width, paddingTop + height), strokeWidth = 2.dp.toPx())
    }
}

@Composable
fun MetricGraphContent(
    data: List<Int>,
    durationSeconds: Long,
    accentColor: Color,
    drawYText: Boolean = true,
    isDetailed: Boolean = false,
    minRange: Float = 0f,
    splitSeconds: List<Long> = emptyList(),
    phaseBoundaries: List<Pair<Long, String>> = emptyList(),
    zoomLevel: Float = 1f,
    showExactSeconds: Boolean = false,
    revealProgress: Float = 1f,
    showAxisLabels: Boolean = true
) {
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
            val stepSize = graphYAxisStepSize(range, isDetailed, isSpo2, zoomLevel)
            val numberOfSteps = (range / stepSize).toInt()
            for (i in 0..numberOfSteps) {
                val value = min + (i * stepSize); if (value > max) continue
                val y = height - (height * ((value - min) / range))
                drawLine(color = LightGray.copy(alpha = 0.5f), start = Offset(0f, y), end = Offset(width, y), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
                if (drawYText && showAxisLabels) drawText(textMeasurer = textMeasurer, text = formatGraphYAxisValue(value), style = TextStyle(color = LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold), topLeft = Offset(-paddingStart + 4.dp.toPx(), y - 8.dp.toPx()))
            }
            drawLine(color = LightGray, start = Offset(0f, height), end = Offset(width, height), strokeWidth = 2.dp.toPx())
            if (durationSeconds > 0L && showAxisLabels) {
                val targetIntervals = (width / 88.dp.toPx()).toInt().coerceIn(1, 11)
                val minimumInterval = if (!showExactSeconds && durationSeconds >= 60L) 60L else 1L
                val approximateInterval = kotlin.math.ceil(durationSeconds.toDouble() / targetIntervals).toLong().coerceAtLeast(minimumInterval)
                val niceIntervals = listOf(
                    1L, 2L, 5L, 10L, 15L, 30L, 60L, 120L, 300L, 600L, 900L, 1800L,
                    3600L, 7200L, 14400L, 28800L, 43200L, 86400L
                )
                val tickInterval = niceIntervals.firstOrNull { it >= approximateInterval } ?: approximateInterval
                val tickSeconds = mutableListOf(0L)
                var nextTick = tickInterval
                while (nextTick < durationSeconds) {
                    tickSeconds += nextTick
                    nextTick += tickInterval
                }
                if (tickSeconds.last() != durationSeconds) tickSeconds += durationSeconds

                // Keep the exact end time, dropping a nearby interior tick when its label would collide.
                while (tickSeconds.size > 2) {
                    val lastIntervalPx = width * (durationSeconds - tickSeconds[tickSeconds.lastIndex - 1]).toFloat() / durationSeconds
                    if (lastIntervalPx >= 60.dp.toPx()) break
                    tickSeconds.removeAt(tickSeconds.lastIndex - 1)
                }

                tickSeconds.forEachIndexed { index, elapsedSeconds ->
                    val x = width * (elapsedSeconds.toFloat() / durationSeconds)
                    val label = formatGraphElapsedTime(
                        totalSeconds = elapsedSeconds,
                        isEndTick = index == tickSeconds.lastIndex,
                        showExactSeconds = showExactSeconds
                    )
                    val textLayoutResult = textMeasurer.measure(label, TextStyle(color = LightGray, fontSize = 10.sp))
                    val labelLeft = when (index) {
                        0 -> x
                        tickSeconds.lastIndex -> x - textLayoutResult.size.width
                        else -> x - textLayoutResult.size.width / 2f
                    }.coerceIn(0f, (width - textLayoutResult.size.width).coerceAtLeast(0f))
                    drawText(textLayoutResult, topLeft = Offset(labelLeft, height + 8.dp.toPx()))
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
            clipRect(right = width * revealProgress.coerceIn(0f, 1f)) {
                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint().apply { isAntiAlias = true; style = android.graphics.Paint.Style.STROKE; strokeWidth = 4.dp.toPx(); color = accentColor.toArgb(); setShadowLayer(20f, 0f, 0f, accentColor.copy(alpha = 0.8f).toArgb()) }
                    canvas.nativeCanvas.drawPath(path.asAndroidPath(), paint)
                }
                drawPath(path = fillPath, brush = Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.4f), Color.Transparent), 0f, height))
                drawPath(path = path, color = accentColor, style = Stroke(width = 3.dp.toPx()))
            }

            if (durationSeconds > 0L) {
                phaseBoundaries.forEach { (boundarySeconds, label) ->
                    val fraction = boundarySeconds.toFloat() / durationSeconds
                    if (fraction in 0f..1f) {
                        val boundaryX = width * fraction
                        drawLine(
                            color = PureWhite.copy(alpha = 0.9f),
                            start = Offset(boundaryX, 0f),
                            end = Offset(boundaryX, height),
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))
                        )
                        val labelLayout = textMeasurer.measure(label, TextStyle(color = PureWhite, fontSize = 9.sp, fontWeight = FontWeight.Bold))
                        drawText(labelLayout, topLeft = Offset((boundaryX + 4.dp.toPx()).coerceAtMost((width - labelLayout.size.width).coerceAtLeast(0f)), 2.dp.toPx()))
                    }
                }
            }

            // Draw table round markers above the plotted data so they remain visible on O₂ graphs.
            apneaTableSplitLineFractions(durationSeconds, splitSeconds).forEachIndexed { index, splitFraction ->
                val splitX = width * splitFraction
                drawLine(
                    color = GoldAccent,
                    start = Offset(splitX, 16.dp.toPx()),
                    end = Offset(splitX, height),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                )
                val roundLabel = textMeasurer.measure(
                    (index + 1).toString(),
                    TextStyle(color = DarkBackground, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                )
                drawCircle(color = GoldAccent, radius = 8.dp.toPx(), center = Offset(splitX, 8.dp.toPx()))
                drawText(
                    textLayoutResult = roundLabel,
                    topLeft = Offset(splitX - roundLabel.size.width / 2f, 8.dp.toPx() - roundLabel.size.height / 2f)
                )
            }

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
