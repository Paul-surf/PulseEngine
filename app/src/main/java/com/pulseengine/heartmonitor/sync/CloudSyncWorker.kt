package com.pulseengine.heartmonitor.sync

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pulseengine.heartmonitor.data.AppDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class CloudSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!CloudAuthStore.isConfigured()) return@withContext Result.failure()
        val token = try {
            CloudAuthManager.freshAccessToken(applicationContext)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return@withContext Result.retry()
        } ?: return@withContext Result.failure()
        val database = AppDatabase.getDatabase(applicationContext)
        val exerciseDao = database.exerciseDao()
        val bodyMetricsDao = database.bodyMetricsDao()

        try {
            for (exercise in exerciseDao.getDirtyExercises(limit = 20)) {
                CloudApi.put(
                    "/api/v1/sessions",
                    CloudPayloads.sessions(listOf(exercise)),
                    token
                )
                exerciseDao.markExerciseSynced(exercise.id, exercise.syncUpdatedAtMillis)
            }

            bodyMetricsDao.getDirtyBodyMetrics()?.let { metrics ->
                CloudApi.put("/api/v1/profile", CloudPayloads.profile(metrics), token)
                bodyMetricsDao.markBodyMetricsSynced(metrics.syncUpdatedAtMillis)
            }

            for (deletion in exerciseDao.getPendingDeletions(limit = 100)) {
                CloudApi.delete("/api/v1/sessions/${Uri.encode(deletion.syncId)}", token)
                exerciseDao.removePendingDeletion(deletion.syncId)
            }
            Result.success()
        } catch (error: CloudApiException) {
            if (error.statusCode == 429 || error.statusCode >= 500) Result.retry() else Result.failure()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

private class CloudApiException(val statusCode: Int) : Exception("Cloud API returned $statusCode")

private object CloudApi {
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    fun put(path: String, body: String, accessToken: String) {
        request("PUT", path, body, accessToken)
    }

    fun delete(path: String, accessToken: String) {
        request("DELETE", path, null, accessToken)
    }

    private fun request(method: String, path: String, body: String?, accessToken: String) {
        val connection = (URL(CloudConfig.apiBaseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                val errorText = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val message = runCatching { JSONObject(errorText).optString("error") }.getOrNull().orEmpty()
                throw CloudApiException(statusCode).also {
                    if (message.isNotBlank()) it.addSuppressed(IllegalStateException(message))
                }
            }
            connection.inputStream?.close()
        } finally {
            connection.disconnect()
        }
    }
}
