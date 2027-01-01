package com.example.ai

import com.example.data.local.AiProviderConfigEntity
import com.example.data.local.CustomToolEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ExternalAiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun chatCompletion(
        provider: AiProviderConfigEntity,
        apiKey: String,
        prompt: String,
        systemPrompt: String = "You are Novara, a mobile AI operator assistant."
    ): String = withContext(Dispatchers.IO) {
        val endpoint = provider.endpointUrl.trim().trimEnd('/')
        when (provider.providerType.uppercase()) {
            "ANTHROPIC" -> callAnthropic(endpoint, apiKey, provider.modelId, systemPrompt, prompt, provider.maxTokens)
            else -> callOpenAiCompatible(endpoint, apiKey, provider.modelId, systemPrompt, prompt, provider.temperature, provider.maxTokens)
        }
    }

    private fun callOpenAiCompatible(
        baseOrFullUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
        temperature: Float,
        maxTokens: Int
    ): String {
        val url = if (baseOrFullUrl.endsWith("/chat/completions")) {
            baseOrFullUrl
        } else {
            "$baseOrFullUrl/chat/completions"
        }
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }
        val bodyJson = JSONObject().apply {
            put("model", modelId)
            put("messages", messages)
            put("temperature", temperature.toDouble())
            put("max_tokens", maxTokens)
        }.toString()

        val req = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .apply {
                if (apiKey.isNotBlank()) addHeader("Authorization", "Bearer $apiKey")
            }
            .post(bodyJson.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}: ${raw.take(200)}")
            }
            val parsed = JSONObject(raw)
            return parsed.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        }
    }

    private fun callAnthropic(
        baseOrFullUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int
    ): String {
        val url = when {
            baseOrFullUrl.endsWith("/messages") -> baseOrFullUrl
            baseOrFullUrl.endsWith("/v1") -> "$baseOrFullUrl/messages"
            else -> "$baseOrFullUrl/v1/messages"
        }
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }
        val bodyJson = JSONObject().apply {
            put("model", modelId)
            put("max_tokens", maxTokens)
            put("system", systemPrompt)
            put("messages", messages)
        }.toString()

        val req = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .addHeader("anthropic-version", "2023-06-01")
            .apply {
                if (apiKey.isNotBlank()) addHeader("x-api-key", apiKey)
            }
            .post(bodyJson.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}: ${raw.take(200)}")
            }
            val parsed = JSONObject(raw)
            val contentArr = parsed.getJSONArray("content")
            return contentArr.getJSONObject(0).optString("text", "")
        }
    }

    suspend fun createAgentPlan(
        provider: AiProviderConfigEntity,
        apiKey: String,
        userGoal: String,
        currentPackage: String,
        visibleNodesSummary: String,
        availableToolsSummary: String
    ): AgentPlan {
        val systemPrompt = """
            You are NOVARA, a mobile AI operator on Android.
            Respond ONLY with valid raw JSON (no markdown fences) matching:
            {"understanding":"...","screenSummary":"...","steps":[{"actionType":"LAUNCH_APP|OPEN_URL|TAP|LONG_PRESS|SCROLL|TYPE|BACK|HOME|DRAW|COPY|PASTE|OPEN_FILE|CAPTURE_SCREEN|READ_UI|CUSTOM_API|WAIT|VERIFY","target":"...","value":"...","explanation":"...","requiresConfirmation":false,"verificationCriteria":"...","targetX":0.5,"targetY":0.5}],"finalResponse":"..."}
        """.trimIndent()
        val userPrompt = buildString {
            appendLine("Goal: $userGoal")
            appendLine("Foreground package: ${currentPackage.ifBlank { "unknown" }}")
            appendLine("Visible UI nodes: ${visibleNodesSummary.ifBlank { "none" }}")
            if (availableToolsSummary.isNotBlank()) appendLine("Custom API tools: $availableToolsSummary")
        }
        val raw = chatCompletion(provider, apiKey, userPrompt, systemPrompt)
        val trimmed = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val startIdx = trimmed.indexOf('{')
        val endIdx = trimmed.lastIndexOf('}')
        val cleanJson = if (startIdx >= 0 && endIdx > startIdx) {
            trimmed.substring(startIdx, endIdx + 1)
        } else {
            throw IllegalStateException("External provider did not return valid JSON.")
        }
        val obj = JSONObject(cleanJson)
        val arr = obj.optJSONArray("steps")
        val steps = mutableListOf<AgentStep>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                steps.add(
                    AgentStep(
                        index = i + 1,
                        actionType = item.optString("actionType", "VERIFY"),
                        target = item.optString("target", ""),
                        value = item.optString("value", ""),
                        explanation = item.optString("explanation", ""),
                        requiresConfirmation = item.optBoolean("requiresConfirmation", false),
                        verificationCriteria = item.optString("verificationCriteria", ""),
                        targetX = item.optDouble("targetX", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                        targetY = item.optDouble("targetY", 0.5).toFloat().coerceIn(0.08f, 0.92f)
                    )
                )
            }
        }
        return AgentPlan(
            goal = userGoal,
            understanding = obj.optString("understanding", userGoal),
            screenSummary = obj.optString("screenSummary", "External provider plan"),
            steps = steps,
            finalResponse = obj.optString("finalResponse", "Plan ready."),
            providerUsed = provider.displayName,
            isOffline = false
        )
    }

    suspend fun testProvider(provider: AiProviderConfigEntity, apiKey: String): ProviderTestResult {
        val start = System.currentTimeMillis()
        return try {
            val reply = chatCompletion(
                provider = provider,
                apiKey = apiKey,
                prompt = "Respond with OK",
                systemPrompt = "Return exactly OK."
            )
            ProviderTestResult(
                success = reply.isNotBlank(),
                message = "HTTP 200 · \"${reply.trim().take(24)}\"",
                latencyMs = System.currentTimeMillis() - start
            )
        } catch (e: Exception) {
            ProviderTestResult(
                success = false,
                message = e.localizedMessage ?: "Request failed",
                latencyMs = System.currentTimeMillis() - start
            )
        }
    }

    suspend fun executeCustomTool(
        tool: CustomToolEntity,
        authToken: String,
        inputVariables: Map<String, String> = emptyMap()
    ): CustomToolExecResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            var url = tool.url.trim()
            if (!url.startsWith("https://") && !url.startsWith("http://")) {
                return@withContext CustomToolExecResult(
                    success = false,
                    statusCode = 0,
                    bodyPreview = "",
                    latencyMs = 0L,
                    error = "URL must start with http:// or https://"
                )
            }
            var body = tool.bodyTemplate
            inputVariables.forEach { (k, v) ->
                val encodedUrlVal = java.net.URLEncoder.encode(v, "UTF-8")
                val escapedJsonVal = v
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                url = url.replace("{{$k}}", encodedUrlVal)
                body = body.replace("{{$k}}", escapedJsonVal)
            }

            val builder = Request.Builder().url(url)
            try {
                val headersObj = JSONObject(tool.headersJson.ifBlank { "{}" })
                headersObj.keys().forEach { key ->
                    builder.addHeader(key, headersObj.optString(key, ""))
                }
            } catch (_: Exception) {}

            if (authToken.isNotBlank()) {
                when (tool.authType.uppercase()) {
                    "BEARER" -> builder.addHeader("Authorization", "Bearer $authToken")
                    "API_KEY_HEADER" -> builder.addHeader(tool.authHeaderName.ifBlank { "X-API-Key" }, authToken)
                }
            }

            val method = tool.httpMethod.uppercase()
            val reqBody = if (method in listOf("POST", "PUT", "PATCH")) {
                body.ifBlank { "{}" }.toRequestBody("application/json".toMediaType())
            } else {
                null
            }
            builder.method(method, reqBody)

            client.newCall(builder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val mapped = if (tool.responseMapping.isNotBlank()) {
                    extractSimpleJsonField(raw, tool.responseMapping)
                } else {
                    raw
                }
                CustomToolExecResult(
                    success = resp.isSuccessful,
                    statusCode = resp.code,
                    bodyPreview = mapped.take(800),
                    latencyMs = System.currentTimeMillis() - start,
                    error = if (resp.isSuccessful) null else "HTTP ${resp.code}"
                )
            }
        } catch (e: Exception) {
            CustomToolExecResult(
                success = false,
                statusCode = 0,
                bodyPreview = "",
                latencyMs = System.currentTimeMillis() - start,
                error = e.localizedMessage ?: "Tool execution failed"
            )
        }
    }

    private fun extractSimpleJsonField(rawJson: String, dotPath: String): String {
        return try {
            val segments = dotPath.split(".").filter { it.isNotBlank() }
            var current: Any? = JSONObject(rawJson)
            for (seg in segments) {
                current = when (current) {
                    is JSONObject -> current.opt(seg)
                    is JSONArray -> current.opt(seg.toIntOrNull() ?: 0)
                    else -> break
                }
            }
            current?.toString() ?: rawJson
        } catch (_: Exception) {
            rawJson
        }
    }
}
