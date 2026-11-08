package com.pulseengine.heartmonitor.data

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromIntList(value: List<Int>?): String {
        return value?.joinToString(",") ?: ""
    }

    @TypeConverter
    fun toIntList(value: String?): List<Int> {
        if (value.isNullOrEmpty()) return emptyList()
        return value.split(",").mapNotNull { it.toIntOrNull() }
    }

    @TypeConverter
    fun fromSex(value: BiologicalSex): String = value.name

    @TypeConverter
    fun toSex(value: String): BiologicalSex = try {
        BiologicalSex.valueOf(value)
    } catch (e: Exception) {
        BiologicalSex.UNDISCLOSED
    }

    @TypeConverter
    fun fromExerciseType(value: ExerciseType): String = value.name

    @TypeConverter
    fun toExerciseType(value: String): ExerciseType = try {
        ExerciseType.valueOf(value)
    } catch (e: Exception) {
        ExerciseType.STANDARD
    }
}
