package com.example.engine

import com.example.ai.AgentPlan
import com.example.ai.AgentStep

enum class CursorMode {
    IDLE,
    THINKING,
    MOVING,
    TAPPING,
    LONG_PRESSING,
    TYPING,
    SCROLLING,
    DRAWING,
    WAITING,
    PAUSED,
    ERROR
}

data class CursorVisualState(
    val x: Float = 0.5f, // normalized 0..1
    val y: Float = 0.45f,
    val mode: CursorMode = CursorMode.IDLE,
    val targetLabel: String = "",
    val highlightWidth: Float = 0.28f,
    val highlightHeight: Float = 0.08f,
    val typingText: String = "",
    val pulseTick: Int = 0
)

enum class OperatorRunState {
    IDLE,
    PLANNING,
    RUNNING,
    PAUSED,
    AWAITING_CONFIRMATION,
    COMPLETED,
    STOPPED,
    ERROR
}

data class PendingConfirmation(
    val step: AgentStep,
    val reason: String,
    val isSimulated: Boolean
)

data class LiveControlState(
    val runState: OperatorRunState = OperatorRunState.IDLE,
    val isSimulatedMode: Boolean = false,
    val currentPlan: AgentPlan? = null,
    val currentStepIndex: Int = -1,
    val currentActionLabel: String = "Standby",
    val statusDetail: String = "Ready for voice or text command",
    val cursor: CursorVisualState = CursorVisualState(),
    val pendingConfirmation: PendingConfirmation? = null,
    val lastError: String? = null
)

data class ActionExecResult(
    val success: Boolean,
    val message: String,
    val requiresManualNotice: Boolean = false,
    val error: String? = null
)

data class SimulatedElement(
    val id: String,
    val label: String,
    val type: String, // SEARCH_BAR, BUTTON, CARD, SWITCH, INPUT, NAV_ICON
    val normX: Float,
    val normY: Float,
    val normW: Float,
    val normH: Float,
    val isToggled: Boolean = false,
    val currentText: String = ""
)
