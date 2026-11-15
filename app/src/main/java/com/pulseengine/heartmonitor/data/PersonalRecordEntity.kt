package com.pulseengine.heartmonitor.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlin.math.floor
import kotlin.math.roundToInt

enum class PersonalRecordCategory(val title: String, val unitLabel: String) {
    STA("STA", "time"),
    DNF("DNF", "distance"),
    DYN("DYN", "distance"),
    DYNB("DYNB", "distance"),
    CO2("CO₂ Table", "rounds"),
    O2("O₂ Table", "rounds")
}

@Entity(
    tableName = "personal_records",
    indices = [Index(value = ["category"], unique = true)]
)
data class PersonalRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val category: PersonalRecordCategory,
    /** Seconds for STA, meters for dynamic dives, or completed rounds for tables. */
    val value: Long,
    val recordedAtMillis: Long,
    /** Links to a saved session when this PR was sourced from an in-app exercise. */
    val exerciseId: Int? = null,
    val notes: String = "",
    val diveTimeSeconds: Long? = null
)

class PersonalRecordCategoryConverter {
    @androidx.room.TypeConverter
    fun fromCategory(category: PersonalRecordCategory): String = category.name

    @androidx.room.TypeConverter
    fun toCategory(value: String): PersonalRecordCategory = try {
        PersonalRecordCategory.valueOf(value)
    } catch (_: IllegalArgumentException) {
        PersonalRecordCategory.STA
    }
}

object PersonalRecordRules {
    data class DivePerformance(
        val averageSplitSeconds: Double,
        val averageSpeedMetersPerSecond: Double,
        val averageWallRotationSeconds: Double,
        val poolLengthMeters: Int
    ) {
        val average25mSplitSeconds: Double
            get() = averageSplitSeconds

        val totalAverageSpeedMetersPerSecond: Double
            get() = poolLengthMeters / (averageSplitSeconds + averageWallRotationSeconds)
    }

    fun valueFromSession(category: PersonalRecordCategory, exercise: ExerciseEntity): Long? {
        return valueFromSession(
            category = category,
            exerciseType = exercise.exerciseType,
            durationSeconds = exercise.durationSeconds,
            actualBreathHoldSeconds = exercise.actualBreathHoldSeconds,
            diveLengthMeters = exercise.diveLengthMeters,
            breathHoldSplits = exercise.apneaTableBreathHoldSplitsSeconds
        )
    }

    fun valueFromSession(
        category: PersonalRecordCategory,
        exerciseType: ExerciseType,
        durationSeconds: Long,
        actualBreathHoldSeconds: Long,
        diveLengthMeters: Int,
        breathHoldSplits: List<Long>
    ): Long? {
        val value = when (category) {
            PersonalRecordCategory.STA -> if (exerciseType == ExerciseType.STA) {
                actualBreathHoldSeconds.takeIf { it > 0L }
            } else null
            PersonalRecordCategory.DNF,
            PersonalRecordCategory.DYN,
            PersonalRecordCategory.DYNB -> if (exerciseType == ExerciseType.DIVE) {
                diveLengthMeters.toLong()
            } else null
            PersonalRecordCategory.CO2 -> if (exerciseType == ExerciseType.CO2) {
                breathHoldSplits.size.toLong()
            } else null
            PersonalRecordCategory.O2 -> if (exerciseType == ExerciseType.O2) {
                breathHoldSplits.size.toLong()
            } else null
        }
        return value?.takeIf { it > 0L }
    }

    fun formatValue(category: PersonalRecordCategory, value: Long): String = when (category) {
        PersonalRecordCategory.STA -> {
            val minutes = value / 60L
            val seconds = value % 60L
            when {
                minutes > 0 && seconds > 0 -> "$minutes ${if (minutes == 1L) "minute" else "minutes"} $seconds ${if (seconds == 1L) "second" else "seconds"}"
                minutes > 0 -> "$minutes ${if (minutes == 1L) "minute" else "minutes"}"
                else -> "$seconds ${if (seconds == 1L) "second" else "seconds"}"
            }
        }
        PersonalRecordCategory.DNF,
        PersonalRecordCategory.DYN,
        PersonalRecordCategory.DYNB -> "$value m"
        PersonalRecordCategory.CO2,
        PersonalRecordCategory.O2 -> "$value ${if (value == 1L) "round" else "rounds"}"
    }

