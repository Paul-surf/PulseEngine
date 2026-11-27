package com.pulseengine.heartmonitor.data

import org.json.JSONArray
import org.json.JSONObject

enum class ExportFormat(val mimeType: String, val extension: String) {
    CSV("text/csv", "csv"),
    JSON("application/json", "json")
}

object DataExport {
    fun toJson(exercises: List<ExerciseEntity>, bodyMetrics: BodyMetricsEntity?): String {
        val root = JSONObject()
        root.put("formatVersion", 1)
        root.put("exercises", JSONArray().apply {
            exercises.forEach { exercise ->
                put(JSONObject().apply {
                    put("id", exercise.id)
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
                })
            }
        })
        root.put("bodyMetrics", bodyMetrics?.toJson() ?: JSONObject.NULL)
        return root.toString(2)
    }

    fun toCsv(exercises: List<ExerciseEntity>, bodyMetrics: BodyMetricsEntity?): String {
        val columns = listOf(
            "recordType", "id", "name", "dateMillis", "durationSeconds", "avgHr", "effort",
            "hrData", "spo2Data", "recoveryHrData", "recoverySpo2Data", "recoveryDurationSeconds", "breathUpHrData", "breathUpSpo2Data", "exerciseType", "isFavorite", "favoriteOrder",
            "breathUpDurationSeconds", "actualBreathHoldSeconds", "sessionStartTimestamp", "sessionEndTimestamp",
            "diveLengthMeters", "estimatedDiveLengthMeters", "divePoolLengthMeters", "diveSplits", "apneaTableBreathHoldSplitsSeconds",
            "age", "heightCm", "weightKg", "sex", "lastSyncTimeMillis", "waistCm", "neckCm",
            "hipCm", "chestCm", "armCm", "thighCm", "useImperial"
        )
        val rows = mutableListOf(columns.joinToString(","))
        exercises.forEach { exercise ->
            rows += listOf(
                "exercise", exercise.id, exercise.name, exercise.dateMillis, exercise.durationSeconds,
                exercise.avgHr, exercise.effort, exercise.hrData.toJsonArray(), exercise.spo2Data.toJsonArray(),
                exercise.recoveryHrData.toJsonArray(), exercise.recoverySpo2Data.toJsonArray(), exercise.recoveryDurationSeconds,
                exercise.breathUpHrData.toJsonArray(), exercise.breathUpSpo2Data.toJsonArray(),
                exercise.exerciseType.name, exercise.isFavorite, exercise.favoriteOrder,
                exercise.breathUpDurationSeconds, exercise.actualBreathHoldSeconds,
                exercise.sessionStartTimestamp, exercise.sessionEndTimestamp,
                exercise.diveLengthMeters, exercise.estimatedDiveLengthMeters, exercise.divePoolLengthMeters, exercise.diveSplits.toDiveSplitJsonArray(),
                exercise.apneaTableBreathHoldSplitsSeconds.joinToString(";"),
                "", "", "", "", "", "", "", "", "", "", "", ""
            ).joinToString(",") { it.toString().csvEscape() }
        }
        bodyMetrics?.let { metrics ->
            rows += (listOf("bodyMetrics", metrics.id) + List(21) { "" } + listOf(
                metrics.age, metrics.heightCm, metrics.weightKg, metrics.sex.name, metrics.lastSyncTimeMillis,
                metrics.waistCm, metrics.neckCm, metrics.hipCm, metrics.chestCm, metrics.armCm,
                metrics.thighCm, metrics.useImperial
            )).joinToString(",") { it.toString().csvEscape() }
        }
        return rows.joinToString("\r\n")
    }

    private fun BodyMetricsEntity.toJson() = JSONObject().apply {
        put("id", id)
        putNullable("age", age)
        putNullable("heightCm", heightCm)
        putNullable("weightKg", weightKg)
        put("sex", sex.name)
        putNullable("lastSyncTimeMillis", lastSyncTimeMillis)
        putNullable("waistCm", waistCm)
        putNullable("neckCm", neckCm)
        putNullable("hipCm", hipCm)
        putNullable("chestCm", chestCm)
        putNullable("armCm", armCm)
        putNullable("thighCm", thighCm)
        put("useImperial", useImperial)
    }

    private fun JSONObject.putNullable(key: String, value: Any?) {
        put(key, value ?: JSONObject.NULL)
    }

    private fun List<Int>.toJsonArray() = JSONArray().also { array -> forEach(array::put) }

    private fun List<Long>.toLongJsonArray() = JSONArray().also { array -> forEach(array::put) }

    private fun List<DiveSplitRecord>.toDiveSplitJsonArray() = JSONArray().also { array ->
        forEach { split ->
            array.put(JSONObject().apply {
                put("swimDurationMillis", split.swimDurationMillis)
                putNullable("wallRotationMillis", split.wallRotationMillis)
                put("endedAtWallTouch", split.endedAtWallTouch)
            })
        }
    }

    private fun String.csvEscape(): String = "\"${replace("\"", "\"\"")}\""
}
