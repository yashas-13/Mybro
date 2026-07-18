package com.example.repository

import com.example.data.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BrowserRepository(private val browserDao: BrowserDao) {

    val allBookmarks: Flow<List<Bookmark>> = browserDao.getAllBookmarks()
    val allHistory: Flow<List<HistoryItem>> = browserDao.getAllHistory()
    val allChatMessages: Flow<List<ChatMessage>> = browserDao.getAllChatMessages()
    val allSkills: Flow<List<AutomationSkill>> = browserDao.getAllSkills()

    suspend fun insertBookmark(bookmark: Bookmark) = withContext(Dispatchers.IO) {
        browserDao.insertBookmark(bookmark)
    }

    suspend fun deleteBookmarkByUrl(url: String) = withContext(Dispatchers.IO) {
        browserDao.deleteBookmarkByUrl(url)
    }

    suspend fun isBookmarked(url: String): Boolean = withContext(Dispatchers.IO) {
        browserDao.isBookmarked(url)
    }

    suspend fun insertHistoryItem(item: HistoryItem) = withContext(Dispatchers.IO) {
        browserDao.insertHistoryItem(item)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        browserDao.clearHistory()
    }

    suspend fun insertChatMessage(message: ChatMessage) = withContext(Dispatchers.IO) {
        browserDao.insertChatMessage(message)
    }

    suspend fun clearChat() = withContext(Dispatchers.IO) {
        browserDao.clearChat()
    }

    suspend fun insertSkill(skill: AutomationSkill) = withContext(Dispatchers.IO) {
        browserDao.insertSkill(skill)
    }

    suspend fun deleteSkill(skill: AutomationSkill) = withContext(Dispatchers.IO) {
        browserDao.deleteSkill(skill)
    }

    suspend fun getSkillById(id: Int): AutomationSkill? = withContext(Dispatchers.IO) {
        browserDao.getSkillById(id)
    }

    suspend fun askGemini(
        chatHistory: List<ChatMessage>,
        currentPrompt: String,
        systemInstruction: String,
        apiKey: String
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "API Key is missing. Please configure your GEMINI_API_KEY in the Secrets panel in AI Studio to activate the browser AI agent."
        }

        val contentsList = mutableListOf<GeminiContent>()

        // Load historical chat turns (max 12 to maintain concise prompt size and speed)
        val recentHistory = if (chatHistory.size > 12) chatHistory.takeLast(12) else chatHistory
        for (msg in recentHistory) {
            contentsList.add(
                GeminiContent(
                    parts = listOf(GeminiPart(text = msg.content)),
                    role = if (msg.role == "user") "user" else "model"
                )
            )
        }

        // Add current user prompt
        contentsList.add(
            GeminiContent(
                parts = listOf(GeminiPart(text = currentPrompt)),
                role = "user"
            )
        )

        val request = GeminiRequest(
            contents = contentsList,
            systemInstruction = GeminiContent(
                parts = listOf(GeminiPart(text = systemInstruction))
            ),
            generationConfig = GeminiGenerationConfig(
                temperature = 0.7f
            )
        )

        try {
            val response = RetrofitClient.service.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: "I apologize, but I could not formulate a reply right now. Would you mind repeating your question?"
        } catch (e: Exception) {
            "An error occurred while connecting to my AI core: ${e.localizedMessage}. Please verify your network connection or API key."
        }
    }
}
