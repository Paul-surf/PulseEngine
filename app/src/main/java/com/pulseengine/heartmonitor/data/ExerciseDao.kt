package com.pulseengine.heartmonitor.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY dateMillis DESC")
    fun getAllExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises ORDER BY dateMillis DESC")
    suspend fun getAllExercisesForExport(): List<ExerciseEntity>

    @Query("SELECT * FROM personal_records ORDER BY category ASC")
    fun getPersonalRecords(): Flow<List<PersonalRecordEntity>>

    @Query("DELETE FROM personal_records WHERE category = :category")
    suspend fun deletePersonalRecord(category: PersonalRecordCategory)

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun replacePersonalRecord(record: PersonalRecordEntity)

    @Query("SELECT * FROM exercises WHERE isFavorite = 1 ORDER BY favoriteOrder ASC")
    fun getFavoriteExercises(): Flow<List<ExerciseEntity>>

    @Insert
    suspend fun insertExercise(exercise: ExerciseEntity): Long

    @Query("SELECT * FROM exercises WHERE syncDirty = 1 ORDER BY syncUpdatedAtMillis ASC LIMIT :limit")
    suspend fun getDirtyExercises(limit: Int): List<ExerciseEntity>

    @Query("SELECT * FROM pending_exercise_deletions ORDER BY deletedAtMillis ASC LIMIT :limit")
    suspend fun getPendingDeletions(limit: Int): List<PendingExerciseDeletionEntity>

    @Query("UPDATE exercises SET syncDirty = 0 WHERE id = :id AND syncUpdatedAtMillis = :updatedAtMillis")
    suspend fun markExerciseSynced(id: Int, updatedAtMillis: Long)

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertPendingDeletion(deletion: PendingExerciseDeletionEntity)

    @Query("DELETE FROM pending_exercise_deletions WHERE syncId = :syncId")
    suspend fun removePendingDeletion(syncId: String)

    @Query("SELECT syncId FROM exercises WHERE id = :id")
    suspend fun getSyncId(id: Int): String?

    @Query("DELETE FROM exercises WHERE id = :id")
    suspend fun deleteExerciseRowById(id: Int)

    @Transaction
    suspend fun deleteExerciseById(id: Int) {
        val syncId = getSyncId(id) ?: return
        insertPendingDeletion(PendingExerciseDeletionEntity(syncId, System.currentTimeMillis()))
        deleteExerciseRowById(id)
    }

    @Query("UPDATE exercises SET name = :name, effort = :effort, exerciseType = :type, syncDirty = 1, syncUpdatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun updateExerciseDetails(id: Int, name: String, effort: Int, type: ExerciseType, updatedAtMillis: Long)

    @Query("UPDATE exercises SET isFavorite = :isFavorite, syncDirty = 1, syncUpdatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun updateFavoriteStatus(id: Int, isFavorite: Boolean, updatedAtMillis: Long)

    @Query("UPDATE exercises SET favoriteOrder = :order, syncDirty = 1, syncUpdatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun updateFavoriteOrder(id: Int, order: Int, updatedAtMillis: Long)

    @Query("SELECT MAX(favoriteOrder) FROM exercises WHERE isFavorite = 1")
    suspend fun getMaxFavoriteOrder(): Int?
}
