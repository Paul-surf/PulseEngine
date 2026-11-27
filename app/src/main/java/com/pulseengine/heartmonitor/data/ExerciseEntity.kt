package com.pulseengine.heartmonitor.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import androidx.room.TypeConverter
import androidx.room.TypeConverters

enum class ExerciseType {
    STANDARD, SLEEP, STA, CO2, O2, DIVE
}

data class DiveSplitRecord(
    val swimDurationMillis: Long,
    val wallRotationMillis: Long?,
    val endedAtWallTouch: Boolean
)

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
    @ColumnInfo(defaultValue = "''") val syncId: String = java.util.UUID.randomUUID().toString(),
    @ColumnInfo(defaultValue = "0") val syncUpdatedAtMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "1") val syncDirty: Boolean = true,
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
    val sessionEndTimestamp: Long = 0,
    @ColumnInfo(defaultValue = "0") val diveLengthMeters: Int = 0,
    @ColumnInfo(defaultValue = "0") val estimatedDiveLengthMeters: Int = 0,
    @ColumnInfo(defaultValue = "25") val divePoolLengthMeters: Int = 25,
    @ColumnInfo(defaultValue = "''") val diveSplits: List<DiveSplitRecord> = emptyList(),
    @ColumnInfo(defaultValue = "''") val recoveryHrData: List<Int> = emptyList(),
    @ColumnInfo(defaultValue = "''") val recoverySpo2Data: List<Int> = emptyList(),
    @ColumnInfo(defaultValue = "0") val recoveryDurationSeconds: Long = 0,
    @ColumnInfo(defaultValue = "''") val apneaTableBreathHoldSplitsSeconds: List<Long> = emptyList(),
    @ColumnInfo(defaultValue = "''") val breathUpHrData: List<Int> = emptyList(),
    @ColumnInfo(defaultValue = "''") val breathUpSpo2Data: List<Int> = emptyList()
)
