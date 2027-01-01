package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class ScreenUiNode(
    val id: String,
    val label: String,
    val className: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val isScrollable: Boolean
) {
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

data class AccessibilitySnapshot(
    val isConnected: Boolean = false,
    val currentPackage: String = "",
    val uiNodes: List<ScreenUiNode> = emptyList(),
    val lastEventAt: Long = 0L
)

class NovaraAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _snapshot.value = _snapshot.value.copy(isConnected = true, lastEventAt = System.currentTimeMillis())
        Log.d(TAG, "NovaraAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isNotBlank() && pkg != packageName) {
            _snapshot.value = _snapshot.value.copy(
                isConnected = true,
                currentPackage = pkg,
                lastEventAt = System.currentTimeMillis()
            )
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "NovaraAccessibilityService interrupted")
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _snapshot.value = AccessibilitySnapshot(isConnected = false)
        super.onDestroy()
    }

    fun refreshUiTree(redactPasswords: Boolean = true): List<ScreenUiNode> {
        val root = rootInActiveWindow
        if (root == null) {
            _snapshot.value = _snapshot.value.copy(
                isConnected = true,
                uiNodes = emptyList(),
                lastEventAt = System.currentTimeMillis()
            )
            return emptyList()
        }
        val nodes = mutableListOf<ScreenUiNode>()
        try {
            collectNodes(root, nodes, redactPasswords, depth = 0, maxNodes = 80)
        } finally {
            // Note: on modern API levels nodes are managed automatically
        }
        _snapshot.value = _snapshot.value.copy(
            isConnected = true,
            currentPackage = root.packageName?.toString() ?: _snapshot.value.currentPackage,
            uiNodes = nodes,
            lastEventAt = System.currentTimeMillis()
        )
        return nodes
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo,
        out: MutableList<ScreenUiNode>,
        redactPasswords: Boolean,
        depth: Int,
        maxNodes: Int
    ) {
        if (out.size >= maxNodes || depth > 14) return
        if (redactPasswords && node.isPassword) return

        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val label = when {
            text.isNotEmpty() -> text
            desc.isNotEmpty() -> desc
            else -> ""
        }
        val bounds = Rect()
        node.getBoundsInScreen(bounds)

        if (bounds.width() > 0 && bounds.height() > 0 &&
            (label.isNotEmpty() || node.isClickable || node.isEditable || node.isScrollable)
        ) {
            out.add(
                ScreenUiNode(
                    id = "node_${out.size}",
                    label = label.ifEmpty { node.className?.toString()?.substringAfterLast('.') ?: "Element" },
                    className = node.className?.toString()?.substringAfterLast('.').orEmpty(),
                    left = bounds.left,
                    top = bounds.top,
                    right = bounds.right,
                    bottom = bounds.bottom,
                    isClickable = node.isClickable,
                    isEditable = node.isEditable,
                    isScrollable = node.isScrollable
                )
            )
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectNodes(child, out, redactPasswords, depth + 1, maxNodes)
        }
    }

    suspend fun performTap(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x.coerceAtLeast(1f), y.coerceAtLeast(1f)) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        return dispatchGestureAwait(GestureDescription.Builder().addStroke(stroke).build())
    }

    suspend fun performLongPress(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x.coerceAtLeast(1f), y.coerceAtLeast(1f)) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 650L)
        return dispatchGestureAwait(GestureDescription.Builder().addStroke(stroke).build())
    }

    suspend fun performScroll(startX: Float, startY: Float, endX: Float, endY: Float, durationMs: Long = 380L): Boolean {
        val path = Path().apply {
            moveTo(startX.coerceAtLeast(1f), startY.coerceAtLeast(1f))
            lineTo(endX.coerceAtLeast(1f), endY.coerceAtLeast(1f))
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(150L, 1200L))
        return dispatchGestureAwait(GestureDescription.Builder().addStroke(stroke).build())
    }

    suspend fun performDrawStroke(points: List<Pair<Float, Float>>, durationMs: Long = 900L): Boolean {
        if (points.size < 2) return false
        val path = Path().apply {
            moveTo(points.first().first.coerceAtLeast(1f), points.first().second.coerceAtLeast(1f))
            points.drop(1).forEach { (px, py) ->
                lineTo(px.coerceAtLeast(1f), py.coerceAtLeast(1f))
            }
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(250L, 2500L))
        return dispatchGestureAwait(GestureDescription.Builder().addStroke(stroke).build())
    }

    fun performGlobalNav(action: String): Boolean {
        return when (action.uppercase()) {
            "BACK" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "HOME" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "RECENTS" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            "NOTIFICATIONS" -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            else -> false
        }
    }

    fun inputText(text: String, targetHint: String? = null): Boolean {
        val root = rootInActiveWindow ?: return false
        val editable = findEditableNode(root, targetHint) ?: return false
        if (editable.isPassword) return false // Security invariant: never inject into password fields
        editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findEditableNode(node: AccessibilityNodeInfo, targetHint: String?): AccessibilityNodeInfo? {
        val editables = mutableListOf<AccessibilityNodeInfo>()
        collectEditableNodes(node, editables)
        if (editables.isEmpty()) return null
        if (!targetHint.isNullOrBlank()) {
            val hintMatch = editables.firstOrNull { candidate ->
                val hint = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    candidate.hintText?.toString().orEmpty()
                } else {
                    ""
                }
                val label = "${candidate.text?.toString().orEmpty()} ${candidate.contentDescription?.toString().orEmpty()} $hint"
                label.contains(targetHint, ignoreCase = true)
            }
            if (hintMatch != null) return hintMatch
        }
        return editables.firstOrNull { it.isFocused } ?: editables.first()
    }

    private fun collectEditableNodes(node: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>) {
        if (node.isEditable && !node.isPassword) {
            out.add(node)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectEditableNodes(child, out)
        }
    }

    private suspend fun dispatchGestureAwait(gesture: GestureDescription): Boolean {
        return suspendCancellableCoroutine { cont ->
            val dispatched = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(false)
                    }
                },
                null
            )
            if (!dispatched && cont.isActive) {
                cont.resume(false)
            }
        }
    }

    companion object {
        private const val TAG = "NovaraAccessibility"

        @Volatile
        var instance: NovaraAccessibilityService? = null
            private set

        private val _snapshot = MutableStateFlow(AccessibilitySnapshot())
        val snapshot: StateFlow<AccessibilitySnapshot> = _snapshot.asStateFlow()

        fun isServiceEnabledInSettings(context: Context): Boolean {
            if (instance != null) return true
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val expected = "${context.packageName}/${NovaraAccessibilityService::class.java.name}"
            val splitter = TextUtils.SimpleStringSplitter(':').apply { setString(enabledServices) }
            while (splitter.hasNext()) {
                val component = splitter.next()
                if (component.equals(expected, ignoreCase = true)) return true
            }
            return false
        }
    }
}
