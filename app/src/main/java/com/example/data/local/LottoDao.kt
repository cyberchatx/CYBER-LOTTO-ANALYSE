package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LottoDao {

    @Query("SELECT * FROM draws ORDER BY drawDate DESC")
    fun observeAllDraws(): Flow<List<DrawEntity>>

    @Query("SELECT * FROM draws WHERE lotteryType = :lotteryType ORDER BY drawDate DESC")
    suspend fun getDrawsForLottery(lotteryType: String): List<DrawEntity>

    @Query("SELECT COUNT(*) FROM draws WHERE lotteryType = :lotteryType")
    suspend fun countDrawsForLottery(lotteryType: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDraws(draws: List<DrawEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDraw(draw: DrawEntity)

    @Query("DELETE FROM draws WHERE id = :id")
    suspend fun deleteDrawById(id: String)

    @Query("SELECT * FROM suggestion_batches ORDER BY createdAtMillis DESC")
    fun observeAllSuggestionBatches(): Flow<List<SuggestionBatchEntity>>

    @Query("SELECT * FROM suggestion_batches WHERE lotteryType = :lotteryType AND status = 'PENDING' ORDER BY createdAtMillis DESC")
    suspend fun getPendingBatches(lotteryType: String): List<SuggestionBatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSuggestionBatch(batch: SuggestionBatchEntity)

    @Query("DELETE FROM suggestion_batches WHERE id = :id")
    suspend fun deleteSuggestionBatchById(id: String)

    @Query("SELECT * FROM model_runs ORDER BY createdAtMillis DESC")
    fun observeAllModelRuns(): Flow<List<ModelRunEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModelRun(run: ModelRunEntity)

    @Query("SELECT * FROM learning_logs ORDER BY createdAtMillis DESC")
    fun observeAllLearningLogs(): Flow<List<LearningLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLearningLog(entry: LearningLogEntity)
}
