package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Isolated Simulated Phone Environment strictly for the Novara Test Lab.
 * Clearly labeled as SIMULATED in all UI surfaces and logs.
 */
class SimulatedScreenEngine {
    private val _currentMockApp = MutableStateFlow("Launcher Home")
    val currentMockApp: StateFlow<String> = _currentMockApp.asStateFlow()

    private val _searchText = MutableStateFlow("")
    val searchText: StateFlow<String> = _searchText.asStateFlow()

    private val _scrollOffset = MutableStateFlow(0)
    val scrollOffset: StateFlow<Int> = _scrollOffset.asStateFlow()

    private val _lastEvent = MutableStateFlow("Simulated test screen ready")
    val lastEvent: StateFlow<String> = _lastEvent.asStateFlow()

    private val _elements = MutableStateFlow(defaultElements())
    val elements: StateFlow<List<SimulatedElement>> = _elements.asStateFlow()

    fun handleTap(normX: Float, normY: Float, fallbackLabel: String = ""): String? {
        val hit = _elements.value.firstOrNull { el ->
            normX in (el.normX - el.normW / 2f)..(el.normX + el.normW / 2f) &&
                normY in (el.normY - el.normH / 2f)..(el.normY + el.normH / 2f)
        } ?: _elements.value.firstOrNull {
            fallbackLabel.isNotBlank() && it.label.contains(fallbackLabel, ignoreCase = true)
        }

        if (hit != null) {
            if (hit.type == "SWITCH") {
                _elements.value = _elements.value.map {
                    if (it.id == hit.id) it.copy(isToggled = !it.isToggled) else it
                }
                _lastEvent.value = "Toggled ${hit.label} -> ${!hit.isToggled}"
            } else if (hit.id == "app_video") {
                openMockApp("Video Feed (Simulated)", "simulated://video-feed")
            } else if (hit.id == "app_browser") {
                openMockApp("Web Browser (Simulated)", "simulated://browser")
            } else {
                _lastEvent.value = "Tapped \"${hit.label}\""
            }
            return hit.label
        }
        _lastEvent.value = "Tapped canvas (${(normX * 100).toInt()}%, ${(normY * 100).toInt()}%)"
        return null
    }

    fun handleType(target: String, text: String) {
        _searchText.value = text
        _elements.value = _elements.value.map {
            if (it.type == "SEARCH_BAR" || it.type == "INPUT" || it.label.contains(target, ignoreCase = true)) {
                it.copy(currentText = text)
            } else {
                it
            }
        }
        _lastEvent.value = "Typed \"$text\" into ${target.ifBlank { "Search" }}"
    }

    fun handleScroll(direction: String) {
        val delta = if (direction.equals("UP", ignoreCase = true)) -1 else 1
        _scrollOffset.value = (_scrollOffset.value + delta).coerceIn(0, 4)
        _lastEvent.value = "Scrolled $direction (page ${_scrollOffset.value + 1})"
    }

    fun handleBack() {
        _currentMockApp.value = "Launcher Home"
        _scrollOffset.value = 0
        _lastEvent.value = "Back -> Launcher Home"
    }

    fun openMockApp(name: String, urlOrPkg: String) {
        _currentMockApp.value = name
        if (urlOrPkg.startsWith("http")) {
            _searchText.value = urlOrPkg
        }
        _lastEvent.value = "Opened simulated app: $name"
    }

    fun resetScreen() {
        _currentMockApp.value = "Launcher Home"
        _searchText.value = ""
        _scrollOffset.value = 0
        _elements.value = defaultElements()
        _lastEvent.value = "Test screen reset"
    }

    /**
     * Renders the current simulated screen into an Android Bitmap so Vision AI
     * screen recognition tests can genuinely analyze it.
     */
    fun renderToBitmap(width: Int = 540, height: Int = 960): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#0B101B"))

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            textSize = 26f
            isFakeBoldText = true
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#ECF2FA")
            textSize = 22f
        }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#162033")
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A3B59")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }

        canvas.drawText("SIMULATED: ${_currentMockApp.value}", 30f, 54f, titlePaint)
        _elements.value.forEach { el ->
            val cx = el.normX * width
            val cy = el.normY * height
            val hw = el.normW * width / 2f
            val hh = el.normH * height / 2f
            val rect = RectF(cx - hw, cy - hh, cx + hw, cy + hh)
            canvas.drawRoundRect(rect, 18f, 18f, cardPaint)
            canvas.drawRoundRect(rect, 18f, 18f, borderPaint)
            val txt = if (el.currentText.isNotBlank()) "${el.label}: ${el.currentText}" else el.label
            canvas.drawText(txt.take(28), rect.left + 20f, rect.centerY() + 8f, labelPaint)
        }
        return bmp
    }

    private fun defaultElements(): List<SimulatedElement> = listOf(
        SimulatedElement("search_bar", "Search or enter URL", "SEARCH_BAR", 0.5f, 0.16f, 0.86f, 0.10f),
        SimulatedElement("app_video", "Video Feed", "BUTTON", 0.28f, 0.34f, 0.40f, 0.12f),
        SimulatedElement("app_browser", "Web Browser", "BUTTON", 0.72f, 0.34f, 0.40f, 0.12f),
        SimulatedElement("feed_card", "Tutorial Card: HTML Basics", "CARD", 0.5f, 0.53f, 0.86f, 0.16f),
        SimulatedElement("privacy_switch", "Safe Guard", "SWITCH", 0.5f, 0.70f, 0.86f, 0.10f, isToggled = true),
        SimulatedElement("send_btn", "Submit Action", "BUTTON", 0.5f, 0.85f, 0.62f, 0.09f)
    )
}
