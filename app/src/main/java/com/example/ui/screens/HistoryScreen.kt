package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ActionLogEntity
import com.example.data.local.ConversationEntity
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.IonIndigo
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    conversations: List<ConversationEntity>,
    actionLogs: List<ActionLogEntity>,
    errorLogs: List<ActionLogEntity>,
    onOpenConversation: (Long) -> Unit,
    onRenameConversation: (Long, String) -> Unit,
    onExportConversation: (ConversationEntity) -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onClearLogs: () -> Unit
) {
    var tab by remember { mutableStateOf("CHATS") }
    var search by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<ConversationEntity?>(null) }
    var confirmClearLogs by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("History & Logs", style = MaterialTheme.typography.headlineMedium)
                if (tab != "CHATS") {
                    TextButton(onClick = { confirmClearLogs = true }, modifier = Modifier.testTag("history_clear_logs")) {
                        Text("Clear", color = CrimsonAlert)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == "CHATS", onClick = { tab = "CHATS" }, label = { Text("Chats (${conversations.size})") })
                FilterChip(selected = tab == "ACTIONS", onClick = { tab = "ACTIONS" }, label = { Text("Actions (${actionLogs.size})") })
                FilterChip(selected = tab == "ERRORS", onClick = { tab = "ERRORS" }, label = { Text("Errors (${errorLogs.size})") })
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search history...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (tab) {
                "CHATS" -> {
                    val itemsList = conversations.filter { search.isBlank() || it.title.contains(search, true) }
                    if (itemsList.isEmpty()) {
                        item { Text("No saved conversations yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(itemsList, key = { it.id }) { conv ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenConversation(conv.id) },
                                color = ObsidianElevated,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, ObsidianOutline)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(conv.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                        Text("${conv.mode} · ${fmt.format(Date(conv.updatedAt))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { renaming = conv; renameText = conv.title }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onExportConversation(conv) }) {
                                        Icon(Icons.Rounded.Download, contentDescription = "Export transcript", tint = ElectricCyan)
                                    }
                                    IconButton(onClick = { deleting = conv }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }
                "ACTIONS" -> {
                    val itemsList = actionLogs.filter { search.isBlank() || it.summary.contains(search, true) || it.actionType.contains(search, true) }
                    if (itemsList.isEmpty()) {
                        item { Text("No action logs recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(itemsList, key = { it.id }) { log ->
                            LogItemCard(log, fmt)
                        }
                    }
                }
                "ERRORS" -> {
                    val itemsList = errorLogs.filter { search.isBlank() || (it.errorMessage.orEmpty()).contains(search, true) || it.summary.contains(search, true) }
                    if (itemsList.isEmpty()) {
                        item { Text("No errors recorded.", style = MaterialTheme.typography.bodyMedium, color = EmeraldSignal) }
                    } else {
                        items(itemsList, key = { it.id }) { log ->
                            LogItemCard(log, fmt)
                        }
                    }
                }
            }
        }
    }

    if (renaming != null) {
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename Conversation") },
            text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = { renaming?.let { onRenameConversation(it.id, renameText) }; renaming = null }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } }
        )
    }

    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete Conversation") },
            text = { Text("Delete \"${deleting?.title}\" and all its messages?") },
            confirmButton = {
                TextButton(onClick = { deleting?.let { onDeleteConversation(it.id) }; deleting = null }) { Text("Delete", color = CrimsonAlert) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }

    if (confirmClearLogs) {
        AlertDialog(
            onDismissRequest = { confirmClearLogs = false },
            title = { Text("Clear All Logs") },
            text = { Text("Permanently remove all recorded action and error logs?") },
            confirmButton = {
                TextButton(onClick = { onClearLogs(); confirmClearLogs = false }) { Text("Clear", color = CrimsonAlert) }
            },
            dismissButton = { TextButton(onClick = { confirmClearLogs = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun LogItemCard(log: ActionLogEntity, fmt: SimpleDateFormat) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = ObsidianElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (log.status == "FAILED") CrimsonAlert.copy(alpha = 0.55f) else ObsidianOutline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(log.actionType, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        label = if (log.isSimulated) "SIM" else "LIVE",
                        accent = if (log.isSimulated) AmberPulse else IonIndigo,
                        pulsingDot = false
                    )
                    StatusPill(
                        label = log.status,
                        accent = when (log.status) {
                            "EXECUTED", "VERIFIED" -> EmeraldSignal
                            "FAILED", "STOPPED" -> CrimsonAlert
                            else -> AmberPulse
                        },
                        pulsingDot = false
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(log.summary, style = MaterialTheme.typography.bodyMedium)
            if (!log.errorMessage.isNullOrBlank()) {
                Text(log.errorMessage, style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
            }
            Text(fmt.format(Date(log.timestamp)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
