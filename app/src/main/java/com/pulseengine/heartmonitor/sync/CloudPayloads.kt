package com.pulseengine.heartmonitor.sync

import com.pulseengine.heartmonitor.data.BodyMetricsEntity
import com.pulseengine.heartmonitor.data.DiveSplitRecord
import com.pulseengine.heartmonitor.data.ExerciseEntity
import org.json.JSONArray
import org.json.JSONObject

object CloudPayloads {
    fun sessions(exercises: List<ExerciseEntity>): String = JSONObject()
        .put("sessions", JSONArray().apply { exercises.forEach { put(session(it)) } })
        .toString()

    fun session(exercise: ExerciseEntity): JSONObject = JSONObject().apply {
        put("syncId", exercise.syncId)
        put("name", exercise.name)
        put("dateMillis", exercise.dateMillis)
        put("durationSeconds", exercise.durationSeconds)
        put("avgHr", exercise.avgHr)
        put("effort", exercise.effort)
        put("hrData", exercise.hrData.toJsonArray())
        put("spo2Data", exercise.spo2Data.toJsonArray())
        put("recoveryHrData", exercise.recoveryHrData.toJsonArray())
        put("recoverySpo2Data", exercise.recoverySpo2Data.toJsonArray())
        put("recoveryDurationSeconds", exercise.recoveryDurationSeconds)
        put("breathUpHrData", exercise.breathUpHrData.toJsonArray())
        put("breathUpSpo2Data", exercise.breathUpSpo2Data.toJsonArray())
        put("apneaTableBreathHoldSplitsSeconds", exercise.apneaTableBreathHoldSplitsSeconds.toLongJsonArray())
        put("exerciseType", exercise.exerciseType.name)
        put("isFavorite", exercise.isFavorite)
        put("favoriteOrder", exercise.favoriteOrder)
        put("breathUpDurationSeconds", exercise.breathUpDurationSeconds)
        put("actualBreathHoldSeconds", exercise.actualBreathHoldSeconds)
        put("sessionStartTimestamp", exercise.sessionStartTimestamp)
        put("sessionEndTimestamp", exercise.sessionEndTimestamp)
        put("diveLengthMeters", exercise.diveLengthMeters)
        put("estimatedDiveLengthMeters", exercise.estimatedDiveLengthMeters)
        put("divePoolLengthMeters", exercise.divePoolLengthMeters)
        put("diveSplits", exercise.diveSplits.toDiveSplitJsonArray())
        put("updatedAtMillis", exercise.syncUpdatedAtMillis)
    }

    fun profile(metrics: BodyMetricsEntity): String = JSONObject().apply {
        putNullable("age", metrics.age)
        putNullable("heightCm", metrics.heightCm)
        putNullable("weightKg", metrics.weightKg)
        put("sex", metrics.sex.name)
        putNullable("lastSyncTimeMillis", metrics.lastSyncTimeMillis)
        putNullable("waistCm", metrics.waistCm)
        putNullable("neckCm", metrics.neckCm)
        putNullable("hipCm", metrics.hipCm)
        putNullable("chestCm", metrics.chestCm)
        putNullable("armCm", metrics.armCm)
        putNullable("thighCm", metrics.thighCm)
        put("useImperial", metrics.useImperial)
        put("updatedAtMillis", metrics.syncUpdatedAtMillis)
    }.toString()

    private fun List<Int>.toJsonArray() = JSONArray().also { array -> forEach(array::put) }

    private fun List<Long>.toLongJsonArray() = JSONArray().also { array -> forEach(array::put) }

    private fun List<DiveSplitRecord>.toDiveSplitJsonArray() = JSONArray().also { array ->
        forEach { split ->
            array.put(JSONObject().apply {
                put("swimDurationMillis", split.swimDurationMillis)
                put("wallRotationMillis", split.wallRotationMillis ?: JSONObject.NULL)
                put("endedAtWallTouch", split.endedAtWallTouch)
            })
        }
    }

    private fun JSONObject.putNullable(key: String, value: Any?) {
        put(key, value ?: JSONObject.NULL)
    }
}
