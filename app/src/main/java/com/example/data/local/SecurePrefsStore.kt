package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VoiceSettings(
    val provider: String = "SYSTEM_TTS", // SYSTEM_TTS, CUSTOM_HTTP
    val languageTag: String = "en-US",
    val voiceName: String = "",
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val customEndpoint: String = "",
    val customVoiceId: String = "alloy",
    val autoSpeakResponses: Boolean = false,
    val isEnabled: Boolean = true
)

data class PrivacySettings(
    val offlineMode: Boolean = false,
    val deepThinkingEnabled: Boolean = false,
    val frameSamplingIntervalMs: Long = 2000L,
    val redactPasswords: Boolean = true,
    val confirmSensitiveActions: Boolean = true,
    val autoVerifyAfterAction: Boolean = true,
    val privacyOverlayNotice: Boolean = true
)

/**
 * Private on-device credential & preferences store.
 * API keys and tokens are kept in MODE_PRIVATE preferences isolated from exported database tables.
 */
class SecurePrefsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "novara_private_store",
        Context.MODE_PRIVATE
    )

    private val _voiceSettings = MutableStateFlow(loadVoiceSettings())
    val voiceSettings: StateFlow<VoiceSettings> = _voiceSettings.asStateFlow()

    private val _privacySettings = MutableStateFlow(loadPrivacySettings())
    val privacySettings: StateFlow<PrivacySettings> = _privacySettings.asStateFlow()

    fun saveProviderApiKey(providerId: Long, apiKey: String) {
        prefs.edit().putString("provider_key_$providerId", apiKey.trim()).apply()
    }

    fun getProviderApiKey(providerId: Long): String {
        return prefs.getString("provider_key_$providerId", "").orEmpty()
    }

    fun deleteProviderApiKey(providerId: Long) {
        prefs.edit().remove("provider_key_$providerId").apply()
    }

    fun saveToolToken(toolId: Long, token: String) {
        prefs.edit().putString("tool_token_$toolId", token.trim()).apply()
    }

    fun getToolToken(toolId: Long): String {
        return prefs.getString("tool_token_$toolId", "").orEmpty()
    }

    fun deleteToolToken(toolId: Long) {
        prefs.edit().remove("tool_token_$toolId").apply()
    }

    fun saveCustomTtsKey(apiKey: String) {
        prefs.edit().putString("voice_custom_key", apiKey.trim()).apply()
    }

    fun getCustomTtsKey(): String {
        return prefs.getString("voice_custom_key", "").orEmpty()
    }

    fun updateVoiceSettings(updated: VoiceSettings) {
        prefs.edit()
            .putString("voice_provider", updated.provider)
            .putString("voice_lang", updated.languageTag)
            .putString("voice_name", updated.voiceName)
            .putFloat("voice_rate", updated.speechRate)
            .putFloat("voice_pitch", updated.pitch)
            .putString("voice_endpoint", updated.customEndpoint)
            .putString("voice_custom_id", updated.customVoiceId)
            .putBoolean("voice_auto_speak", updated.autoSpeakResponses)
            .putBoolean("voice_enabled", updated.isEnabled)
            .apply()
        _voiceSettings.value = updated
    }

    fun updatePrivacySettings(updated: PrivacySettings) {
        prefs.edit()
            .putBoolean("offline_mode", updated.offlineMode)
            .putBoolean("deep_thinking", updated.deepThinkingEnabled)
            .putLong("frame_sampling_ms", updated.frameSamplingIntervalMs)
            .putBoolean("redact_passwords", updated.redactPasswords)
            .putBoolean("confirm_sensitive", updated.confirmSensitiveActions)
            .putBoolean("auto_verify", updated.autoVerifyAfterAction)
            .putBoolean("privacy_overlay_notice", updated.privacyOverlayNotice)
            .apply()
        _privacySettings.value = updated
    }

    private fun loadVoiceSettings(): VoiceSettings = VoiceSettings(
        provider = prefs.getString("voice_provider", "SYSTEM_TTS") ?: "SYSTEM_TTS",
        languageTag = prefs.getString("voice_lang", "en-US") ?: "en-US",
        voiceName = prefs.getString("voice_name", "") ?: "",
        speechRate = prefs.getFloat("voice_rate", 1.0f),
        pitch = prefs.getFloat("voice_pitch", 1.0f),
        customEndpoint = prefs.getString("voice_endpoint", "") ?: "",
        customVoiceId = prefs.getString("voice_custom_id", "alloy") ?: "alloy",
        autoSpeakResponses = prefs.getBoolean("voice_auto_speak", false),
        isEnabled = prefs.getBoolean("voice_enabled", true)
    )

    private fun loadPrivacySettings(): PrivacySettings = PrivacySettings(
        offlineMode = prefs.getBoolean("offline_mode", false),
        deepThinkingEnabled = prefs.getBoolean("deep_thinking", false),
        frameSamplingIntervalMs = prefs.getLong("frame_sampling_ms", 2000L),
        redactPasswords = prefs.getBoolean("redact_passwords", true),
        confirmSensitiveActions = prefs.getBoolean("confirm_sensitive", true),
        autoVerifyAfterAction = prefs.getBoolean("auto_verify", true),
        privacyOverlayNotice = prefs.getBoolean("privacy_overlay_notice", true)
    )
}
