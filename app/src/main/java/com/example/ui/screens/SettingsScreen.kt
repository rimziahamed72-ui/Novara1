package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.CustomToolExecResult
import com.example.data.local.AiProviderConfigEntity
import com.example.data.local.CustomToolEntity
import com.example.data.local.PrivacySettings
import com.example.data.local.VoiceSettings
import com.example.service.VoiceUiState
import com.example.ui.components.DeckCard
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
fun SettingsScreen(
    providers: List<AiProviderConfigEntity>,
    customTools: List<CustomToolEntity>,
    toolExecResult: CustomToolExecResult?,
    voiceSettings: VoiceSettings,
    voiceState: VoiceUiState,
    privacySettings: PrivacySettings,
    isAccessibilityEnabled: Boolean,
    hasProviderKey: (Long) -> Boolean,
    hasToolToken: (Long) -> Boolean,
    hasCustomTtsKey: Boolean,
    onSaveProvider: (AiProviderConfigEntity, String?) -> Unit,
    onDeleteProvider: (AiProviderConfigEntity) -> Unit,
    onSetPrimaryProvider: (Long) -> Unit,
    onSetBackupProvider: (Long) -> Unit,
    onTestProvider: (AiProviderConfigEntity) -> Unit,
    onSaveTool: (CustomToolEntity, String?) -> Unit,
    onDeleteTool: (CustomToolEntity) -> Unit,
    onTestTool: (CustomToolEntity) -> Unit,
    onUpdateVoice: (VoiceSettings, String?) -> Unit,
    onTestVoice: (String) -> Unit,
    onStopVoice: () -> Unit,
    onUpdatePrivacy: (PrivacySettings) -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    var section by remember { mutableStateOf("PROVIDERS") }
    var showAddProvider by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<AiProviderConfigEntity?>(null) }
    var showAddTool by remember { mutableStateOf(false) }
    var editingTool by remember { mutableStateOf<CustomToolEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        "PROVIDERS" to "AI Providers",
                        "VOICE" to "Voice & TTS",
                        "TOOLS" to "API Tools",
                        "SECURITY" to "Security"
                    )
                ) { (key, label) ->
                    FilterChip(
                        selected = section == key,
                        onClick = { section = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("settings_tab_${key.lowercase()}")
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (section) {
                "PROVIDERS" -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Configured Providers",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Button(
                                onClick = { showAddProvider = true },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBase),
                                modifier = Modifier.testTag("settings_add_provider")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }

                    items(providers, key = { it.id }) { p ->
                        DeckCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = when {
                                p.isPrimary -> ElectricCyan.copy(alpha = 0.7f)
                                p.isBackup -> IonIndigo.copy(alpha = 0.6f)
                                else -> ObsidianOutline
                            }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text("${p.providerType} · ${p.modelId}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                        Text(p.endpointUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    Switch(
                                        checked = p.isEnabled,
                                        onCheckedChange = { onSaveProvider(p.copy(isEnabled = it), null) }
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (p.isPrimary) StatusPill("PRIMARY", ElectricCyan, pulsingDot = false)
                                    if (p.isBackup) StatusPill("BACKUP", IonIndigo, pulsingDot = false)
                                    if (p.supportsVision) StatusPill("VISION", EmeraldSignal, pulsingDot = false)
                                    if (hasProviderKey(p.id)) StatusPill("KEY SAVED", EmeraldSignal, pulsingDot = false)
                                }
                                Text(
                                    text = "Status: ${p.lastTestStatus}${p.lastLatencyMs?.let { " (${it}ms)" } ?: ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (p.lastTestStatus.startsWith("FAIL")) CrimsonAlert else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { onTestProvider(p) }) {
                                        Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Test")
                                    }
                                    if (p.providerType != "GEMINI_FIREBASE" && p.providerType != "LOCAL") {
                                        TextButton(onClick = { editingProvider = p }) { Text("Edit") }
                                    }
                                    if (!p.isPrimary) {
                                        TextButton(onClick = { onSetPrimaryProvider(p.id) }) { Text("Primary") }
                                    }
                                    if (!p.isBackup) {
                                        TextButton(onClick = { onSetBackupProvider(p.id) }) { Text("Backup") }
                                    }
                                    if (p.providerType != "GEMINI_FIREBASE" && p.providerType != "LOCAL") {
                                        IconButton(onClick = { onDeleteProvider(p) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete provider", tint = CrimsonAlert)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "VOICE" -> {
                    item {
                        VoiceSettingsSection(
                            settings = voiceSettings,
                            voiceState = voiceState,
                            hasSavedKey = hasCustomTtsKey,
                            onUpdate = onUpdateVoice,
                            onTest = onTestVoice,
                            onStop = onStopVoice
                        )
                    }
                }

                "TOOLS" -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Custom API Tool Registry", style = MaterialTheme.typography.titleMedium)
                            Button(
                                onClick = { showAddTool = true },
                                colors = ButtonDefaults.buttonColors(containerColor = IonIndigo, contentColor = ObsidianBase),
                                modifier = Modifier.testTag("settings_add_tool")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Tool")
                            }
                        }
                    }
                    if (customTools.isEmpty()) {
                        item {
                            DeckCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Api, contentDescription = null, tint = IonIndigo, modifier = Modifier.size(28.dp))
                                    Text("No custom API tools yet", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Register REST endpoints with method, headers, auth token, body template, and JSON response path. Tools execute only via HTTP — never as arbitrary code.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(customTools, key = { it.id }) { tool ->
                            DeckCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${tool.httpMethod} · ${tool.name}", style = MaterialTheme.typography.titleSmall)
                                            Text(tool.url, style = MaterialTheme.typography.labelSmall, color = ElectricCyan, maxLines = 1)
                                            Text("Status: ${tool.lastTestStatus}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Switch(checked = tool.isEnabled, onCheckedChange = { onSaveTool(tool.copy(isEnabled = it), null) })
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(onClick = { onTestTool(tool) }) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Test Call")
                                        }
                                        TextButton(onClick = { editingTool = tool }) { Text("Edit") }
                                        if (hasToolToken(tool.id)) {
                                            StatusPill("TOKEN", EmeraldSignal, pulsingDot = false)
                                        }
                                        IconButton(onClick = { onDeleteTool(tool) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete tool", tint = CrimsonAlert)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (toolExecResult != null) {
                        item {
                            DeckCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = if (toolExecResult.success) EmeraldSignal else CrimsonAlert
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        "Last Response: HTTP ${toolExecResult.statusCode} · ${toolExecResult.latencyMs}ms",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (toolExecResult.success) EmeraldSignal else CrimsonAlert
                                    )
                                    Text(
                                        toolExecResult.bodyPreview.ifBlank { toolExecResult.error.orEmpty() },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }

                "SECURITY" -> {
                    item {
                        DeckCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Security, contentDescription = null, tint = EmeraldSignal)
                                    Text("Privacy, Safety & Permissions", style = MaterialTheme.typography.titleMedium)
                                }

                                SettingSwitchRow(
                                    title = "Offline Mode",
                                    subtitle = "Disable cloud AI calls; use local commands, canvas & files only",
                                    checked = privacySettings.offlineMode,
                                    onCheckedChange = { onUpdatePrivacy(privacySettings.copy(offlineMode = it)) }
                                )
                                SettingSwitchRow(
                                    title = "Deep Thinking (Gemini)",
                                    subtitle = "Use HIGH thinking depth for complex planning & reasoning",
                                    checked = privacySettings.deepThinkingEnabled,
                                    onCheckedChange = { onUpdatePrivacy(privacySettings.copy(deepThinkingEnabled = it)) }
                                )
                                SettingSwitchRow(
                                    title = "Redact Password Fields",
                                    subtitle = "Skip password inputs when reading Accessibility UI nodes",
                                    checked = privacySettings.redactPasswords,
                                    onCheckedChange = { onUpdatePrivacy(privacySettings.copy(redactPasswords = it)) }
                                )
                                SettingSwitchRow(
                                    title = "Confirm Sensitive Actions",
                                    subtitle = "Pause before deleting files, sending messages, or purchases",
                                    checked = privacySettings.confirmSensitiveActions,
                                    onCheckedChange = { onUpdatePrivacy(privacySettings.copy(confirmSensitiveActions = it)) }
                                )

                                Column {
                                    Text(
                                        "Screen Frame Sampling: ${privacySettings.frameSamplingIntervalMs} ms",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Slider(
                                        value = privacySettings.frameSamplingIntervalMs.toFloat(),
                                        onValueChange = { onUpdatePrivacy(privacySettings.copy(frameSamplingIntervalMs = it.toLong())) },
                                        valueRange = 500f..10000f
                                    )
                                }

                                OutlinedButton(
                                    onClick = onOpenAccessibilitySettings,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isAccessibilityEnabled) "Accessibility Active (Manage)" else "Open Accessibility Settings")
                                }
                            }
                        }
                    }

                    item {
                        DeckCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("On-Device Testing Guide", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                                Text(
                                    "1. Install APK on an Android phone.\n" +
                                        "2. Enable Novara in Android Accessibility Settings for real touch/text actions.\n" +
                                        "3. Open Live Control and tap Share Screen for explicit MediaProjection consent.\n" +
                                        "4. Grant Microphone permission when using voice commands.\n" +
                                        "5. Use Test Lab anytime to validate actions safely in simulation mode.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddProvider || editingProvider != null) {
        AddProviderDialog(
            existing = editingProvider,
            onDismiss = {
                showAddProvider = false
                editingProvider = null
            },
            onSave = { entity, apiKey ->
                onSaveProvider(entity, apiKey)
                showAddProvider = false
                editingProvider = null
            }
        )
    }

    if (showAddTool || editingTool != null) {
        AddToolDialog(
            existing = editingTool,
            onDismiss = {
                showAddTool = false
                editingTool = null
            },
            onSave = { entity, token ->
                onSaveTool(entity, token)
                showAddTool = false
                editingTool = null
            }
        )
    }
}

@Composable
private fun VoiceSettingsSection(
    settings: VoiceSettings,
    voiceState: VoiceUiState,
    hasSavedKey: Boolean,
    onUpdate: (VoiceSettings, String?) -> Unit,
    onTest: (String) -> Unit,
    onStop: () -> Unit
) {
    var endpoint by remember(settings.customEndpoint) { mutableStateOf(settings.customEndpoint) }
    var voiceId by remember(settings.customVoiceId) { mutableStateOf(settings.customVoiceId) }
    var selectedSystemVoice by remember(settings.voiceName) { mutableStateOf(settings.voiceName) }
    var lang by remember(settings.languageTag) { mutableStateOf(settings.languageTag) }
    var apiKey by remember { mutableStateOf("") }
    var rate by remember(settings.speechRate) { mutableFloatStateOf(settings.speechRate) }
    var pitch by remember(settings.pitch) { mutableFloatStateOf(settings.pitch) }

    DeckCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingSwitchRow(
                title = "Enable Voice Output (TTS)",
                subtitle = voiceState.statusMessage,
                checked = settings.isEnabled,
                onCheckedChange = { onUpdate(settings.copy(isEnabled = it), null) }
            )
            SettingSwitchRow(
                title = "Auto-Speak AI Replies",
                subtitle = "Automatically read assistant messages aloud",
                checked = settings.autoSpeakResponses,
                onCheckedChange = { onUpdate(settings.copy(autoSpeakResponses = it), null) }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.provider == "SYSTEM_TTS",
                    onClick = { onUpdate(settings.copy(provider = "SYSTEM_TTS"), null) },
                    label = { Text("Android TTS") }
                )
                FilterChip(
                    selected = settings.provider == "CUSTOM_HTTP",
                    onClick = { onUpdate(settings.copy(provider = "CUSTOM_HTTP"), null) },
                    label = { Text("Custom HTTP") }
                )
            }
            OutlinedTextField(value = lang, onValueChange = { lang = it }, label = { Text("Language Tag (e.g. en-US)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Text("Speed: ${"%.2f".format(rate)}x", style = MaterialTheme.typography.labelSmall)
            Slider(value = rate, onValueChange = { rate = it }, valueRange = 0.6f..1.8f)
            Text("Pitch: ${"%.2f".format(pitch)}x", style = MaterialTheme.typography.labelSmall)
            Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.6f..1.6f)

            if (settings.provider == "SYSTEM_TTS" && voiceState.availableVoices.isNotEmpty()) {
                Text("Installed Voices", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(voiceState.availableVoices.take(12)) { vName ->
                        FilterChip(
                            selected = selectedSystemVoice == vName,
                            onClick = { selectedSystemVoice = vName },
                            label = { Text(vName.take(18)) }
                        )
                    }
                }
            }

            if (settings.provider == "CUSTOM_HTTP") {
                OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Custom TTS Endpoint URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = voiceId, onValueChange = { voiceId = it }, label = { Text("Voice ID") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(if (hasSavedKey) "Bearer API Key (saved — enter to replace)" else "Bearer API Key (stored privately)") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val updated = settings.copy(
                            languageTag = lang.trim(),
                            voiceName = selectedSystemVoice,
                            speechRate = rate,
                            pitch = pitch,
                            customEndpoint = endpoint.trim(),
                            customVoiceId = voiceId.trim()
                        )
                        onUpdate(updated, apiKey.ifBlank { null })
                        onTest("Novara voice system is calibrated and ready.")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBase),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save & Test")
                }
                OutlinedButton(onClick = onStop) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Stop speaking", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AddProviderDialog(
    existing: AiProviderConfigEntity? = null,
    onDismiss: () -> Unit,
    onSave: (AiProviderConfigEntity, String?) -> Unit
) {
    var type by remember(existing) { mutableStateOf(existing?.providerType ?: "OPENAI") }
    var name by remember(existing) { mutableStateOf(existing?.displayName ?: "OpenAI") }
    var endpoint by remember(existing) { mutableStateOf(existing?.endpointUrl ?: "https://api.openai.com/v1") }
    var model by remember(existing) { mutableStateOf(existing?.modelId ?: "gpt-4o-mini") }
    var apiKey by remember(existing) { mutableStateOf("") }
    var vision by remember(existing) { mutableStateOf(existing?.supportsVision ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add AI Provider" else "Edit AI Provider") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("OPENAI", "ANTHROPIC", "OPENROUTER", "CUSTOM", "LOCAL")) { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                if (existing == null) {
                                    when (t) {
                                        "OPENAI" -> { name = "OpenAI"; endpoint = "https://api.openai.com/v1"; model = "gpt-4o-mini" }
                                        "ANTHROPIC" -> { name = "Anthropic"; endpoint = "https://api.anthropic.com"; model = "claude-3-5-sonnet-latest" }
                                        "OPENROUTER" -> { name = "OpenRouter"; endpoint = "https://openrouter.ai/api/v1"; model = "google/gemini-2.5-flash" }
                                        "LOCAL" -> { name = "Ollama Local"; endpoint = "http://127.0.0.1:11434/v1"; model = "llama3.2" }
                                        else -> { name = "Custom API"; endpoint = "https://"; model = "default" }
                                    }
                                }
                            },
                            label = { Text(t) }
                        )
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true)
                OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Endpoint URL") }, singleLine = true)
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model ID") }, singleLine = true)
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(if (existing == null) "API Key (stored privately)" else "New API Key (leave blank to keep)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                SettingSwitchRow("Supports Vision", "Enable image input payloads", vision) { vision = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank() && endpoint.isNotBlank() && model.isNotBlank()) {
                        onSave(
                            (existing ?: AiProviderConfigEntity(
                                providerType = type,
                                displayName = name.trim(),
                                endpointUrl = endpoint.trim(),
                                modelId = model.trim()
                            )).copy(
                                providerType = type,
                                displayName = name.trim(),
                                endpointUrl = endpoint.trim(),
                                modelId = model.trim(),
                                supportsVision = vision
                            ),
                            apiKey.ifBlank { null }
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddToolDialog(
    existing: CustomToolEntity? = null,
    onDismiss: () -> Unit,
    onSave: (CustomToolEntity, String?) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var url by remember(existing) { mutableStateOf(existing?.url ?: "https://") }
    var method by remember(existing) { mutableStateOf(existing?.httpMethod ?: "GET") }
    var body by remember(existing) { mutableStateOf(existing?.bodyTemplate ?: "") }
    var mapping by remember(existing) { mutableStateOf(existing?.responseMapping ?: "") }
    var token by remember(existing) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Custom API Tool" else "Edit Custom API Tool") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tool Name") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, singleLine = true)
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("HTTP URL") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("GET", "POST", "PUT", "DELETE").forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                    }
                }
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text(if (existing == null) "Bearer Token (optional)" else "New Token (leave blank to keep)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                if (method != "GET") {
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("JSON Body Template") }, maxLines = 2)
                }
                OutlinedTextField(value = mapping, onValueChange = { mapping = it }, label = { Text("Response JSON Path (e.g. data.title)") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank() && url.startsWith("http")) {
                        onSave(
                            (existing ?: CustomToolEntity(
                                name = name.trim(),
                                description = description.trim(),
                                url = url.trim()
                            )).copy(
                                name = name.trim(),
                                description = description.trim(),
                                url = url.trim(),
                                httpMethod = method,
                                authType = if (token.isNotBlank()) "BEARER" else (existing?.authType ?: "NONE"),
                                bodyTemplate = body.trim(),
                                responseMapping = mapping.trim()
                            ),
                            token.ifBlank { null }
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
