package com.pulseengine.heartmonitor.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

enum class BiologicalSex {
    MALE, FEMALE, UNDISCLOSED
}

@Entity(tableName = "body_metrics")
data class BodyMetricsEntity(
    @PrimaryKey val id: Int = 0, // Single user profile for now
    @ColumnInfo(defaultValue = "0") val syncUpdatedAtMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "1") val syncDirty: Boolean = true,
    val age: Int? = null,
    val heightCm: Float? = null,
    val weightKg: Float? = null,
    val sex: BiologicalSex = BiologicalSex.UNDISCLOSED,
    val lastSyncTimeMillis: Long? = null,
    
    // Optional circumferences for enhanced estimation
    val waistCm: Float? = null,
    val neckCm: Float? = null,
    val hipCm: Float? = null,
    val chestCm: Float? = null,
    val armCm: Float? = null,
    val thighCm: Float? = null,
    
    val useImperial: Boolean = false
)

@Dao
interface BodyMetricsDao {
    @Query("SELECT * FROM body_metrics WHERE id = 0")
    fun getBodyMetrics(): Flow<BodyMetricsEntity?>

    @Query("SELECT * FROM body_metrics WHERE id = 0")
    suspend fun getBodyMetricsForExport(): BodyMetricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateBodyMetrics(metrics: BodyMetricsEntity)

    @Query("SELECT * FROM body_metrics WHERE id = 0 AND syncDirty = 1")
    suspend fun getDirtyBodyMetrics(): BodyMetricsEntity?

    @Query("UPDATE body_metrics SET syncDirty = 0 WHERE id = 0 AND syncUpdatedAtMillis = :updatedAtMillis")
    suspend fun markBodyMetricsSynced(updatedAtMillis: Long)
}
