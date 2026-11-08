package com.pulseengine.heartmonitor.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY dateMillis DESC")
    fun getAllExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE isFavorite = 1 ORDER BY favoriteOrder ASC")
    fun getFavoriteExercises(): Flow<List<ExerciseEntity>>

    @Insert
    suspend fun insertExercise(exercise: ExerciseEntity)

    @Query("DELETE FROM exercises WHERE id = :id")
    suspend fun deleteExerciseById(id: Int)

    @Query("UPDATE exercises SET name = :name, effort = :effort, exerciseType = :type WHERE id = :id")
    suspend fun updateExerciseDetails(id: Int, name: String, effort: Int, type: ExerciseType)

    @Query("UPDATE exercises SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavoriteStatus(id: Int, isFavorite: Boolean)

    @Query("UPDATE exercises SET favoriteOrder = :order WHERE id = :id")
    suspend fun updateFavoriteOrder(id: Int, order: Int)

    @Query("SELECT MAX(favoriteOrder) FROM exercises WHERE isFavorite = 1")
    suspend fun getMaxFavoriteOrder(): Int?
}
