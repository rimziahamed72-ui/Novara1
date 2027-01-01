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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.LiveControlState
import com.example.engine.OperatorRunState
import com.example.service.ScreenCaptureState
import com.example.service.VoiceUiState
import com.example.ui.NovaraDestination
import com.example.ui.components.CoreOrbMood
import com.example.ui.components.DeckCard
import com.example.ui.components.LiveCursorOverlay
import com.example.ui.components.NovaraCoreOrb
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
fun HomeScreen(
    liveState: LiveControlState,
    captureState: ScreenCaptureState,
    voiceState: VoiceUiState,
    isAccessibilityEnabled: Boolean,
    isOfflineMode: Boolean,
    isGenerating: Boolean,
    primaryProviderName: String,
    attachedLabel: String?,
    onSubmitCommand: (String, Boolean) -> Unit,
    onStopAll: () -> Unit,
    onToggleVoice: () -> Unit,
    onAttachImage: () -> Unit,
    onClearAttachment: () -> Unit,
    onNavigate: (NovaraDestination) -> Unit
) {
    var inputText by remember { mutableStateOf("") }

    val mood = when {
        captureState.isCapturing -> CoreOrbMood.CAPTURING
        voiceState.isListening -> CoreOrbMood.LISTENING
        voiceState.isSpeaking -> CoreOrbMood.SPEAKING
        liveState.runState == OperatorRunState.ERROR -> CoreOrbMood.ERROR
        liveState.runState == OperatorRunState.PAUSED -> CoreOrbMood.PAUSED
        isGenerating || liveState.runState == OperatorRunState.PLANNING -> CoreOrbMood.THINKING
        liveState.runState == OperatorRunState.RUNNING -> CoreOrbMood.ACTING
        else -> CoreOrbMood.IDLE
    }

    val quickCommands = remember {
        listOf(
            "Open YouTube and search HTML tutorials",
            "Open Chrome and visit wikipedia.org",
            "Draw a circle on the screen",
            "Read visible screen elements"
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header brand bar + status pills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "NOVARA",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = primaryProviderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        label = if (isOfflineMode) "OFFLINE" else "ONLINE",
                        accent = if (isOfflineMode) AmberPulse else EmeraldSignal
                    )
                    if (captureState.isCapturing) {
                        StatusPill(label = "SHARING", accent = CrimsonAlert)
                    }
                }
            }
        }

        // Hero AI Core Orb Deck with generated atmospheric backdrop
        item {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_novara_hero_bg_1798714479934)
            } else {
                null
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(ObsidianElevated),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = R.drawable.img_novara_hero_bg_1798714479934,
                    contentDescription = "Novara AI core backdrop",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x66080B12),
                                    Color(0xAA080B12)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NovaraCoreOrb(mood = mood, size = 148.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (voiceState.isListening) {
                            voiceState.partialTranscript.ifBlank { "Listening for command..." }
                        } else {
                            liveState.currentActionLabel
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = liveState.statusDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
            }
        }

        // Primary Command Bar (Voice + Text + Attachment)
        item {
            DeckCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (attachedLabel != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(label = "ATTACHED: ${attachedLabel.take(22)}", accent = IonIndigo, pulsingDot = false)
                            AssistChip(
                                onClick = onClearAttachment,
                                label = { Text("Remove") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_command_input"),
                        placeholder = {
                            Text(
                                "Ask Novara to open an app, search, draw, or summarize...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = ObsidianOutline,
                            focusedContainerColor = ObsidianBase,
                            unfocusedContainerColor = ObsidianBase
                        ),
                        shape = RoundedCornerShape(16.dp),
                        maxLines = 3,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank() || attachedLabel != null) {
                                    onSubmitCommand(inputText, attachedLabel == null)
                                    inputText = ""
                                }
                            }
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = onAttachImage,
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = Color(0xFF1A2438),
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.testTag("home_attach_button")
                            ) {
                                Icon(Icons.Rounded.AttachFile, contentDescription = "Attach image")
                            }
                            IconButton(
                                onClick = onToggleVoice,
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = if (voiceState.isListening) EmeraldSignal else Color(0xFF1A2438),
                                    contentColor = if (voiceState.isListening) ObsidianBase else ElectricCyan
                                ),
                                modifier = Modifier.testTag("home_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (voiceState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = "Voice command"
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isGenerating || liveState.runState == OperatorRunState.RUNNING) {
                                IconButton(
                                    onClick = onStopAll,
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = CrimsonAlert,
                                        contentColor = ObsidianBase
                                    ),
                                    modifier = Modifier.testTag("home_stop_button")
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = "Stop")
                                }
                            }
                            Surface(
                                onClick = {
                                    if (inputText.isNotBlank() || attachedLabel != null) {
                                        onSubmitCommand(inputText, attachedLabel == null)
                                        inputText = ""
                                    } else {
                                        onNavigate(NovaraDestination.CHAT)
                                    }
                                },
                                color = ElectricCyan,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("home_operate_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (inputText.isNotBlank() || attachedLabel != null) Icons.Rounded.PlayArrow else Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Run command",
                                        tint = ObsidianBase,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (inputText.isNotBlank() || attachedLabel != null) {
                                            if (inputText.isBlank() && attachedLabel != null) "Analyze" else "Operate"
                                        } else "Chat",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ObsidianBase
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Operator Prompts
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickCommands) { cmd ->
                    AssistChip(
                        onClick = { onSubmitCommand(cmd, true) },
                        label = { Text(cmd, style = MaterialTheme.typography.bodySmall) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = ObsidianElevated,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, ObsidianOutline),
                        shape = RoundedCornerShape(50)
                    )
                }
            }
        }

        // Live Cursor Preview Mini-Deck + Device Readiness
        item {
            DeckCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(NovaraDestination.LIVE) }
                    .testTag("home_live_preview_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(92.dp)
                            .height(126.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0A101D))
                    ) {
                        LiveCursorOverlay(cursor = liveState.cursor)
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Live Cursor & Screen",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        StatusRow(
                            icon = Icons.Rounded.Videocam,
                            label = if (captureState.isCapturing) "Screen share active" else "Screen share off",
                            ok = captureState.isCapturing
                        )
                        StatusRow(
                            icon = Icons.Rounded.AccessibilityNew,
                            label = if (isAccessibilityEnabled) "Touch control enabled" else "Accessibility needed",
                            ok = isAccessibilityEnabled
                        )
                        StatusRow(
                            icon = Icons.Rounded.TouchApp,
                            label = "Cursor ${(liveState.cursor.x * 100).toInt()}%, ${(liveState.cursor.y * 100).toInt()}%",
                            ok = true
                        )
                    }
                }
            }
        }

        // Workspace Hub Grid
        item {
            Text(
                text = "WORKSPACE",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShortcutTile(
                        title = "Drawing",
                        subtitle = "Canvas & AI art",
                        icon = Icons.Rounded.Brush,
                        accent = ElectricCyan,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(NovaraDestination.DRAW) }
                    )
                    ShortcutTile(
                        title = "Files",
                        subtitle = "SAF & exports",
                        icon = Icons.Rounded.FolderOpen,
                        accent = IonIndigo,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(NovaraDestination.FILES) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShortcutTile(
                        title = "History",
                        subtitle = "Logs & chats",
                        icon = Icons.Rounded.History,
                        accent = EmeraldSignal,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(NovaraDestination.HISTORY) }
                    )
                    ShortcutTile(
                        title = "Test Lab",
                        subtitle = "Simulated cursor",
                        icon = Icons.Rounded.Science,
                        accent = AmberPulse,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(NovaraDestination.TEST_LAB) }
                    )
                }
                ShortcutTile(
                    title = "Settings & Providers",
                    subtitle = "Gemini, OpenAI, Anthropic, Voices, Custom APIs & Security",
                    icon = Icons.Rounded.Settings,
                    accent = ElectricCyan,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onNavigate(NovaraDestination.SETTINGS) }
                )
            }
        }
    }
}

@Composable
private fun StatusRow(icon: ImageVector, label: String, ok: Boolean) {
    val tint = if (ok) EmeraldSignal else AmberPulse
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.testTag("shortcut_${title.lowercase().replace(" ", "_")}"),
        color = ObsidianElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ObsidianOutline)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
