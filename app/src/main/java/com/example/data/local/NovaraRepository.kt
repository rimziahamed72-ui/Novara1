package com.example.data.local

import kotlinx.coroutines.flow.Flow

class NovaraRepository(
    private val database: NovaraDatabase,
    val securePrefs: SecurePrefsStore
) {
    private val conversationDao = database.conversationDao()
    private val actionLogDao = database.actionLogDao()
    private val providerDao = database.aiProviderDao()
    private val toolDao = database.customToolDao()
    private val replayDao = database.savedReplayDao()

    val conversations: Flow<List<ConversationEntity>> = conversationDao.observeAll()
    val actionLogs: Flow<List<ActionLogEntity>> = actionLogDao.observeRecent()
    val errorLogs: Flow<List<ActionLogEntity>> = actionLogDao.observeErrors()
    val providers: Flow<List<AiProviderConfigEntity>> = providerDao.observeAll()
    val customTools: Flow<List<CustomToolEntity>> = toolDao.observeAll()
    val savedReplays: Flow<List<SavedReplayEntity>> = replayDao.observeAll()

    fun observeMessages(conversationId: Long): Flow<List<ChatMessageEntity>> =
        conversationDao.observeMessages(conversationId)

    fun observeLogsByMode(simulated: Boolean): Flow<List<ActionLogEntity>> =
        actionLogDao.observeByMode(simulated)

    suspend fun ensureDefaultsSeeded() {
        val existingProviders = providerDao.getAllOnce()
        if (existingProviders.isEmpty()) {
            providerDao.insert(
                AiProviderConfigEntity(
                    providerType = "GEMINI_FIREBASE",
                    displayName = "Gemini (Firebase AI Logic)",
                    endpointUrl = "firebase://ai-logic",
                    modelId = "gemini-4-hydrogen",
                    supportsVision = true,
                    supportsTools = true,
                    isEnabled = true,
                    isPrimary = true,
                    isBackup = false,
                    temperature = 0.4f,
                    maxTokens = 4096,
                    lastTestStatus = "Ready (App Check)"
                )
            )
            providerDao.insert(
                AiProviderConfigEntity(
                    providerType = "LOCAL",
                    displayName = "Local Offline Command Engine",
                    endpointUrl = "local://on-device",
                    modelId = "novara-local-v1",
                    supportsVision = false,
                    supportsTools = true,
                    isEnabled = true,
                    isPrimary = false,
                    isBackup = true,
                    temperature = 0.0f,
                    maxTokens = 1024,
                    lastTestStatus = "Ready (Offline)"
                )
            )
        }
    }

    suspend fun createConversation(title: String, mode: String = "AGENT"): Long {
        return conversationDao.insert(ConversationEntity(title = title.take(60), mode = mode))
    }

    suspend fun renameConversation(id: Long, newTitle: String) {
        conversationDao.rename(id, newTitle.trim().take(60))
    }

    suspend fun deleteConversation(id: Long) {
        conversationDao.deleteById(id)
    }

    suspend fun addMessage(message: ChatMessageEntity): Long {
        val id = conversationDao.insertMessage(message)
        conversationDao.touch(message.conversationId)
        return id
    }

    suspend fun updateMessageContent(id: Long, content: String) {
        conversationDao.updateMessageContent(id, content)
    }

    suspend fun deleteMessage(id: Long) {
        conversationDao.deleteMessage(id)
    }

    suspend fun getMessagesOnce(conversationId: Long): List<ChatMessageEntity> =
        conversationDao.getMessagesOnce(conversationId)

    suspend fun logAction(
        actionType: String,
        summary: String,
        target: String,
        status: String,
        isSimulated: Boolean,
        cursorX: Float? = null,
        cursorY: Float? = null,
        detail: String = "",
        errorMessage: String? = null
    ): Long {
        return actionLogDao.insert(
            ActionLogEntity(
                actionType = actionType,
                summary = summary,
                target = target,
                status = status,
                isSimulated = isSimulated,
                cursorX = cursorX,
                cursorY = cursorY,
                detail = detail,
                errorMessage = errorMessage
            )
        )
    }

    suspend fun clearAllLogs() = actionLogDao.clearAll()
    suspend fun clearLogsByMode(simulated: Boolean) = actionLogDao.clearByMode(simulated)

    suspend fun getProvidersOnce(): List<AiProviderConfigEntity> = providerDao.getAllOnce()

    suspend fun saveProvider(provider: AiProviderConfigEntity, apiKey: String?): Long {
        val id = if (provider.id == 0L) {
            providerDao.insert(provider)
        } else {
            providerDao.update(provider)
            provider.id
        }
        if (apiKey != null && apiKey.isNotBlank()) {
            securePrefs.saveProviderApiKey(id, apiKey)
        }
        return id
    }

    suspend fun deleteProvider(provider: AiProviderConfigEntity) {
        providerDao.delete(provider)
        securePrefs.deleteProviderApiKey(provider.id)
    }

    suspend fun setPrimaryProvider(id: Long) {
        providerDao.clearPrimary()
        providerDao.setPrimary(id)
    }

    suspend fun setBackupProvider(id: Long) {
        providerDao.clearBackup()
        providerDao.setBackup(id)
    }

    suspend fun updateProviderTestStatus(id: Long, status: String, latencyMs: Long?) {
        providerDao.updateTestStatus(id, status, latencyMs)
    }

    suspend fun getEnabledToolsOnce(): List<CustomToolEntity> = toolDao.getEnabledOnce()

    suspend fun saveCustomTool(tool: CustomToolEntity, authToken: String?): Long {
        val id = if (tool.id == 0L) {
            toolDao.insert(tool)
        } else {
            toolDao.update(tool)
            tool.id
        }
        if (authToken != null && authToken.isNotBlank()) {
            securePrefs.saveToolToken(id, authToken)
        }
        return id
    }

    suspend fun deleteCustomTool(tool: CustomToolEntity) {
        toolDao.delete(tool)
        securePrefs.deleteToolToken(tool.id)
    }

    suspend fun updateToolTestStatus(id: Long, status: String) {
        toolDao.updateTestStatus(id, status)
    }

    suspend fun saveReplay(name: String, description: String, stepsJson: String): Long =
        replayDao.insert(SavedReplayEntity(name = name, description = description, stepsJson = stepsJson))

    suspend fun deleteReplay(id: Long) = replayDao.deleteById(id)
}
