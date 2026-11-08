package com.pulseengine.heartmonitor.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseengine.heartmonitor.data.BiologicalSex
import com.pulseengine.heartmonitor.data.BodyMetricsEntity
import com.pulseengine.heartmonitor.ui.BodyViewModel
import com.pulseengine.heartmonitor.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyScreen(viewModel: BodyViewModel) {
    val metrics by viewModel.metrics.collectAsState()
    var showEditDialog by remember { mutableStateOf(false) }
    var showAdvancedEdit by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    
    // Entrance animation
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Body Composition", color = PureWhite, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                actions = {
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = PureWhite)
                    }
                }
            )
        }
    ) { padding ->
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(600)) + slideInVertically(tween(600)) { it / 8 },
            modifier = Modifier.padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (metrics == null || metrics?.weightKg == null || metrics?.heightCm == null) {
                    OnboardingCard { showEditDialog = true }
                } else {
                    val m = metrics!!
                    val bmi = viewModel.calculateBMI(m.weightKg!!, m.heightCm!!)
                    val bodyFat = viewModel.estimateBodyFat(m)
                    val isEnhanced = m.waistCm != null && m.neckCm != null

                    // Primary Metrics Row
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        MetricCard(
                            label = "BMI",
                            value = String.format("%.1f", bmi),
                            sublabel = viewModel.getBMICategory(bmi),
                            color = getBMIColor(bmi),
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            label = "Body Fat",
                            value = if (bodyFat != null) String.format("%.1f%%", bodyFat) else "--",
                            sublabel = if (bodyFat != null) viewModel.getBodyFatCategory(bodyFat, m.sex) else "Pending",
                            color = if (bodyFat != null) getBodyFatColor(bodyFat, m.sex) else LightGray,
                            modifier = Modifier.weight(1f),
                            badge = if (isEnhanced) "ENHANCED" else null
                        )
                    }

                    // Detailed List
                    MetricRowCard("Weight", if (m.useImperial) String.format("%.1f lbs", m.weightKg * 2.20462f) else String.format("%.1f kg", m.weightKg), Icons.Filled.MonitorWeight)
                    MetricRowCard("Height", if (m.useImperial) String.format("%d' %d\"", (m.heightCm / 30.48).toInt(), ((m.heightCm / 2.54) % 12).toInt()) else String.format("%.0f cm", m.heightCm), Icons.Filled.Height)
                    MetricRowCard("Age", "${m.age ?: "--"}", Icons.Filled.Cake)
                    
                    if (isEnhanced) {
                        Text("Advanced Metrics", color = LightGray, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                        MetricRowCard("Waist", "${m.waistCm} cm", Icons.Filled.Straighten)
                        MetricRowCard("Neck", "${m.neckCm} cm", Icons.Filled.Straighten)
                        if (m.hipCm != null) MetricRowCard("Hips", "${m.hipCm} cm", Icons.Filled.Straighten)
                    }

                    Button(
                        onClick = { showAdvancedEdit = true },
                        modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = PureWhite)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isEnhanced) "Update Measurements" else "Improve Accuracy", color = PureWhite)
                    }
                }
                Spacer(modifier = Modifier.height(100.dp))
            }
        }
    }

    if (showEditDialog) {
        EditMetricsDialog(
            metrics = metrics ?: BodyMetricsEntity(),
            onDismiss = { showEditDialog = false },
            onSave = { 
                viewModel.updateMetrics(it)
                showEditDialog = false
            }
        )
    }

    if (showAdvancedEdit) {
        AdvancedMetricsDialog(
            metrics = metrics ?: BodyMetricsEntity(),
            onDismiss = { showAdvancedEdit = false },
            onSave = {
                viewModel.updateMetrics(it)
                showAdvancedEdit = false
            }
        )
    }
}

