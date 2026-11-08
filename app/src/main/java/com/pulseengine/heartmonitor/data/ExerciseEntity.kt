package com.pulseengine.heartmonitor.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters

enum class ExerciseType {
    STANDARD, SLEEP, STA
}

class ExerciseTypeConverter {
    @TypeConverter
    fun fromString(value: String): ExerciseType {
        return try {
            ExerciseType.valueOf(value)
        } catch (e: IllegalArgumentException) {
            ExerciseType.STANDARD
        }
    }

    @TypeConverter
    fun toString(type: ExerciseType): String {
        return type.name
    }
}

@Entity(tableName = "exercises")
@TypeConverters(ExerciseTypeConverter::class)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val dateMillis: Long,
    val durationSeconds: Long,
    val avgHr: Int,
    val effort: Int,
    val hrData: List<Int> = emptyList(),
    val spo2Data: List<Int> = emptyList(),
    val exerciseType: ExerciseType = ExerciseType.STANDARD,
    val isFavorite: Boolean = false,
    val favoriteOrder: Int = 0,
    
    // STA Metadata
    val breathUpDurationSeconds: Long = 0,
    val actualBreathHoldSeconds: Long = 0,
    val sessionStartTimestamp: Long = 0,
    val sessionEndTimestamp: Long = 0
)
