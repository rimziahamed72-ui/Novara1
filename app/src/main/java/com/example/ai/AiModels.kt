package com.example.ai

import com.google.firebase.ai.type.AspectRatio

enum class AspectRatioOption(val label: String, val ratio: AspectRatio) {
    SQUARE_1_1("1:1", AspectRatio.SQUARE_1x1),
    PORTRAIT_2_3("2:3", AspectRatio.PORTRAIT_2x3),
    LANDSCAPE_3_2("3:2", AspectRatio.LANDSCAPE_3x2),
    PORTRAIT_3_4("3:4", AspectRatio.PORTRAIT_3x4),
    LANDSCAPE_4_3("4:3", AspectRatio.LANDSCAPE_4x3),
    PORTRAIT_9_16("9:16", AspectRatio.PORTRAIT_9x16),
    LANDSCAPE_16_9("16:9", AspectRatio.LANDSCAPE_16x9)
}

data class AgentStep(
    val index: Int,
    val actionType: String, // LAUNCH_APP, OPEN_URL, TAP, LONG_PRESS, SCROLL, TYPE, BACK, HOME, DRAW, COPY, PASTE, OPEN_FILE, CAPTURE_SCREEN, READ_UI, CUSTOM_API, WAIT, VERIFY
    val target: String,
    val value: String = "",
    val explanation: String,
    val requiresConfirmation: Boolean = false,
    val verificationCriteria: String = "",
    val targetX: Float = 0.5f, // normalized 0..1 for cursor visualization
    val targetY: Float = 0.5f
)

data class AgentPlan(
    val goal: String,
    val understanding: String,
    val screenSummary: String,
    val steps: List<AgentStep>,
    val finalResponse: String,
    val providerUsed: String,
    val isOffline: Boolean = false
)

data class DetectedUiElement(
    val label: String,
    val elementType: String,
    val normalizedX: Float,
    val normalizedY: Float,
    val suggestedAction: String
)

data class ScreenAnalysisResult(
    val summary: String,
    val currentAppGuess: String,
    val elements: List<DetectedUiElement>,
    val recommendedNextStep: String
)

data class ProviderTestResult(
    val success: Boolean,
    val message: String,
    val latencyMs: Long
)

data class CustomToolExecResult(
    val success: Boolean,
    val statusCode: Int,
    val bodyPreview: String,
    val latencyMs: Long,
    val error: String? = null
)
