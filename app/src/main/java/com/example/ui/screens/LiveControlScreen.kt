package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.ScreenAnalysisResult
import com.example.data.local.ActionLogEntity
import com.example.engine.LiveControlState
import com.example.engine.OperatorRunState
import com.example.service.AccessibilitySnapshot
import com.example.service.ScreenCaptureState
import com.example.ui.components.DeckCard
import com.example.ui.components.LiveCursorOverlay
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.IonIndigo
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline

@Composable
fun LiveControlScreen(
    liveState: LiveControlState,
    captureState: ScreenCaptureState,
    accessibilitySnapshot: AccessibilitySnapshot,
    isAccessibilityEnabled: Boolean,
    screenAnalysis: ScreenAnalysisResult?,
    isAnalyzingVision: Boolean,
    actionLogs: List<ActionLogEntity>,
    onStartScreenShare: () -> Unit,
    onStopScreenShare: () -> Unit,
    onCaptureNow: () -> Unit,
    onReadLiveUi: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onAnalyzeCurrentFrame: () -> Unit,
    onExecuteLiveCommand: (String) -> Unit,
    onPauseControl: () -> Unit,
    onResumeControl: () -> Unit,
    onStopControl: () -> Unit
) {
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }
    var liveCommandText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Live Control",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (liveState.isSimulatedMode) "Simulated Test Session" else "Native Android Operator",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (liveState.isSimulatedMode) AmberPulse else ElectricCyan
                    )
                }
                StatusPill(
                    label = liveState.runState.name,
                    accent = when (liveState.runState) {
                        OperatorRunState.RUNNING -> EmeraldSignal
                        OperatorRunState.PAUSED, OperatorRunState.AWAITING_CONFIRMATION -> AmberPulse
                        OperatorRunState.ERROR, OperatorRunState.STOPPED -> CrimsonAlert
                        OperatorRunState.PLANNING -> IonIndigo
                        else -> ElectricCyan
                    }
                )
            }
        }

        // Live Screen Preview with Cursor Overlay
        item {
            DeckCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (captureState.isCapturing) CrimsonAlert.copy(alpha = 0.7f) else ObsidianOutline
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(9f / 11f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0A101D))
                ) {
                    val bmp = captureState.lastFrame
                    if (bmp != null && !bmp.isRecycled && captureState.isCapturing) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Live screen preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = ElectricCyan.copy(alpha = 0.7f),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "No Active Screen Share",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Start MediaProjection below to observe live screen frames with explicit Android authorization. For safe dry runs, open Test Lab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    LiveCursorOverlay(cursor = liveState.cursor)

                    // Top overlay telemetry badge
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            label = if (captureState.isCapturing) "LIVE ${captureState.width}x${captureState.height}" else "STANDBY",
                            accent = if (captureState.isCapturing) CrimsonAlert else ElectricCyan
                        )
                        StatusPill(
                            label = "${(liveState.cursor.x * 100).toInt()}%, ${(liveState.cursor.y * 100).toInt()}%",
                            accent = IonIndigo,
                            pulsingDot = false
                        )
                    }
                }
            }
        }

        // Real Live Operator Command Deck
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Execute Live Task", style = MaterialTheme.typography.titleMedium)
                    androidx.compose.material3.OutlinedTextField(
                        value = liveCommandText,
                        onValueChange = { liveCommandText = it },
                        placeholder = { Text("e.g. Open Chrome and visit wikipedia.org") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_command_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (liveState.runState == OperatorRunState.PAUSED) {
                                    onResumeControl()
                                } else if (liveCommandText.isNotBlank()) {
                                    onExecuteLiveCommand(liveCommandText.trim())
                                } else {
                                    onReadLiveUi()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_start_control"),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBase)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                when {
                                    liveState.runState == OperatorRunState.PAUSED -> "Resume"
                                    liveCommandText.isNotBlank() -> "Run"
                                    else -> "Scan UI"
                                }
                            )
                        }
                        OutlinedButton(
                            onClick = onPauseControl,
                            enabled = liveState.runState == OperatorRunState.RUNNING,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_pause_control")
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pause")
                        }
                        Button(
                            onClick = onStopControl,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_stop_control"),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = ObsidianBase)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Stop")
                        }
                    }
                }
            }
        }

        // MediaProjection & Accessibility Controls
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("System Connections", style = MaterialTheme.typography.titleMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (captureState.isCapturing) onStopScreenShare() else onStartScreenShare()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (captureState.isCapturing) CrimsonAlert else IonIndigo,
                                contentColor = ObsidianBase
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_toggle_share")
                        ) {
                            Icon(
                                if (captureState.isCapturing) Icons.Rounded.StopScreenShare else Icons.Rounded.Videocam,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (captureState.isCapturing) "Stop Share" else "Share Screen")
                        }
                        OutlinedButton(
                            onClick = onCaptureNow,
                            enabled = captureState.isCapturing,
                            modifier = Modifier.testTag("live_capture_frame")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Snap")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAccessibilityDisclosure = true },
                            border = BorderStroke(1.dp, if (isAccessibilityEnabled) EmeraldSignal else AmberPulse),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_accessibility_button")
                        ) {
                            Icon(
                                Icons.Rounded.AccessibilityNew,
                                contentDescription = null,
                                tint = if (isAccessibilityEnabled) EmeraldSignal else AmberPulse,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (isAccessibilityEnabled) "Touch Active" else "Enable Touch",
                                color = if (isAccessibilityEnabled) EmeraldSignal else AmberPulse
                            )
                        }
                        Button(
                            onClick = onAnalyzeCurrentFrame,
                            enabled = !isAnalyzingVision && captureState.lastFrame != null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_vision_analyze"),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSignal, contentColor = ObsidianBase)
                        ) {
                            if (isAnalyzingVision) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianBase)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Analyze UI")
                        }
                    }

                    Text(
                        text = "App: ${accessibilitySnapshot.currentPackage.ifBlank { "Novara (internal)" }} · Nodes: ${accessibilitySnapshot.uiNodes.size} · Frames: ${captureState.frameCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Vision Detection Output
        if (screenAnalysis != null) {
            item {
                DeckCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldSignal.copy(alpha = 0.5f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Vision UI Detection · ${screenAnalysis.currentAppGuess}", style = MaterialTheme.typography.titleSmall, color = EmeraldSignal)
                        Text(screenAnalysis.summary, style = MaterialTheme.typography.bodySmall)
                        Text("Next step: ${screenAnalysis.recommendedNextStep}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        Spacer(modifier = Modifier.height(4.dp))
                        screenAnalysis.elements.take(6).forEach { el ->
                            Text(
                                text = "• ${el.label} [${el.elementType}] (${(el.normalizedX * 100).toInt()}%, ${(el.normalizedY * 100).toInt()}%) → ${el.suggestedAction}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Action History Timeline
        item {
            Text(
                text = "RECENT OPERATOR ACTIONS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(actionLogs.take(15), key = { it.id }) { log ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = ObsidianElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = log.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${log.actionType} · ${if (log.isSimulated) "SIMULATED" else "LIVE"}${log.errorMessage?.let { " · $it" } ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (log.status == "FAILED") CrimsonAlert else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = log.status,
                        accent = when (log.status) {
                            "EXECUTED", "VERIFIED" -> EmeraldSignal
                            "FAILED", "STOPPED" -> CrimsonAlert
                            "CONFIRM_REQUIRED", "PAUSED" -> AmberPulse
                            else -> IonIndigo
                        },
                        pulsingDot = false
                    )
                }
            }
        }
    }

    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDisclosure = false },
            title = { Text("Accessibility Permission Disclosure") },
            text = {
                Text(
                    "Novara uses Android's AccessibilityService API only when you actively enable it to:\n" +
                        "• Inspect visible UI labels (password fields are automatically redacted).\n" +
                        "• Execute authorized taps, scrolls, navigation, and text input.\n\n" +
                        "Novara never records silently, bypasses security, or reads passwords. You can stop automation at any time."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccessibilityDisclosure = false
                        onOpenAccessibilitySettings()
                    }
                ) { Text("Open Android Settings") }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDisclosure = false }) { Text("Cancel") }
            }
        )
    }
}