    fun formatDurationSeconds(value: Long): String {
        val minutes = value.coerceAtLeast(0L) / 60L
        val seconds = value.coerceAtLeast(0L) % 60L
        return when {
            minutes > 0L && seconds > 0L -> "$minutes:${seconds.toString().padStart(2, '0')}"
            minutes > 0L -> "$minutes:00"
            else -> "0:${seconds.toString().padStart(2, '0')}"
        }
    }

    fun parseStaTimeSeconds(input: String): Long? {
        val value = input.trim()
        if (value.isEmpty()) return null
        val parts = value.split(':')
        val seconds = when (parts.size) {
            1 -> parts[0].toLongOrNull()
            2 -> {
                val minutes = parts[0].toLongOrNull() ?: return null
                val remainder = parts[1].toLongOrNull() ?: return null
                if (remainder !in 0L..59L) return null
                minutes * 60L + remainder
            }
            else -> null
        }
        return seconds?.takeIf { it > 0L }
    }

    fun lowestSensorValue(values: List<Int>): Int? = values.filter { it > 0 }.minOrNull()

    fun divePerformance(splits: List<DiveSplitRecord>, poolLengthMeters: Int = 25): DivePerformance? {
        val poolLength = poolLengthMeters.takeIf { it == 25 || it == 50 } ?: 25
        val completedSplits = splits.filter { it.endedAtWallTouch }
        val averageSplitSeconds = completedSplits
            .takeIf { it.isNotEmpty() }
            ?.map { it.swimDurationMillis / 1000.0 }
            ?.average()
            ?.takeIf { it > 0.0 }
            ?: return null
        return DivePerformance(
            averageSplitSeconds = averageSplitSeconds,
            averageSpeedMetersPerSecond = poolLength / averageSplitSeconds,
            averageWallRotationSeconds = completedSplits
                .mapNotNull { it.wallRotationMillis }
                .takeIf { it.isNotEmpty() }
                ?.map { it / 1000.0 }
                ?.average()
                ?: 0.0,
            poolLengthMeters = poolLength
        )
    }

    /**
     * Estimates distance from swim pace and wall rotations. The initial push-off and
     * the final wall touch do not add rotation time; only turns between lengths do.
     */
    fun estimateDiveDistanceMeters(elapsedMillis: Long, splits: List<DiveSplitRecord>, poolLengthMeters: Int = 25): Int {
        val performance = divePerformance(splits, poolLengthMeters) ?: return 0
        val elapsedSeconds = elapsedMillis.coerceAtLeast(0L) / 1000.0
        val splitSeconds = performance.averageSplitSeconds
        val rotationSeconds = performance.averageWallRotationSeconds
        if (elapsedSeconds <= 0.0 || splitSeconds <= 0.0) return 0

        val estimatedMeters = if (elapsedSeconds <= splitSeconds) {
            // The first length starts immediately, without a wall rotation.
            elapsedSeconds / splitSeconds * performance.poolLengthMeters
        } else {
            val afterFirstLength = elapsedSeconds - splitSeconds
            val timePerFollowingLength = splitSeconds + rotationSeconds
            val completedFollowingLengths = floor(afterFirstLength / timePerFollowingLength)
            val timeIntoNextLength = afterFirstLength % timePerFollowingLength
            val swimSecondsIntoNextLength = (timeIntoNextLength - rotationSeconds)
                .coerceIn(0.0, splitSeconds)

            performance.poolLengthMeters + completedFollowingLengths * performance.poolLengthMeters +
                (swimSecondsIntoNextLength / splitSeconds * performance.poolLengthMeters)
        }
        return estimatedMeters.roundToInt().coerceAtLeast(0)
    }
}
