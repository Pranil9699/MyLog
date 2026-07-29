package com.example.data.repository

import com.example.data.blockchain.BlockchainManager
import com.example.data.blockchain.IntegrityVerificationResult
import com.example.data.dao.BlockchainDao
import com.example.data.dao.LogDao
import com.example.data.dao.UserDao
import com.example.data.model.BlockchainBlockEntity
import com.example.data.model.LogEntity
import com.example.data.model.UserEntity
import com.example.data.sync.FirebaseSyncManager
import com.example.data.sync.SyncStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LogRepository(
    private val logDao: LogDao,
    private val userDao: UserDao,
    private val blockchainDao: BlockchainDao,
    private val blockchainManager: BlockchainManager,
    val syncManager: FirebaseSyncManager,
    val geminiRepository: GeminiRepository = GeminiRepository()
) {

    val allBlockchainBlocks: Flow<List<BlockchainBlockEntity>> = blockchainDao.getAllBlocks()
    val totalBlocksCount: Flow<Int> = blockchainDao.getBlockCount()
    val syncStatus: StateFlow<SyncStatus> = syncManager.syncStatus

    fun getLogsForUser(userId: String): Flow<List<LogEntity>> = logDao.getLogsForUser(userId)

    fun getFavoriteLogsForUser(userId: String): Flow<List<LogEntity>> = logDao.getFavoriteLogsForUser(userId)

    fun searchLogsForUser(userId: String, query: String): Flow<List<LogEntity>> = logDao.searchLogsForUser(userId, query)

    fun getLogsByCategoryForUser(userId: String, category: String): Flow<List<LogEntity>> =
        logDao.getLogsByCategoryForUser(userId, category)

    fun getLogsByMoodForUser(userId: String, mood: String): Flow<List<LogEntity>> =
        logDao.getLogsByMoodForUser(userId, mood)

    suspend fun getLogById(id: String): LogEntity? = withContext(Dispatchers.IO) {
        logDao.getLogById(id)
    }

    suspend fun triggerFirebaseSync(userId: String): SyncStatus = withContext(Dispatchers.IO) {
        syncManager.syncAllWithFirebase(userId)
    }

    suspend fun saveLog(
        userId: String,
        id: String? = null,
        title: String,
        content: String,
        moodEmoji: String,
        moodLabel: String,
        category: String,
        isFavorite: Boolean = false
    ): LogEntity = withContext(Dispatchers.IO) {
        val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        val now = System.currentTimeMillis()
        val formattedDate = dateFormat.format(Date(now))

        val logId = id ?: java.util.UUID.randomUUID().toString()

        var tempLog = LogEntity(
            id = logId,
            userId = userId,
            title = title,
            content = content,
            moodEmoji = moodEmoji,
            moodLabel = moodLabel,
            category = category,
            timestamp = now,
            dateFormatted = formattedDate,
            isFavorite = isFavorite,
            isSynced = false,
            dataHash = ""
        )

        // Calculate cryptographic hash for data integrity
        val computedDataHash = blockchainManager.computeLogDataHash(tempLog)
        tempLog = tempLog.copy(dataHash = computedDataHash)

        // Save to Room DB locally
        logDao.insertLog(tempLog)

        // Anchor log in local blockchain ledger
        blockchainManager.createAndMineBlock(tempLog)

        // Push to Firebase Realtime Database
        val pushed = syncManager.pushSingleLog(userId, tempLog)
        if (pushed) {
            tempLog = tempLog.copy(isSynced = true)
        }

        tempLog
    }

    suspend fun toggleFavorite(userId: String, log: LogEntity) = withContext(Dispatchers.IO) {
        val updated = log.copy(isFavorite = !log.isFavorite)
        logDao.updateLog(updated)
        syncManager.pushSingleLog(userId, updated)
    }

    suspend fun deleteLog(userId: String, log: LogEntity) = withContext(Dispatchers.IO) {
        logDao.deleteLog(log)
        syncManager.deleteRemoteLog(userId, log.id)
    }

    suspend fun verifyBlockchainIntegrity(): IntegrityVerificationResult = withContext(Dispatchers.IO) {
        blockchainManager.verifyIntegrity()
    }

    // User Authentication Methods
    suspend fun registerUser(
        email: String,
        password: String,
        firstName: String,
        lastName: String
    ): UserEntity? = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val existing = userDao.getUserByEmail(cleanEmail)
        if (existing != null) return@withContext null // Email already exists

        val pwdHash = hashString(password)
        val newUser = UserEntity(
            email = cleanEmail,
            passwordHash = pwdHash,
            firstName = firstName.trim(),
            lastName = lastName.trim(),
            avatarUrl = "😊"
        )
        userDao.insertUser(newUser)
        newUser
    }

    suspend fun loginUser(email: String, password: String): UserEntity? = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val user = userDao.getUserByEmail(cleanEmail) ?: return@withContext null
        if (user.passwordHash == hashString(password)) {
            user
        } else {
            null
        }
    }

    suspend fun updateUserProfile(user: UserEntity) = withContext(Dispatchers.IO) {
        userDao.updateUser(user)
    }

    private fun hashString(input: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    // Gemini API Services
    suspend fun chatWithGemini(userMessage: String, userLogs: List<LogEntity>): String {
        return geminiRepository.chatWithGemini(userMessage, userLogs)
    }

    suspend fun generate5PointSentimentAnalysis(logs: List<LogEntity>, userName: String): List<String> {
        return geminiRepository.generate5PointSentimentAnalysis(logs, userName)
    }

    suspend fun generateAIReflection(logs: List<LogEntity>): String {
        return geminiRepository.generateAIReflection(logs)
    }

    suspend fun generateMoodPrompt(moodEmoji: String, moodLabel: String): String {
        return geminiRepository.generateMoodPrompt(moodEmoji, moodLabel)
    }

    suspend fun seedInitialSampleDataForUserIfEmpty(userId: String, userName: String) = withContext(Dispatchers.IO) {
        val currentLogs = logDao.getAllLogsSyncForUser(userId)
        if (currentLogs.isEmpty()) {
            saveLog(
                userId = userId,
                title = "Welcome to MyLog! 🚀",
                content = "Hello $userName! This is your personal offline-first daily journal. Your logs are stored safely on your device and backed up to Firebase Realtime Database.",
                moodEmoji = "🤩",
                moodLabel = "Excited",
                category = "General",
                isFavorite = true
            )
            saveLog(
                userId = userId,
                title = "Mindful Reflection & Productivity 🌿",
                content = "Reflecting on my goals for the week. Spending time writing down thoughts helps organize my mind and track my happiness trajectory.",
                moodEmoji = "😌",
                moodLabel = "Calm",
                category = "Personal",
                isFavorite = true
            )

            syncManager.syncAllWithFirebase(userId)
        }
    }
}
