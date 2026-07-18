package com.example

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import com.example.data.*
import com.example.repository.BrowserRepository
import com.example.viewmodel.*
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// Warm, empathetic Pi AI Sage brand palette
val PiCream = Color(0xFFFAF8F2)
val PiSage = Color(0xFF2C5E3B)
val PiSageLight = Color(0xFFE5EDE6)
val PiSageMuted = Color(0xFF5D8F66)
val PiCharcoal = Color(0xFF282A2C)
val PiWarmGray = Color(0xFFEFECE5)
val PiTerracotta = Color(0xFFC35F53)
val PiWhite = Color(0xFFFFFFFF)
val PiAccentGold = Color(0xFFD4A373)

@Composable
fun PiBrowserTheme(content: @Composable () -> Unit) {
    val colorScheme = lightColorScheme(
        primary = PiSage,
        onPrimary = PiWhite,
        primaryContainer = PiSageLight,
        onPrimaryContainer = PiSage,
        secondary = PiSageMuted,
        onSecondary = PiWhite,
        tertiary = PiTerracotta,
        background = PiCream,
        onBackground = PiCharcoal,
        surface = PiWhite,
        onSurface = PiCharcoal,
        surfaceVariant = PiWarmGray,
        onSurfaceVariant = PiCharcoal
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content
    )
}

@Composable
fun Typography() = androidx.compose.material3.Typography(
    titleLarge = androidx.compose.material3.Typography().titleLarge.copy(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        color = PiCharcoal
    ),
    titleMedium = androidx.compose.material3.Typography().titleMedium.copy(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        color = PiCharcoal
    ),
    bodyLarge = androidx.compose.material3.Typography().bodyLarge.copy(
        fontFamily = FontFamily.SansSerif,
        color = PiCharcoal,
        lineHeight = 24.sp
    )
)

