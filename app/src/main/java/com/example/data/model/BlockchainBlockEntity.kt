package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blockchain_blocks")
data class BlockchainBlockEntity(
    @PrimaryKey val index: Long,
    val timestamp: Long,
    val logId: String,
    val previousHash: String,
    val hash: String,
    val dataHash: String,
    val nonce: Long,
    val proofOfWork: String,
    val isValidated: Boolean = true
)
