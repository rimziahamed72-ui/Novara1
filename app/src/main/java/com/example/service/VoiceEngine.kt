package com.example.service

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.local.VoiceSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

data class VoiceUiState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val partialTranscript: String = "",
    val availableVoices: List<String> = emptyList(),
    val statusMessage: String = "Voice ready",
    val errorMessage: String? = null
)

class VoiceEngine(private val context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(VoiceUiState())
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var mediaPlayer: MediaPlayer? = null
    private var currentTempFile: File? = null

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    init {
        try {
            tts = TextToSpeech(appContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "TTS init failed", e)
            _state.value = _state.value.copy(errorMessage = "Text-to-speech unavailable on this device.")
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _state.value = _state.value.copy(isSpeaking = true, statusMessage = "Speaking...")
                }

                override fun onDone(utteranceId: String?) {
                    _state.value = _state.value.copy(isSpeaking = false, statusMessage = "Voice ready")
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _state.value = _state.value.copy(
                        isSpeaking = false,
                        statusMessage = "Speech failed",
                        errorMessage = "TTS playback error"
                    )
                }
            })
            val voices = tts?.voices
                ?.sortedBy { it.name }
                ?.map { it.name }
                ?.take(40)
                ?: emptyList()
            _state.value = _state.value.copy(availableVoices = voices, statusMessage = "System TTS ready")
        } else {
            ttsReady = false
            _state.value = _state.value.copy(statusMessage = "TTS unavailable", errorMessage = "TTS initialization failed ($status)")
        }
    }

    fun startListening(languageTag: String, onFinalResult: (String) -> Unit) {
        stopSpeaking()
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _state.value = _state.value.copy(
                isListening = false,
                errorMessage = "Speech recognition service is not available on this device."
            )
            return
        }
        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = _state.value.copy(
                        isListening = true,
                        partialTranscript = "",
                        statusMessage = "Listening...",
                        errorMessage = null
                    )
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _state.value = _state.value.copy(isListening = false, statusMessage = "Processing speech...")
                }

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                        SpeechRecognizer.ERROR_NETWORK -> "Network error during recognition"
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                        else -> "Speech error ($error)"
                    }
                    _state.value = _state.value.copy(isListening = false, statusMessage = msg, errorMessage = msg)
                }

                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    _state.value = _state.value.copy(
                        isListening = false,
                        partialTranscript = text,
                        statusMessage = if (text.isNotEmpty()) "Captured voice command" else "Ready"
                    )
                    if (text.isNotEmpty()) {
                        onFinalResult(text)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    _state.value = _state.value.copy(partialTranscript = partial)
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag.ifBlank { Locale.getDefault().toLanguageTag() })
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start listening", e)
            _state.value = _state.value.copy(isListening = false, errorMessage = e.localizedMessage ?: "Mic error")
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {}
        _state.value = _state.value.copy(isListening = false, statusMessage = "Voice ready")
    }

    suspend fun speak(text: String, settings: VoiceSettings, customApiKey: String) {
        if (!settings.isEnabled || text.isBlank()) return
        stopSpeaking()
        if (settings.provider == "CUSTOM_HTTP" && settings.customEndpoint.isNotBlank()) {
            speakCustomHttp(text, settings, customApiKey)
        } else {
            speakSystemTts(text, settings)
        }
    }

    private fun speakSystemTts(text: String, settings: VoiceSettings) {
        val engine = tts
        if (!ttsReady || engine == null) {
            _state.value = _state.value.copy(errorMessage = "System TTS is not ready yet.")
            return
        }
        val locale = try {
            Locale.forLanguageTag(settings.languageTag)
        } catch (_: Exception) {
            Locale.US
        }
        engine.language = locale
        engine.setSpeechRate(settings.speechRate.coerceIn(0.5f, 2.0f))
        engine.setPitch(settings.pitch.coerceIn(0.5f, 2.0f))

        if (settings.voiceName.isNotBlank()) {
            engine.voices?.firstOrNull { it.name == settings.voiceName }?.let { engine.voice = it }
        }
        val cleanText = text.replace(Regex("[*#`_]"), "").take(2500)
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        _state.value = _state.value.copy(isSpeaking = true, statusMessage = "Speaking...", errorMessage = null)
    }

    private suspend fun speakCustomHttp(text: String, settings: VoiceSettings, apiKey: String) {
        _state.value = _state.value.copy(isSpeaking = true, statusMessage = "Requesting custom TTS...", errorMessage = null)
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject().apply {
                    put("input", text.take(1500))
                    put("voice", settings.customVoiceId.ifBlank { "alloy" })
                    put("speed", settings.speechRate.toDouble())
                }.toString()

                val endpoint = settings.customEndpoint.trim()
                if (!endpoint.startsWith("http://") && !endpoint.startsWith("https://")) {
                    val msg = "Custom TTS endpoint must start with http:// or https://"
                    _state.value = _state.value.copy(isSpeaking = false, statusMessage = msg, errorMessage = msg)
                    return@withContext
                }
                val reqBuilder = Request.Builder()
                    .url(endpoint)
                    .post(payload.toRequestBody("application/json".toMediaType()))
                if (apiKey.isNotBlank()) {
                    reqBuilder.addHeader("Authorization", "Bearer $apiKey")
                }

                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        val msg = "Custom TTS failed (HTTP ${response.code})"
                        _state.value = _state.value.copy(isSpeaking = false, statusMessage = msg, errorMessage = msg)
                        return@withContext
                    }
                    val bytes = response.body?.bytes()
                    if (bytes == null || bytes.isEmpty()) {
                        _state.value = _state.value.copy(isSpeaking = false, errorMessage = "Empty audio response")
                        return@withContext
                    }
                    val tempFile = File.createTempFile("novara_tts_", ".mp3", appContext.cacheDir)
                    tempFile.writeBytes(bytes)
                    currentTempFile = tempFile
                    withContext(Dispatchers.Main) {
                        var player: MediaPlayer? = null
                        try {
                            player = MediaPlayer().apply {
                                setAudioAttributes(
                                    android.media.AudioAttributes.Builder()
                                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                                        .setUsage(android.media.AudioAttributes.USAGE_ASSISTANT)
                                        .build()
                                )
                                setDataSource(tempFile.absolutePath)
                                setOnCompletionListener {
                                    it.release()
                                    tempFile.delete()
                                    if (currentTempFile === tempFile) currentTempFile = null
                                    mediaPlayer = null
                                    _state.value = _state.value.copy(isSpeaking = false, statusMessage = "Voice ready")
                                }
                                setOnErrorListener { mp, _, _ ->
                                    mp.release()
                                    tempFile.delete()
                                    if (currentTempFile === tempFile) currentTempFile = null
                                    mediaPlayer = null
                                    _state.value = _state.value.copy(isSpeaking = false, errorMessage = "Audio playback failed")
                                    true
                                }
                                prepare()
                                start()
                            }
                            mediaPlayer = player
                        } catch (playErr: Exception) {
                            try { player?.release() } catch (_: Exception) {}
                            tempFile.delete()
                            if (currentTempFile === tempFile) currentTempFile = null
                            throw playErr
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Custom HTTP TTS failed", e)
                _state.value = _state.value.copy(
                    isSpeaking = false,
                    statusMessage = "Custom TTS error",
                    errorMessage = e.localizedMessage ?: "Custom TTS request failed."
                )
            }
        }
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
        currentTempFile?.let {
            try { it.delete() } catch (_: Exception) {}
        }
        currentTempFile = null
        _state.value = _state.value.copy(isSpeaking = false, statusMessage = "Voice ready")
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun release() {
        stopSpeaking()
        stopListening()
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {}
        try {
            tts?.shutdown()
        } catch (_: Exception) {}
    }

    companion object {
        private const val TAG = "VoiceEngine"
    }
}
