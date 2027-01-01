package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.local.ChatMessageEntity
import com.example.service.VoiceUiState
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
fun ChatScreen(
    messages: List<ChatMessageEntity>,
    streamingText: String,
    isGenerating: Boolean,
    deepThinkingEnabled: Boolean,
    isOfflineMode: Boolean,
    voiceState: VoiceUiState,
    attachedLabel: String?,
    onToggleDeepThinking: () -> Unit,
    onSend: (String, Boolean) -> Unit,
    onStopGeneration: () -> Unit,
    onNewChat: () -> Unit,
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit,
    onClearAttachment: () -> Unit,
    onToggleVoice: () -> Unit,
    onSpeakMessage: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onEditMessage: (Long, String) -> Unit,
    onDeleteMessage: (Long) -> Unit
) {
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    var draft by remember { mutableStateOf("") }
    var agentMode by remember { mutableStateOf(false) }
    var editingMsg by remember { mutableStateOf<ChatMessageEntity?>(null) }
    var editBuffer by remember { mutableStateOf("") }

    LaunchedEffect(messages.size, streamingText.length) {
        if (messages.isNotEmpty() || streamingText.isNotEmpty()) {
            listState.animateScrollToItem((messages.size + if (streamingText.isNotEmpty()) 1 else 0).coerceAtLeast(1) - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase)
    ) {
        // Header Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0B101B))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Novara Chat",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    StatusPill(
                        label = if (isOfflineMode) "OFFLINE" else "LIVE AI",
                        accent = if (isOfflineMode) AmberPulse else EmeraldSignal
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (voiceState.isSpeaking) {
                        IconButton(onClick = onStopSpeaking, modifier = Modifier.testTag("chat_stop_speaking_button")) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = "Stop speaking", tint = CrimsonAlert)
                        }
                    }
                    IconButton(onClick = onNewChat, modifier = Modifier.testTag("chat_new_button")) {
                        Icon(Icons.Rounded.Add, contentDescription = "New conversation", tint = ElectricCyan)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !agentMode,
                    onClick = { agentMode = false },
                    label = { Text("Chat") },
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                        selectedLabelColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("mode_chat_chip")
                )
                FilterChip(
                    selected = agentMode,
                    onClick = { agentMode = true },
                    label = { Text("Operate Agent") },
                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldSignal.copy(alpha = 0.2f),
                        selectedLabelColor = EmeraldSignal
                    ),
                    modifier = Modifier.testTag("mode_agent_chip")
                )
                FilterChip(
                    selected = deepThinkingEnabled,
                    onClick = onToggleDeepThinking,
                    label = { Text("Deep Think") },
                    leadingIcon = { Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IonIndigo.copy(alpha = 0.24f),
                        selectedLabelColor = IonIndigo
                    ),
                    modifier = Modifier.testTag("mode_thinking_chip")
                )
            }
        }

        if (isGenerating && streamingText.isEmpty()) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = ElectricCyan,
                trackColor = ObsidianElevated
            )
        }

        // Messages Thread
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && streamingText.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "Ready for voice or text instructions",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Switch to Operate Agent to plan & execute phone actions, or attach an image/video for Gemini Vision analysis.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                MessageBubble(
                    message = msg,
                    onCopy = { clipboard.setText(AnnotatedString(msg.content)) },
                    onSpeak = { onSpeakMessage(msg.content) },
                    onEdit = {
                        editingMsg = msg
                        editBuffer = msg.content
                    },
                    onDelete = { onDeleteMessage(msg.id) }
                )
            }

            if (streamingText.isNotEmpty()) {
                item(key = "streaming") {
                    MessageBubble(
                        message = ChatMessageEntity(
                            id = -1,
                            conversationId = -1,
                            role = "assistant",
                            content = streamingText,
                            providerName = if (deepThinkingEnabled) "Gemini · Deep Think" else "Streaming..."
                        ),
                        onCopy = {},
                        onSpeak = {},
                        onEdit = {},
                        onDelete = {}
                    )
                }
            }
        }

        // Voice Listening Banner
        if (voiceState.isListening) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                color = EmeraldSignal.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, EmeraldSignal.copy(alpha = 0.6f))
            ) {
                Text(
                    text = "Listening: ${voiceState.partialTranscript.ifBlank { "Speak now..." }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldSignal,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Attachment Banner
        if (attachedLabel != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(label = "ATTACHED: ${attachedLabel.take(26)}", accent = IonIndigo, pulsingDot = false)
                TextButton(onClick = onClearAttachment) { Text("Clear") }
            }
        }

        // Composer Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFF0B101B),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_message_input"),
                    placeholder = {
                        Text(
                            if (agentMode) "Instruct Novara to operate your phone..." else "Message Novara...",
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
                    maxLines = 4
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = onPickImage, modifier = Modifier.testTag("chat_pick_image")) {
                            Icon(Icons.Rounded.Image, contentDescription = "Attach image", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onPickVideo, modifier = Modifier.testTag("chat_pick_video")) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = "Analyze video", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = {
                                val pasted = clipboard.getText()?.text.orEmpty()
                                if (pasted.isNotBlank()) draft = if (draft.isBlank()) pasted else "$draft $pasted"
                            },
                            modifier = Modifier.testTag("chat_paste_button")
                        ) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = onToggleVoice,
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = if (voiceState.isListening) EmeraldSignal else ElectricCyan
                            ),
                            modifier = Modifier.testTag("chat_mic_button")
                        ) {
                            Icon(
                                if (voiceState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = "Voice input"
                            )
                        }
                    }

                    if (isGenerating) {
                        IconButton(
                            onClick = onStopGeneration,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = CrimsonAlert,
                                contentColor = ObsidianBase
                            ),
                            modifier = Modifier.testTag("chat_stop_button")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop generation")
                        }
                    } else {
                        IconButton(
                            onClick = {
                                if (draft.isNotBlank() || attachedLabel != null) {
                                    onSend(draft, agentMode)
                                    draft = ""
                                }
                            },
                            enabled = draft.isNotBlank() || attachedLabel != null,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = ElectricCyan,
                                contentColor = ObsidianBase,
                                disabledContainerColor = ObsidianElevated
                            ),
                            modifier = Modifier.testTag("chat_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                        }
                    }
                }
            }
        }
    }

    // Edit Message Dialog
    if (editingMsg != null) {
        AlertDialog(
            onDismissRequest = { editingMsg = null },
            title = { Text("Edit Message") },
            text = {
                OutlinedTextField(
                    value = editBuffer,
                    onValueChange = { editBuffer = it },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 5
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        editingMsg?.let { onEditMessage(it.id, editBuffer) }
                        editingMsg = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingMsg = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessageEntity,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isUser = message.role == "user"
    val isPlan = message.role == "plan"
    val isSystem = message.role == "system"

    val bg = when {
        isUser -> Color(0xFF0E3442)
        isPlan -> Color(0xFF142138)
        isSystem -> Color(0xFF33131E)
        else -> ObsidianElevated
    }
    val border = when {
        isUser -> ElectricCyan.copy(alpha = 0.45f)
        isPlan -> IonIndigo.copy(alpha = 0.65f)
        isSystem -> CrimsonAlert.copy(alpha = 0.55f)
        else -> ObsidianOutline
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 320.dp),
            color = bg,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            border = BorderStroke(1.dp, border)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (!isUser) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPlan) "AGENT PLAN · ${message.providerName}" else message.providerName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPlan) IonIndigo else if (isSystem) CrimsonAlert else ElectricCyan
                        )
                        if (message.isOffline) {
                            Text(
                                text = "OFFLINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberPulse
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
                if (message.attachmentLabel != null) {
                    Text(
                        text = "[Attachment: ${message.attachmentLabel}]",
                        style = MaterialTheme.typography.labelSmall,
                        color = IonIndigo
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (message.id > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                        IconButton(onClick = onCopy) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onSpeak) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Speak", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isUser) {
                            IconButton(onClick = onEdit) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
