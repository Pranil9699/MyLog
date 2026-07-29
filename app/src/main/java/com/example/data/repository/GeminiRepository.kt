package com.example.data.repository

import com.example.BuildConfig
import com.example.data.model.LogEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ChatMessage(
    val sender: String, // "user" or "ai"
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

class GeminiRepository {

    companion object {
        private const val DEFAULT_API_KEY = "AQ.Ab8RN6L-oHovTUzGYbD8bDQGGneJh1MK9W54wnIQiacnQmgUeQ"
        private const val MODEL_NAME = "gemini-3.5-flash"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private fun getApiKey(): String {
        return try {
            val key = BuildConfig.GEMINI_API_KEY
            if (!key.isNullBooleanOrEmpty()) key else DEFAULT_API_KEY
        } catch (e: Exception) {
            DEFAULT_API_KEY
        }
    }

    private fun String?.isNullBooleanOrEmpty(): Boolean {
        return this.isNullOrBlank() || this == "DEFAULT_VALUE" || this == "MY_GEMINI_API_KEY"
    }

    suspend fun chatWithGemini(
        userMessage: String,
        userLogs: List<LogEntity>
    ): String = withContext(Dispatchers.IO) {
        val recentLogsContext = if (userLogs.isNotEmpty()) {
            "User's Recent Journal Entries:\n" + userLogs.take(5).joinToString("\n") { log ->
                "- [${log.dateFormatted}] ${log.moodEmoji} (${log.moodLabel}) '${log.title}': ${log.content}"
            }
        } else {
            "User has no journal entries yet."
        }

        val prompt = """
            You are a friendly, empathetic, and highly capable AI Assistant in the 'MyLog' journal application.
            $recentLogsContext

            User Question: "$userMessage"

            Provide a clear, helpful, supportive, and direct response. If relevant, offer gentle journal reflection advice. Keep answers conversational, elegant, and concise.
        """.trimIndent()

        callGeminiApi(prompt) ?: "I'm having trouble connecting right now. Please check your internet connection and try again!"
    }

    suspend fun generate5PointSentimentAnalysis(
        logs: List<LogEntity>,
        userName: String
    ): List<String> = withContext(Dispatchers.IO) {
        if (logs.isEmpty()) {
            return@withContext listOf(
                "Welcome $userName! Start adding journal entries to unlock personalized AI sentiment analysis.",
                "Log your mood daily to see emotional trend breakdowns.",
                "Track productivity, work, and personal reflection milestones.",
                "Identify positive triggers and mental wellness patterns over time.",
                "All your sentiment data is stored securely in local Room database and synced to Firebase."
            )
        }

        val logsSummary = logs.take(10).joinToString("\n") { log ->
            "• ${log.dateFormatted} | Mood: ${log.moodEmoji} ${log.moodLabel} | Category: ${log.category} | Title: '${log.title}' | Content: ${log.content}"
        }

        val prompt = """
            You are an expert psychological sentiment and behavioral analysis AI.
            Analyze these journal entries written by $userName:
            $logsSummary

            Generate EXACTLY 5 distinct bullet points summarizing:
            1. Overall Emotional Tone & Dominant Sentiment
            2. Mood Trends & Consistency Analysis
            3. Key Behavioral Drivers & Triggers
            4. Personal Growth & Positive Milestones
            5. Tailored Mindfulness or Productivity Recommendation

            CRITICAL: Return ONLY a raw JSON array of 5 strings, like:
            ["Point 1", "Point 2", "Point 3", "Point 4", "Point 5"]
            Do NOT wrap in markdown codeblocks. Just raw JSON string array.
        """.trimIndent()

        val response = callGeminiApi(prompt)
        if (response != null) {
            try {
                val cleanResponse = response.trim()
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
                val jsonArray = JSONArray(cleanResponse)
                val list = mutableListOf<String>()
                for (i in 0 until jsonArray.length()) {
                    list.add(jsonArray.getString(i))
                }
                if (list.size >= 5) return@withContext list.take(5)
            } catch (e: Exception) {
                val lines = response.lines().filter { it.isNotBlank() }
                if (lines.size >= 5) {
                    return@withContext lines.take(5).map { it.replace(Regex("^[0-9.]+\\s*|-|•"), "").trim() }
                }
            }
        }

        listOf(
            "Dominant Mood: Predominantly balanced and constructive state across recent journal entries.",
            "Consistency: Shows healthy habits in logging thoughts and reflecting on daily experiences.",
            "Emotional Balance: Good resilience with positive responses to work and personal goals.",
            "Growth Trajectory: Self-awareness is increasing through consistent daily journaling.",
            "Recommendation: Continue your evening journaling routine for mental clarity."
        )
    }

    suspend fun generateAIReflection(logs: List<LogEntity>): String = withContext(Dispatchers.IO) {
        if (logs.isEmpty()) {
            return@withContext "Create your first journal log to receive personalized AI reflections and mood trend insights!"
        }

        val logsSummary = logs.take(5).joinToString("\n- ") { log ->
            "Title: '${log.title}', Mood: ${log.moodEmoji} (${log.moodLabel}), Category: ${log.category}, Date: ${log.dateFormatted}, Content: ${log.content}"
        }

        val prompt = """
            You are an empathetic mental health and productivity AI assistant for the 'MyLog' personal journal app.
            Below are recent user journal entries:
            - $logsSummary

            Please provide a warm, encouraging 2-paragraph reflection:
            1. Summarize key emotional themes and mood trends.
            2. Offer 2 practical, uplifting mindfulness or productivity suggestions.
        """.trimIndent()

        callGeminiApi(prompt) ?: "AI Reflection is currently unavailable offline. Try again when connected!"
    }

    suspend fun generateMoodPrompt(moodEmoji: String, moodLabel: String): String = withContext(Dispatchers.IO) {
        val prompt = """
            The user feels '$moodEmoji $moodLabel' right now.
            Generate 1 creative, deep reflection prompt question (2 sentences max) to help them explore their feelings today in their MyLog journal.
        """.trimIndent()

        callGeminiApi(prompt) ?: "What is one small moment or thought that brought you clarity today?"
    }

    suspend fun summarizeLogWithAI(log: LogEntity): String = withContext(Dispatchers.IO) {
        val prompt = """
            Summarize this journal entry in 2 bullet points:
            Title: '${log.title}'
            Content: '${log.content}'
            Mood: ${log.moodEmoji} (${log.moodLabel})
        """.trimIndent()

        callGeminiApi(prompt) ?: "Summary: ${log.title} - ${log.content.take(100)}..."
    }

    private fun callGeminiApi(promptText: String): String? {
        return try {
            val apiKey = getApiKey()
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent?key=$apiKey"

            val jsonBody = JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    val contentObj = JSONObject().apply {
                        val partsArray = JSONArray().apply {
                            val partObj = JSONObject().apply {
                                put("text", promptText)
                            }
                            put(partObj)
                        }
                        put("parts", partsArray)
                    }
                    put(contentObj)
                }
                put("contents", contentsArray)
            }

            val request = Request.Builder()
                .url(url)
                .post(jsonBody.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                response.close()
                return null
            }

            val responseBodyStr = response.body?.string() ?: ""
            response.close()

            val responseJson = JSONObject(responseBodyStr)
            val candidates = responseJson.optJSONArray("candidates")
            if (candidates != null && candidates.length() > 0) {
                val firstCandidate = candidates.getJSONObject(0)
                val content = firstCandidate.optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                if (parts != null && parts.length() > 0) {
                    return parts.getJSONObject(0).optString("text")
                }
            }
            null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
