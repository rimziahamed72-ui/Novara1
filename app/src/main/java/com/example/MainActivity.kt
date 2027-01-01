package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.ui.NovaraDestination
import com.example.ui.NovaraViewModel
import com.example.ui.components.ActiveCaptureBanner
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DrawingScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveControlScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TestLabScreen
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.IonIndigo
import com.example.ui.theme.NovaraTheme
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            NovaraTheme {
                NovaraAppRoot()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaraAppRoot(viewModel: NovaraViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    val currentDest by viewModel.currentDestination.collectAsStateWithLifecycle()
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val captureState by viewModel.captureState.collectAsStateWithLifecycle()
    val accessibilitySnapshot by viewModel.accessibilitySnapshot.collectAsStateWithLifecycle()
    val isAccessibilityEnabled by viewModel.isAccessibilityEnabled.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val voiceSettings by viewModel.voiceSettings.collectAsStateWithLifecycle()
    val privacySettings by viewModel.privacySettings.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val actionLogs by viewModel.actionLogs.collectAsStateWithLifecycle()
    val errorLogs by viewModel.errorLogs.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val customTools by viewModel.customTools.collectAsStateWithLifecycle()
    val toolExecResult by viewModel.toolExecResult.collectAsStateWithLifecycle()
    val savedReplays by viewModel.savedReplays.collectAsStateWithLifecycle()
    val workspaceFiles by viewModel.workspaceFiles.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val attachedLabel by viewModel.attachedLabel.collectAsStateWithLifecycle()
    val screenAnalysis by viewModel.screenAnalysis.collectAsStateWithLifecycle()
    val isAnalyzingVision by viewModel.isAnalyzingVision.collectAsStateWithLifecycle()
    val drawDemoShape by viewModel.drawDemoShape.collectAsStateWithLifecycle()
    val generatedCanvasBitmap by viewModel.generatedCanvasBitmap.collectAsStateWithLifecycle()
    val isGeneratingImage by viewModel.isGeneratingImage.collectAsStateWithLifecycle()
    val imageGenError by viewModel.imageGenError.collectAsStateWithLifecycle()
    val uiNotice by viewModel.uiNotice.collectAsStateWithLifecycle()
    val hasCustomTtsKey by viewModel.hasCustomTtsKeyState.collectAsStateWithLifecycle()

    val mockAppName by viewModel.simulatedEngine.currentMockApp.collectAsStateWithLifecycle()
    val simElements by viewModel.simulatedEngine.elements.collectAsStateWithLifecycle()
    val simLastEvent by viewModel.simulatedEngine.lastEvent.collectAsStateWithLifecycle()

    var showHubSheet by remember { mutableStateOf(false) }

    // Refresh accessibility state when returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAccessibilityStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiNotice) {
        val msg = uiNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearNotice()
    }

    // Intercept system Back for secondary screens
    BackHandler(enabled = currentDest != NovaraDestination.HOME) {
        if (!viewModel.navigateBack()) {
            viewModel.navigateTo(NovaraDestination.HOME, clearStack = true)
        }
    }

    // Real Android Activity Result Launchers
    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            viewModel.startScreenCapture(result.resultCode, result.data!!)
            viewModel.postNotice("Screen awareness started")
        } else {
            viewModel.postNotice("Screen capture permission denied")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceInput { transcript ->
                viewModel.submitPrompt(transcript, asOperatorTask = true, navigateToChat = currentDest != NovaraDestination.CHAT)
            }
        } else {
            viewModel.postNotice("Microphone permission is required for voice commands.")
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImageFromUri(uri)
            viewModel.postNotice("Image attached for analysis")
            if (currentDest == NovaraDestination.FILES) {
                viewModel.navigateTo(NovaraDestination.CHAT)
            }
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.analyzeVideoFromUri(uri, "Analyze this video for key information and UI steps.")
        }
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val openIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, context.contentResolver.getType(uri) ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                context.startActivity(openIntent)
            } catch (_: Exception) {
                viewModel.postNotice("Selected document: ${uri.lastPathSegment ?: "file"}")
            }
        }
    }

    val triggerVoiceToggle: () -> Unit = {
        if (voiceState.isListening) {
            viewModel.stopVoiceInput()
        } else {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.startVoiceInput { transcript ->
                    viewModel.submitPrompt(transcript, asOperatorTask = true, navigateToChat = currentDest != NovaraDestination.CHAT)
                }
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        val mpm = context.getSystemService(MediaProjectionManager::class.java)
        screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
    }

    val triggerScreenShare: () -> Unit = {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val mpm = context.getSystemService(MediaProjectionManager::class.java)
            screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
        }
    }

    val openAccessibilitySettings: () -> Unit = {
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            viewModel.postNotice("Could not open Accessibility Settings")
        }
    }

    val primaryProviderName = providers.firstOrNull { it.isPrimary }?.displayName ?: "Gemini · Firebase AI Logic"

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianBase)) {
        val isExpanded = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBase,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isExpanded) {
                    NovaraBottomBar(
                        current = currentDest,
                        onSelect = { dest -> viewModel.navigateTo(dest) },
                        onOpenHub = { showHubSheet = true }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    NovaraRail(
                        current = currentDest,
                        onSelect = { dest -> viewModel.navigateTo(dest) }
                    )
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (captureState.isCapturing) {
                        ActiveCaptureBanner(
                            frameCount = captureState.frameCount,
                            onStopCapture = { viewModel.stopScreenCapture() },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (currentDest) {
                            NovaraDestination.HOME -> HomeScreen(
                                liveState = liveState,
                                captureState = captureState,
                                voiceState = voiceState,
                                isAccessibilityEnabled = isAccessibilityEnabled,
                                isOfflineMode = privacySettings.offlineMode,
                                isGenerating = isGenerating,
                                primaryProviderName = primaryProviderName,
                                attachedLabel = attachedLabel,
                                onSubmitCommand = { cmd, op -> viewModel.submitPrompt(cmd, asOperatorTask = op, navigateToChat = true) },
                                onStopAll = {
                                    viewModel.stopGeneration()
                                    viewModel.stopOperator()
                                },
                                onToggleVoice = triggerVoiceToggle,
                                onAttachImage = { imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                onClearAttachment = { viewModel.clearAttachment() },
                                onNavigate = { viewModel.navigateTo(it) }
                            )
                            NovaraDestination.CHAT -> ChatScreen(
                                messages = messages,
                                streamingText = streamingText,
                                isGenerating = isGenerating,
                                deepThinkingEnabled = privacySettings.deepThinkingEnabled,
                                isOfflineMode = privacySettings.offlineMode,
                                voiceState = voiceState,
                                attachedLabel = attachedLabel,
                                onToggleDeepThinking = { viewModel.updatePrivacySettings(privacySettings.copy(deepThinkingEnabled = !privacySettings.deepThinkingEnabled)) },
                                onSend = { text, op -> viewModel.submitPrompt(text, asOperatorTask = op) },
                                onStopGeneration = { viewModel.stopGeneration() },
                                onNewChat = { viewModel.startNewConversation() },
                                onPickImage = { imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                onPickVideo = { videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                onClearAttachment = { viewModel.clearAttachment() },
                                onToggleVoice = triggerVoiceToggle,
                                onSpeakMessage = { viewModel.speakText(it) },
                                onStopSpeaking = { viewModel.stopSpeaking() },
                                onEditMessage = { id, content -> viewModel.editMessageContent(id, content) },
                                onDeleteMessage = { id -> viewModel.deleteMessage(id) }
                            )
                            NovaraDestination.LIVE -> LiveControlScreen(
                                liveState = liveState,
                                captureState = captureState,
                                accessibilitySnapshot = accessibilitySnapshot,
                                isAccessibilityEnabled = isAccessibilityEnabled,
                                screenAnalysis = screenAnalysis,
                                isAnalyzingVision = isAnalyzingVision,
                                actionLogs = actionLogs,
                                onStartScreenShare = triggerScreenShare,
                                onStopScreenShare = { viewModel.stopScreenCapture() },
                                onCaptureNow = { viewModel.captureCurrentFrameNow() },
                                onReadLiveUi = { viewModel.refreshLiveUiNodes() },
                                onOpenAccessibilitySettings = openAccessibilitySettings,
                                onAnalyzeCurrentFrame = {
                                    val bmp = captureState.lastFrame
                                    if (bmp != null && !bmp.isRecycled) {
                                        viewModel.analyzeBitmapFrame(bmp, "Live MediaProjection frame", isSimulated = false)
                                    } else {
                                        viewModel.postNotice("Start screen sharing and capture a live frame first.")
                                    }
                                },
                                onExecuteLiveCommand = { cmd ->
                                    viewModel.submitPrompt(cmd, asOperatorTask = true, simulatedMode = false, navigateToChat = false)
                                },
                                onPauseControl = { viewModel.pauseOperator() },
                                onResumeControl = { viewModel.resumeOperator() },
                                onStopControl = { viewModel.stopOperator() }
                            )
                            NovaraDestination.DRAW -> DrawingScreen(
                                pendingDemoShape = drawDemoShape,
                                generatedBitmap = generatedCanvasBitmap,
                                isGeneratingImage = isGeneratingImage,
                                imageGenError = imageGenError,
                                onConsumeDemoShape = { viewModel.consumeDrawDemoShape() },
                                onSaveDrawing = { bmp -> viewModel.saveDrawingBitmap(bmp) },
                                onGenerateImage = { prompt, ratio -> viewModel.generateDrawingBackground(prompt, ratio) },
                                onClearGeneratedImage = { viewModel.clearGeneratedCanvasBitmap() }
                            )
                            NovaraDestination.FILES -> FilesScreen(
                                files = workspaceFiles,
                                onPickImageForVision = { imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                onPickVideoForAnalysis = { videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                onPickDocument = { docPickerLauncher.launch(arrayOf("*/*")) },
                                onDeleteFile = { viewModel.deleteLocalFile(it) }
                            )
                            NovaraDestination.HISTORY -> HistoryScreen(
                                conversations = conversations,
                                actionLogs = actionLogs,
                                errorLogs = errorLogs,
                                onOpenConversation = { id ->
                                    viewModel.selectConversation(id)
                                    viewModel.navigateTo(NovaraDestination.CHAT)
                                },
                                onRenameConversation = { id, t -> viewModel.renameConversation(id, t) },
                                onExportConversation = { viewModel.exportConversationToFile(it) },
                                onDeleteConversation = { viewModel.deleteConversation(it) },
                                onClearLogs = { viewModel.clearLogs() }
                            )
                            NovaraDestination.TEST_LAB -> TestLabScreen(
                                mockAppName = mockAppName,
                                elements = simElements,
                                lastEvent = simLastEvent,
                                liveState = liveState,
                                replays = savedReplays,
                                simLogs = actionLogs.filter { it.isSimulated },
                                screenAnalysis = screenAnalysis,
                                isAnalyzingVision = isAnalyzingVision,
                                onRunSampleSequence = { viewModel.runSampleTestSequence() },
                                onRunVisionTest = {
                                    val bmp = viewModel.simulatedEngine.renderToBitmap()
                                    viewModel.analyzeBitmapFrame(bmp, "Simulated Test Lab screen", isSimulated = true)
                                },
                                onTapSimulatedElement = { el -> viewModel.simulatedEngine.handleTap(el.normX, el.normY, el.label) },
                                onResetSimulated = { viewModel.simulatedEngine.resetScreen() },
                                onRunPromptSimulated = { cmd -> viewModel.submitPrompt(cmd, asOperatorTask = true, simulatedMode = true) },
                                onReplay = { viewModel.replaySaved(it) },
                                onDeleteReplay = { viewModel.deleteReplay(it) }
                            )
                            NovaraDestination.SETTINGS -> SettingsScreen(
                                providers = providers,
                                customTools = customTools,
                                toolExecResult = toolExecResult,
                                voiceSettings = voiceSettings,
                                voiceState = voiceState,
                                privacySettings = privacySettings,
                                isAccessibilityEnabled = isAccessibilityEnabled,
                                hasProviderKey = { viewModel.hasProviderKey(it) },
                                hasToolToken = { viewModel.hasToolToken(it) },
                                hasCustomTtsKey = hasCustomTtsKey,
                                onSaveProvider = { p, key -> viewModel.saveProvider(p, key) },
                                onDeleteProvider = { viewModel.deleteProvider(it) },
                                onSetPrimaryProvider = { viewModel.setPrimaryProvider(it) },
                                onSetBackupProvider = { viewModel.setBackupProvider(it) },
                                onTestProvider = { viewModel.testProvider(it) },
                                onSaveTool = { t, tok -> viewModel.saveCustomTool(t, tok) },
                                onDeleteTool = { viewModel.deleteCustomTool(it) },
                                onTestTool = { viewModel.testCustomTool(it) },
                                onUpdateVoice = { vs, key -> viewModel.updateVoiceSettings(vs, key) },
                                onTestVoice = { viewModel.speakText(it) },
                                onStopVoice = { viewModel.stopSpeaking() },
                                onUpdatePrivacy = { viewModel.updatePrivacySettings(it) },
                                onOpenAccessibilitySettings = openAccessibilitySettings
                            )
                        }
                    }
                }
            }
        }
    }

    // Hub Sheet (Files, History, Test Lab, Settings)
    if (showHubSheet) {
        ModalBottomSheet(
            onDismissRequest = { showHubSheet = false },
            containerColor = ObsidianElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Novara Hub", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(4.dp))
                HubRowItem("Files & Media", "SAF picker, photos, videos & saved drawings", Icons.Rounded.FolderOpen, IonIndigo) {
                    showHubSheet = false
                    viewModel.navigateTo(NovaraDestination.FILES)
                }
                HubRowItem("History & Logs", "Conversations, action plans & errors", Icons.Rounded.History, EmeraldSignal) {
                    showHubSheet = false
                    viewModel.navigateTo(NovaraDestination.HISTORY)
                }
                HubRowItem("Test Lab", "Simulated phone screen & safe replay runner", Icons.Rounded.Science, AmberPulse) {
                    showHubSheet = false
                    viewModel.navigateTo(NovaraDestination.TEST_LAB)
                }
                HubRowItem("Settings & Providers", "AI models, voices, custom APIs & security", Icons.Rounded.Settings, ElectricCyan) {
                    showHubSheet = false
                    viewModel.navigateTo(NovaraDestination.SETTINGS)
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Global Safety Confirmation Dialog
    val pendingConfirm = liveState.pendingConfirmation
    if (pendingConfirm != null) {
        AlertDialog(
            onDismissRequest = { viewModel.resolveConfirmation(false) },
            title = { Text("Confirm Sensitive Action") },
            text = {
                Text(
                    "${pendingConfirm.reason}\n\nTarget: ${pendingConfirm.step.target}\nMode: ${if (pendingConfirm.isSimulated) "SIMULATED" else "LIVE DEVICE"}"
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.resolveConfirmation(true) }) {
                    Text("Approve", color = AmberPulse)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.resolveConfirmation(false) }) {
                    Text("Cancel", color = CrimsonAlert)
                }
            }
        )
    }
}

@Composable
private fun NovaraBottomBar(
    current: NovaraDestination,
    onSelect: (NovaraDestination) -> Unit,
    onOpenHub: () -> Unit
) {
    val isHubActive = current in listOf(
        NovaraDestination.FILES,
        NovaraDestination.HISTORY,
        NovaraDestination.TEST_LAB,
        NovaraDestination.SETTINGS
    )

    NavigationBar(
        containerColor = Color(0xFF0B101B),
        contentColor = ElectricCyan,
        windowInsets = WindowInsets.navigationBars
    ) {
        val navColors = NavigationBarItemDefaults.colors(
            selectedIconColor = ElectricCyan,
            selectedTextColor = ElectricCyan,
            indicatorColor = ElectricCyan.copy(alpha = 0.16f),
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
        NavigationBarItem(
            selected = current == NovaraDestination.HOME,
            onClick = { onSelect(NovaraDestination.HOME) },
            icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
            label = { Text("Home") },
            colors = navColors
        )
        NavigationBarItem(
            selected = current == NovaraDestination.CHAT,
            onClick = { onSelect(NovaraDestination.CHAT) },
            icon = { Icon(Icons.Rounded.ChatBubble, contentDescription = "Chat") },
            label = { Text("Chat") },
            colors = navColors
        )
        NavigationBarItem(
            selected = current == NovaraDestination.LIVE,
            onClick = { onSelect(NovaraDestination.LIVE) },
            icon = { Icon(Icons.Rounded.Videocam, contentDescription = "Live") },
            label = { Text("Live") },
            colors = navColors
        )
        NavigationBarItem(
            selected = current == NovaraDestination.DRAW,
            onClick = { onSelect(NovaraDestination.DRAW) },
            icon = { Icon(Icons.Rounded.Brush, contentDescription = "Draw") },
            label = { Text("Draw") },
            colors = navColors
        )
        NavigationBarItem(
            selected = isHubActive,
            onClick = onOpenHub,
            icon = { Icon(Icons.Rounded.Apps, contentDescription = "Hub") },
            label = { Text("Hub") },
            colors = navColors
        )
    }
}

@Composable
private fun NovaraRail(
    current: NovaraDestination,
    onSelect: (NovaraDestination) -> Unit
) {
    val entries = listOf(
        Triple(NovaraDestination.HOME, "Home", Icons.Rounded.Home),
        Triple(NovaraDestination.CHAT, "Chat", Icons.Rounded.ChatBubble),
        Triple(NovaraDestination.LIVE, "Live", Icons.Rounded.Videocam),
        Triple(NovaraDestination.DRAW, "Draw", Icons.Rounded.Brush),
        Triple(NovaraDestination.FILES, "Files", Icons.Rounded.FolderOpen),
        Triple(NovaraDestination.HISTORY, "History", Icons.Rounded.History),
        Triple(NovaraDestination.TEST_LAB, "Test Lab", Icons.Rounded.Science),
        Triple(NovaraDestination.SETTINGS, "Settings", Icons.Rounded.Settings)
    )
    NavigationRail(containerColor = Color(0xFF0B101B)) {
        entries.forEach { (dest, label, icon) ->
            NavigationRailItem(
                selected = current == dest,
                onClick = { onSelect(dest) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label) }
            )
        }
    }
}

@Composable
private fun HubRowItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = ObsidianBase,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ObsidianOutline)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
