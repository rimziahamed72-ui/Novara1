package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mode: String = "AGENT", // AGENT, CHAT, VOICE
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String, // user, assistant, system, plan
    val content: String,
    val providerName: String = "Gemini",
    val isOffline: Boolean = false,
    val attachmentLabel: String? = null,
    val planJson: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "action_logs")
data class ActionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actionType: String,
    val summary: String,
    val target: String,
    val status: String, // PLANNED, EXECUTED, VERIFIED, PAUSED, CONFIRM_REQUIRED, FAILED, STOPPED
    val isSimulated: Boolean = false,
    val cursorX: Float? = null,
    val cursorY: Float? = null,
    val detail: String = "",
    val errorMessage: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_providers")
data class AiProviderConfigEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val providerType: String, // GEMINI_FIREBASE, OPENAI, ANTHROPIC, OPENROUTER, CUSTOM, LOCAL
    val displayName: String,
    val endpointUrl: String,
    val modelId: String,
    val supportsVision: Boolean = true,
    val supportsTools: Boolean = false,
    val isEnabled: Boolean = true,
    val isPrimary: Boolean = false,
    val isBackup: Boolean = false,
    val temperature: Float = 0.4f,
    val maxTokens: Int = 2048,
    val lastTestStatus: String = "Not tested",
    val lastLatencyMs: Long? = null
)

@Entity(tableName = "custom_tools")
data class CustomToolEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val url: String,
    val httpMethod: String = "GET", // GET, POST, PUT, DELETE
    val authType: String = "NONE", // NONE, BEARER, API_KEY_HEADER
    val authHeaderName: String = "X-API-Key",
    val headersJson: String = "{}",
    val bodyTemplate: String = "",
    val responseMapping: String = "",
    val isEnabled: Boolean = true,
    val lastTestStatus: String = "Not tested"
)

@Entity(tableName = "saved_replays")
data class SavedReplayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val stepsJson: String,
    val createdAt: Long = System.currentTimeMillis()
)
