package com.example.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.dao.LogDao
import com.example.data.model.LogEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed class SyncStatus {
    object Idle : SyncStatus()
    object Syncing : SyncStatus()
    data class Synced(val count: Int, val lastSyncTime: String) : SyncStatus()
    data class Offline(val pendingCount: Int, val message: String = "Saved on local device") : SyncStatus()
    data class Error(val message: String) : SyncStatus()
}

class FirebaseSyncManager(
    private val context: Context,
    private val logDao: LogDao
) {
    companion object {
        const val FIREBASE_RTDB_BASE_URL = "https://mylog-6c060-default-rtdb.asia-southeast1.firebasedatabase.app"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    fun isNetworkAvailable(): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun syncAllWithFirebase(userId: String): SyncStatus = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext SyncStatus.Idle
        _syncStatus.value = SyncStatus.Syncing

        if (!isNetworkAvailable()) {
            val unsyncedLogs = logDao.getAllLogsSyncForUser(userId).filter { !it.isSynced }
            val offlineState = SyncStatus.Offline(
                pendingCount = unsyncedLogs.size,
                message = "Offline - Saved locally on device (${unsyncedLogs.size} pending sync)"
            )
            _syncStatus.value = offlineState
            return@withContext offlineState
        }

        try {
            val userLogs = logDao.getAllLogsSyncForUser(userId)

            // Step 1: Push all local user logs to Firebase Realtime Database
            var syncedCount = 0
            for (log in userLogs) {
                val success = pushLogToFirebase(userId, log)
                if (success) {
                    if (!log.isSynced) {
                        logDao.updateLog(log.copy(isSynced = true))
                    }
                    syncedCount++
                }
            }

            // Step 2: Fetch remote logs from Firebase RTDB
            pullLogsFromFirebase(userId)

            val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
            val status = SyncStatus.Synced(
                count = syncedCount,
                lastSyncTime = timeFormat.format(Date())
            )
            _syncStatus.value = status
            status
        } catch (e: Exception) {
            val errorState = SyncStatus.Error("Sync failed: ${e.localizedMessage ?: "Network error"}")
            _syncStatus.value = errorState
            errorState
        }
    }

    suspend fun pushSingleLog(userId: String, log: LogEntity): Boolean = withContext(Dispatchers.IO) {
        val activeUserId = if (userId.isNotBlank()) userId else log.userId
        if (activeUserId.isBlank()) return@withContext false

        if (!isNetworkAvailable()) {
            _syncStatus.value = SyncStatus.Offline(
                pendingCount = 1,
                message = "Offline - Log saved in local Room database."
            )
            return@withContext false
        }

        val success = pushLogToFirebase(activeUserId, log)
        if (success) {
            logDao.updateLog(log.copy(isSynced = true))
            val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
            val count = logDao.getAllLogsSyncForUser(activeUserId).size
            _syncStatus.value = SyncStatus.Synced(count, timeFormat.format(Date()))
        } else {
            _syncStatus.value = SyncStatus.Offline(pendingCount = 1, message = "Saved locally on device.")
        }
        success
    }

    suspend fun deleteRemoteLog(userId: String, logId: String): Boolean = withContext(Dispatchers.IO) {
        if (!isNetworkAvailable() || userId.isBlank()) return@withContext false
        try {
            val url = "$FIREBASE_RTDB_BASE_URL/users/$userId/logs/$logId.json"
            val request = Request.Builder()
                .url(url)
                .delete()
                .build()
            val response = client.newCall(request).execute()
            val isSuccessful = response.isSuccessful
            response.close()
            isSuccessful
        } catch (e: Exception) {
            false
        }
    }

    private fun pushLogToFirebase(userId: String, log: LogEntity): Boolean {
        return try {
            val json = JSONObject().apply {
                put("id", log.id)
                put("userId", userId)
                put("title", log.title)
                put("content", log.content)
                put("moodEmoji", log.moodEmoji)
                put("moodLabel", log.moodLabel)
                put("category", log.category)
                put("timestamp", log.timestamp)
                put("dateFormatted", log.dateFormatted)
                put("isFavorite", log.isFavorite)
                put("isSynced", true)
                put("dataHash", log.dataHash)
            }

            val requestBody = json.toString().toRequestBody(JSON_MEDIA_TYPE)
            val url = "$FIREBASE_RTDB_BASE_URL/users/$userId/logs/${log.id}.json"

            val request = Request.Builder()
                .url(url)
                .put(requestBody)
                .build()

            val response = client.newCall(request).execute()
            val isSuccess = response.isSuccessful
            response.close()
            isSuccess
        } catch (e: Exception) {
            false
        }
    }

    private suspend fun pullLogsFromFirebase(userId: String) {
        if (userId.isBlank()) return
        try {
            val url = "$FIREBASE_RTDB_BASE_URL/users/$userId/logs.json"
            val request = Request.Builder().url(url).get().build()
            val response = client.newCall(request).execute()

            if (response.isSuccessful) {
                val bodyString = response.body?.string()
                if (!bodyString.isNullOrBlank() && bodyString != "null") {
                    val rootJson = JSONObject(bodyString)
                    val keys = rootJson.keys()

                    while (keys.hasNext()) {
                        val key = keys.next()
                        val item = rootJson.optJSONObject(key) ?: continue

                        val id = item.optString("id", key)
                        val title = item.optString("title", "")
                        val content = item.optString("content", "")
                        val moodEmoji = item.optString("moodEmoji", "😊")
                        val moodLabel = item.optString("moodLabel", "Happy")
                        val category = item.optString("category", "General")
                        val timestamp = item.optLong("timestamp", System.currentTimeMillis())
                        val dateFormatted = item.optString("dateFormatted", "")
                        val isFavorite = item.optBoolean("isFavorite", false)
                        val dataHash = item.optString("dataHash", "")

                        val existing = logDao.getLogById(id)
                        if (existing == null && title.isNotBlank()) {
                            val newLog = LogEntity(
                                id = id,
                                userId = userId,
                                title = title,
                                content = content,
                                moodEmoji = moodEmoji,
                                moodLabel = moodLabel,
                                category = category,
                                timestamp = timestamp,
                                dateFormatted = dateFormatted,
                                isFavorite = isFavorite,
                                isSynced = true,
                                dataHash = dataHash
                            )
                            logDao.insertLog(newLog)
                        }
                    }
                }
            }
            response.close()
        } catch (e: Exception) {
            // Local fallback
        }
    }
}