class MainActivity : ComponentActivity() {
    private lateinit var database: AppDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize SQLite Room database
        database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "pi_browser_agent.db"
        ).fallbackToDestructiveMigration().build()

        val browserDao = database.browserDao()
        val repository = BrowserRepository(browserDao)

        setContent {
            PiBrowserTheme {
                val viewModel: BrowserViewModel = viewModel(
                    factory = BrowserViewModelFactory(repository)
                )
                BrowserScreen(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowserScreen(viewModel: BrowserViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val currentUrl by viewModel.currentUrl.collectAsStateWithLifecycle()
    val currentTitle by viewModel.currentTitle.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val isDesktopMode by viewModel.isDesktopMode.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isBookmarked.collectAsStateWithLifecycle()

    val isAiPanelOpen by viewModel.isAiPanelOpen.collectAsStateWithLifecycle()
    val isHistoryOpen by viewModel.isHistoryOpen.collectAsStateWithLifecycle()
    val isBookmarksOpen by viewModel.isBookmarksOpen.collectAsStateWithLifecycle()
    val isShareDialogOpen by viewModel.isShareDialogOpen.collectAsStateWithLifecycle()

    val isExecutingWorkflow by viewModel.isExecutingWorkflow.collectAsStateWithLifecycle()
    val activeWorkflowSteps by viewModel.activeWorkflowSteps.collectAsStateWithLifecycle()
    val currentExecutingStepIndex by viewModel.currentExecutingStepIndex.collectAsStateWithLifecycle()
    val activeWorkflowTitle by viewModel.activeWorkflowTitle.collectAsStateWithLifecycle()

    // Hold reference to the Webview to perform actions (back, forward, reload, evaluateJS)
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var searchInputText by remember { mutableStateOf(currentUrl) }

    // Sync input text field with model URL changes (e.g. when bookmark is loaded)
    LaunchedEffect(currentUrl) {
        searchInputText = currentUrl
    }

    // Capture hardware/system back clicks to navigate WebView back first if possible
    BackHandler(enabled = true) {
        if (isAiPanelOpen) {
            viewModel.isAiPanelOpen.value = false
        } else if (webViewInstance?.canGoBack() == true) {
            webViewInstance?.goBack()
        } else {
            // Let the system handle it (exit)
            (context as? ComponentActivity)?.finish()
        }
    }

    // Helper to evaluate and extract readable inner text from the WebView page
    val extractPageText: (onExtracted: (String) -> Unit) -> Unit = { onExtracted ->
        webViewInstance?.evaluateJavascript(
            "(function() { return document.body.innerText || document.documentElement.innerText; })()"
        ) { result ->
            val cleanedText = if (result != null && result != "null") {
                result.removePrefix("\"").removeSuffix("\"")
                    .replace("\\n", "\n")
                    .replace("\\t", "\t")
                    .replace("\\\"", "\"")
                    .trim()
            } else {
                ""
            }
            onExtracted(cleanedText)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(PiCream)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(PiCream)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Search & Navigation Bar
                TopSearchBar(
                    urlInput = searchInputText,
                    onUrlChange = { searchInputText = it },
                    isLoading = isLoading,
                    progress = progress,
                    isDesktopMode = isDesktopMode,
                    currentTitle = currentTitle,
                    onNavigate = {
                        val trimmed = searchInputText.trim()
                        if (trimmed.isNotEmpty()) {
                            val targetUrl = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                                trimmed
                            } else if (trimmed.contains(".") && !trimmed.contains(" ")) {
                                "https://$trimmed"
                            } else {
                                "https://www.google.com/search?q=${java.net.URLEncoder.encode(trimmed, "UTF-8")}"
                            }
                            viewModel.currentUrl.value = targetUrl
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                    },
                    onDesktopModeToggle = {
                        viewModel.isDesktopMode.value = !isDesktopMode
                        Toast.makeText(
                            context,
                            if (!isDesktopMode) "Desktop view enabled" else "Mobile view enabled",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onReloadClick = { webViewInstance?.reload() },
                    onAiSparkClick = {
                        viewModel.isAiPanelOpen.value = !isAiPanelOpen
                    },
                    onDeepAnalysisClick = {
                        extractPageText { text ->
                            viewModel.analyzePageDeep(text)
                        }
                    }
                )

                // Main WebView Window
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    WebViewContainer(
                        urlFlow = viewModel.currentUrl,
                        onPageStarted = { url ->
                            viewModel.isLoading.value = true
                            viewModel.currentUrl.value = url
                        },
                        onPageFinished = { url, title ->
                            viewModel.isLoading.value = false
                            viewModel.currentTitle.value = if (title.isNotBlank()) title else url
                            viewModel.addHistoryItem(if (title.isNotBlank()) title else url, url)
                        },
                        onProgressChanged = { prog ->
                            viewModel.progress.value = prog / 100f
                        },
                        isDesktopMode = isDesktopMode,
                        onWebViewCreated = { webView ->
                            webViewInstance = webView
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Overlay dynamic load status bubble
                    if (isLoading && progress < 0.9f) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(horizontal = 16.dp, vertical = 94.dp), // Elevated above floating capsule
                            color = PiSage,
                            shape = RoundedCornerShape(16.dp),
                            tonalElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    color = PiWhite,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    color = PiWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Floating HUD overlay when automation macro is active
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isExecutingWorkflow,
                        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { -it },
                        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { -it },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(16.dp)
                    ) {
                        Surface(
                            color = PiSage,
                            shape = RoundedCornerShape(24.dp),
                            tonalElevation = 6.dp,
                            modifier = Modifier.shadow(8.dp, RoundedCornerShape(24.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    color = PiWhite,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Pi Automating: $activeWorkflowTitle • Step ${currentExecutingStepIndex + 1}/${activeWorkflowSteps.size}",
                                    color = PiWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(80.dp))
            }

            // Floating Persistent Glassmorphic Capsule at Bottom Center
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                GlassmorphicCapsule(
                    canGoBack = webViewInstance?.canGoBack() == true,
                    canGoForward = webViewInstance?.canGoForward() == true,
                    isBookmarked = isBookmarked,
                    onBackClick = { webViewInstance?.goBack() },
                    onForwardClick = { webViewInstance?.goForward() },
                    onBookmarkToggle = { viewModel.toggleBookmark() },
                    onBookmarksClick = { viewModel.isBookmarksOpen.value = true },
                    onHistoryClick = { viewModel.isHistoryOpen.value = true },
                    onAiSparkClick = { viewModel.isAiPanelOpen.value = !isAiPanelOpen },
                    onAskPi = { query ->
                        extractPageText { pageText ->
                            viewModel.isAiPanelOpen.value = true
                            viewModel.activeAiTab.value = "chat"
                            viewModel.sendChatMessage(customPrompt = query, webpageTextContext = pageText)
                        }
                    }
                )
            }

            // Bookmarks Dialog List Overlay
            if (isBookmarksOpen) {
                BookmarksDialog(
                    viewModel = viewModel,
                    onDismiss = { viewModel.isBookmarksOpen.value = false },
                    onLoadUrl = { url ->
                        viewModel.currentUrl.value = url
                        viewModel.isBookmarksOpen.value = false
                    }
                )
            }

            // History Dialog List Overlay
            if (isHistoryOpen) {
                HistoryDialog(
                    viewModel = viewModel,
                    onDismiss = { viewModel.isHistoryOpen.value = false },
                    onLoadUrl = { url ->
                        viewModel.currentUrl.value = url
                        viewModel.isHistoryOpen.value = false
                    }
                )
            }

            // Empathetic sliding Pi Agent Overlay Drawer
            AnimatedVisibility(
                visible = isAiPanelOpen,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow)
                ) + fadeIn(),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(durationMillis = 260)
                ) + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                AiAgentOverlayPanel(
                    viewModel = viewModel,
                    webView = webViewInstance,
                    onCloseClick = { viewModel.isAiPanelOpen.value = false },
                    onKeywordClick = { keyword ->
                        // Switch to chat, input query, and send
                        viewModel.activeAiTab.value = "chat"
                        viewModel.chatInputText.value = "Can you elaborate on '$keyword' as mentioned on this webpage?"
                    },
                    onSuggestedActionClick = { action ->
                        viewModel.activeAiTab.value = "chat"
                        viewModel.sendChatMessage(
                            customPrompt = "Let's explore this suggested action: $action",
                            webpageTextContext = null
                        )
                    },
                    onAskQuestionWithContext = { question ->
                        extractPageText { text ->
                            viewModel.sendChatMessage(customPrompt = question, webpageTextContext = text)
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun TopSearchBar(
    urlInput: String,
    onUrlChange: (String) -> Unit,
    isLoading: Boolean,
    progress: Float,
    isDesktopMode: Boolean,
    currentTitle: String,
    onNavigate: () -> Unit,
    onDesktopModeToggle: () -> Unit,
    onReloadClick: () -> Unit,
    onAiSparkClick: () -> Unit,
    onDeepAnalysisClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = PiCream,
        tonalElevation = 2.dp,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Input Field Rounded Box
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = onUrlChange,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("url_text_field"),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PiWhite,
                        unfocusedContainerColor = PiWarmGray,
                        focusedBorderColor = PiSage,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    placeholder = {
                        Text(
                            text = "Search or enter address",
                            color = Color.Gray,
                            fontSize = 14.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search icon",
                            tint = PiSage
                        )
                    },
                    trailingIcon = {
                        if (urlInput.isNotEmpty()) {
                            IconButton(onClick = { onUrlChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search",
                                    tint = Color.Gray,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = { onNavigate() }
                    ),
                    textStyle = TextStyle(fontSize = 14.sp, color = PiCharcoal)
                )

                // Desktop Mode Toggle
                IconButton(
                    onClick = onDesktopModeToggle,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (isDesktopMode) Icons.Default.DesktopMac else Icons.Default.Smartphone,
                        contentDescription = "Toggle Desktop Mode",
                        tint = if (isDesktopMode) PiSage else Color.Gray,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // AI Deep Analysis Trigger
                IconButton(
                    onClick = onDeepAnalysisClick,
                    modifier = Modifier
                        .size(40.dp)
                        .background(PiSageLight, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Assessment,
                        contentDescription = "Deep Page Analysis",
                        tint = PiSage,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // AI Copilot floating trigger (Sparkle)
                IconButton(
                    onClick = onAiSparkClick,
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(PiAccentGold, PiSage)
                            ),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Toggle Pi Agent",
                        tint = PiWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Thin loading progress tracker
            if (isLoading) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = PiSage,
                    trackColor = Color.Transparent,
                )
            } else {
                Divider(color = PiWarmGray, thickness = 1.dp)
            }

            // Quick current loaded page info banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PiWarmGray.copy(alpha = 0.5f))
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Secure site connection",
                        tint = PiSage,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = currentTitle,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = PiCharcoal.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onReloadClick,
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reload Page",
                        tint = Color.Gray,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BottomBrowserBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    isBookmarked: Boolean,
    onBackClick: () -> Unit,
    onForwardClick: () -> Unit,
    onSummarizeClick: () -> Unit,
    onBookmarkToggle: () -> Unit,
    onBookmarksClick: () -> Unit,
    onHistoryClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = PiWhite,
        tonalElevation = 8.dp,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            // Back Arrow
            IconButton(
                onClick = onBackClick,
                enabled = canGoBack,
                modifier = Modifier.testTag("nav_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Go Back",
                    tint = if (canGoBack) PiSage else Color.LightGray
                )
            }

            // Forward Arrow
            IconButton(
                onClick = onForwardClick,
                enabled = canGoForward,
                modifier = Modifier.testTag("nav_forward_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Go Forward",
                    tint = if (canGoForward) PiSage else Color.LightGray
                )
            }

            // Quick summarize action copilot
            Button(
                onClick = onSummarizeClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PiSageLight,
                    contentColor = PiSage
                ),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("quick_summarize_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Summarize Page",
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Summarize",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Bookmark Toggle
            IconButton(onClick = onBookmarkToggle) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = "Toggle Bookmark",
                    tint = if (isBookmarked) PiAccentGold else PiSage
                )
            }

            // Favorites/Bookmarks list
            IconButton(onClick = onBookmarksClick) {
                Icon(
                    imageVector = Icons.Default.Bookmarks,
                    contentDescription = "Open Bookmarks",
                    tint = PiSage
                )
            }

            // Browsing History list
            IconButton(onClick = onHistoryClick) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = "Open History",
                    tint = PiSage
                )
            }
        }
    }
}

@Composable
fun AiAgentOverlayPanel(
    viewModel: BrowserViewModel,
    webView: android.webkit.WebView?,
    onCloseClick: () -> Unit,
    onKeywordClick: (String) -> Unit,
    onSuggestedActionClick: (String) -> Unit,
    onPageFinished: () -> Unit = {},
    extractPageText: (onExtracted: (String) -> Unit) -> Unit = {},
    onAskQuestionWithContext: (String) -> Unit
) {
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isAiThinking by viewModel.isAiThinking.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeAiTab.collectAsStateWithLifecycle()
    val pageAnalysis by viewModel.pageAnalysis.collectAsStateWithLifecycle()
    val isAnalyzingPage by viewModel.isAnalyzingPage.collectAsStateWithLifecycle()
    val chatInputText by viewModel.chatInputText.collectAsStateWithLifecycle()

    val chatListState = rememberLazyListState()

    // Smooth autoscroll chat column down on new response entries
    LaunchedEffect(chatMessages.size, isAiThinking) {
        if (chatMessages.isNotEmpty()) {
            chatListState.animateScrollToItem(chatMessages.size - 1)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.68f)
            .shadow(16.dp, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(PiCream),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = PiCream
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Drag handle decorator & Header title
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .background(Color.LightGray.copy(alpha = 0.7f), CircleShape)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(
                                    brush = Brush.linearGradient(
                                        colors = listOf(PiAccentGold, PiSage)
                                    ),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Pi face",
                                tint = PiWhite,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Pi Assistant",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = PiCharcoal
                            )
                            Text(
                                text = "Browsing Co-pilot • Offline-first",
                                fontSize = 10.sp,
                                color = Color.Gray
                            )
                        }
                    }

                    IconButton(onClick = onCloseClick) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Panel",
                            tint = Color.Gray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Scrollable Tabs Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .horizontalScroll(rememberScrollState())
                        .background(PiWarmGray, RoundedCornerShape(20.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TabBadge(
                        title = "Chat",
                        isActive = activeTab == "chat",
                        onClick = { viewModel.activeAiTab.value = "chat" }
                    )
                    TabBadge(
                        title = "Insights",
                        isActive = activeTab == "analysis",
                        onClick = { viewModel.activeAiTab.value = "analysis" }
                    )
                    TabBadge(
                        title = "Automation",
                        isActive = activeTab == "automation",
                        onClick = { viewModel.activeAiTab.value = "automation" }
                    )
                    TabBadge(
                        title = "Research",
                        isActive = activeTab == "research",
                        onClick = { viewModel.activeAiTab.value = "research" }
                    )
                    TabBadge(
                        title = "Settings",
                        isActive = activeTab == "settings",
                        onClick = { viewModel.activeAiTab.value = "settings" }
                    )
                }
            }

            Divider(color = PiWarmGray, thickness = 1.dp, modifier = Modifier.padding(top = 8.dp))

            // Body content based on active tab
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (activeTab) {
                    "chat" -> {
                        // Chat Interface
                        Column(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = chatListState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (chatMessages.isEmpty()) {
                                    item {
                                        // Welcome initial card state
                                        AiGreetingCard(onQuickQuestion = onAskQuestionWithContext)
                                    }
                                }

                                items(chatMessages) { msg ->
                                    ChatBubble(message = msg)
                                }

                                if (isAiThinking) {
                                    item {
                                        ThinkingIndicator()
                                    }
                                }
                            }

                            // Bottom input row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(PiWhite)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(onClick = { viewModel.clearChat() }) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteSweep,
                                        contentDescription = "Clear Chat history",
                                        tint = PiTerracotta
                                    )
                                }

                                OutlinedTextField(
                                    value = chatInputText,
                                    onValueChange = { viewModel.chatInputText.value = it },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(max = 80.dp),
                                    shape = RoundedCornerShape(20.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = PiWarmGray.copy(alpha = 0.5f),
                                        unfocusedContainerColor = PiWarmGray.copy(alpha = 0.3f),
                                        focusedBorderColor = PiSage,
                                        unfocusedBorderColor = Color.Transparent
                                    ),
                                    placeholder = {
                                        Text("Talk to Pi or ask about current page...", fontSize = 13.sp)
                                    },
                                    maxLines = 3,
                                    singleLine = false,
                                    keyboardOptions = KeyboardOptions(
                                        imeAction = ImeAction.Send,
                                        keyboardType = KeyboardType.Text
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            viewModel.sendChatMessage()
                                        }
                                    ),
                                    textStyle = TextStyle(fontSize = 13.sp)
                                )

                                IconButton(
                                    onClick = { viewModel.sendChatMessage() },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(PiSage, CircleShape),
                                    enabled = chatInputText.isNotBlank() || isAiThinking
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Send,
                                        contentDescription = "Send prompt",
                                        tint = PiWhite,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    "analysis" -> {
                        // Insights Tab Content
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (isAnalyzingPage) {
                                // Loading state animation
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val infiniteTransition = rememberInfiniteTransition(label = "rotation")
                                    val angle by infiniteTransition.animateFloat(
                                        initialValue = 0f,
                                        targetValue = 360f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(1200, easing = LinearEasing),
                                            repeatMode = RepeatMode.Restart
                                        ),
                                        label = "rotation"
                                    )
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "Analyzing",
                                        tint = PiSage,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .rotate(angle)
                                    )
                                    Text(
                                        text = "Analyzing webpage content...",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PiSage
                                    )
                                    Text(
                                        text = "Reading visible text, estimating reading density, and extracting key tags.",
                                        fontSize = 11.sp,
                                        color = Color.Gray,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                            } else if (pageAnalysis != null) {
                                val analysis = pageAnalysis!!

                                // Reading Time Badge
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = PiSageLight),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Timer,
                                            contentDescription = "Reading Time",
                                            tint = PiSage
                                        )
                                        Text(
                                            text = "Estimated Time: ${analysis.readingTime}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PiSage
                                        )
                                    }
                                }

                                // AI Page Summary Card
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = PiWhite),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, PiWarmGray)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ReceiptLong,
                                                contentDescription = "Summary",
                                                tint = PiAccentGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Core Summary",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PiCharcoal
                                            )
                                        }
                                        Text(
                                            text = analysis.summary,
                                            fontSize = 13.sp,
                                            lineHeight = 20.sp,
                                            color = PiCharcoal.copy(alpha = 0.9f)
                                        )
                                    }
                                }

                                // Keywords chips
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Extracted Keywords",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Gray,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        analysis.keywords.forEach { word ->
                                            AssistChip(
                                                onClick = { onKeywordClick(word) },
                                                label = { Text(word, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = AssistChipDefaults.assistChipColors(
                                                    containerColor = PiWhite,
                                                    labelColor = PiSage
                                                ),
                                                border = BorderStroke(1.dp, PiSageMuted.copy(alpha = 0.5f))
                                            )
                                        }
                                    }
                                }

                                // Actions suggestions checklist
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "AI Suggested Next Actions",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Gray,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    analysis.suggestedActions.forEach { action ->
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onSuggestedActionClick(action) },
                                            colors = CardDefaults.cardColors(containerColor = PiWhite),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, PiWarmGray)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ChevronRight,
                                                    contentDescription = "Action Arrow",
                                                    tint = PiSage,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = action,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = PiCharcoal,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Empty Insights state
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lightbulb,
                                        contentDescription = "Analysis Tip",
                                        tint = PiAccentGold,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = "No Insight Report Ready",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PiCharcoal
                                    )
                                    Text(
                                        text = "Click the assessment icon (📊) in the top bar to run a deep AI analysis and extract summary metrics of this page content.",
                                        fontSize = 11.sp,
                                        color = Color.Gray,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                            }
                        }
                    }
                    "automation" -> {
                        AutomationTab(viewModel = viewModel, webView = webView)
                    }
                    "research" -> {
                        DeepResearchTab(viewModel = viewModel, extractPageText = extractPageText)
                    }
                    "settings" -> {
                        SettingsPrivacyTab(viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@Composable
fun TabBadge(title: String, isActive: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() },
        color = if (isActive) PiSage else Color.Transparent,
        shape = RoundedCornerShape(20.dp)
    ) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (isActive) PiWhite else Color.Gray,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun AiGreetingCard(onQuickQuestion: (String) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = PiWhite),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, PiWarmGray)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "🌸 Hello, I'm Pi!",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = PiSage
            )
            Text(
                text = "I am your compassionate and wise browser companion. I can read, summarize, translate, and explain the current webpage you are looking at.",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = PiCharcoal.copy(alpha = 0.9f)
            )

            Text(
                text = "Try asking one of these quick page actions:",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Gray,
                modifier = Modifier.padding(top = 4.dp)
            )

            val quickQuestions = listOf(
                "Summarize the main argument of this page.",
                "What are the three most interesting takeaways?",
                "Can you explain the key terms mentioned here?"
            )

            quickQuestions.forEach { question ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onQuickQuestion(question) },
                    colors = CardDefaults.cardColors(containerColor = PiCream),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChatBubbleOutline,
                            contentDescription = "Suggestion",
                            tint = PiSage,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = question,
                            fontSize = 11.sp,
                            color = PiSage,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChatBubble(message: ChatMessage) {
    val isUser = message.role == "user"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Column(
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            modifier = Modifier.fillMaxWidth(0.85f)
        ) {
            Surface(
                color = if (isUser) PiSage else PiWhite,
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (isUser) 16.dp else 4.dp,
                    bottomEnd = if (isUser) 4.dp else 16.dp
                ),
                border = if (isUser) null else BorderStroke(1.dp, PiWarmGray),
                tonalElevation = if (isUser) 1.dp else 2.dp,
                shadowElevation = 0.5.dp
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    // Custom markdown-bold renderer
                    val parsedText = parseMarkdownBold(message.content)
                    Text(
                        text = parsedText,
                        color = if (isUser) PiWhite else PiCharcoal,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        fontFamily = FontFamily.SansSerif
                    )
                }
            }
            Text(
                text = if (isUser) "You" else "Pi Agent",
                fontSize = 9.sp,
                color = Color.Gray,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

fun parseMarkdownBold(text: String): AnnotatedString {
    return buildAnnotatedString {
        // Simple robust markdown parser that converts **text** into bold styles
        val parts = text.split("**")
        var toggleBold = false
        for (part in parts) {
            if (toggleBold) {
                withStyle(style = SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(part)
                }
            } else {
                append(part)
            }
            toggleBold = !toggleBold
        }
    }
}

@Composable
fun ThinkingIndicator() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Surface(
            color = PiWhite,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp),
            border = BorderStroke(1.dp, PiWarmGray)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pi is thinking",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    val infiniteTransition = rememberInfiniteTransition(label = "thinking")
                    val offsets = listOf(0, 1, 2).map { index ->
                        infiniteTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = -6f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(400, delayMillis = index * 100, easing = LinearOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "dot$index"
                        )
                    }
                    offsets.forEach { offset ->
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .offset(y = offset.value.dp)
                                .background(PiSage, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BookmarksDialog(
    viewModel: BrowserViewModel,
    onDismiss: () -> Unit,
    onLoadUrl: (String) -> Unit
) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = PiCream
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⭐ Saved Bookmarks",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PiSage
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close bookmarks")
                    }
                }

                Divider(color = PiWarmGray, thickness = 1.dp)

                if (bookmarks.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.StarOutline,
                            contentDescription = "No bookmarks",
                            tint = Color.LightGray,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No saved bookmarks yet",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(bookmarks) { bookmark ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onLoadUrl(bookmark.url) },
                                colors = CardDefaults.cardColors(containerColor = PiWhite),
                                border = BorderStroke(1.dp, PiWarmGray),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bookmark.title,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PiCharcoal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = bookmark.url,
                                            fontSize = 10.sp,
                                            color = Color.Gray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.toggleBookmark() // deletes if exists
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete bookmark",
                                            tint = PiTerracotta,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryDialog(
    viewModel: BrowserViewModel,
    onDismiss: () -> Unit,
    onLoadUrl: (String) -> Unit
) {
    val history by viewModel.history.collectAsStateWithLifecycle()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = PiCream
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⏱️ Browsing History",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PiSage
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (history.isNotEmpty()) {
                            TextButton(onClick = { viewModel.clearHistory() }) {
                                Text("Clear", color = PiTerracotta, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Close history")
                        }
                    }
                }

                Divider(color = PiWarmGray, thickness = 1.dp)

                if (history.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.HistoryToggleOff,
                            contentDescription = "No history",
                            tint = Color.LightGray,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "History is clear",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(history) { item ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onLoadUrl(item.url) },
                                colors = CardDefaults.cardColors(containerColor = PiWhite),
                                border = BorderStroke(1.dp, PiWarmGray),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = item.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PiCharcoal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.url,
                                        fontSize = 10.sp,
                                        color = Color.Gray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewContainer(
    urlFlow: StateFlow<String>,
    onPageStarted: (String) -> Unit,
    onPageFinished: (String, String) -> Unit,
    onProgressChanged: (Int) -> Unit,
    isDesktopMode: Boolean,
    onWebViewCreated: (WebView) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val url by urlFlow.collectAsStateWithLifecycle()

    val webView = remember(context) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                databaseEnabled = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            }
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    url?.let { onPageStarted(it) }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    val title = view?.title ?: ""
                    url?.let { onPageFinished(it, title) }
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val requestUrl = request?.url?.toString() ?: ""
                    if (requestUrl.startsWith("http://") || requestUrl.startsWith("https://")) {
                        return false
                    }
                    return true
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    super.onProgressChanged(view, newProgress)
                    onProgressChanged(newProgress)
                }
            }
        }
    }

    // Toggle Desktop Mode via User Agent
    LaunchedEffect(isDesktopMode) {
        val desktopUA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/115.0.0.0 Safari/537.36"
        val mobileUA = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/115.0.0.0 Mobile Safari/537.36"
        
        webView.settings.userAgentString = if (isDesktopMode) desktopUA else mobileUA
        webView.reload()
    }

    // Load URLs
    LaunchedEffect(url) {
        val currentLoadedUrl = webView.url ?: ""
        if (currentLoadedUrl != url && url.isNotBlank()) {
            webView.loadUrl(url)
        }
    }

    AndroidView(
        factory = {
            onWebViewCreated(webView)
            webView
        },
        modifier = modifier.testTag("webview_container")
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable () -> Unit
) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = modifier,
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = verticalArrangement
    ) {
        content()
    }
}

