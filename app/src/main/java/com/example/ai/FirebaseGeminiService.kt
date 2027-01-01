package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream

private const val TAG = "FirebaseGeminiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val NOVARA_SYSTEM_PROMPT = """
You are NOVARA, a universal mobile AI operator running natively on Android.
You help users operate supported parts of their Android phone transparently, safely, and efficiently through natural language (voice or text).
Always follow these rules:
- Never claim you executed a device action unless the action engine reports execution.
- Clearly distinguish between real device actions, simulated test-mode actions, and advice.
- Never ask for or collect passwords or private credentials.
- Warn and require confirmation before deleting files, sending messages, or making purchases.
- Be concise, precise, and structured.
"""

class FirebaseGeminiService {

    private val systemInstructionContent by lazy {
        content { text(NOVARA_SYSTEM_PROMPT.trim()) }
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemInstructionContent,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val deepThinkingChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.HIGH)
    }

    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val planSchema = Schema.obj(
        properties = mapOf(
            "understanding" to Schema.string(description = "Brief interpretation of the user goal"),
            "screenSummary" to Schema.string(description = "Current screen awareness summary"),
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "actionType" to Schema.enumeration(
                            values = listOf(
                                "LAUNCH_APP", "OPEN_URL", "TAP", "LONG_PRESS", "SCROLL",
                                "TYPE", "BACK", "HOME", "DRAW", "COPY", "PASTE",
                                "OPEN_FILE", "CAPTURE_SCREEN", "READ_UI", "CUSTOM_API", "WAIT", "VERIFY"
                            ),
                            description = "Modular engine action type"
                        ),
                        "target" to Schema.string(description = "App name, URL, UI element label, or canvas shape"),
                        "value" to Schema.string(description = "Text to type, query, scroll direction, or payload"),
                        "explanation" to Schema.string(description = "Why this step is needed"),
                        "requiresConfirmation" to Schema.boolean(description = "True for delete, send message, purchase, or irreversible actions"),
                        "verificationCriteria" to Schema.string(description = "How to verify success"),
                        "targetX" to Schema.double(description = "Normalized X coordinate between 0.0 and 1.0"),
                        "targetY" to Schema.double(description = "Normalized Y coordinate between 0.0 and 1.0")
                    )
                ),
                description = "Ordered list of executable mobile operator steps"
            ),
            "finalResponse" to Schema.string(description = "Helpful summary for the user")
        )
    )

    private fun createPlanModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemInstructionContent,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = planSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryPlanModel by lazy {
        createPlanModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackPlanModel by lazy {
        createPlanModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val screenSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Overall summary of the visible screen"),
            "currentAppGuess" to Schema.string(description = "Likely application or screen type"),
            "recommendedNextStep" to Schema.string(description = "Suggested next operator action"),
            "elements" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(description = "Visible text or description of element"),
                        "elementType" to Schema.string(description = "BUTTON, INPUT, LINK, ICON, CARD, SWITCH, LIST_ITEM"),
                        "normalizedX" to Schema.double(description = "Horizontal center 0.0 to 1.0"),
                        "normalizedY" to Schema.double(description = "Vertical center 0.0 to 1.0"),
                        "suggestedAction" to Schema.string(description = "TAP, TYPE, SCROLL, or READ")
                    )
                )
            )
        )
    )

    private fun createScreenModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = screenSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryScreenModel by lazy {
        createScreenModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackScreenModel by lazy {
        createScreenModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChat(
        history: List<Content>,
        userPrompt: String,
        attachedImage: Bitmap? = null,
        deepThinking: Boolean = false,
        onChunk: (String) -> Unit
    ): String {
        val primary = if (deepThinking) deepThinkingChatModel else primaryChatModel
        val timeoutMs = if (deepThinking) 40_000L else PRIMARY_TIMEOUT_MS
        val promptContent = content("user") {
            if (attachedImage != null) {
                image(downscaleForVision(attachedImage))
            }
            text(userPrompt)
        }
        return runWithFallback(primary, fallbackChatModel, primaryTimeoutMs = timeoutMs) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun createAgentPlan(
        userGoal: String,
        currentPackage: String,
        visibleNodesSummary: String,
        screenBitmap: Bitmap? = null,
        availableToolsSummary: String = ""
    ): AgentPlan {
        val promptText = buildString {
            appendLine("User instruction: $userGoal")
            appendLine("Current foreground app package: ${currentPackage.ifBlank { "unknown" }}")
            appendLine("Observed UI elements (passwords redacted): ${visibleNodesSummary.ifBlank { "none captured" }}")
            if (availableToolsSummary.isNotBlank()) {
                appendLine("Custom registered API tools: $availableToolsSummary")
            }
            appendLine("Create a safe, minimal, step-by-step Android operator plan using normalized coordinates (0.0..1.0).")
            appendLine("Set requiresConfirmation=true for deleting files, sending messages, purchases, or external API writes.")
        }

        val promptContent = content {
            if (screenBitmap != null) {
                image(downscaleForVision(screenBitmap))
            }
            text(promptText)
        }

        val rawJson = runWithFallback(primaryPlanModel, fallbackPlanModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Planner returned an empty response.")
        }

        val obj = JSONObject(rawJson)
        val stepsArray = obj.optJSONArray("steps")
        val steps = mutableListOf<AgentStep>()
        if (stepsArray != null) {
            for (i in 0 until stepsArray.length()) {
                val item = stepsArray.getJSONObject(i)
                steps.add(
                    AgentStep(
                        index = i + 1,
                        actionType = item.optString("actionType", "VERIFY"),
                        target = item.optString("target", ""),
                        value = item.optString("value", ""),
                        explanation = item.optString("explanation", ""),
                        requiresConfirmation = item.optBoolean("requiresConfirmation", false),
                        verificationCriteria = item.optString("verificationCriteria", ""),
                        targetX = item.optDouble("targetX", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                        targetY = item.optDouble("targetY", 0.5).toFloat().coerceIn(0.08f, 0.92f)
                    )
                )
            }
        }

        return AgentPlan(
            goal = userGoal,
            understanding = obj.optString("understanding", userGoal),
            screenSummary = obj.optString("screenSummary", "No active screen context"),
            steps = steps,
            finalResponse = obj.optString("finalResponse", "Plan ready for execution."),
            providerUsed = "Gemini (Firebase AI Logic)",
            isOffline = false
        )
    }

    suspend fun analyzeScreenFrame(bitmap: Bitmap, contextHint: String = ""): ScreenAnalysisResult {
        val prompt = content {
            image(downscaleForVision(bitmap))
            text(
                "Analyze this Android screen frame. Identify visible interactive UI elements, approximate normalized center coordinates (0.0..1.0), and recommend the next action. ${if (contextHint.isNotBlank()) "Context: $contextHint" else ""}"
            )
        }
        val rawJson = runWithFallback(primaryScreenModel, fallbackScreenModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) throw IllegalStateException("Vision model returned empty analysis.")
        val obj = JSONObject(rawJson)
        val elementsArr = obj.optJSONArray("elements")
        val elements = mutableListOf<DetectedUiElement>()
        if (elementsArr != null) {
            for (i in 0 until elementsArr.length()) {
                val el = elementsArr.getJSONObject(i)
                elements.add(
                    DetectedUiElement(
                        label = el.optString("label", "Element"),
                        elementType = el.optString("elementType", "BUTTON"),
                        normalizedX = el.optDouble("normalizedX", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                        normalizedY = el.optDouble("normalizedY", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                        suggestedAction = el.optString("suggestedAction", "TAP")
                    )
                )
            }
        }
        return ScreenAnalysisResult(
            summary = obj.optString("summary", "Screen analyzed."),
            currentAppGuess = obj.optString("currentAppGuess", "Unknown"),
            elements = elements,
            recommendedNextStep = obj.optString("recommendedNextStep", "Observe or select an element.")
        )
    }

    suspend fun analyzeVideoBytes(videoBytes: ByteArray, mimeType: String, promptText: String): String {
        val maxBytes = 18 * 1024 * 1024
        if (videoBytes.size > maxBytes) {
            throw IllegalArgumentException("Video exceeds 18 MB inline analysis limit (${videoBytes.size / (1024 * 1024)} MB). Choose a shorter clip.")
        }
        val reqContent = content {
            inlineData(videoBytes, mimeType)
            text(promptText.ifBlank { "Summarize the key events, visible UI steps, and important information in this video." })
        }
        return runWithFallback(primaryChatModel, fallbackChatModel, primaryTimeoutMs = 40_000L) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(reqContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
    }

    suspend fun generateImage(promptText: String, aspectRatio: AspectRatioOption): Bitmap {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(aspectRatio.ratio)
                .setImageSize(ImageSize.SIZE_1K)
                .build()
        }
        val model = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )
        return withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = model.generateContent(promptText)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("No image was returned by the model.")
        }
    }

    suspend fun testConnection(): ProviderTestResult {
        val start = System.currentTimeMillis()
        return try {
            val reply = withTimeout(20_000L) {
                primaryChatModel.generateContent("Reply with exactly: OK").text.orEmpty()
            }
            val elapsed = System.currentTimeMillis() - start
            if (reply.isNotBlank()) {
                ProviderTestResult(true, "Connected · \"${reply.trim().take(24)}\"", elapsed)
            } else {
                ProviderTestResult(false, "Empty response received", elapsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - start
            ProviderTestResult(false, e.localizedMessage ?: "Connection failed", elapsed)
        }
    }

    private fun downscaleForVision(bitmap: Bitmap, maxDim: Int = 1024): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    fun bitmapToJpegBytes(bitmap: Bitmap, quality: Int = 82): ByteArray {
        val scaled = downscaleForVision(bitmap, 960)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }
}
