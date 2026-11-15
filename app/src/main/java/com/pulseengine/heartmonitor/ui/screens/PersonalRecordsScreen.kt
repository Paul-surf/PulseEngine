package com.pulseengine.heartmonitor.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseengine.heartmonitor.data.PersonalRecordCategory
import com.pulseengine.heartmonitor.data.PersonalRecordEntity
import com.pulseengine.heartmonitor.data.PersonalRecordRules
import com.pulseengine.heartmonitor.ui.ExerciseViewModel
import com.pulseengine.heartmonitor.ui.theme.LightGray
import com.pulseengine.heartmonitor.ui.theme.PureWhite
import com.pulseengine.heartmonitor.ui.theme.RedAccent
import com.pulseengine.heartmonitor.ui.theme.DarkSurface
import com.pulseengine.heartmonitor.ui.theme.LocalUiDesign
import com.pulseengine.heartmonitor.ui.theme.UiDesign
import com.pulseengine.heartmonitor.ui.theme.silverGlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PersonalRecordsScreen(viewModel: ExerciseViewModel) {
    val records by viewModel.personalRecords.collectAsState()
    val exercises by viewModel.allExercises.collectAsState()
    val uiDesign = LocalUiDesign.current
    var editingCategory by remember { mutableStateOf<PersonalRecordCategory?>(null) }
    var selectedPersonalRecord by remember { mutableStateOf<PersonalRecordEntity?>(null) }

    val selectedPrRecord = selectedPersonalRecord
    val selectedPrExercise = selectedPrRecord?.exerciseId?.let { id -> exercises.firstOrNull { it.id == id } }
    if (selectedPrRecord != null && selectedPrExercise != null) {
        Column(modifier = Modifier.fillMaxSize()) {
            PersonalRecordDetailSummary(selectedPrRecord, selectedPrExercise)
            Box(Modifier.weight(1f)) {
                ExerciseDetail(
                    exercise = selectedPrExercise,
                    onBack = { selectedPersonalRecord = null },
                    onUpdate = { name, effort, type ->
                        viewModel.updateExercise(selectedPrExercise.id, name, effort, type)
                    },
                    onToggleFavorite = { id, isFavorite -> viewModel.toggleFavorite(id, isFavorite) }
                )
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Personal Records", color = PureWhite, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Your current best for each discipline.", color = LightGray, fontSize = 14.sp)
            }
            if (uiDesign == UiDesign.ORIGINAL) {
                Button(
                    onClick = { editingCategory = PersonalRecordCategory.STA },
                    colors = ButtonDefaults.buttonColors(containerColor = RedAccent, contentColor = PureWhite),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add PR")
                }
            } else {
                OutlinedButton(
                    onClick = { editingCategory = PersonalRecordCategory.STA },
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Black, contentColor = PureWhite),
                    border = BorderStroke(1.dp, SilverOutline),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add PR")
                }
            }
        }

        PersonalRecordCategory.values().forEach { category ->
            val record = records.firstOrNull { it.category == category }
            if (record == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DarkSurface, RoundedCornerShape(12.dp))
                        .silverGlow()
                        .clickable { editingCategory = category }
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(category.title, color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Add your ${category.unitLabel} PR", color = LightGray, fontSize = 13.sp)
                }
            } else {
                val sourceExercise = record.exerciseId?.let { id -> exercises.firstOrNull { it.id == id } }
                PersonalRecordCard(
                    category = category,
                    record = record,
                    sourceExercise = sourceExercise,
                    onOpenSession = { selectedPersonalRecord = record },
                    onEdit = { editingCategory = category },
                    onDelete = { viewModel.deletePersonalRecord(category) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    editingCategory?.let { category ->
        val current = records.firstOrNull { it.category == category }
        PersonalRecordEditor(
            initialCategory = category,
            existing = current,
            exercises = exercises,
            onDismiss = { editingCategory = null },
            onSave = { savedCategory, value, recordedAtMillis, exerciseId, notes, diveTimeSeconds ->
                viewModel.savePersonalRecord(savedCategory, value, recordedAtMillis, exerciseId, notes, diveTimeSeconds)
                editingCategory = null
            }
        )
    }
}

private val SilverOutline = Color(0xFFB8BCC2)

@Composable
private fun PersonalRecordDetailSummary(record: PersonalRecordEntity, exercise: ExerciseRecord) {
    val dateTime = remember(record.recordedAtMillis) {
        SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(record.recordedAtMillis))
    }
    val minimumHr = PersonalRecordRules.lowestSensorValue(exercise.hrData + exercise.recoveryHrData)
    val minimumSpo2 = PersonalRecordRules.lowestSensorValue(exercise.spo2Data + exercise.recoverySpo2Data)
    val divePerformance = if (record.category in setOf(
            PersonalRecordCategory.DNF,
            PersonalRecordCategory.DYN,
            PersonalRecordCategory.DYNB
        )
    ) PersonalRecordRules.divePerformance(exercise.diveSplits, exercise.divePoolLengthMeters) else null
    val isDiveRecord = record.category in setOf(PersonalRecordCategory.DNF, PersonalRecordCategory.DYN, PersonalRecordCategory.DYNB)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .background(Color.Black, RoundedCornerShape(14.dp))
            .border(1.dp, SilverOutline, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text("${record.category.title} PR · ${PersonalRecordRules.formatValue(record.category, record.value)}", color = PureWhite, fontWeight = FontWeight.Bold)
        Text(dateTime, color = LightGray, fontSize = 12.sp)
        if (isDiveRecord) {
            val diveTimeSeconds = record.diveTimeSeconds ?: exercise.durationSeconds
            Text("Dive time · ${PersonalRecordRules.formatDurationSeconds(diveTimeSeconds)}", color = PureWhite, fontSize = 12.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            minimumHr?.let { Text("Lowest HR · $it BPM", color = PureWhite, fontSize = 12.sp) }
            minimumSpo2?.let { Text("Lowest SpO₂ · $it%", color = PureWhite, fontSize = 12.sp) }
        }
        divePerformance?.let { metrics ->
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Average speed · ${String.format(Locale.US, "%.2f", metrics.averageSpeedMetersPerSecond)} m/s", color = PureWhite, fontSize = 12.sp)
                Text("Average ${metrics.poolLengthMeters} m split · ${String.format(Locale.US, "%.2f", metrics.averageSplitSeconds)} sec", color = PureWhite, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PersonalRecordCard(
    category: PersonalRecordCategory,
    record: PersonalRecordEntity,
    sourceExercise: ExerciseRecord?,
    onOpenSession: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dateTime = remember(record.recordedAtMillis) {
        SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(record.recordedAtMillis))
    }
    val lowestHr = sourceExercise?.let { PersonalRecordRules.lowestSensorValue(it.hrData + it.recoveryHrData) }
    val lowestSpo2 = sourceExercise?.let { PersonalRecordRules.lowestSensorValue(it.spo2Data + it.recoverySpo2Data) }
    val divePerformance = if (category in setOf(
            PersonalRecordCategory.DNF,
            PersonalRecordCategory.DYN,
            PersonalRecordCategory.DYNB
        )
    ) sourceExercise?.let { PersonalRecordRules.divePerformance(it.diveSplits, it.divePoolLengthMeters) } else null
    val isDiveRecord = category in setOf(PersonalRecordCategory.DNF, PersonalRecordCategory.DYN, PersonalRecordCategory.DYNB)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkSurface, RoundedCornerShape(12.dp))
            .silverGlow()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(category.title, color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(PersonalRecordRules.formatValue(category, record.value), color = PureWhite, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Remove ${category.title} PR", tint = LightGray)
            }
        }
        Text(dateTime, color = LightGray, fontSize = 13.sp)
        if (isDiveRecord) {
            val diveTimeSeconds = record.diveTimeSeconds ?: sourceExercise?.durationSeconds
            Text(
                diveTimeSeconds?.let { "Dive time · ${PersonalRecordRules.formatDurationSeconds(it)}" } ?: "Dive time · Not entered",
                color = PureWhite,
                fontSize = 13.sp
            )
        }
        if (lowestHr != null || lowestSpo2 != null) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                lowestHr?.let { Text("Lowest HR · $it BPM", color = PureWhite, fontSize = 13.sp) }
                lowestSpo2?.let { Text("Lowest SpO₂ · $it%", color = PureWhite, fontSize = 13.sp) }
            }
        }
        divePerformance?.let { metrics ->
            Spacer(Modifier.height(6.dp))
            Text("Average speed · ${String.format(Locale.US, "%.2f", metrics.averageSpeedMetersPerSecond)} m/s", color = PureWhite, fontSize = 13.sp)
            Text("Average ${metrics.poolLengthMeters} m split · ${String.format(Locale.US, "%.2f", metrics.averageSplitSeconds)} sec", color = PureWhite, fontSize = 13.sp)
        }
        if (record.notes.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(record.notes, color = LightGray, fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (record.exerciseId != null && sourceExercise != null) {
                TextButton(onClick = onOpenSession) {
                    Text("View heart-rate and SpO₂ graphs", color = SilverOutline)
                }
            } else {
                Text(
                    if (record.exerciseId != null) "Linked session was removed" else "Entered manually",
                    color = LightGray,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onEdit) { Text("Update", color = PureWhite) }
        }
    }
}

private data class SessionOption(val exercise: ExerciseRecord, val value: Long)

@Composable
private fun PersonalRecordEditor(
    initialCategory: PersonalRecordCategory,
    existing: PersonalRecordEntity?,
    exercises: List<ExerciseRecord>,
    onDismiss: () -> Unit,
    onSave: (PersonalRecordCategory, Long, Long, Int?, String, Long?) -> Unit
) {
    val uiDesign = LocalUiDesign.current
    var category by remember(initialCategory, existing?.id) { mutableStateOf(initialCategory) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var useSavedSession by remember(initialCategory, existing?.id) { mutableStateOf(existing?.exerciseId != null) }
    var valueText by remember(initialCategory, existing?.id) {
        mutableStateOf(existing?.value?.let { value ->
            if (initialCategory == PersonalRecordCategory.STA) {
                "${value / 60L}:${(value % 60L).toString().padStart(2, '0')}"
            } else value.toString()
        }.orEmpty())
    }
    var selectedExerciseId by remember(initialCategory, existing?.id) { mutableStateOf(existing?.exerciseId) }
    var notes by remember(initialCategory, existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var diveTimeText by remember(initialCategory, existing?.id) {
        mutableStateOf(existing?.diveTimeSeconds?.let(PersonalRecordRules::formatDurationSeconds).orEmpty())
    }

    val sessions = remember(category, exercises) {
        exercises.mapNotNull { exercise ->
            val value = PersonalRecordRules.valueFromSession(
                category = category,
                exerciseType = exercise.type,
                durationSeconds = exercise.durationSeconds,
                actualBreathHoldSeconds = exercise.actualBreathHoldSeconds,
                diveLengthMeters = exercise.diveLengthMeters,
                breathHoldSplits = exercise.apneaTableBreathHoldSplitsSeconds
            ) ?: return@mapNotNull null
            SessionOption(exercise, value)
        }
    }
    val selectedOption = sessions.firstOrNull { it.exercise.id == selectedExerciseId }

    AlertDialog(
        modifier = if (uiDesign == UiDesign.BLACK_AND_SILVER) {
            Modifier.border(1.dp, SilverOutline, RoundedCornerShape(28.dp))
        } else Modifier,
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add ${category.title} PR" else "Update ${category.title} PR") },
        containerColor = DarkSurface,
        tonalElevation = 0.dp,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Discipline", color = LightGray, fontSize = 12.sp)
                OutlinedButton(
                    onClick = { categoryMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = DarkSurface, contentColor = PureWhite),
                    border = BorderStroke(1.dp, uiDesign.outlineColor)
                ) {
                    Text(category.title, modifier = Modifier.weight(1f))
                    Text("▼")
                    DropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false },
                        modifier = Modifier.background(DarkSurface).border(1.dp, uiDesign.outlineColor, RoundedCornerShape(8.dp))
                    ) {
                        PersonalRecordCategory.values().forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.title, color = PureWhite) },
                                onClick = {
                                    category = option
                                    selectedExerciseId = null
                                    valueText = ""
                                    diveTimeText = ""
                                    categoryMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = !useSavedSession,
                        onClick = { useSavedSession = false },
                            colors = RadioButtonDefaults.colors(selectedColor = uiDesign.accentColor, unselectedColor = LightGray)
                    )
                    Text("Enter manually", color = PureWhite, modifier = Modifier.clickable { useSavedSession = false })
                    Spacer(Modifier.width(10.dp))
                    RadioButton(
                        selected = useSavedSession,
                        onClick = { useSavedSession = true },
                            colors = RadioButtonDefaults.colors(selectedColor = uiDesign.accentColor, unselectedColor = LightGray)
                    )
                    Text("Saved session", color = PureWhite, modifier = Modifier.clickable { useSavedSession = true })
                }

                if (useSavedSession) {
                    Text("Choose a matching saved exercise to attach its timestamp and sensor graphs.", color = LightGray, fontSize = 12.sp)
                    if (sessions.isEmpty()) {
                        Text("No matching sessions yet. Enter a starting PR manually, or save a matching exercise first.", color = LightGray, fontSize = 13.sp)
                    } else {
                        sessions.forEach { option ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedExerciseId = option.exercise.id }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedExerciseId == option.exercise.id,
                                    onClick = { selectedExerciseId = option.exercise.id },
                                    colors = RadioButtonDefaults.colors(selectedColor = uiDesign.accentColor, unselectedColor = LightGray)
                                )
                                Column {
                                    Text("${option.exercise.name} · ${PersonalRecordRules.formatValue(category, option.value)}", color = PureWhite, fontSize = 13.sp)
                                    Text(option.exercise.date, color = LightGray, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                } else {
                    val valueLabel = when (category) {
                        PersonalRecordCategory.STA -> "Time (m:ss)"
                        PersonalRecordCategory.DNF,
                        PersonalRecordCategory.DYN,
                        PersonalRecordCategory.DYNB -> "Distance in meters"
                        PersonalRecordCategory.CO2,
                        PersonalRecordCategory.O2 -> "Completed rounds"
                    }
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = {
                            valueText = if (category == PersonalRecordCategory.STA) {
                                it.filter { character -> character.isDigit() || character == ':' }
                            } else {
                                it.filter(Char::isDigit)
                            }
                        },
                        label = { Text(valueLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (category == PersonalRecordCategory.STA) KeyboardType.Ascii else KeyboardType.Number
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = uiDesign.accentColor,
                            unfocusedBorderColor = uiDesign.outlineColor,
                            focusedContainerColor = DarkSurface,
                            unfocusedContainerColor = DarkSurface,
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                            focusedLabelColor = uiDesign.accentColor,
                            unfocusedLabelColor = LightGray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (category in setOf(PersonalRecordCategory.DNF, PersonalRecordCategory.DYN, PersonalRecordCategory.DYNB)) {
                        OutlinedTextField(
                            value = diveTimeText,
                            onValueChange = {
                                diveTimeText = it.filter { character -> character.isDigit() || character == ':' }
                            },
                            label = { Text("Dive time (m:ss)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = uiDesign.accentColor,
                                unfocusedBorderColor = uiDesign.outlineColor,
                                focusedContainerColor = DarkSurface,
                                unfocusedContainerColor = DarkSurface,
                                focusedTextColor = PureWhite,
                                unfocusedTextColor = PureWhite,
                                focusedLabelColor = uiDesign.accentColor,
                                unfocusedLabelColor = LightGray
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = uiDesign.accentColor,
                            unfocusedBorderColor = uiDesign.outlineColor,
                            focusedContainerColor = DarkSurface,
                            unfocusedContainerColor = DarkSurface,
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                            focusedLabelColor = uiDesign.accentColor,
                            unfocusedLabelColor = LightGray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            val enteredValue = if (category == PersonalRecordCategory.STA) {
                PersonalRecordRules.parseStaTimeSeconds(valueText)
            } else {
                valueText.toLongOrNull()?.takeIf { it > 0L }
            }
            val needsDiveTime = category in setOf(PersonalRecordCategory.DNF, PersonalRecordCategory.DYN, PersonalRecordCategory.DYNB)
            val enteredDiveTime = if (needsDiveTime && !useSavedSession) {
                PersonalRecordRules.parseStaTimeSeconds(diveTimeText)
            } else null
            val canSave = if (useSavedSession) selectedOption != null else enteredValue != null && (!needsDiveTime || enteredDiveTime != null)
            TextButton(
                enabled = canSave,
                onClick = {
                    if (useSavedSession) {
                        selectedOption?.let { option ->
                            onSave(
                                category,
                                option.value,
                                option.exercise.dateMillis,
                                option.exercise.id,
                                notes,
                                if (needsDiveTime) option.exercise.durationSeconds else null
                            )
                        }
                    } else {
                        enteredValue?.let { onSave(category, it, System.currentTimeMillis(), null, notes, enteredDiveTime) }
                    }
                }
            ) { Text("Save PR", color = uiDesign.accentColor) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = LightGray) } }
    )
}
