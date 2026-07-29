package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.blockchain.BlockchainManager
import com.example.data.blockchain.IntegrityVerificationResult
import com.example.data.database.AppDatabase
import com.example.data.model.BlockchainBlockEntity
import com.example.data.model.LogEntity
import com.example.data.model.UserEntity
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.ChatMessage
import com.example.data.repository.GeminiRepository
import com.example.data.repository.LogRepository
import com.example.data.sync.FirebaseSyncManager
import com.example.data.sync.SyncStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class UiEvent {
    object ShowConfetti : UiEvent()
    data class ShowSnackbar(val message: String) : UiEvent()
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val blockchainManager = BlockchainManager(database.blockchainDao(), database.logDao())
    val syncManager = FirebaseSyncManager(application, database.logDao())
    val repository = LogRepository(
        logDao = database.logDao(),
        userDao = database.userDao(),
        blockchainDao = database.blockchainDao(),
        blockchainManager = blockchainManager,
        syncManager = syncManager,
        geminiRepository = GeminiRepository()
    )
    val preferencesRepository = UserPreferencesRepository(application)

    // User Session State
    val isLoggedIn: StateFlow<Boolean> = preferencesRepository.isLoggedIn.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val currentUserId: StateFlow<String> = preferencesRepository.currentUserId.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    val userFirstName: StateFlow<String> = preferencesRepository.userFirstName.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "Alex"
    )

    val userLastName: StateFlow<String> = preferencesRepository.userLastName.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "Morgan"
    )

    val userEmail: StateFlow<String> = preferencesRepository.userEmail.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    val userAvatar: StateFlow<String> = preferencesRepository.userAvatar.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "😊"
    )

    val themeMode: StateFlow<ThemeMode> = preferencesRepository.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThemeMode.SYSTEM
    )

    // Sync state
    val syncStatus: StateFlow<SyncStatus> = repository.syncStatus

    // UI Events channel
    private val _uiEvent = MutableSharedFlow<UiEvent>()
    val uiEvent: SharedFlow<UiEvent> = _uiEvent.asSharedFlow()

    // Filters and Search
    val searchQuery = MutableStateFlow("")
    val selectedCategory = MutableStateFlow("All")
    val selectedMood = MutableStateFlow("All")
    val onlyFavorites = MutableStateFlow(false)

    // Multi-user User Logs Flow
    val userLogsFlow = currentUserId.flatMapLatest { userId ->
        if (userId.isNotBlank()) {
            repository.getLogsForUser(userId)
        } else {
            flowOf(emptyList())
        }
    }

    val logsFlow: StateFlow<List<LogEntity>> = combine(
        searchQuery,
        selectedCategory,
        selectedMood,
        onlyFavorites,
        userLogsFlow
    ) { query, category, mood, favs, userLogs ->
        userLogs.filter { log ->
            val matchesQuery = query.isBlank() ||
                    log.title.contains(query, ignoreCase = true) ||
                    log.content.contains(query, ignoreCase = true)
            val matchesCategory = category == "All" || log.category.equals(category, ignoreCase = true)
            val matchesMood = mood == "All" || log.moodEmoji == mood || log.moodLabel.equals(mood, ignoreCase = true)
            val matchesFav = !favs || log.isFavorite

            matchesQuery && matchesCategory && matchesMood && matchesFav
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val favoriteLogs: StateFlow<List<LogEntity>> = currentUserId.flatMapLatest { userId ->
        if (userId.isNotBlank()) {
            repository.getFavoriteLogsForUser(userId)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Active Dialog/Sheet State
    val showAddEditSheet = MutableStateFlow(false)
    val editingLog = MutableStateFlow<LogEntity?>(null)
    val selectedLogForDetail = MutableStateFlow<LogEntity?>(null)

    // AI Reflections & Prompt state
    private val _aiReflection = MutableStateFlow<String?>(null)
    val aiReflection: StateFlow<String?> = _aiReflection.asStateFlow()

    private val _isGeneratingReflection = MutableStateFlow(false)
    val isGeneratingReflection: StateFlow<Boolean> = _isGeneratingReflection.asStateFlow()

    private val _aiPromptSuggestion = MutableStateFlow<String?>(null)
    val aiPromptSuggestion: StateFlow<String?> = _aiPromptSuggestion.asStateFlow()

    private val _isGeneratingPrompt = MutableStateFlow(false)
    val isGeneratingPrompt: StateFlow<Boolean> = _isGeneratingPrompt.asStateFlow()

    private val _logSummaryResult = MutableStateFlow<String?>(null)
    val logSummaryResult: StateFlow<String?> = _logSummaryResult.asStateFlow()

    private val _isSummarizingLog = MutableStateFlow(false)
    val isSummarizingLog: StateFlow<Boolean> = _isSummarizingLog.asStateFlow()

    // 5-Point AI Sentiment Analysis State
    private val _ai5PointAnalysis = MutableStateFlow<List<String>>(emptyList())
    val ai5PointAnalysis: StateFlow<List<String>> = _ai5PointAnalysis.asStateFlow()

    private val _isAnalyzingSentiment = MutableStateFlow(false)
    val isAnalyzingSentiment: StateFlow<Boolean> = _isAnalyzingSentiment.asStateFlow()

    // Interactive AI Chat State
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage("ai", "Hello! I am your AI Assistant in MyLog. How can I help you reflect or process your thoughts today?")
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    init {
        viewModelScope.launch {
            currentUserId.collect { userId ->
                if (userId.isNotBlank()) {
                    repository.seedInitialSampleDataForUserIfEmpty(userId, userFirstName.value)
                    triggerFirebaseSync()
                    generate5PointSentimentAnalysis()
                }
            }
        }
    }

    // Authentication Actions
    fun loginUser(email: String, password: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val user = repository.loginUser(email, password)
            if (user != null) {
                preferencesRepository.saveUserSession(
                    userId = user.id,
                    email = user.email,
                    firstName = user.firstName,
                    lastName = user.lastName,
                    avatar = user.avatarUrl
                )
                onResult(true, null)
                _uiEvent.emit(UiEvent.ShowSnackbar("Welcome back, ${user.firstName}! 👋"))
            } else {
                onResult(false, "Invalid email or password.")
            }
        }
    }

    fun registerUser(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            val user = repository.registerUser(email, password, firstName, lastName)
            if (user != null) {
                preferencesRepository.saveUserSession(
                    userId = user.id,
                    email = user.email,
                    firstName = user.firstName,
                    lastName = user.lastName,
                    avatar = user.avatarUrl
                )
                onResult(true, null)
                _uiEvent.emit(UiEvent.ShowSnackbar("Account created! Welcome, ${user.firstName}! 🎉"))
            } else {
                onResult(false, "An account with this email already exists.")
            }
        }
    }

    fun updateUserProfile(firstName: String, lastName: String, avatar: String) {
        viewModelScope.launch {
            preferencesRepository.updateUserProfile(firstName, lastName, avatar)
            _uiEvent.emit(UiEvent.ShowSnackbar("Profile updated successfully!"))
            generate5PointSentimentAnalysis()
        }
    }

    fun logout() {
        viewModelScope.launch {
            preferencesRepository.logout()
            _chatMessages.value = listOf(
                ChatMessage("ai", "Hello! I am your AI Assistant in MyLog. How can I help you reflect or process your thoughts today?")
            )
            _uiEvent.emit(UiEvent.ShowSnackbar("Logged out successfully."))
        }
    }

    // Sync Actions
    fun triggerFirebaseSync() {
        viewModelScope.launch {
            val uId = currentUserId.value
            if (uId.isBlank()) return@launch
            val result = repository.triggerFirebaseSync(uId)
            when (result) {
                is SyncStatus.Synced -> {
                    _uiEvent.emit(UiEvent.ShowSnackbar("Synced with Firebase Realtime Database! ☁️"))
                }
                is SyncStatus.Offline -> {
                    _uiEvent.emit(UiEvent.ShowSnackbar("Saved on local device (Offline Mode). 📱"))
                }
                is SyncStatus.Error -> {
                    _uiEvent.emit(UiEvent.ShowSnackbar(result.message))
                }
                else -> {}
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun openAddLogSheet() {
        editingLog.value = null
        showAddEditSheet.value = true
    }

    fun openEditLogSheet(log: LogEntity) {
        editingLog.value = log
        showAddEditSheet.value = true
    }

    fun closeAddEditSheet() {
        showAddEditSheet.value = false
        editingLog.value = null
    }

    fun saveLog(
        id: String?,
        title: String,
        content: String,
        moodEmoji: String,
        moodLabel: String,
        category: String
    ) {
        viewModelScope.launch {
            val uId = currentUserId.value
            if (uId.isBlank()) return@launch

            repository.saveLog(
                userId = uId,
                id = id,
                title = title,
                content = content,
                moodEmoji = moodEmoji,
                moodLabel = moodLabel,
                category = category
            )
            closeAddEditSheet()
            _uiEvent.emit(UiEvent.ShowConfetti)
            val isOnline = syncManager.isNetworkAvailable()
            val msg = if (isOnline) {
                "Log saved & backed up to cloud! ☁️"
            } else {
                "Saved in local Room DB (Offline). 📱"
            }
            _uiEvent.emit(UiEvent.ShowSnackbar(msg))
            generate5PointSentimentAnalysis()
        }
    }

    fun toggleFavorite(log: LogEntity) {
        viewModelScope.launch {
            val uId = currentUserId.value
            repository.toggleFavorite(uId, log)
        }
    }

    fun deleteLog(log: LogEntity) {
        viewModelScope.launch {
            val uId = currentUserId.value
            repository.deleteLog(uId, log)
            if (selectedLogForDetail.value?.id == log.id) {
                selectedLogForDetail.value = null
            }
            _uiEvent.emit(UiEvent.ShowSnackbar("Log deleted."))
            generate5PointSentimentAnalysis()
        }
    }

    // Gemini API Actions
    fun sendChatMessage(userText: String) {
        if (userText.isBlank()) return
        val currentList = _chatMessages.value.toMutableList()
        currentList.add(ChatMessage("user", userText))
        _chatMessages.value = currentList

        viewModelScope.launch {
            _isChatLoading.value = true
            val aiResponse = repository.chatWithGemini(userText, logsFlow.value)
            val updatedList = _chatMessages.value.toMutableList()
            updatedList.add(ChatMessage("ai", aiResponse))
            _chatMessages.value = updatedList
            _isChatLoading.value = false
        }
    }

    fun generate5PointSentimentAnalysis() {
        viewModelScope.launch {
            _isAnalyzingSentiment.value = true
            val points = repository.generate5PointSentimentAnalysis(
                logs = logsFlow.value,
                userName = userFirstName.value
            )
            _ai5PointAnalysis.value = points
            _isAnalyzingSentiment.value = false
        }
    }

    fun generateGeminiReflection(logs: List<LogEntity>) {
        viewModelScope.launch {
            _isGeneratingReflection.value = true
            val reflection = repository.generateAIReflection(logs)
            _aiReflection.value = reflection
            _isGeneratingReflection.value = false
        }
    }

    fun generateAIPromptForMood(moodEmoji: String, moodLabel: String = "Happy") {
        viewModelScope.launch {
            _isGeneratingPrompt.value = true
            val prompt = repository.generateMoodPrompt(moodEmoji, moodLabel)
            _aiPromptSuggestion.value = prompt
            _isGeneratingPrompt.value = false
        }
    }

    fun summarizeLogWithGemini(log: LogEntity) {
        viewModelScope.launch {
            _isSummarizingLog.value = true
            val summary = repository.geminiRepository.summarizeLogWithAI(log)
            _logSummaryResult.value = summary
            _isSummarizingLog.value = false
        }
    }

    fun clearAIPrompt() {
        _aiPromptSuggestion.value = null
    }

    fun clearLogSummary() {
        _logSummaryResult.value = null
    }
}
