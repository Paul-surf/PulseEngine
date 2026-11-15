package com.pulseengine.heartmonitor.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pulseengine.heartmonitor.data.BiologicalSex
import com.pulseengine.heartmonitor.data.BodyMetricsDao
import com.pulseengine.heartmonitor.data.BodyMetricsEntity
import com.pulseengine.heartmonitor.sync.CloudSyncScheduler
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.math.log10
import kotlin.math.pow

class BodyViewModel(private val dao: BodyMetricsDao, private val appContext: Context) : ViewModel() {

    val metrics: StateFlow<BodyMetricsEntity?> = dao.getBodyMetrics()
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    fun updateMetrics(newMetrics: BodyMetricsEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            dao.updateBodyMetrics(newMetrics.copy(syncUpdatedAtMillis = now, syncDirty = true))
            CloudSyncScheduler.enqueue(appContext)
        }
    }

    fun calculateBMI(weightKg: Float, heightCm: Float): Float {
        val heightM = heightCm / 100f
        return weightKg / heightM.pow(2)
    }

    fun getBMICategory(bmi: Float): String = when {
        bmi < 18.5f -> "Underweight"
        bmi < 25f -> "Normal"
        bmi < 30f -> "Overweight"
        else -> "Obese"
    }

    fun estimateBodyFat(m: BodyMetricsEntity): Float? {
        val weight = m.weightKg ?: return null
        val height = m.heightCm ?: return null
        val age = m.age ?: return null
        val bmi = calculateBMI(weight, height)
        
        // Use Navy Method if circumferences are available
        if (m.waistCm != null && m.neckCm != null) {
            return if (m.sex == BiologicalSex.MALE) {
                495f / (1.0324f - 0.19077f * log10(m.waistCm - m.neckCm) + 0.15456f * log10(height)) - 450f
            } else if (m.hipCm != null) {
                495f / (1.29579f - 0.35004f * log10(m.waistCm + m.hipCm - m.neckCm) + 0.22100f * log10(height)) - 450f
            } else {
                estimateBodyFatBMI(bmi, age, m.sex)
            }
        }
        
        return estimateBodyFatBMI(bmi, age, m.sex)
    }

    private fun estimateBodyFatBMI(bmi: Float, age: Int, sex: BiologicalSex): Float {
        val sexFactor = if (sex == BiologicalSex.MALE) 1 else 0
        return (1.20f * bmi) + (0.23f * age) - (10.8f * sexFactor) - 5.4f
    }

    fun getBodyFatCategory(fat: Float, sex: BiologicalSex): String {
        return if (sex == BiologicalSex.MALE) {
            when {
                fat < 6 -> "Lean"
                fat < 14 -> "Athletic"
                fat < 18 -> "Average"
                fat < 25 -> "High"
                else -> "Obese"
            }
        } else {
            when {
                fat < 14 -> "Lean"
                fat < 21 -> "Athletic"
                fat < 25 -> "Average"
                fat < 32 -> "High"
                else -> "Obese"
            }
        }
    }
}

class BodyViewModelFactory(
    private val dao: BodyMetricsDao,
    private val appContext: Context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BodyViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return BodyViewModel(dao, appContext) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
