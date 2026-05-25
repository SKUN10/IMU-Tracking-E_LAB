package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TrialDao {
    @Query("SELECT * FROM trials ORDER BY timestamp DESC")
    fun getAllTrials(): Flow<List<TrialEntity>>

    @Query("SELECT * FROM trials WHERE userId = :userId ORDER BY timestamp DESC")
    fun getTrialsByUser(userId: String): Flow<List<TrialEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrial(trial: TrialEntity): Long

    @Delete
    suspend fun deleteTrial(trial: TrialEntity)

    @Query("DELETE FROM trials")
    suspend fun clearAllTrials()
}
