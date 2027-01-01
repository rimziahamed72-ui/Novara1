package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiProviderRouter
import com.example.ai.AspectRatioOption
import com.example.ai.CustomToolExecResult
import com.example.ai.ExternalAiClient
import com.example.ai.FirebaseGeminiService
import com.example.ai.ScreenAnalysisResult
import com.example.data.local.ActionLogEntity
import com.example.data.local.AiProviderConfigEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.CustomToolEntity
import com.example.data.local.NovaraDatabase
import com.example.data.local.NovaraRepository
import com.example.data.local.PrivacySettings
import com.example.data.local.SavedReplayEntity
import com.example.data.local.SecurePrefsStore
import com.example.data.local.VoiceSettings
import com.example.engine.ActionEngine
import com.example.engine.CursorMode
import com.example.engine.CursorVisualState
import com.example.engine.LiveControlState
import com.example.engine.OfflineCommandEngine
import com.example.engine.OperatorRunState
import com.example.engine.PendingConfirmation
import com.example.engine.SimulatedScreenEngine
import com.example.service.NovaraAccessibilityService
import com.example.service.ScreenCaptureManager
import com.example.service.ScreenCaptureService
import com.example.service.VoiceEngine
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class NovaraDestination(val route: String, val label: String) {
    HOME("home", "Home"),
    CHAT("chat", "Chat"),
    LIVE("live", "Live"),
    DRAW("draw", "Draw"),
    FILES("files", "Files"),
    HISTORY("history", "History"),
    TEST_LAB("test_lab", "Test Lab"),
    SETTINGS("settings", "Settings")
}

data class LocalWorkspaceFile(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val kind: String // DRAWING, EXPORT, IMAGE, VIDEO, DOCUMENT
)

