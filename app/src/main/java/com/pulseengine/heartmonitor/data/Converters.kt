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
    fun fromLongSecondsList(value: List<Long>?): String = value.orEmpty().joinToString(",")

    @TypeConverter
    fun toLongSecondsList(value: String?): List<Long> {
        if (value.isNullOrEmpty()) return emptyList()
        return value.split(",").mapNotNull { it.toLongOrNull()?.takeIf { seconds -> seconds >= 0L } }
    }

    @TypeConverter
    fun fromDiveSplitList(value: List<DiveSplitRecord>?): String = value.orEmpty().joinToString(";") { split ->
        "${split.swimDurationMillis},${split.wallRotationMillis ?: -1L},${if (split.endedAtWallTouch) 1 else 0}"
    }

    @TypeConverter
    fun toDiveSplitList(value: String?): List<DiveSplitRecord> {
        if (value.isNullOrBlank()) return emptyList()
        return value.split(';').mapNotNull { encoded ->
            val parts = encoded.split(',')
            val duration = parts.getOrNull(0)?.toLongOrNull()?.takeIf { it >= 0L } ?: return@mapNotNull null
            val rotation = parts.getOrNull(1)?.toLongOrNull()?.takeIf { it >= 0L }
            val endedAtWallTouch = parts.getOrNull(2)?.toIntOrNull()?.let { it != 0 } ?: return@mapNotNull null
            DiveSplitRecord(duration, rotation, endedAtWallTouch)
        }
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
