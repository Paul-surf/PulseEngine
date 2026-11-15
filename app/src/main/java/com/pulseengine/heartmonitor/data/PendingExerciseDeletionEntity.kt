package com.pulseengine.heartmonitor.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pending_exercise_deletions")
data class PendingExerciseDeletionEntity(
    @PrimaryKey val syncId: String,
    val deletedAtMillis: Long
)