@Composable
fun MetricCard(label: String, value: String, sublabel: String, color: Color, modifier: Modifier = Modifier, badge: String? = null) {
    Box(
        modifier = modifier
            .background(DarkSurface, RoundedCornerShape(24.dp))
            .silverGlow()
            .padding(20.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = LightGray, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.background(color.copy(alpha = 0.2f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 2.dp)) {
                        Text(badge, color = color, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(value, color = PureWhite, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            Text(sublabel, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun MetricRowCard(label: String, value: String, icon: ImageVector) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkSurface, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = LightGray, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, color = PureWhite, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        Text(value, color = PureWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun OnboardingCard(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkSurface, RoundedCornerShape(24.dp))
            .clickable { onClick() }
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = RedAccent, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(16.dp))
        Text("Setup Your Profile", color = PureWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Enter your metrics to calculate BMI and body composition.", color = LightGray, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(24.dp))
        Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = PureWhite), shape = RoundedCornerShape(12.dp)) {
            Text("GET STARTED", color = Color.Black, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditMetricsDialog(metrics: BodyMetricsEntity, onDismiss: () -> Unit, onSave: (BodyMetricsEntity) -> Unit) {
    var age by remember { mutableStateOf(metrics.age?.toString() ?: "") }
    var weight by remember { mutableStateOf(metrics.weightKg?.toString() ?: "") }
    var height by remember { mutableStateOf(metrics.heightCm?.toString() ?: "") }
    var sex by remember { mutableStateOf(metrics.sex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkBackground,
        title = { Text("Update Core Metrics", color = PureWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = age, onValueChange = { age = it }, label = { Text("Age") }, colors = dialogTextFieldColors())
                OutlinedTextField(value = height, onValueChange = { height = it }, label = { Text("Height (cm)") }, colors = dialogTextFieldColors())
                OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("Weight (kg)") }, colors = dialogTextFieldColors())
                
                Text("Biological Sex", color = LightGray, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiologicalSex.entries.forEach { s ->
                        FilterChip(
                            selected = sex == s,
                            onClick = { sex = s },
                            label = { Text(s.name) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = RedAccent)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { 
                onSave(metrics.copy(
                    age = age.toIntOrNull(),
                    heightCm = height.toFloatOrNull(),
                    weightKg = weight.toFloatOrNull(),
                    sex = sex
                ))
            }) { Text("Save") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedMetricsDialog(metrics: BodyMetricsEntity, onDismiss: () -> Unit, onSave: (BodyMetricsEntity) -> Unit) {
    var waist by remember { mutableStateOf(metrics.waistCm?.toString() ?: "") }
    var neck by remember { mutableStateOf(metrics.neckCm?.toString() ?: "") }
    var hip by remember { mutableStateOf(metrics.hipCm?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkBackground,
        title = { Text("Advanced Measurements", color = PureWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Required for US Navy Method", color = LightGray, fontSize = 12.sp)
                OutlinedTextField(value = waist, onValueChange = { waist = it }, label = { Text("Waist (cm)") }, colors = dialogTextFieldColors())
                OutlinedTextField(value = neck, onValueChange = { neck = it }, label = { Text("Neck (cm)") }, colors = dialogTextFieldColors())
                if (metrics.sex == BiologicalSex.FEMALE) {
                    OutlinedTextField(value = hip, onValueChange = { hip = it }, label = { Text("Hips (cm)") }, colors = dialogTextFieldColors())
                }
            }
        },
        confirmButton = {
            Button(onClick = { 
                onSave(metrics.copy(
                    waistCm = waist.toFloatOrNull(),
                    neckCm = neck.toFloatOrNull(),
                    hipCm = if (metrics.sex == BiologicalSex.FEMALE) hip.toFloatOrNull() else null
                ))
            }) { Text("Update") }
        }
    )
}

@Composable
fun dialogTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RedAccent,
    unfocusedBorderColor = LightGray,
    focusedTextColor = PureWhite,
    unfocusedTextColor = PureWhite,
    focusedLabelColor = RedAccent,
    unfocusedLabelColor = LightGray
)

fun getBMIColor(bmi: Float) = when {
    bmi < 18.5f -> Color(0xFF00BFFF)
    bmi < 25f -> Color(0xFF4CAF50)
    bmi < 30f -> Color(0xFFFFC107)
    else -> Color(0xFFE53935)
}

fun getBodyFatColor(fat: Float, sex: BiologicalSex) = if (sex == BiologicalSex.MALE) {
    when {
        fat < 6 -> Color(0xFF00BFFF)
        fat < 18 -> Color(0xFF4CAF50)
        fat < 25 -> Color(0xFFFFC107)
        else -> Color(0xFFE53935)
    }
} else {
    when {
        fat < 14 -> Color(0xFF00BFFF)
        fat < 25 -> Color(0xFF4CAF50)
        fat < 32 -> Color(0xFFFFC107)
        else -> Color(0xFFE53935)
    }
}
