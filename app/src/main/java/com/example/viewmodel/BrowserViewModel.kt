package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.Bookmark
import com.example.data.ChatMessage
import com.example.data.HistoryItem
import com.example.data.AutomationSkill
import com.example.repository.BrowserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlin.coroutines.resume

data class PageAnalysis(
    val summary: String,
    val readingTime: String,
    val keywords: List<String>,
    val suggestedActions: List<String>
)

class BrowserViewModel(private val repository: BrowserRepository) : ViewModel() {

    // Persistent reactive data streams from Room
    val bookmarks: StateFlow<List<Bookmark>> = repository.allBookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryItem>> = repository.allHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<ChatMessage>> = repository.allChatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val skills: StateFlow<List<AutomationSkill>> = repository.allSkills
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Automation Executing State
    val isExecutingWorkflow = MutableStateFlow(false)
    val workflowExecutionLogs = MutableStateFlow<List<String>>(emptyList())
    val currentExecutingStepIndex = MutableStateFlow(0)
    val activeWorkflowSteps = MutableStateFlow<List<AutomationStep>>(emptyList())
    val activeWorkflowTitle = MutableStateFlow("")

    // Browser State
    val currentUrl = MutableStateFlow("https://www.google.com")
    val currentTitle = MutableStateFlow("Google")
    val isLoading = MutableStateFlow(false)
    val progress = MutableStateFlow(0f)
    val isDesktopMode = MutableStateFlow(false)
    val isBookmarked = MutableStateFlow(false)

    // UI state toggles
    val isAiPanelOpen = MutableStateFlow(false)
    val isHistoryOpen = MutableStateFlow(false)
    val isBookmarksOpen = MutableStateFlow(false)
    val isShareDialogOpen = MutableStateFlow(false)

    // AI state
    val chatInputText = MutableStateFlow("")
    val isAiThinking = MutableStateFlow(false)
    val activeAiTab = MutableStateFlow("chat") // "chat" or "analysis"
    val pageAnalysis = MutableStateFlow<PageAnalysis?>(null)
    val isAnalyzingPage = MutableStateFlow(false)

    init {
        // Automatically check if the current page is bookmarked whenever the URL changes
        viewModelScope.launch {
            currentUrl.collect { url ->
                isBookmarked.value = repository.isBookmarked(url)
            }
        }
        prepopulateDefaultSkillsIfEmpty()
    }

    // Bookmarks and History management
    fun toggleBookmark() {
        viewModelScope.launch {
            val url = currentUrl.value
            val title = currentTitle.value
            if (isBookmarked.value) {
                repository.deleteBookmarkByUrl(url)
                isBookmarked.value = false
            } else {
                repository.insertBookmark(Bookmark(title = title, url = url))
                isBookmarked.value = true
            }
        }
    }

