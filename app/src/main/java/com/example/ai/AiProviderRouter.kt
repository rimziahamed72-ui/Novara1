package com.example.ai

import android.graphics.Bitmap
import com.example.data.local.AiProviderConfigEntity
import com.example.data.local.NovaraRepository
import com.google.firebase.ai.type.Content
import kotlinx.coroutines.CancellationException

data class RoutedChatResult(
    val text: String,
    val providerName: String,
    val isOffline: Boolean,
    val usedBackup: Boolean = false
)

class AiProviderRouter(
    private val repository: NovaraRepository,
    val geminiService: FirebaseGeminiService,
    val externalClient: ExternalAiClient
) {
    suspend fun sendChat(
        history: List<Content>,
        userPrompt: String,
        attachedImage: Bitmap? = null,
        deepThinking: Boolean = false,
        offlineMode: Boolean = false,
        onChunk: (String) -> Unit
    ): RoutedChatResult {
        if (offlineMode) {
            val localMsg = "Offline mode is active. Switch off Offline Mode in Settings to send online AI requests, or use local commands such as \"open youtube\", \"open chrome\", \"draw circle\", or \"open files\"."
            onChunk(localMsg)
            return RoutedChatResult(localMsg, "Local Offline Engine", isOffline = true)
        }

        val providers = repository.getProvidersOnce().filter { it.isEnabled }
        val primary = providers.firstOrNull { it.isPrimary } ?: providers.firstOrNull()
        val backup = providers.firstOrNull { it.isBackup && it.id != primary?.id }

        if (primary == null || primary.providerType == "GEMINI_FIREBASE") {
            return try {
                val reply = geminiService.streamChat(history, userPrompt, attachedImage, deepThinking, onChunk)
                RoutedChatResult(reply, "Gemini · Firebase AI Logic", isOffline = false)
            } catch (e: CancellationException) {
                throw e
            } catch (primaryErr: Exception) {
                if (backup != null && backup.providerType != "LOCAL" && backup.providerType != "GEMINI_FIREBASE") {
                    val key = repository.securePrefs.getProviderApiKey(backup.id)
                    val reply = externalClient.chatCompletion(backup, key, userPrompt)
                    onChunk(reply)
                    return RoutedChatResult(reply, backup.displayName, isOffline = false, usedBackup = true)
                }
                throw primaryErr
            }
        }

        if (primary.providerType == "LOCAL") {
            val localMsg = "Primary provider is set to Local Offline Engine. Select Gemini or an external endpoint in Settings for cloud responses."
            onChunk(localMsg)
            return RoutedChatResult(localMsg, primary.displayName, isOffline = true)
        }

        return try {
            val key = repository.securePrefs.getProviderApiKey(primary.id)
            val reply = externalClient.chatCompletion(primary, key, userPrompt)
            onChunk(reply)
            RoutedChatResult(reply, primary.displayName, isOffline = false)
        } catch (e: CancellationException) {
            throw e
        } catch (primaryErr: Exception) {
            if (backup != null && backup.providerType == "GEMINI_FIREBASE") {
                val reply = geminiService.streamChat(history, userPrompt, attachedImage, deepThinking, onChunk)
                RoutedChatResult(reply, "Gemini (Backup)", isOffline = false, usedBackup = true)
            } else if (backup != null && backup.providerType != "LOCAL") {
                val key = repository.securePrefs.getProviderApiKey(backup.id)
                val reply = externalClient.chatCompletion(backup, key, userPrompt)
                onChunk(reply)
                RoutedChatResult(reply, "${backup.displayName} (Backup)", isOffline = false, usedBackup = true)
            } else {
                throw primaryErr
            }
        }
    }

    suspend fun createPlan(
        userGoal: String,
        currentPackage: String,
        visibleNodesSummary: String,
        screenBitmap: Bitmap? = null,
        availableToolsSummary: String = ""
    ): AgentPlan {
        val providers = repository.getProvidersOnce().filter { it.isEnabled }
        val primary = providers.firstOrNull { it.isPrimary } ?: providers.firstOrNull()
        val backup = providers.firstOrNull { it.isBackup && it.id != primary?.id }

        if (primary == null || primary.providerType == "GEMINI_FIREBASE" || primary.providerType == "LOCAL") {
            return geminiService.createAgentPlan(
                userGoal = userGoal,
                currentPackage = currentPackage,
                visibleNodesSummary = visibleNodesSummary,
                screenBitmap = screenBitmap,
                availableToolsSummary = availableToolsSummary
            )
        }

        return try {
            val key = repository.securePrefs.getProviderApiKey(primary.id)
            externalClient.createAgentPlan(
                provider = primary,
                apiKey = key,
                userGoal = userGoal,
                currentPackage = currentPackage,
                visibleNodesSummary = visibleNodesSummary,
                availableToolsSummary = availableToolsSummary
            )
        } catch (e: CancellationException) {
            throw e
        } catch (primaryErr: Exception) {
            if (backup != null && backup.providerType == "GEMINI_FIREBASE") {
                geminiService.createAgentPlan(
                    userGoal = userGoal,
                    currentPackage = currentPackage,
                    visibleNodesSummary = visibleNodesSummary,
                    screenBitmap = screenBitmap,
                    availableToolsSummary = availableToolsSummary
                ).copy(providerUsed = "Gemini (Backup)")
            } else {
                throw primaryErr
            }
        }
    }

    suspend fun testProvider(provider: AiProviderConfigEntity): ProviderTestResult {
        return when (provider.providerType.uppercase()) {
            "GEMINI_FIREBASE" -> geminiService.testConnection()
            "LOCAL" -> ProviderTestResult(true, "On-device deterministic engine ready", 1L)
            else -> {
                val key = repository.securePrefs.getProviderApiKey(provider.id)
                externalClient.testProvider(provider, key)
            }
        }
    }
}