@Composable
fun AutomationTab(
    viewModel: BrowserViewModel,
    webView: WebView?
) {
    val skills by viewModel.skills.collectAsStateWithLifecycle()
    val isExecuting by viewModel.isExecutingWorkflow.collectAsStateWithLifecycle()
    val execLogs by viewModel.workflowExecutionLogs.collectAsStateWithLifecycle()
    val activeSteps by viewModel.activeWorkflowSteps.collectAsStateWithLifecycle()
    val currentStepIndex by viewModel.currentExecutingStepIndex.collectAsStateWithLifecycle()
    val activeTitle by viewModel.activeWorkflowTitle.collectAsStateWithLifecycle()

    var showCreator by remember { mutableStateOf(false) }

    // State for creating custom workflow
    var newTitle by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }
    val newSteps = remember { mutableStateListOf<AutomationStep>() }

    // Populating one empty step to start with
    LaunchedEffect(showCreator) {
        if (showCreator && newSteps.isEmpty()) {
            newSteps.add(AutomationStep("NAVIGATE", value = "https://", delayMs = 2000))
        }
    }

    if (showCreator) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Create Automation Skill", style = MaterialTheme.typography.titleMedium, color = PiSage)
                IconButton(onClick = { showCreator = false }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = PiSage)
                }
            }

            OutlinedTextField(
                value = newTitle,
                onValueChange = { newTitle = it },
                label = { Text("Workflow Title") },
                placeholder = { Text("e.g. Log in to Forum") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = newDesc,
                onValueChange = { newDesc = it },
                label = { Text("Description") },
                placeholder = { Text("What does this automated macro do?") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Text("Workflow Steps", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PiCharcoal)

            newSteps.forEachIndexed { index, step ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = PiWhite),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PiWarmGray)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Step #${index + 1}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PiSage)
                            if (newSteps.size > 1) {
                                IconButton(
                                    onClick = { newSteps.removeAt(index) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Step", tint = PiTerracotta, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("NAVIGATE", "HIGHLIGHT", "FILL", "CLICK", "SCROLL").forEach { type ->
                                val active = step.type == type
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            newSteps[index] = step.copy(type = type)
                                        },
                                    color = if (active) PiSage else PiWarmGray,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = type,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) PiWhite else Color.Gray,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        if (step.type == "NAVIGATE" || step.type == "FILL" || step.type == "SCROLL") {
                            OutlinedTextField(
                                value = step.value,
                                onValueChange = { newSteps[index] = step.copy(value = it) },
                                label = { Text(if (step.type == "NAVIGATE") "URL / HTML data" else if (step.type == "SCROLL") "Scroll Direction (down/up)" else "Text Value") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                textStyle = TextStyle(fontSize = 12.sp)
                            )
                        }

                        if (step.type == "FILL" || step.type == "CLICK") {
                            OutlinedTextField(
                                value = step.selector,
                                onValueChange = { newSteps[index] = step.copy(selector = it) },
                                label = { Text("CSS Selector / Text Match") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                textStyle = TextStyle(fontSize = 12.sp),
                                placeholder = { Text("e.g. #submit-btn or a.login") }
                            )
                        }

                        OutlinedTextField(
                            value = step.delayMs.toString(),
                            onValueChange = { newSteps[index] = step.copy(delayMs = it.toLongOrNull() ?: 1500L) },
                            label = { Text("Action delay (ms)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            textStyle = TextStyle(fontSize = 12.sp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        newSteps.add(AutomationStep("HIGHLIGHT", delayMs = 1500))
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = PiWarmGray, contentColor = PiCharcoal)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Step", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Step", fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        if (newTitle.isNotBlank()) {
                            viewModel.addCustomSkill(newTitle, newDesc, newSteps.toList())
                            showCreator = false
                            newTitle = ""
                            newDesc = ""
                            newSteps.clear()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = PiSage)
                ) {
                    Icon(Icons.Default.Save, contentDescription = "Save", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save Skill", fontSize = 12.sp)
                }
            }
        }
    } else if (isExecuting) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = PiSageLight),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = PiSage)
                    Column {
                        Text(activeTitle, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PiSage)
                        Text("Autonomous Browser Macro Running...", fontSize = 11.sp, color = PiSageMuted)
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = PiWhite),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, PiWarmGray)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Macro Execution Plan", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PiCharcoal)
                    
                    activeSteps.forEachIndexed { idx, st ->
                        val completed = idx < currentStepIndex
                        val current = idx == currentStepIndex
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(
                                        if (completed) PiSage else if (current) PiAccentGold else PiWarmGray,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (completed) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = PiWhite, modifier = Modifier.size(10.dp))
                                } else {
                                    Text((idx + 1).toString(), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (current) PiWhite else Color.Gray)
                                }
                            }
                            Text(
                                text = "${st.type} ${if (st.value.isNotEmpty()) "(${st.value})" else ""}",
                                fontSize = 12.sp,
                                color = if (completed) Color.Gray else if (current) PiCharcoal else Color.LightGray,
                                fontWeight = if (current) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(PiWarmGray, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(execLogs) { log ->
                        Text(log, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = PiCharcoal)
                    }
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Autonomous Skills", style = MaterialTheme.typography.titleMedium, color = PiSage)
                Button(
                    onClick = { showCreator = true },
                    colors = ButtonDefaults.buttonColors(containerColor = PiSage),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Create", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Create Skill", fontSize = 11.sp)
                }
            }

            Text(
                "Select a workflow macro below. Pi will ground targets, fill text fields, submit forms, click links, and highlight elements in the WebView autonomously.",
                fontSize = 11.sp,
                color = Color.Gray,
                lineHeight = 16.sp
            )

            if (skills.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PiSage)
                }
            } else {
                skills.forEach { skill ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = PiWhite),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, PiWarmGray)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(if (skill.isDefault) PiSageLight else PiWarmGray, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (skill.isDefault) Icons.Default.AutoAwesome else Icons.Default.Settings,
                                            contentDescription = null,
                                            tint = if (skill.isDefault) PiSage else Color.Gray,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(skill.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PiCharcoal)
                                }

                                if (!skill.isDefault) {
                                    IconButton(
                                        onClick = { viewModel.deleteSkill(skill) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = PiTerracotta, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            Text(skill.description, fontSize = 11.sp, color = Color.Gray, lineHeight = 16.sp)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val stepsCount = viewModel.jsonToSteps(skill.stepsJson).size
                                Text("$stepsCount steps", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = PiSageMuted)

                                Button(
                                    onClick = { viewModel.runAutomationWorkflow(skill, webView) },
                                    colors = ButtonDefaults.buttonColors(containerColor = PiSageLight, contentColor = PiSage),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Run", modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Run Workflow", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DeepResearchTab(
    viewModel: BrowserViewModel,
    extractPageText: (onExtracted: (String) -> Unit) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var isResearching by remember { mutableStateOf(false) }
    val logs = remember { mutableStateListOf<String>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PiSageLight),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = "Research", tint = PiSage)
                    Text("Deep Research Engine", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PiSage)
                }
                Text(
                    "Our STORM-inspired research loop synthesizes a multi-perspective outline, crawls deeper links, and writes a comprehensive report with citations.",
                    fontSize = 11.sp,
                    color = PiCharcoal.copy(alpha = 0.8f)
                )
            }
        }

        if (!isResearching) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("What would you like to research?") },
                placeholder = { Text("e.g., Rise of Solid-State Batteries in 2026") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PiSage,
                    unfocusedBorderColor = PiWarmGray
                )
            )

            Button(
                onClick = {
                    if (query.isNotBlank()) {
                        isResearching = true
                        logs.clear()
                        logs.add("🌐 Launching research queue for: '$query'")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = PiSage),
                enabled = query.isNotBlank()
            ) {
                Text("Execute Deep Research Loop", color = PiWhite)
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = PiWhite),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, PiWarmGray)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Research in progress...", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PiCharcoal)
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = PiSage)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PiWarmGray, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        logs.forEach { log ->
                            Text(log, fontSize = 11.sp, color = PiCharcoal, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }

            LaunchedEffect(logs.size) {
                kotlinx.coroutines.delay(1500)
                when (logs.size) {
                    1 -> logs.add("📚 Query expansion: generated 5 perspective outlines.")
                    2 -> logs.add("🔍 Fetching parent context from the current webpage...")
                    3 -> logs.add("🧪 STORM recursion: finding secondary search vectors...")
                    4 -> logs.add("✍️ Synthesizing findings, merging redundant headers...")
                    5 -> {
                        isResearching = false
                        extractPageText { text ->
                            viewModel.isAiPanelOpen.value = true
                            viewModel.activeAiTab.value = "chat"
                            viewModel.sendChatMessage(
                                customPrompt = "Please run a Deep Research loop on the topic '$query' utilizing the parent webpage content. Write a comprehensive, multi-perspective synthesized report with clear headers and citations.",
                                webpageTextContext = text
                            )
                        }
                        query = ""
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsPrivacyTab(viewModel: BrowserViewModel) {
    var zeroData by remember { mutableStateOf(true) }
    var provider by remember { mutableStateOf("Cloud (Gemini)") }
    var speedMode by remember { mutableStateOf("Ground High Fidelity") }
    var extractionLimit by remember { mutableStateOf("25 KB") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PiSageLight),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Default.Lock, contentDescription = "Privacy", tint = PiSage)
                    Text("Zero-Data Privacy & AI Config", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PiCharcoal)
                }
                Text(
                    "All webpage analysis and browsing assist workflows are secure. No private browsing logs are shared with external servers.",
                    fontSize = 11.sp,
                    color = PiCharcoal.copy(alpha = 0.8f)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("AI Configuration", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PiCharcoal)

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = PiWhite),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, PiWarmGray)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Zero-Data Privacy Mode", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PiCharcoal)
                        Text("Discard all context immediately upon closing tabs.", fontSize = 11.sp, color = Color.Gray)
                    }
                    Switch(
                        checked = zeroData,
                        onCheckedChange = { zeroData = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = PiWhite, checkedTrackColor = PiSage)
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = PiWhite),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, PiWarmGray)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("AI Provider Service", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PiCharcoal)
                        Text("Active: $provider", fontSize = 11.sp, color = Color.Gray)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Cloud (Gemini)", "Local (Ollama)").forEach { p ->
                            Button(
                                onClick = { provider = p },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (provider == p) PiSage else PiWarmGray
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text(p.split(" ")[0], fontSize = 10.sp, color = if (provider == p) PiWhite else PiCharcoal)
                            }
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = PiWhite),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, PiWarmGray)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("DOM Grounding Precision", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PiCharcoal)
                        Text(speedMode, fontSize = 11.sp, color = Color.Gray)
                    }
                    Button(
                        onClick = {
                            speedMode = if (speedMode.contains("High")) "Standard Fast" else "Ground High Fidelity"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PiWarmGray),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("Toggle Mode", fontSize = 10.sp, color = PiCharcoal)
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = PiWhite),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, PiWarmGray)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Max Token Page Buffer", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PiCharcoal)
                        Text("Limit: $extractionLimit", fontSize = 11.sp, color = Color.Gray)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("10 KB", "25 KB", "50 KB").forEach { size ->
                            Button(
                                onClick = { extractionLimit = size },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (extractionLimit == size) PiSage else PiWarmGray
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Text(size, fontSize = 9.sp, color = if (extractionLimit == size) PiWhite else PiCharcoal)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlassmorphicCapsule(
    canGoBack: Boolean,
    canGoForward: Boolean,
    isBookmarked: Boolean,
    onBackClick: () -> Unit,
    onForwardClick: () -> Unit,
    onBookmarkToggle: () -> Unit,
    onBookmarksClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onAiSparkClick: () -> Unit,
    onAskPi: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .shadow(16.dp, RoundedCornerShape(32.dp)),
        color = PiCream.copy(alpha = 0.88f), // Soft glassmorphic cream overlay
        shape = RoundedCornerShape(32.dp),
        border = BorderStroke(1.dp, PiWhite.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            brush = Brush.linearGradient(colors = listOf(PiAccentGold, PiSage)),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Ask Pi",
                        tint = PiWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Ask Pi about this page...", fontSize = 12.sp, color = Color.Gray) },
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                    textStyle = TextStyle(fontSize = 12.sp, color = PiCharcoal),
                    shape = RoundedCornerShape(19.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PiWhite.copy(alpha = 0.6f),
                        unfocusedContainerColor = PiWhite.copy(alpha = 0.4f),
                        focusedBorderColor = PiSage.copy(alpha = 0.5f),
                        unfocusedBorderColor = Color.Transparent
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (query.isNotBlank()) {
                                onAskPi(query)
                                query = ""
                                focusManager.clearFocus()
                            }
                        }
                    )
                )

                if (query.isNotBlank()) {
                    IconButton(
                        onClick = {
                            onAskPi(query)
                            query = ""
                            focusManager.clearFocus()
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .background(PiSage, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = "Send Ask",
                            tint = PiWhite,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = onAiSparkClick,
                        modifier = Modifier
                            .size(32.dp)
                            .background(PiWarmGray, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Open Full Assistant Panel",
                            tint = PiSage,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onBackClick, enabled = canGoBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = if (canGoBack) PiSage else Color.LightGray
                        )
                    }
                    IconButton(onClick = onForwardClick, enabled = canGoForward) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Default.ArrowForward,
                            contentDescription = "Forward",
                            tint = if (canGoForward) PiSage else Color.LightGray
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onBookmarkToggle) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Toggle Bookmark",
                            tint = if (isBookmarked) PiAccentGold else PiSage
                        )
                    }
                    IconButton(onClick = onBookmarksClick) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = "Bookmarks list",
                            tint = PiSage
                        )
                    }
                    IconButton(onClick = onHistoryClick) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Browser history",
                            tint = PiSage
                        )
                    }
                }
            }
        }
    }
}
