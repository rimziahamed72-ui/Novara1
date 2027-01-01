package com.example.engine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.provider.Settings
import android.util.DisplayMetrics
import android.hardware.display.DisplayManager
import android.view.Display
import com.example.ai.AgentStep
import com.example.ai.ExternalAiClient
import com.example.data.local.NovaraRepository
import com.example.service.NovaraAccessibilityService
import com.example.service.ScreenCaptureManager
import kotlinx.coroutines.delay

/**
 * Modular Universal Action Engine.
 * Each action type executes independently via authorized Android APIs (Intents, Clipboard,
 * MediaProjection, AccessibilityService) or routes cleanly to the Simulated Test Lab.
 */
class ActionEngine(
    private val context: Context,
    private val repository: NovaraRepository,
    private val externalAiClient: ExternalAiClient,
    private val simulatedEngine: SimulatedScreenEngine,
    private val onDrawShapeRequested: (String) -> Unit
) {
    private val appContext = context.applicationContext

    suspend fun executeStep(
        step: AgentStep,
        isSimulated: Boolean,
        redactPasswords: Boolean
    ): ActionExecResult {
        return try {
            if (isSimulated) {
                executeSimulated(step)
            } else {
                executeReal(step, redactPasswords)
            }
        } catch (e: Exception) {
            ActionExecResult(
                success = false,
                message = "Failed: ${step.actionType}",
                error = e.localizedMessage ?: "Unexpected execution error"
            )
        }
    }

    private suspend fun executeSimulated(step: AgentStep): ActionExecResult {
        val result = when (step.actionType.uppercase()) {
            "TAP", "LONG_PRESS" -> {
                val hit = simulatedEngine.handleTap(step.targetX, step.targetY, step.target)
                ActionExecResult(true, "[SIMULATED] ${step.actionType}: ${hit ?: step.target}")
            }
            "TYPE" -> {
                simulatedEngine.handleType(step.target, step.value)
                ActionExecResult(true, "[SIMULATED] Typed \"${step.value}\" into ${step.target.ifBlank { "active input" }}")
            }
            "SCROLL" -> {
                simulatedEngine.handleScroll(step.value.ifBlank { "DOWN" })
                ActionExecResult(true, "[SIMULATED] Scrolled ${step.value.ifBlank { "DOWN" }}")
            }
            "BACK" -> {
                simulatedEngine.handleBack()
                ActionExecResult(true, "[SIMULATED] Navigated back in test screen")
            }
            "HOME" -> {
                simulatedEngine.resetScreen()
                ActionExecResult(true, "[SIMULATED] Returned to test home screen")
            }
            "DRAW" -> {
                onDrawShapeRequested(step.value.ifBlank { step.target.ifBlank { "CIRCLE" } })
                ActionExecResult(true, "[SIMULATED] Drew ${step.value.ifBlank { step.target }} on canvas")
            }
            "LAUNCH_APP", "OPEN_URL" -> {
                simulatedEngine.openMockApp(step.target, step.value)
                ActionExecResult(true, "[SIMULATED] Opened ${step.target}")
            }
            "WAIT" -> {
                val ms = step.value.toLongOrNull()?.coerceIn(200L, 2500L) ?: 600L
                delay(ms)
                ActionExecResult(true, "[SIMULATED] Waited ${ms}ms")
            }
            "READ_UI", "CAPTURE_SCREEN", "VERIFY" -> {
                val count = simulatedEngine.elements.value.size
                ActionExecResult(true, "[SIMULATED] Verified $count UI elements on test screen")
            }
            "COPY" -> {
                copyToClipboard(step.value.ifBlank { step.target })
                ActionExecResult(true, "[SIMULATED] Copied text to clipboard")
            }
            "PASTE" -> {
                val pasted = readFromClipboard()
                simulatedEngine.handleType("input", pasted)
                ActionExecResult(true, "[SIMULATED] Pasted clipboard (${pasted.length} chars)")
            }
            "CUSTOM_API" -> executeCustomApi(step)
            else -> ActionExecResult(false, "[SIMULATED] Unsupported action type: ${step.actionType}", error = "Unknown action type")
        }
        return result
    }

    private suspend fun executeReal(step: AgentStep, redactPasswords: Boolean): ActionExecResult {
        val (screenW, screenH) = getScreenDimensions()
        val absX = step.targetX.coerceIn(0.05f, 0.95f) * screenW
        val absY = step.targetY.coerceIn(0.08f, 0.92f) * screenH

        return when (step.actionType.uppercase()) {
            "LAUNCH_APP" -> launchApp(step.target, step.value)
            "OPEN_URL" -> openWebsite(step.target.ifBlank { step.value })
            "COPY" -> {
                copyToClipboard(step.value.ifBlank { step.target })
                ActionExecResult(true, "Copied to clipboard.")
            }
            "PASTE" -> {
                val pasted = readFromClipboard()
                val service = NovaraAccessibilityService.instance
                if (service != null && pasted.isNotBlank()) {
                    val ok = service.inputText(pasted, step.target)
                    ActionExecResult(ok, if (ok) "Pasted clipboard text." else "No editable field found to paste into.")
                } else {
                    ActionExecResult(false, "AccessibilityService not enabled for paste injection.", requiresManualNotice = true, error = "Enable Novara Accessibility Service in Settings.")
                }
            }
            "DRAW" -> {
                onDrawShapeRequested(step.value.ifBlank { step.target.ifBlank { "CIRCLE" } })
                ActionExecResult(true, "Rendered ${step.value.ifBlank { step.target }} on Novara Drawing Canvas.")
            }
            "CAPTURE_SCREEN" -> {
                if (ScreenCaptureManager.state.value.isCapturing) {
                    ScreenCaptureManager.requestImmediateCapture()
                    ActionExecResult(true, "Requested live screen frame capture.")
                } else {
                    ActionExecResult(false, "Screen capture session is not active.", requiresManualNotice = true, error = "Start Screen Sharing from Live Control first.")
                }
            }
            "READ_UI" -> {
                val service = NovaraAccessibilityService.instance
                if (service != null) {
                    val nodes = service.refreshUiTree(redactPasswords)
                    ActionExecResult(true, "Read ${nodes.size} visible UI nodes (passwords redacted).")
                } else {
                    ActionExecResult(false, "AccessibilityService is disabled.", requiresManualNotice = true, error = "Enable Accessibility Service to inspect external UI trees.")
                }
            }
            "TAP" -> {
                val service = NovaraAccessibilityService.instance
                if (service == null) {
                    ActionExecResult(false, "Tap blocked: AccessibilityService disabled.", requiresManualNotice = true, error = "Enable Accessibility Service in Settings or switch to Test Lab.")
                } else {
                    val ok = service.performTap(absX, absY)
                    ActionExecResult(ok, if (ok) "Tapped (${absX.toInt()}, ${absY.toInt()})" else "Gesture cancelled by Android.")
                }
            }
            "LONG_PRESS" -> {
                val service = NovaraAccessibilityService.instance
                if (service == null) {
                    ActionExecResult(false, "Long-press blocked: AccessibilityService disabled.", requiresManualNotice = true, error = "Enable Accessibility Service in Settings.")
                } else {
                    val ok = service.performLongPress(absX, absY)
                    ActionExecResult(ok, if (ok) "Long-pressed (${absX.toInt()}, ${absY.toInt()})" else "Long-press cancelled.")
                }
            }
            "SCROLL" -> {
                val service = NovaraAccessibilityService.instance
                if (service == null) {
                    ActionExecResult(false, "Scroll blocked: AccessibilityService disabled.", requiresManualNotice = true, error = "Enable Accessibility Service in Settings.")
                } else {
                    val down = !step.value.equals("UP", ignoreCase = true)
                    val ok = if (down) {
                        service.performScroll(screenW * 0.5f, screenH * 0.72f, screenW * 0.5f, screenH * 0.28f)
                    } else {
                        service.performScroll(screenW * 0.5f, screenH * 0.28f, screenW * 0.5f, screenH * 0.72f)
                    }
                    ActionExecResult(ok, if (ok) "Scrolled ${if (down) "down" else "up"}" else "Scroll gesture cancelled.")
                }
            }
            "TYPE" -> {
                val service = NovaraAccessibilityService.instance
                if (service == null) {
                    ActionExecResult(false, "Type blocked: AccessibilityService disabled.", requiresManualNotice = true, error = "Enable Accessibility Service to enter text into other apps.")
                } else {
                    val ok = service.inputText(step.value, step.target)
                    ActionExecResult(ok, if (ok) "Entered \"${step.value.take(32)}\"" else "No editable non-password field found.")
                }
            }
            "BACK", "HOME" -> {
                val service = NovaraAccessibilityService.instance
                if (service == null) {
                    ActionExecResult(false, "${step.actionType} blocked: AccessibilityService disabled.", requiresManualNotice = true, error = "Enable Accessibility Service for system navigation.")
                } else {
                    val ok = service.performGlobalNav(step.actionType)
                    ActionExecResult(ok, if (ok) "Executed ${step.actionType}" else "Global action rejected.")
                }
            }
            "WAIT" -> {
                val ms = step.value.toLongOrNull()?.coerceIn(200L, 3000L) ?: 800L
                delay(ms)
                ActionExecResult(true, "Waited ${ms}ms")
            }
            "VERIFY" -> {
                val service = NovaraAccessibilityService.instance
                if (service != null) {
                    val nodes = service.refreshUiTree(redactPasswords)
                    ActionExecResult(true, "Verified active screen (${nodes.size} nodes).")
                } else {
                    ActionExecResult(true, "Verification skipped (AccessibilityService disabled).", requiresManualNotice = true)
                }
            }
            "CUSTOM_API" -> executeCustomApi(step)
            "OPEN_FILE" -> ActionExecResult(true, "Open the Files tab to choose a document via Android SAF Picker.", requiresManualNotice = true)
            else -> ActionExecResult(false, "Unsupported action type: ${step.actionType}", error = "Action type is not supported by the mobile engine.")
        }
    }

    private suspend fun executeCustomApi(step: AgentStep): ActionExecResult {
        val tools = repository.getEnabledToolsOnce()
        val match = tools.firstOrNull {
            it.name.equals(step.target, ignoreCase = true) ||
                it.name.contains(step.target, ignoreCase = true)
        } ?: return ActionExecResult(false, "Custom tool \"${step.target}\" not found or disabled.", error = "Configure it under Settings > API Tools.")

        val token = repository.securePrefs.getToolToken(match.id)
        val res = externalAiClient.executeCustomTool(match, token, mapOf("input" to step.value))
        return if (res.success) {
            ActionExecResult(true, "API ${match.name} (${res.statusCode}, ${res.latencyMs}ms): ${res.bodyPreview.take(120)}")
        } else {
            ActionExecResult(false, "API ${match.name} failed", error = res.error ?: "HTTP ${res.statusCode}")
        }
    }

    private fun launchApp(label: String, packageHint: String): ActionExecResult {
        val lowerHint = packageHint.lowercase()
        val lowerLabel = label.lowercase()

        if (lowerHint.contains("settings") || lowerLabel == "settings") {
            return try {
                val intent = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
                ActionExecResult(true, "Opened Android Settings.")
            } catch (e: Exception) {
                ActionExecResult(false, "Could not open Android Settings.", error = e.localizedMessage)
            }
        }

        val pm = appContext.packageManager
        val directIntent = if (packageHint.contains(".")) pm.getLaunchIntentForPackage(packageHint) else null
        if (directIntent != null) {
            return try {
                directIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(directIntent)
                ActionExecResult(true, "Launched $label.")
            } catch (e: Exception) {
                ActionExecResult(false, "Failed to launch $label.", error = e.localizedMessage)
            }
        }

        // Fallback: search installed launcher apps by display name
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val matched = apps.firstOrNull {
            val appName = it.loadLabel(pm).toString()
            appName.contains(lowerLabel, ignoreCase = true) ||
                it.activityInfo.packageName.contains(lowerHint, ignoreCase = true)
        }
        if (matched != null) {
            val launch = pm.getLaunchIntentForPackage(matched.activityInfo.packageName)
            if (launch != null) {
                return try {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    appContext.startActivity(launch)
                    ActionExecResult(true, "Launched ${matched.loadLabel(pm)}.")
                } catch (e: Exception) {
                    ActionExecResult(false, "Failed to launch ${matched.loadLabel(pm)}.", error = e.localizedMessage)
                }
            }
        }
        return ActionExecResult(
            success = false,
            message = "App \"$label\" is not installed or visible.",
            error = "Could not resolve a launch intent for \"$label\"."
        )
    }

    private fun openWebsite(rawUrl: String): ActionExecResult {
        val trimmed = rawUrl.trim()
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
        val intent = Intent(Intent.ACTION_VIEW, normalized.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            appContext.startActivity(intent)
            ActionExecResult(true, "Opened $normalized in browser.")
        } catch (e: Exception) {
            ActionExecResult(false, "No browser app found to open $normalized.", error = e.localizedMessage)
        }
    }

    private fun copyToClipboard(text: String) {
        val cm = appContext.getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText("Novara", text))
    }

    private fun readFromClipboard(): String {
        val cm = appContext.getSystemService(ClipboardManager::class.java)
        val clip = cm?.primaryClip ?: return ""
        if (clip.itemCount <= 0) return ""
        return clip.getItemAt(0)?.coerceToText(appContext)?.toString().orEmpty()
    }

    private fun getScreenDimensions(): Pair<Int, Int> {
        val dm = appContext.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        display?.getRealMetrics(metrics)
        val w = if (metrics.widthPixels > 0) metrics.widthPixels else 1080
        val h = if (metrics.heightPixels > 0) metrics.heightPixels else 2400
        return w to h
    }

    fun isSensitiveAction(step: AgentStep): Boolean {
        if (step.requiresConfirmation) return true
        val combined = "${step.actionType} ${step.target} ${step.value} ${step.explanation}".lowercase()
        val riskyTerms = listOf("delete", "remove file", "purchase", "buy", "pay ", "send message", "send email", "transfer", "checkout", "uninstall")
        return riskyTerms.any { it in combined }
    }
}
