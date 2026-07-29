package com.example.data.blockchain

import com.example.data.dao.BlockchainDao
import com.example.data.dao.LogDao
import com.example.data.model.BlockchainBlockEntity
import com.example.data.model.LogEntity
import java.security.MessageDigest
import java.util.Locale

data class IntegrityVerificationResult(
    val isChainValid: Boolean,
    val totalBlocks: Int,
    val totalLogs: Int,
    val tamperedLogIds: List<String> = emptyList(),
    val invalidBlockIndices: List<Long> = emptyList(),
    val verificationTimestamp: Long = System.currentTimeMillis()
)

class BlockchainManager(
    private val blockchainDao: BlockchainDao,
    private val logDao: LogDao
) {

    /**
     * Calculates SHA-256 hash for any string input
     */
    fun calculateSHA256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Compute log content data hash
     */
    fun computeLogDataHash(log: LogEntity): String {
        val rawData = "${log.id}:${log.title}:${log.content}:${log.moodEmoji}:${log.category}:${log.timestamp}"
        return calculateSHA256(rawData)
    }

    /**
     * Mine a block for a given log using proof of work
     */
    suspend fun createAndMineBlock(log: LogEntity): BlockchainBlockEntity {
        val dataHash = computeLogDataHash(log)
        val latestBlock = blockchainDao.getLatestBlock()

        val nextIndex: Long
        val previousHash: String

        if (latestBlock == null) {
            // Create Genesis Block if no block exists
            val genesisTime = System.currentTimeMillis()
            val genesisPrevHash = "0".repeat(64)
            val genesisDataHash = calculateSHA256("GENESIS_BLOCK_MYLOG_INIT")
            val (genesisNonce, genesisHash) = mineProofOfWork(0, genesisPrevHash, genesisDataHash, genesisTime)

            val genesisBlock = BlockchainBlockEntity(
                index = 0,
                timestamp = genesisTime,
                logId = "GENESIS",
                previousHash = genesisPrevHash,
                hash = genesisHash,
                dataHash = genesisDataHash,
                nonce = genesisNonce,
                proofOfWork = "00_DIFFICULTY_MET",
                isValidated = true
            )
            blockchainDao.insertBlock(genesisBlock)

            nextIndex = 1
            previousHash = genesisHash
        } else {
            nextIndex = latestBlock.index + 1
            previousHash = latestBlock.hash
        }

        val currentTime = System.currentTimeMillis()
        val (nonce, blockHash) = mineProofOfWork(nextIndex, previousHash, dataHash, currentTime)

        val newBlock = BlockchainBlockEntity(
            index = nextIndex,
            timestamp = currentTime,
            logId = log.id,
            previousHash = previousHash,
            hash = blockHash,
            dataHash = dataHash,
            nonce = nonce,
            proofOfWork = "00_DIFFICULTY_MET",
            isValidated = true
        )

        blockchainDao.insertBlock(newBlock)
        return newBlock
    }

    /**
     * Proof-Of-Work mining loop searching for hash prefix "00"
     */
    private fun mineProofOfWork(
        index: Long,
        previousHash: String,
        dataHash: String,
        timestamp: Long
    ): Pair<Long, String> {
        var nonce = 0L
        var hash = ""
        val targetPrefix = "00" // Adjustable difficulty

        while (true) {
            val input = "$index:$previousHash:$dataHash:$timestamp:$nonce"
            hash = calculateSHA256(input)
            if (hash.startsWith(targetPrefix)) {
                break
            }
            nonce++
            // Circuit breaker to prevent infinite loops in edge cases
            if (nonce > 500000) break
        }
        return Pair(nonce, hash)
    }

    /**
     * Perform full audit and verify integrity of entire blockchain and Room DB log content
     */
    suspend fun verifyIntegrity(): IntegrityVerificationResult {
        val blocks = blockchainDao.getAllBlocksSync()
        val logs = logDao.getAllLogsSync().associateBy { it.id }

        if (blocks.isEmpty()) {
            return IntegrityVerificationResult(
                isChainValid = true,
                totalBlocks = 0,
                totalLogs = logs.size
            )
        }

        val tamperedLogIds = mutableListOf<String>()
        val invalidBlockIndices = mutableListOf<Long>()
        var isChainValid = true

        for (i in blocks.indices) {
            val currentBlock = blocks[i]

            // 1. Verify previous block hash link
            if (i > 0) {
                val previousBlock = blocks[i - 1]
                if (currentBlock.previousHash != previousBlock.hash) {
                    isChainValid = false
                    invalidBlockIndices.add(currentBlock.index)
                }
            }

            // 2. Verify block hash calculation
            val recalculatedHash = calculateSHA256(
                "${currentBlock.index}:${currentBlock.previousHash}:${currentBlock.dataHash}:${currentBlock.timestamp}:${currentBlock.nonce}"
            )
            if (recalculatedHash != currentBlock.hash) {
                isChainValid = false
                invalidBlockIndices.add(currentBlock.index)
            }

            // 3. Verify Log Data Integrity matching current log content
            if (currentBlock.logId != "GENESIS") {
                val matchingLog = logs[currentBlock.logId]
                if (matchingLog == null) {
                    // Log missing or deleted without chain update
                    isChainValid = false
                    tamperedLogIds.add(currentBlock.logId)
                } else {
                    val recalculatedDataHash = computeLogDataHash(matchingLog)
                    if (recalculatedDataHash != currentBlock.dataHash) {
                        // Log content tampered in local DB!
                        isChainValid = false
                        tamperedLogIds.add(currentBlock.logId)
                    }
                }
            }
        }

        return IntegrityVerificationResult(
            isChainValid = isChainValid && tamperedLogIds.isEmpty() && invalidBlockIndices.isEmpty(),
            totalBlocks = blocks.size,
            totalLogs = logs.size,
            tamperedLogIds = tamperedLogIds,
            invalidBlockIndices = invalidBlockIndices
        )
    }
}
