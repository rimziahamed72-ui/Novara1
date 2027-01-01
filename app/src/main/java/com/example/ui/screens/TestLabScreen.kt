package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.ScreenAnalysisResult
import com.example.data.local.ActionLogEntity
import com.example.data.local.SavedReplayEntity
import com.example.engine.LiveControlState
import com.example.engine.SimulatedElement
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
fun TestLabScreen(
    mockAppName: String,
    elements: List<SimulatedElement>,
    lastEvent: String,
    liveState: LiveControlState,
    replays: List<SavedReplayEntity>,
    simLogs: List<ActionLogEntity>,
    screenAnalysis: ScreenAnalysisResult?,
    isAnalyzingVision: Boolean,
    onRunSampleSequence: () -> Unit,
    onRunVisionTest: () -> Unit,
    onTapSimulatedElement: (SimulatedElement) -> Unit,
    onResetSimulated: () -> Unit,
    onRunPromptSimulated: (String) -> Unit,
    onReplay: (SavedReplayEntity) -> Unit,
    onDeleteReplay: (Long) -> Unit
) {
    var simCommand by remember { mutableStateOf("Tap Video Feed and search HTML") }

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
                    Text("Test Lab", style = MaterialTheme.typography.headlineMedium)
                    Text("Isolated safe environment · not real phone control", style = MaterialTheme.typography.bodySmall, color = AmberPulse)
                }
                StatusPill(label = "SIMULATED", accent = AmberPulse)
            }
        }

        // Interactive Simulated Phone Screen
        item {
            DeckCard(modifier = Modifier.fillMaxWidth(), borderColor = AmberPulse.copy(alpha = 0.55f)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Science, contentDescription = null, tint = AmberPulse, modifier = Modifier.size(18.dp))
                            Text(mockAppName, style = MaterialTheme.typography.titleSmall, color = AmberPulse)
                        }
                        IconButton(onClick = onResetSimulated, modifier = Modifier.testTag("test_reset_screen")) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reset simulated screen")
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(9f / 11f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF0A101D))
                            .padding(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            elements.forEach { el ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onTapSimulatedElement(el) },
                                    color = ObsidianElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, ObsidianOutline)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(el.label, style = MaterialTheme.typography.bodyMedium)
                                            if (el.currentText.isNotBlank()) {
                                                Text(el.currentText, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                            }
                                        }
                                        if (el.type == "SWITCH") {
                                            Switch(checked = el.isToggled, onCheckedChange = { onTapSimulatedElement(el) })
                                        } else {
                                            Text(el.type, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }

                        LiveCursorOverlay(cursor = liveState.cursor)
                    }

                    Text(lastEvent, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                }
            }
        }

        // Simulation Command Runner & Buttons
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = simCommand,
                        onValueChange = { simCommand = it },
                        label = { Text("Test Agent Instruction") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRunSampleSequence,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberPulse, contentColor = ObsidianBase),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_run_demo_sequence")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Run Replay")
                        }
                        Button(
                            onClick = { if (simCommand.isNotBlank()) onRunPromptSimulated(simCommand) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBase),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_run_ai_simulated")
                        ) {
                            Text("AI Simulate")
                        }
                    }
                    OutlinedButton(
                        onClick = onRunVisionTest,
                        enabled = !isAnalyzingVision,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_vision_recognition")
                    ) {
                        if (isAnalyzingVision) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Run Screen Recognition Test (Gemini Vision)")
                    }
                    if (screenAnalysis != null) {
                        Text(
                            text = "Vision Result (${screenAnalysis.elements.size} elements): ${screenAnalysis.summary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldSignal
                        )
                    }
                }
            }
        }

        // Saved Replays
        if (replays.isNotEmpty()) {
            item { Text("SAVED REPLAYS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(replays, key = { it.id }) { rep ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ObsidianOutline)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rep.name, style = MaterialTheme.typography.titleSmall)
                            Text(rep.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onReplay(rep) }) {
                            Icon(Icons.Rounded.Replay, contentDescription = "Replay", tint = AmberPulse)
                        }
                        IconButton(onClick = { onDeleteReplay(rep.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete replay", tint = CrimsonAlert)
                        }
                    }
                }
            }
        }

        // Simulated Logs
        item { Text("SIMULATED ACTION LOGS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(simLogs.take(10), key = { it.id }) { log ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = ObsidianElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        Text(log.actionType, style = MaterialTheme.typography.labelSmall, color = IonIndigo)
                    }
                    StatusPill(label = log.status, accent = if (log.status == "FAILED") CrimsonAlert else EmeraldSignal, pulsingDot = false)
                }
            }
        }
    }
}
