package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.LogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LogDao {
    @Query("SELECT * FROM logs WHERE userId = :userId ORDER BY timestamp DESC")
    fun getLogsForUser(userId: String): Flow<List<LogEntity>>

    @Query("SELECT * FROM logs WHERE userId = :userId AND isFavorite = 1 ORDER BY timestamp DESC")
    fun getFavoriteLogsForUser(userId: String): Flow<List<LogEntity>>

    @Query("SELECT * FROM logs WHERE userId = :userId AND category = :category ORDER BY timestamp DESC")
    fun getLogsByCategoryForUser(userId: String, category: String): Flow<List<LogEntity>>

    @Query("SELECT * FROM logs WHERE userId = :userId AND moodEmoji = :mood ORDER BY timestamp DESC")
    fun getLogsByMoodForUser(userId: String, mood: String): Flow<List<LogEntity>>

    @Query("SELECT * FROM logs WHERE id = :id")
    suspend fun getLogById(id: String): LogEntity?

    @Query("SELECT * FROM logs WHERE userId = :userId AND (title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%') ORDER BY timestamp DESC")
    fun searchLogsForUser(userId: String, query: String): Flow<List<LogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: LogEntity)

    @Update
    suspend fun updateLog(log: LogEntity)

    @Delete
    suspend fun deleteLog(log: LogEntity)

    @Query("DELETE FROM logs WHERE id = :id")
    suspend fun deleteLogById(id: String)

    @Query("SELECT COUNT(*) FROM logs WHERE userId = :userId")
    fun getLogCountForUser(userId: String): Flow<Int>

    @Query("SELECT * FROM logs WHERE userId = :userId")
    suspend fun getAllLogsSyncForUser(userId: String): List<LogEntity>

    @Query("SELECT * FROM logs")
    suspend fun getAllLogsSync(): List<LogEntity>
}