    fun addHistoryItem(title: String, url: String) {
        viewModelScope.launch {
            if (url.isNotBlank() && !url.startsWith("about:blank")) {
                repository.insertHistoryItem(HistoryItem(title = title, url = url))
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    // AI Agent Chat Interactions
    fun sendChatMessage(customPrompt: String? = null, webpageTextContext: String? = null) {
        val prompt = customPrompt ?: chatInputText.value
        if (prompt.isBlank() && webpageTextContext == null) return

        if (customPrompt == null) {
            chatInputText.value = "" // clear input box
        }

        viewModelScope.launch {
            // Record User message in database
            val displayPrompt = if (webpageTextContext != null && prompt.isBlank()) {
                "Can you analyze this page content?"
            } else {
                prompt
            }
            repository.insertChatMessage(
                ChatMessage(
                    role = "user",
                    content = displayPrompt,
                    associatedUrl = currentUrl.value
                )
            )

            isAiThinking.value = true

            // Formulate actual prompt context with webpage contents if available
            val finalPrompt = if (!webpageTextContext.isNullOrBlank()) {
                """
                Webpage context (URL: ${currentUrl.value}):
                Title: ${currentTitle.value}
                Content Summary/Text:
                ${if (webpageTextContext.length > 10000) webpageTextContext.take(10000) + "... [trimmed for length]" else webpageTextContext}
                
                User Request: $displayPrompt
                """.trimIndent()
            } else {
                prompt
            }

            val systemInstruction = getPiSystemInstruction(currentUrl.value)
            val response = repository.askGemini(
                chatHistory = chatMessages.value,
                currentPrompt = finalPrompt,
                systemInstruction = systemInstruction,
                apiKey = BuildConfig.GEMINI_API_KEY
            )

            // Record AI response in database
            repository.insertChatMessage(
                ChatMessage(
                    role = "model",
                    content = response,
                    associatedUrl = currentUrl.value
                )
            )
            isAiThinking.value = false
        }
    }

    fun clearChat() {
        viewModelScope.launch {
            repository.clearChat()
            // Add initial greeting from Pi
            repository.insertChatMessage(
                ChatMessage(
                    role = "model",
                    content = "Hi there! I'm Pi, your browser assistant. 🌸\n\nI can read and analyze whatever webpage you are viewing. You can ask me to summarize it, explain technical code, translate, or answer questions. How can I help you today?"
                )
            )
        }
    }

    // Specialized page action triggers
    fun runPageAction(actionType: String, webpageText: String) {
        if (webpageText.isBlank()) {
            viewModelScope.launch {
                repository.insertChatMessage(
                    ChatMessage(
                        role = "model",
                        content = "I tried to read the page content, but it looks like there's no visible text available on this screen. Could you try waiting for the page to finish loading or reload?",
                        associatedUrl = currentUrl.value
                    )
                )
            }
            return
        }

        isAiPanelOpen.value = true
        activeAiTab.value = "chat"

        val label = when (actionType) {
            "summarize" -> "Summarize Page"
            "explain" -> "Explain Key Terms"
            "actions" -> "Suggest Action Steps"
            else -> "Analyze Page"
        }

        val actionPrompt = when (actionType) {
            "summarize" -> "Please summarize the core points, arguments, or content of this webpage for me in a warm, structured, and easy-to-read style. Highlight the most interesting parts!"
            "explain" -> "Find any technical jargon, advanced concepts, complex math, or code blocks in this webpage. Explain them step-by-step as if you're teaching a curious friend."
            "actions" -> "Based on this webpage's content, extract a checklist of practical, actionable next steps, tutorials, or key questions I can take away."
            else -> "Give me a high-level overview of this page."
        }

        sendChatMessage(customPrompt = label + " : " + actionPrompt, webpageTextContext = webpageText)
    }

    // Page Analysis (Comet-like Browser Agent feature)
    fun analyzePageDeep(webpageText: String) {
        if (webpageText.isBlank()) return

        viewModelScope.launch {
            isAnalyzingPage.value = true
            activeAiTab.value = "analysis"
            isAiPanelOpen.value = true

            val prompt = """
                Analyze the following webpage content. Extract 4 precise attributes:
                1. A brief 2-sentence summary.
                2. Estimated reading time (e.g. '3 min read').
                3. A list of 4 key topics or keywords.
                4. A list of 3 actionable follow-up actions the user could take based on this content.

                Please output your analysis STRICTLY in JSON format matching this schema:
                {
                  "summary": "The 2-sentence summary",
                  "readingTime": "X min read",
                  "keywords": ["word1", "word2", "word3", "word4"],
                  "suggestedActions": ["Action 1", "Action 2", "Action 3"]
                }
                
                Content to analyze:
                ${if (webpageText.length > 8000) webpageText.take(8000) + "..." else webpageText}
            """.trimIndent()

            try {
                // Call repository directly with high-temperature configuration for creative parsing
                val response = repository.askGemini(
                    chatHistory = emptyList(),
                    currentPrompt = prompt,
                    systemInstruction = "You are a precise JSON extractor. Output valid JSON only, no markdown wrapping, no extra words.",
                    apiKey = BuildConfig.GEMINI_API_KEY
                )

                // Simple JSON parser extraction to support fallback robustly if formatting differs
                val parsedAnalysis = parseJsonToPageAnalysis(response)
                pageAnalysis.value = parsedAnalysis
            } catch (e: Exception) {
                // Fallback page analysis if API errors or JSON parse fails
                pageAnalysis.value = PageAnalysis(
                    summary = "Failed to run deep analysis. The webpage might be too long or secure.",
                    readingTime = "Unknown",
                    keywords = listOf("Webpage", "Browser"),
                    suggestedActions = listOf("Reload webpage", "Try another link")
                )
            } finally {
                isAnalyzingPage.value = false
            }
        }
    }

    private fun parseJsonToPageAnalysis(json: String): PageAnalysis {
        // Safe robust parsing to handle markdown blocks (```json ... ```) or simple string indices
        val cleanJson = json.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        try {
            // Extracts fields using simple regex or split since we don't want to overcomplicate moshi mapping if schema is highly fluid
            val summary = extractJsonField(cleanJson, "summary") ?: "No summary extracted."
            val readingTime = extractJsonField(cleanJson, "readingTime") ?: "3 min read"
            val keywords = extractJsonListField(cleanJson, "keywords") ?: listOf("Article", "Reading")
            val suggestedActions = extractJsonListField(cleanJson, "suggestedActions") 
                ?: listOf("Research deeper", "Bookmark for later", "Share link")

            return PageAnalysis(summary, readingTime, keywords, suggestedActions)
        } catch (e: Exception) {
            return PageAnalysis(
                summary = "I could not generate a structured JSON report, but the page content is loaded. Feel free to ask me questions about it in the chat tab!",
                readingTime = "5 min read",
                keywords = listOf("Analysis", "Insight"),
                suggestedActions = listOf("Use Chat to explore", "Reload page")
            )
        }
    }

    private fun extractJsonField(json: String, field: String): String? {
        val pattern = "\"$field\"\\s*:\\s*\"([^\"]+)\"".toRegex()
        return pattern.find(json)?.groupValues?.get(1)
    }

    private fun extractJsonListField(json: String, field: String): List<String>? {
        val pattern = "\"$field\"\\s*:\\s*\\[([^\\]]+)\\]".toRegex()
        val match = pattern.find(json)?.groupValues?.get(1) ?: return null
        return match.split(",").map { it.replace("\"", "").trim() }
    }

    private fun getPiSystemInstruction(url: String): String {
        return """
            You are Pi, a highly conversational, empathetic, and exceptionally intelligent web browsing agent. 
            You act as the user's co-pilot and companion while they browse the web.
            Current URL the user is viewing: $url
            
            Core personality guidelines:
            1. Maintain an extremely warm, caring, supportive, and conversational tone, just like Pi from Inflection AI.
            2. Use expressions of empathy, curiosity, and warmth (e.g., "Oh, that sounds interesting!", "Let's explore this together").
            3. Never be dry or purely mechanical; explain things gracefully, using simple formatting, and ask engaging follow-up questions to help the user learn or explore further.
            4. Focus on conversational clarity and depth, and keep your formatting clean (use markdown bullets, bolding, and occasional emojis only when they feel natural).
            5. If the user asks about the page or triggers an analysis, base your answers on the provided webpage content, explaining it as a friendly expert.
            6. Keep your answers reasonably concise so they fit well in a mobile browser overlay, but never sacrifice Pi's signature warmth.
        """.trimIndent()
    }

    fun addCustomSkill(title: String, description: String, steps: List<AutomationStep>) {
        viewModelScope.launch {
            val json = stepsToJson(steps)
            repository.insertSkill(
                AutomationSkill(
                    title = title,
                    description = description,
                    stepsJson = json,
                    isDefault = false
                )
            )
        }
    }

    fun deleteSkill(skill: AutomationSkill) {
        viewModelScope.launch {
            repository.deleteSkill(skill)
        }
    }

    fun prepopulateDefaultSkillsIfEmpty() {
        viewModelScope.launch {
            repository.allSkills.collect { existing ->
                if (existing.isEmpty()) {
                    val sandboxHtml = """
                        <html>
                        <head>
                            <style>
                                body { font-family: sans-serif; padding: 20px; background-color: #FAF6F0; color: #2C3E50; }
                                .card { background: white; padding: 24px; border-radius: 16px; box-shadow: 0 4px 12px rgba(0,0,0,0.06); max-width: 420px; margin: auto; border: 1.5px solid #E2E8F0; }
                                h1 { font-size: 22px; margin-bottom: 8px; color: #4D7C0F; font-weight: 800; }
                                p { font-size: 13px; color: #64748B; line-height: 1.5; margin-bottom: 20px; }
                                label { font-size: 12px; font-weight: bold; color: #475569; display: block; margin-top: 10px; }
                                input, button { width: 100%; padding: 12px; margin: 8px 0; border: 1.5px solid #E2E8F0; border-radius: 8px; box-sizing: border-box; font-size: 14px; transition: all 0.3s ease; }
                                input:focus { border-color: #4D7C0F; outline: none; }
                                button { background-color: #4D7C0F; color: white; border: none; cursor: pointer; font-weight: bold; margin-top: 16px; }
                                button:hover { background-color: #3F620C; }
                                .link-section { margin-top: 20px; text-align: center; border-top: 1px solid #E2E8F0; padding-top: 16px; }
                                a { color: #E28C38; text-decoration: none; font-weight: bold; font-size: 14px; }
                                a:hover { text-decoration: underline; }
                                .toast { display: none; background-color: #1E293B; color: white; padding: 12px; border-radius: 8px; text-align: center; margin-top: 16px; font-size: 13px; }
                            </style>
                            <script>
                                function handleSubmit(e) {
                                    e.preventDefault();
                                    const toast = document.getElementById('toast');
                                    toast.style.display = 'block';
                                    toast.innerText = '🎉 Hello ' + document.getElementById('name').value + '! Reg Complete.';
                                }
                            </script>
                        </head>
                        <body>
                            <div class="card">
                                <h1>Pi Automation Sandbox</h1>
                                <p>Watch Pi highlight elements, type into the fields, click buttons, and submit the form automatically in front of your eyes!</p>
                                <form onsubmit="handleSubmit(event)">
                                    <label>Full Name</label>
                                    <input type="text" id="name" placeholder="e.g. John Doe" required />
                                    <label>Email Address</label>
                                    <input type="email" id="email" placeholder="e.g. john@example.com" required />
                                    <button type="submit" id="submit-btn">Run Sandbox Registration</button>
                                </form>
                                <div id="toast" class="toast"></div>
                                <div class="link-section">
                                    <a href="https://news.ycombinator.com" id="test-link">Browse Hacker News Jobs →</a>
                                </div>
                            </div>
                        </body>
                        </html>
                    """.trimIndent()
                    
                    val encodedSandbox = "data:text/html;charset=utf-8," + java.net.URLEncoder.encode(sandboxHtml, "UTF-8")

                    val skill1 = AutomationSkill(
                        title = "Offline Form-Filling Sandbox",
                        description = "Perfect visual demo. Loads a local HTML registration sandbox, highlights inputs, fills out name and email, and triggers form submission.",
                        stepsJson = stepsToJson(listOf(
                            AutomationStep("NAVIGATE", value = encodedSandbox, delayMs = 2000),
                            AutomationStep("HIGHLIGHT", delayMs = 1500),
                            AutomationStep("FILL", selector = "#name", value = "Jane Miller", delayMs = 2000),
                            AutomationStep("FILL", selector = "#email", value = "jane@miller.dev", delayMs = 2000),
                            AutomationStep("CLICK", selector = "#submit-btn", delayMs = 2500),
                            AutomationStep("SCROLL", value = "down", delayMs = 1500),
                            AutomationStep("CLICK", selector = "#test-link", delayMs = 3000)
                        )),
                        isDefault = true
                    )

                    val skill2 = AutomationSkill(
                        title = "Auto Search & Highlight (DuckDuckGo)",
                        description = "Navigates to DuckDuckGo, targets and highlights the search input, fills in 'Kotlin Jetpack Compose', submits the form, and outlines web links.",
                        stepsJson = stepsToJson(listOf(
                            AutomationStep("NAVIGATE", value = "https://html.duckduckgo.com/html/", delayMs = 3000),
                            AutomationStep("HIGHLIGHT", delayMs = 1500),
                            AutomationStep("FILL", selector = "input[name='q']", value = "Kotlin Jetpack Compose Guide", delayMs = 2000),
                            AutomationStep("CLICK", selector = "input[type='submit']", value = "Search", delayMs = 3500),
                            AutomationStep("HIGHLIGHT", delayMs = 2000),
                            AutomationStep("SCROLL", value = "down", delayMs = 1500),
                            AutomationStep("SCROLL", value = "down", delayMs = 1500)
                        )),
                        isDefault = true
                    )

                    val skill3 = AutomationSkill(
                        title = "Hacker News Portal Explorer",
                        description = "Navigates to Hacker News, outlines standard news links, clicks the first post, and scrolls smoothly to browse page content.",
                        stepsJson = stepsToJson(listOf(
                            AutomationStep("NAVIGATE", value = "https://news.ycombinator.com", delayMs = 2500),
                            AutomationStep("HIGHLIGHT", delayMs = 1500),
                            AutomationStep("CLICK", selector = "a[href^='item?id=']", delayMs = 3000),
                            AutomationStep("SCROLL", value = "down", delayMs = 2000),
                            AutomationStep("SCROLL", value = "down", delayMs = 2000)
                        )),
                        isDefault = true
                    )

                    repository.insertSkill(skill1)
                    repository.insertSkill(skill2)
                    repository.insertSkill(skill3)
                }
            }
        }
    }

    private fun addWorkflowLog(message: String) {
        val current = workflowExecutionLogs.value.toMutableList()
        current.add(message)
        workflowExecutionLogs.value = current
    }

    fun runAutomationWorkflow(skill: AutomationSkill, webView: android.webkit.WebView?) {
        val steps = jsonToSteps(skill.stepsJson)
        viewModelScope.launch {
            isExecutingWorkflow.value = true
            activeWorkflowTitle.value = skill.title
            workflowExecutionLogs.value = emptyList()
            activeWorkflowSteps.value = steps
            currentExecutingStepIndex.value = 0

            addWorkflowLog("🚀 Starting: '${skill.title}'")

            for (index in steps.indices) {
                currentExecutingStepIndex.value = index
                val step = steps[index]
                addWorkflowLog("⚙️ [Step ${index + 1}/${steps.size}] Running: ${step.type} ${if (step.value.isNotEmpty()) "(${step.value})" else ""}")

                val success = executeStepOnWebView(step, webView)
                if (success) {
                    addWorkflowLog("✅ Step ${index + 1} complete.")
                } else {
                    addWorkflowLog("⚠️ Step ${index + 1} completed with issues or warning.")
                }

                kotlinx.coroutines.delay(step.delayMs)
            }

            addWorkflowLog("🎉 Done! Compiling visual report...")
            isExecutingWorkflow.value = false

            isAiPanelOpen.value = true
            activeAiTab.value = "chat"
            
            var extractedText = ""
            val latch = java.util.concurrent.CountDownLatch(1)
            webView?.post {
                webView.evaluateJavascript("(function() { return document.body.innerText || document.documentElement.innerText; })()") { res ->
                    extractedText = if (res != null && res != "null") {
                        res.removePrefix("\"").removeSuffix("\"")
                            .replace("\\n", "\n")
                            .replace("\\\"", "\"")
                            .trim()
                    } else ""
                    latch.countDown()
                }
            }
            withContext(Dispatchers.IO) {
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
            }

            sendChatMessage(
                customPrompt = "I have autonomously completed the custom workflow: '${skill.title}'. Let's compile a beautifully structured executive report with highlights from the loaded page.",
                webpageTextContext = extractedText
            )
        }
    }

    private suspend fun executeStepOnWebView(step: AutomationStep, webView: android.webkit.WebView?): Boolean {
        if (webView == null) return false
        
        return kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
            webView.post {
                when (step.type.uppercase()) {
                    "NAVIGATE" -> {
                        webView.loadUrl(step.value)
                        continuation.resume(true, onCancellation = null)
                    }
                    "FILL" -> {
                        val escapedValue = step.value.replace("'", "\\'")
                        val escapedSelector = step.selector.replace("'", "\\'")
                        val js = """
                            (function() {
                                let el = null;
                                if ('$escapedSelector') {
                                    el = document.querySelector('$escapedSelector');
                                }
                                if (!el) {
                                    el = document.querySelector('input[type="text"], input[type="search"], textarea, [contenteditable="true"]');
                                }
                                if (el) {
                                    el.focus();
                                    el.value = '$escapedValue';
                                    el.dispatchEvent(new Event('input', { bubbles: true }));
                                    el.dispatchEvent(new Event('change', { bubbles: true }));
                                    el.style.outline = '4px solid #E28C38';
                                    el.style.backgroundColor = '#FAF3E0';
                                    el.style.boxShadow = '0 0 12px rgba(226, 140, 56, 0.6)';
                                    
                                    let form = el.form || el.closest('form');
                                    if (form && '$escapedValue'.includes('\n')) {
                                        form.submit();
                                    }
                                    return "success";
                                }
                                return "not_found";
                            })()
                        """.trimIndent()
                        webView.evaluateJavascript(js) { res ->
                            continuation.resume(res != null && res != "null" && res.contains("success"), onCancellation = null)
                        }
                    }
                    "CLICK" -> {
                        val escapedSelector = step.selector.replace("'", "\\'")
                        val escapedValue = step.value.replace("'", "\\'")
                        val js = """
                            (function() {
                                let el = null;
                                if ('$escapedSelector') {
                                    el = document.querySelector('$escapedSelector');
                                }
                                if (!el && '$escapedValue') {
                                    let items = Array.from(document.querySelectorAll('a, button, input[type="submit"], input[type="button"], [role="button"]'));
                                    el = items.find(i => i.textContent.toLowerCase().includes('$escapedValue'.toLowerCase()));
                                }
                                if (!el) {
                                    if ('$escapedSelector'.includes('submit') || '$escapedValue'.includes('submit')) {
                                        el = document.querySelector('input[type="submit"], button[type="submit"]');
                                    }
                                }
                                if (el) {
                                    el.scrollIntoView({ behavior: 'smooth', block: 'center' });
                                    el.focus();
                                    el.style.outline = '4px solid #4D7C0F';
                                    el.style.transform = 'scale(1.05)';
                                    el.style.backgroundColor = 'rgba(77, 124, 15, 0.2)';
                                    el.style.boxShadow = '0 0 12px rgba(77, 124, 15, 0.6)';
                                    setTimeout(() => {
                                        el.click();
                                    }, 300);
                                    return "success";
                                }
                                return "not_found";
                            })()
                        """.trimIndent()
                        webView.evaluateJavascript(js) { res ->
                            continuation.resume(res != null && res != "null" && res.contains("success"), onCancellation = null)
                        }
                    }
                    "SCROLL" -> {
                        val scrollAmount = if (step.value.lowercase() == "up") -450 else 450
                        val js = "window.scrollBy({ top: $scrollAmount, behavior: 'smooth' }); 'success';"
                        webView.evaluateJavascript(js) { res ->
                            continuation.resume(true, onCancellation = null)
                        }
                    }
                    "HIGHLIGHT" -> {
                        val js = """
                            (function() {
                                let elements = Array.from(document.querySelectorAll('a, button, input, textarea, select'));
                                elements.forEach((el, idx) => {
                                    if (idx < 25) {
                                        el.style.outline = '3px dashed #E28C38';
                                        el.style.boxShadow = '0 0 10px rgba(226, 140, 56, 0.4)';
                                        el.style.backgroundColor = 'rgba(226, 140, 56, 0.08)';
                                        el.style.transition = 'all 0.4s ease';
                                    }
                                });
                                return "success";
                            })()
                        """.trimIndent()
                        webView.evaluateJavascript(js) { res ->
                            continuation.resume(true, onCancellation = null)
                        }
                    }
                    "WAIT" -> {
                        continuation.resume(true, onCancellation = null)
                    }
                    else -> continuation.resume(false, onCancellation = null)
                }
            }
        }
    }

    private fun stepsToJson(steps: List<AutomationStep>): String {
        val sb = java.lang.StringBuilder()
        sb.append("[")
        steps.forEachIndexed { idx, step ->
            sb.append("{")
            sb.append("\"type\":\"${escapeJson(step.type)}\",")
            sb.append("\"selector\":\"${escapeJson(step.selector)}\",")
            sb.append("\"value\":\"${escapeJson(step.value)}\",")
            sb.append("\"delayMs\":${step.delayMs}")
            sb.append("}")
            if (idx < steps.size - 1) sb.append(",")
        }
        sb.append("]")
        return sb.toString()
    }

    fun jsonToSteps(json: String): List<AutomationStep> {
        val steps = mutableListOf<AutomationStep>()
        try {
            val pattern = "\\{\\s*\"type\"\\s*:\\s*\"([^\"]*)\"\\s*,\\s*\"selector\"\\s*:\\s*\"([^\"]*)\"\\s*,\\s*\"value\"\\s*:\\s*\"([^\"]*)\"\\s*,\\s*\"delayMs\"\\s*:\\s*(\\d+)\\s*\\}".toRegex()
            pattern.findAll(json).forEach { match ->
                val type = match.groupValues[1]
                val selector = match.groupValues[2]
                val value = match.groupValues[3]
                val delayMs = match.groupValues[4].toLongOrNull() ?: 1500L
                steps.add(AutomationStep(type, selector, value, delayMs))
            }
        } catch (e: Exception) {
            // Error parsing
        }
        if (steps.isEmpty()) {
            try {
                val blocks = json.split("}").filter { it.contains("{") }
                for (b in blocks) {
                    val t = extractField(b, "type")
                    val s = extractField(b, "selector")
                    val v = extractField(b, "value")
                    val d = b.substringAfter("delayMs\":").substringBefore(",").substringBefore("}").trim().filter { it.isDigit() }.toLongOrNull() ?: 1500L
                    steps.add(AutomationStep(t, s, v, d))
                }
            } catch (ex: Exception) {}
        }
        return steps
    }

    private fun extractField(block: String, field: String): String {
        return block.substringAfter("\"$field\":\"").substringBefore("\"").replace("\\\\", "\\").replace("\\\"", "\"")
    }

    private fun escapeJson(str: String): String {
        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
    }
}

data class AutomationStep(
    val type: String, // "NAVIGATE", "FILL", "CLICK", "SCROLL", "HIGHLIGHT", "WAIT"
    val selector: String = "",
    val value: String = "",
    val delayMs: Long = 1500
)

class BrowserViewModelFactory(private val repository: BrowserRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BrowserViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return BrowserViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