@OptIn(ExperimentalCoroutinesApi::class)
class NovaraViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val database = NovaraDatabase.getInstance(appContext)
    val securePrefs = SecurePrefsStore(appContext)
    val repository = NovaraRepository(database, securePrefs)

    val geminiService = FirebaseGeminiService()
    val externalAiClient = ExternalAiClient()
    val aiRouter = AiProviderRouter(repository, geminiService, externalAiClient)
    val voiceEngine = VoiceEngine(appContext)
    val simulatedEngine = SimulatedScreenEngine()

    private val _drawDemoShape = MutableStateFlow<String?>(null)
    val drawDemoShape: StateFlow<String?> = _drawDemoShape.asStateFlow()

    val actionEngine = ActionEngine(
        context = appContext,
        repository = repository,
        externalAiClient = externalAiClient,
        simulatedEngine = simulatedEngine,
        onDrawShapeRequested = { shape ->
            _drawDemoShape.value = shape
            navigateTo(NovaraDestination.DRAW)
        }
    )

    // Navigation backstack
    private val _backStack = MutableStateFlow(listOf(NovaraDestination.HOME))
    val currentDestination: StateFlow<NovaraDestination> = _backStack
        .map { it.lastOrNull() ?: NovaraDestination.HOME }
        .stateIn(viewModelScope, SharingStarted.Eagerly, NovaraDestination.HOME)
    val canGoBack: Boolean get() = _backStack.value.size > 1

    fun navigateTo(dest: NovaraDestination, clearStack: Boolean = false) {
        if (clearStack) {
            _backStack.value = listOf(dest)
        } else {
            val current = _backStack.value
            if (current.lastOrNull() != dest) {
                _backStack.value = current + dest
            }
        }
    }

    fun navigateBack(): Boolean {
        val current = _backStack.value
        return if (current.size > 1) {
            _backStack.value = current.dropLast(1)
            true
        } else {
            false
        }
    }

    // Reactive streams from Room & Services
    val conversations: StateFlow<List<ConversationEntity>> = repository.conversations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val actionLogs: StateFlow<List<ActionLogEntity>> = repository.actionLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val errorLogs: StateFlow<List<ActionLogEntity>> = repository.errorLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val providers: StateFlow<List<AiProviderConfigEntity>> = repository.providers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customTools: StateFlow<List<CustomToolEntity>> = repository.customTools
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedReplays: StateFlow<List<SavedReplayEntity>> = repository.savedReplays
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voiceSettings: StateFlow<VoiceSettings> = securePrefs.voiceSettings
    val privacySettings: StateFlow<PrivacySettings> = securePrefs.privacySettings
    val captureState = ScreenCaptureManager.state
    val accessibilitySnapshot = NovaraAccessibilityService.snapshot
    val voiceState = voiceEngine.state

    // Active conversation
    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    val activeMessages: StateFlow<List<ChatMessageEntity>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Streaming / Agent state
    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _uiNotice = MutableStateFlow<String?>(null)
    val uiNotice: StateFlow<String?> = _uiNotice.asStateFlow()

    private val _attachedImage = MutableStateFlow<Bitmap?>(null)
    val attachedImage: StateFlow<Bitmap?> = _attachedImage.asStateFlow()

    private val _attachedLabel = MutableStateFlow<String?>(null)
    val attachedLabel: StateFlow<String?> = _attachedLabel.asStateFlow()

    // Live control & cursor state
    private val _liveState = MutableStateFlow(LiveControlState())
    val liveState: StateFlow<LiveControlState> = _liveState.asStateFlow()

    // Vision analysis state
    private val _screenAnalysis = MutableStateFlow<ScreenAnalysisResult?>(null)
    val screenAnalysis: StateFlow<ScreenAnalysisResult?> = _screenAnalysis.asStateFlow()

    private val _isAnalyzingVision = MutableStateFlow(false)
    val isAnalyzingVision: StateFlow<Boolean> = _isAnalyzingVision.asStateFlow()

    // Drawing AI image generation state
    private val _generatedCanvasBitmap = MutableStateFlow<Bitmap?>(null)
    val generatedCanvasBitmap: StateFlow<Bitmap?> = _generatedCanvasBitmap.asStateFlow()

    private val _isGeneratingImage = MutableStateFlow(false)
    val isGeneratingImage: StateFlow<Boolean> = _isGeneratingImage.asStateFlow()

    private val _imageGenError = MutableStateFlow<String?>(null)
    val imageGenError: StateFlow<String?> = _imageGenError.asStateFlow()

    // Local workspace files
    private val _workspaceFiles = MutableStateFlow<List<LocalWorkspaceFile>>(emptyList())
    val workspaceFiles: StateFlow<List<LocalWorkspaceFile>> = _workspaceFiles.asStateFlow()

    // Test results
    private val _toolExecResult = MutableStateFlow<CustomToolExecResult?>(null)
    val toolExecResult: StateFlow<CustomToolExecResult?> = _toolExecResult.asStateFlow()

    // Accessibility enabled live check
    private val _isAccessibilityEnabled = MutableStateFlow(false)
    val isAccessibilityEnabled: StateFlow<Boolean> = _isAccessibilityEnabled.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var activeExecutionJob: Job? = null
    private var confirmationDeferred: CompletableDeferred<Boolean>? = null
    private var pauseFlag = false

    init {
        viewModelScope.launch {
            repository.ensureDefaultsSeeded()
            refreshLocalFiles()
            refreshAccessibilityStatus()
        }
        ScreenCaptureManager.updateSamplingInterval(privacySettings.value.frameSamplingIntervalMs)
    }

    fun refreshAccessibilityStatus() {
        _isAccessibilityEnabled.value = NovaraAccessibilityService.isServiceEnabledInSettings(appContext)
    }

    fun refreshLiveUiNodes() {
        val service = NovaraAccessibilityService.instance
        if (service == null) {
            postNotice("Enable Novara Accessibility Service first to inspect live UI elements.")
            return
        }
        val nodes = service.refreshUiTree(privacySettings.value.redactPasswords)
        postNotice("Scanned ${nodes.size} live UI nodes (passwords redacted)")
        viewModelScope.launch {
            repository.logAction(
                actionType = "READ_UI",
                summary = "Scanned ${nodes.size} visible UI nodes",
                target = accessibilitySnapshot.value.currentPackage.ifBlank { "Active Screen" },
                status = "VERIFIED",
                isSimulated = false
            )
        }
    }

    private val _hasCustomTtsKey = MutableStateFlow(securePrefs.getCustomTtsKey().isNotBlank())
    val hasCustomTtsKeyState: StateFlow<Boolean> = _hasCustomTtsKey.asStateFlow()

    fun hasProviderKey(providerId: Long): Boolean = securePrefs.getProviderApiKey(providerId).isNotBlank()
    fun hasToolToken(toolId: Long): Boolean = securePrefs.getToolToken(toolId).isNotBlank()
    fun hasCustomTtsKey(): Boolean = _hasCustomTtsKey.value

    fun clearNotice() {
        _uiNotice.value = null
    }

    fun postNotice(msg: String) {
        _uiNotice.value = msg
    }

    fun consumeDrawDemoShape() {
        _drawDemoShape.value = null
    }

    fun attachImageBitmap(bitmap: Bitmap, label: String) {
        _attachedImage.value = bitmap
        _attachedLabel.value = label
    }

    fun attachImageFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                var sampleSize = 1
                while (maxSide / sampleSize > 1600) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val bmp = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
                if (bmp != null) {
                    _attachedImage.value = bmp
                    _attachedLabel.value = uri.lastPathSegment ?: "Attached image"
                } else {
                    postNotice("Could not decode the selected image.")
                }
            } catch (e: Exception) {
                postNotice("Could not load image: ${e.localizedMessage}")
            }
        }
    }

    fun clearAttachment() {
        _attachedImage.value = null
        _attachedLabel.value = null
    }

    fun startNewConversation() {
        _activeConversationId.value = null
        _streamingText.value = ""
    }

    fun selectConversation(id: Long) {
        _activeConversationId.value = id
    }

    fun renameConversation(id: Long, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.renameConversation(id, title)
            postNotice("Conversation renamed")
        }
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            repository.deleteConversation(id)
            if (_activeConversationId.value == id) {
                _activeConversationId.value = null
            }
            postNotice("Conversation deleted")
        }
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch {
            repository.deleteMessage(id)
        }
    }

    fun editMessageContent(id: Long, updated: String) {
        if (updated.isBlank()) return
        viewModelScope.launch {
            repository.updateMessageContent(id, updated.trim())
        }
    }

    /**
     * Sends a natural language instruction either as standard multi-turn AI chat
     * OR as an executable Novara mobile operator plan (voice or typed).
     */
    fun submitPrompt(
        promptText: String,
        asOperatorTask: Boolean = false,
        simulatedMode: Boolean = false,
        navigateToChat: Boolean = false
    ) {
        val attachedBmp = _attachedImage.value
        val attachedName = _attachedLabel.value
        val text = promptText.trim().ifEmpty {
            if (attachedBmp != null) "Analyze this attached image." else ""
        }
        if (text.isEmpty() || _isGenerating.value) return

        clearAttachment()

        if (navigateToChat) navigateTo(NovaraDestination.CHAT)

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _isGenerating.value = true
            _streamingText.value = ""

            val convId = _activeConversationId.value ?: repository.createConversation(
                title = text.take(44),
                mode = if (asOperatorTask) "AGENT" else "CHAT"
            ).also { _activeConversationId.value = it }

            repository.addMessage(
                ChatMessageEntity(
                    conversationId = convId,
                    role = "user",
                    content = text,
                    isOffline = privacySettings.value.offlineMode,
                    attachmentLabel = attachedName
                )
            )

            try {
                // First check offline deterministic local commands when offline mode is enabled OR direct command requested
                val offline = privacySettings.value.offlineMode
                if (asOperatorTask || offline) {
                    val localPlan = OfflineCommandEngine.tryParseLocalPlan(text)
                    if (localPlan != null && (offline || !asOperatorTask || attachedBmp == null)) {
                        if (offline || localPlan.steps.size == 1 && localPlan.steps.first().actionType in listOf("DRAW", "OPEN_URL", "LAUNCH_APP", "CAPTURE_SCREEN", "READ_UI", "BACK", "HOME")) {
                            repository.addMessage(
                                ChatMessageEntity(
                                    conversationId = convId,
                                    role = "plan",
                                    content = "${localPlan.understanding}\n\n${localPlan.steps.joinToString("\n") { "${it.index}. [${it.actionType}] ${it.target} ${it.value}".trim() }}",
                                    providerName = localPlan.providerUsed,
                                    isOffline = true
                                )
                            )
                            _isGenerating.value = false
                            executePlan(localPlan, isSimulated = simulatedMode)
                            return@launch
                        }
                    }
                }

                if (asOperatorTask && !offline) {
                    _liveState.value = _liveState.value.copy(
                        runState = OperatorRunState.PLANNING,
                        isSimulatedMode = simulatedMode,
                        currentActionLabel = "Planning task",
                        statusDetail = "Observing screen & generating operator plan...",
                        cursor = _liveState.value.cursor.copy(mode = CursorMode.THINKING)
                    )
                    val nodesSummary = if (simulatedMode) {
                        simulatedEngine.elements.value.joinToString("; ") { "${it.label} (${it.type} @ ${"%.2f".format(it.normX)},${"%.2f".format(it.normY)})" }
                    } else {
                        accessibilitySnapshot.value.uiNodes.take(25).joinToString("; ") { "${it.label} (${it.className})" }
                    }
                    val toolsSummary = repository.getEnabledToolsOnce().joinToString(", ") { "${it.name} (${it.httpMethod})" }
                    val frameBmp = attachedBmp ?: if (simulatedMode) simulatedEngine.renderToBitmap() else captureState.value.lastFrame

                    val plan = aiRouter.createPlan(
                        userGoal = text,
                        currentPackage = if (simulatedMode) "Simulated Test Lab" else accessibilitySnapshot.value.currentPackage,
                        visibleNodesSummary = nodesSummary,
                        screenBitmap = frameBmp,
                        availableToolsSummary = toolsSummary
                    )

                    val planBody = buildString {
                        appendLine(plan.understanding)
                        appendLine()
                        plan.steps.forEach { step ->
                            val warn = if (step.requiresConfirmation) " [Confirm]" else ""
                            appendLine("${step.index}. ${step.actionType} · ${step.target}${if (step.value.isNotBlank()) " → ${step.value}" else ""}$warn")
                        }
                    }.trim()

                    repository.addMessage(
                        ChatMessageEntity(
                            conversationId = convId,
                            role = "plan",
                            content = planBody,
                            providerName = plan.providerUsed,
                            isOffline = false
                        )
                    )
                    repository.logAction(
                        actionType = "PLAN",
                        summary = "Created ${plan.steps.size}-step plan: ${plan.goal.take(40)}",
                        target = if (simulatedMode) "Simulated Lab" else "Device",
                        status = "PLANNED",
                        isSimulated = simulatedMode,
                        detail = plan.understanding
                    )
                    _isGenerating.value = false
                    executePlan(plan, isSimulated = simulatedMode)
                } else {
                    val existing = repository.getMessagesOnce(convId)
                    val history = existing.dropLast(1)
                        .filter { it.role == "user" || it.role == "assistant" }
                        .takeLast(14)
                        .map { msg ->
                            content(if (msg.role == "user") "user" else "model") { text(msg.content) }
                        }
                    val result = aiRouter.sendChat(
                        history = history,
                        userPrompt = text,
                        attachedImage = attachedBmp,
                        deepThinking = privacySettings.value.deepThinkingEnabled,
                        offlineMode = offline,
                        onChunk = { partial -> _streamingText.value = partial }
                    )
                    val finalText = result.text.ifBlank { "Model returned an empty response." }
                    repository.addMessage(
                        ChatMessageEntity(
                            conversationId = convId,
                            role = "assistant",
                            content = finalText,
                            providerName = result.providerName,
                            isOffline = result.isOffline
                        )
                    )
                    if (voiceSettings.value.autoSpeakResponses && !result.isOffline) {
                        speakText(finalText)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Prompt execution failed", e)
                val errMsg = e.localizedMessage ?: "AI request failed."
                repository.addMessage(
                    ChatMessageEntity(
                        conversationId = convId,
                        role = "system",
                        content = "Error: $errMsg",
                        providerName = "System",
                        isOffline = false
                    )
                )
                repository.logAction(
                    actionType = "AI_ERROR",
                    summary = "Prompt failed",
                    target = text.take(40),
                    status = "FAILED",
                    isSimulated = simulatedMode,
                    errorMessage = errMsg
                )
                _liveState.value = _liveState.value.copy(
                    runState = OperatorRunState.ERROR,
                    statusDetail = errMsg,
                    lastError = errMsg,
                    cursor = _liveState.value.cursor.copy(mode = CursorMode.ERROR)
                )
            } finally {
                _isGenerating.value = false
                _streamingText.value = ""
            }
        }
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _isGenerating.value = false
        _streamingText.value = ""
        voiceEngine.stopSpeaking()
        postNotice("Generation stopped")
    }

    fun executePlan(plan: com.example.ai.AgentPlan, isSimulated: Boolean) {
        activeExecutionJob?.cancel()
        pauseFlag = false
        activeExecutionJob = viewModelScope.launch {
            _liveState.value = LiveControlState(
                runState = OperatorRunState.RUNNING,
                isSimulatedMode = isSimulated,
                currentPlan = plan,
                currentStepIndex = 0,
                currentActionLabel = "Starting operator",
                statusDetail = plan.understanding,
                cursor = CursorVisualState(0.5f, 0.45f, CursorMode.THINKING, "Ready")
            )

            var hadFailure = false
            var failureMessage: String? = null

            for ((idx, step) in plan.steps.withIndex()) {
                while (pauseFlag) {
                    _liveState.value = _liveState.value.copy(
                        runState = OperatorRunState.PAUSED,
                        statusDetail = "Paused at step ${idx + 1}/${plan.steps.size}",
                        cursor = _liveState.value.cursor.copy(mode = CursorMode.PAUSED)
                    )
                    delay(200)
                }

                // Animate cursor toward intended target
                val mode = when (step.actionType.uppercase()) {
                    "TAP" -> CursorMode.TAPPING
                    "LONG_PRESS" -> CursorMode.LONG_PRESSING
                    "TYPE" -> CursorMode.TYPING
                    "SCROLL" -> CursorMode.SCROLLING
                    "DRAW" -> CursorMode.DRAWING
                    "WAIT", "VERIFY", "READ_UI", "CAPTURE_SCREEN" -> CursorMode.WAITING
                    else -> CursorMode.MOVING
                }
                _liveState.value = _liveState.value.copy(
                    runState = OperatorRunState.RUNNING,
                    currentStepIndex = idx,
                    currentActionLabel = "${step.actionType} · ${step.target}",
                    statusDetail = step.explanation,
                    cursor = CursorVisualState(
                        x = step.targetX,
                        y = step.targetY,
                        mode = mode,
                        targetLabel = step.target,
                        typingText = if (step.actionType.equals("TYPE", true)) step.value else "",
                        pulseTick = idx
                    )
                )
                delay(420)

                // Safety confirmation gate for irreversible/sensitive operations
                if (privacySettings.value.confirmSensitiveActions && actionEngine.isSensitiveAction(step)) {
                    val deferred = CompletableDeferred<Boolean>()
                    confirmationDeferred = deferred
                    _liveState.value = _liveState.value.copy(
                        runState = OperatorRunState.AWAITING_CONFIRMATION,
                        pendingConfirmation = PendingConfirmation(
                            step = step,
                            reason = "Novara detected a potentially sensitive action (${step.actionType}: ${step.target}). Confirm to proceed.",
                            isSimulated = isSimulated
                        )
                    )
                    repository.logAction(
                        actionType = step.actionType,
                        summary = "Confirmation requested: ${step.target}",
                        target = step.target,
                        status = "CONFIRM_REQUIRED",
                        isSimulated = isSimulated,
                        cursorX = step.targetX,
                        cursorY = step.targetY
                    )
                    val approved = deferred.await()
                    confirmationDeferred = null
                    _liveState.value = _liveState.value.copy(
                        pendingConfirmation = null,
                        runState = OperatorRunState.RUNNING
                    )
                    if (!approved) {
                        hadFailure = true
                        failureMessage = "Cancelled by user at step ${idx + 1}."
                        repository.logAction(
                            actionType = step.actionType,
                            summary = "Denied by user",
                            target = step.target,
                            status = "STOPPED",
                            isSimulated = isSimulated
                        )
                        break
                    }
                }

                val execResult = actionEngine.executeStep(
                    step = step,
                    isSimulated = isSimulated,
                    redactPasswords = privacySettings.value.redactPasswords
                )

                repository.logAction(
                    actionType = step.actionType,
                    summary = execResult.message,
                    target = step.target,
                    status = if (execResult.success) "EXECUTED" else "FAILED",
                    isSimulated = isSimulated,
                    cursorX = step.targetX,
                    cursorY = step.targetY,
                    detail = step.explanation,
                    errorMessage = execResult.error
                )

                if (!execResult.success) {
                    hadFailure = true
                    failureMessage = execResult.error ?: execResult.message
                    _liveState.value = _liveState.value.copy(
                        runState = OperatorRunState.ERROR,
                        statusDetail = failureMessage,
                        lastError = failureMessage,
                        cursor = _liveState.value.cursor.copy(mode = CursorMode.ERROR)
                    )
                    break
                }

                delay(320)
            }

            if (!hadFailure) {
                _liveState.value = _liveState.value.copy(
                    runState = OperatorRunState.COMPLETED,
                    currentActionLabel = "Completed",
                    statusDetail = plan.finalResponse,
                    cursor = _liveState.value.cursor.copy(mode = CursorMode.IDLE, targetLabel = "")
                )
            } else if (_liveState.value.runState != OperatorRunState.STOPPED) {
                _liveState.value = _liveState.value.copy(
                    runState = OperatorRunState.ERROR,
                    statusDetail = failureMessage ?: "Task stopped with errors."
                )
            }
        }
    }

    fun resolveConfirmation(approved: Boolean) {
        confirmationDeferred?.complete(approved)
    }

    fun pauseOperator() {
        pauseFlag = true
        _liveState.value = _liveState.value.copy(
            runState = OperatorRunState.PAUSED,
            statusDetail = "Operator paused by user",
            cursor = _liveState.value.cursor.copy(mode = CursorMode.PAUSED)
        )
    }

    fun resumeOperator() {
        pauseFlag = false
        if (_liveState.value.runState == OperatorRunState.PAUSED) {
            _liveState.value = _liveState.value.copy(
                runState = OperatorRunState.RUNNING,
                statusDetail = "Resuming operator..."
            )
        }
    }

    fun stopOperator() {
        pauseFlag = false
        confirmationDeferred?.complete(false)
        confirmationDeferred = null
        activeExecutionJob?.cancel()
        activeExecutionJob = null
        _liveState.value = _liveState.value.copy(
            runState = OperatorRunState.STOPPED,
            currentActionLabel = "Stopped",
            statusDetail = "Automation stopped immediately by user.",
            pendingConfirmation = null,
            cursor = _liveState.value.cursor.copy(mode = CursorMode.IDLE, targetLabel = "")
        )
        viewModelScope.launch {
            repository.logAction(
                actionType = "STOP",
                summary = "Emergency stop triggered",
                target = "Operator",
                status = "STOPPED",
                isSimulated = _liveState.value.isSimulatedMode
            )
        }
    }

    // Screen Capture controls
    fun startScreenCapture(resultCode: Int, data: Intent) {
        ScreenCaptureService.start(appContext, resultCode, data)
    }

    fun stopScreenCapture() {
        ScreenCaptureService.stop(appContext)
    }

    fun captureCurrentFrameNow() {
        if (captureState.value.isCapturing) {
            ScreenCaptureManager.requestImmediateCapture()
            postNotice("Requested immediate screen frame")
        } else {
            postNotice("Start screen sharing first to capture live frames")
        }
    }

    // Vision analysis (Live frame, Simulated screen, or Picked image)
    fun analyzeBitmapFrame(bitmap: Bitmap, contextHint: String, isSimulated: Boolean) {
        if (privacySettings.value.offlineMode) {
            postNotice("Vision analysis requires online AI. Turn off Offline Mode in Settings.")
            return
        }
        viewModelScope.launch {
            _isAnalyzingVision.value = true
            try {
                val analysis = geminiService.analyzeScreenFrame(bitmap, contextHint)
                _screenAnalysis.value = analysis
                repository.logAction(
                    actionType = "VISION_ANALYZE",
                    summary = "Detected ${analysis.elements.size} UI elements",
                    target = analysis.currentAppGuess,
                    status = "VERIFIED",
                    isSimulated = isSimulated,
                    detail = analysis.summary
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision analysis failed", e)
                postNotice("Vision analysis failed: ${e.localizedMessage}")
                repository.logAction(
                    actionType = "VISION_ANALYZE",
                    summary = "Vision analysis error",
                    target = contextHint,
                    status = "FAILED",
                    isSimulated = isSimulated,
                    errorMessage = e.localizedMessage
                )
            } finally {
                _isAnalyzingVision.value = false
            }
        }
    }

    fun analyzeVideoFromUri(uri: Uri, prompt: String) {
        if (privacySettings.value.offlineMode) {
            postNotice("Video analysis requires online AI. Disable Offline Mode first.")
            return
        }
        viewModelScope.launch {
            _isGenerating.value = true
            val convId = _activeConversationId.value ?: repository.createConversation("Video Analysis", "CHAT")
                .also { _activeConversationId.value = it }
            repository.addMessage(
                ChatMessageEntity(
                    conversationId = convId,
                    role = "user",
                    content = prompt.ifBlank { "Analyze this video clip" },
                    attachmentLabel = uri.lastPathSegment ?: "Video clip"
                )
            )
            navigateTo(NovaraDestination.CHAT)
            try {
                val bytes = withContext(Dispatchers.IO) {
                    val maxBytes = 18 * 1024 * 1024
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = ByteArray(16 * 1024)
                        val out = java.io.ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            total += read
                            if (total > maxBytes) {
                                throw IllegalArgumentException("Video exceeds 18 MB inline analysis limit. Choose a shorter clip.")
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toByteArray()
                    }
                } ?: throw IllegalStateException("Unable to read selected video.")
                val mime = appContext.contentResolver.getType(uri) ?: "video/mp4"
                val summary = geminiService.analyzeVideoBytes(bytes, mime, prompt)
                repository.addMessage(
                    ChatMessageEntity(
                        conversationId = convId,
                        role = "assistant",
                        content = summary,
                        providerName = "Gemini Video Vision"
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                repository.addMessage(
                    ChatMessageEntity(
                        conversationId = convId,
                        role = "system",
                        content = "Video analysis error: ${e.localizedMessage}"
                    )
                )
            } finally {
                _isGenerating.value = false
            }
        }
    }

    // Drawing Canvas AI Image Generation
    fun generateDrawingBackground(prompt: String, aspectRatio: AspectRatioOption) {
        if (privacySettings.value.offlineMode) {
            _imageGenError.value = "Offline mode active. Disable Offline Mode in Settings to generate images."
            return
        }
        viewModelScope.launch {
            _isGeneratingImage.value = true
            _imageGenError.value = null
            try {
                val bmp = geminiService.generateImage(prompt, aspectRatio)
                _generatedCanvasBitmap.value = bmp
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageGenError.value = e.localizedMessage ?: "Image generation failed."
            } finally {
                _isGeneratingImage.value = false
            }
        }
    }

    fun clearGeneratedCanvasBitmap() {
        _generatedCanvasBitmap.value = null
        _imageGenError.value = null
    }

    // Voice actions
    fun startVoiceInput(onCommandCaptured: (String) -> Unit) {
        voiceEngine.startListening(voiceSettings.value.languageTag) { transcript ->
            onCommandCaptured(transcript)
        }
    }

    fun stopVoiceInput() {
        voiceEngine.stopListening()
    }

    fun speakText(text: String) {
        viewModelScope.launch {
            voiceEngine.speak(text, voiceSettings.value, securePrefs.getCustomTtsKey())
        }
    }

    fun stopSpeaking() {
        voiceEngine.stopSpeaking()
    }

    // Settings updates
    fun updateVoiceSettings(updated: VoiceSettings, customKey: String? = null) {
        securePrefs.updateVoiceSettings(updated)
        if (customKey != null) {
            securePrefs.saveCustomTtsKey(customKey)
            _hasCustomTtsKey.value = customKey.isNotBlank()
        }
    }

    fun updatePrivacySettings(updated: PrivacySettings) {
        securePrefs.updatePrivacySettings(updated)
        ScreenCaptureManager.updateSamplingInterval(updated.frameSamplingIntervalMs)
    }

    // Providers CRUD & live connection tests
    fun saveProvider(provider: AiProviderConfigEntity, apiKey: String?) {
        viewModelScope.launch {
            repository.saveProvider(provider, apiKey)
            postNotice("Saved provider: ${provider.displayName}")
        }
    }

    fun deleteProvider(provider: AiProviderConfigEntity) {
        viewModelScope.launch {
            repository.deleteProvider(provider)
            postNotice("Removed ${provider.displayName}")
        }
    }

    fun setPrimaryProvider(id: Long) {
        viewModelScope.launch { repository.setPrimaryProvider(id) }
    }

    fun setBackupProvider(id: Long) {
        viewModelScope.launch { repository.setBackupProvider(id) }
    }

    fun testProvider(provider: AiProviderConfigEntity) {
        viewModelScope.launch {
            repository.updateProviderTestStatus(provider.id, "Testing...", null)
            val result = aiRouter.testProvider(provider)
            val label = if (result.success) "OK · ${result.message}" else "FAIL · ${result.message}"
            repository.updateProviderTestStatus(provider.id, label.take(80), result.latencyMs)
            postNotice("${provider.displayName}: ${result.message} (${result.latencyMs}ms)")
        }
    }

    // Custom API Tools CRUD & live execution
    fun saveCustomTool(tool: CustomToolEntity, authToken: String?) {
        viewModelScope.launch {
            repository.saveCustomTool(tool, authToken)
            postNotice("Saved tool: ${tool.name}")
        }
    }

    fun deleteCustomTool(tool: CustomToolEntity) {
        viewModelScope.launch {
            repository.deleteCustomTool(tool)
            postNotice("Deleted tool: ${tool.name}")
        }
    }

    fun testCustomTool(tool: CustomToolEntity) {
        viewModelScope.launch {
            repository.updateToolTestStatus(tool.id, "Testing...")
            val token = securePrefs.getToolToken(tool.id)
            val result = externalAiClient.executeCustomTool(tool, token)
            _toolExecResult.value = result
            val label = if (result.success) "OK (${result.statusCode}, ${result.latencyMs}ms)" else "FAIL (${result.error ?: result.statusCode})"
            repository.updateToolTestStatus(tool.id, label)
            postNotice("${tool.name}: $label")
        }
    }

    // Local Workspace Files (drawings & exports)
    fun refreshLocalFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val drawingsDir = File(appContext.filesDir, "drawings").apply { mkdirs() }
            val exportsDir = File(appContext.filesDir, "exports").apply { mkdirs() }
            val items = mutableListOf<LocalWorkspaceFile>()
            drawingsDir.listFiles()?.forEach { f ->
                items.add(LocalWorkspaceFile(f.name, f.absolutePath, f.length(), f.lastModified(), "DRAWING"))
            }
            exportsDir.listFiles()?.forEach { f ->
                items.add(LocalWorkspaceFile(f.name, f.absolutePath, f.length(), f.lastModified(), "EXPORT"))
            }
            _workspaceFiles.value = items.sortedByDescending { it.lastModified }
        }
    }

    fun saveDrawingBitmap(bitmap: Bitmap, fileNamePrefix: String = "novara_drawing") {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val dir = File(appContext.filesDir, "drawings").apply { mkdirs() }
                val file = File(dir, "${fileNamePrefix}_${System.currentTimeMillis()}.png")
                file.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                refreshLocalFiles()
                postNotice("Saved drawing: ${file.name}")
            } catch (e: Exception) {
                postNotice("Save failed: ${e.localizedMessage}")
            }
        }
    }

    fun exportConversationToFile(conversation: ConversationEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val msgs = repository.getMessagesOnce(conversation.id)
                val dir = File(appContext.filesDir, "exports").apply { mkdirs() }
                val safeName = conversation.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
                val file = File(dir, "${safeName}_${System.currentTimeMillis()}.txt")
                val text = buildString {
                    appendLine("NOVARA CONVERSATION: ${conversation.title}")
                    appendLine("=".repeat(40))
                    msgs.forEach { m ->
                        appendLine("[${m.role.uppercase()}] (${m.providerName})")
                        appendLine(m.content)
                        appendLine()
                    }
                }
                file.writeText(text)
                refreshLocalFiles()
                postNotice("Exported transcript to Files: ${file.name}")
            } catch (e: Exception) {
                postNotice("Export failed: ${e.localizedMessage}")
            }
        }
    }

    fun deleteLocalFile(file: LocalWorkspaceFile) {
        viewModelScope.launch(Dispatchers.IO) {
            val f = File(file.path)
            if (f.exists()) f.delete()
            refreshLocalFiles()
            postNotice("Deleted ${file.name}")
        }
    }

    fun clearLogs(simulatedOnly: Boolean? = null) {
        viewModelScope.launch {
            if (simulatedOnly == null) repository.clearAllLogs()
            else repository.clearLogsByMode(simulatedOnly)
            postNotice("Logs cleared")
        }
    }

    // Test Lab Replay Sequences
    fun runSampleTestSequence() {
        val plan = com.example.ai.AgentPlan(
            goal = "Simulated: Open Video Feed & search HTML tutorials",
            understanding = "Demonstrates smooth cursor movement, app launch, typing, scrolling, and verification inside the isolated Test Lab.",
            screenSummary = "Simulated Test Screen",
            steps = listOf(
                com.example.ai.AgentStep(1, "TAP", "Video Feed", explanation = "Tap the simulated Video Feed button.", targetX = 0.28f, targetY = 0.34f),
                com.example.ai.AgentStep(2, "TAP", "Search or enter URL", explanation = "Focus the search bar.", targetX = 0.50f, targetY = 0.16f),
                com.example.ai.AgentStep(3, "TYPE", "Search or enter URL", value = "HTML tutorials", explanation = "Type query into simulated search bar.", targetX = 0.50f, targetY = 0.16f),
                com.example.ai.AgentStep(4, "SCROLL", "Feed", value = "DOWN", explanation = "Scroll down to inspect results.", targetX = 0.50f, targetY = 0.56f),
                com.example.ai.AgentStep(5, "VERIFY", "Tutorial Card", explanation = "Verify visible cards updated.", targetX = 0.50f, targetY = 0.53f)
            ),
            finalResponse = "Simulated replay completed cleanly.",
            providerUsed = "Test Lab Simulator",
            isOffline = true
        )
        saveReplayIfMissing("HTML Tutorial Search Replay", "5-step simulated cursor & UI test", plan)
        executePlan(plan, isSimulated = true)
    }

    fun replaySaved(replay: SavedReplayEntity) {
        try {
            val arr = JSONArray(replay.stepsJson)
            val steps = mutableListOf<com.example.ai.AgentStep>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                steps.add(
                    com.example.ai.AgentStep(
                        index = i + 1,
                        actionType = o.optString("actionType", "VERIFY"),
                        target = o.optString("target", ""),
                        value = o.optString("value", ""),
                        explanation = o.optString("explanation", ""),
                        targetX = o.optDouble("targetX", 0.5).toFloat(),
                        targetY = o.optDouble("targetY", 0.5).toFloat()
                    )
                )
            }
            val plan = com.example.ai.AgentPlan(
                goal = replay.name,
                understanding = replay.description,
                screenSummary = "Saved Replay",
                steps = steps,
                finalResponse = "Replay finished.",
                providerUsed = "Test Lab Replay",
                isOffline = true
            )
            executePlan(plan, isSimulated = true)
        } catch (e: Exception) {
            postNotice("Failed to replay: ${e.localizedMessage}")
        }
    }

    fun deleteReplay(id: Long) {
        viewModelScope.launch { repository.deleteReplay(id) }
    }

    private fun saveReplayIfMissing(name: String, desc: String, plan: com.example.ai.AgentPlan) {
        viewModelScope.launch {
            if (savedReplays.value.any { it.name == name }) return@launch
            val arr = JSONArray()
            plan.steps.forEach { s ->
                arr.put(
                    JSONObject()
                        .put("actionType", s.actionType)
                        .put("target", s.target)
                        .put("value", s.value)
                        .put("explanation", s.explanation)
                        .put("targetX", s.targetX.toDouble())
                        .put("targetY", s.targetY.toDouble())
                )
            }
            repository.saveReplay(name, desc, arr.toString())
        }
    }

    override fun onCleared() {
        voiceEngine.release()
        super.onCleared()
    }

    companion object {
        private const val TAG = "NovaraViewModel"
    }
}
