package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.BlockchainBlockEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockchainDao {
    @Query("SELECT * FROM blockchain_blocks ORDER BY `index` ASC")
    fun getAllBlocks(): Flow<List<BlockchainBlockEntity>>

    @Query("SELECT * FROM blockchain_blocks ORDER BY `index` DESC LIMIT 1")
    suspend fun getLatestBlock(): BlockchainBlockEntity?

    @Query("SELECT * FROM blockchain_blocks WHERE logId = :logId LIMIT 1")
    suspend fun getBlockByLogId(logId: String): BlockchainBlockEntity?

    @Query("SELECT * FROM blockchain_blocks ORDER BY `index` ASC")
    suspend fun getAllBlocksSync(): List<BlockchainBlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlock(block: BlockchainBlockEntity)

    @Query("DELETE FROM blockchain_blocks")
    suspend fun clearAllBlocks()

    @Query("SELECT COUNT(*) FROM blockchain_blocks")
    fun getBlockCount(): Flow<Int>
}
