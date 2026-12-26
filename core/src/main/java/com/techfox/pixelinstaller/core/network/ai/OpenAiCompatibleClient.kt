package com.techfox.pixelinstaller.core.network.ai

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class AiConnectionTestResult(
    val latencyMs: Long,
    val replyPreview: String,
)

class OpenAiCompatibleClient(
    private val client: HttpClient = defaultClient,
) {
    suspend fun chatCompletion(
        config: AiProviderConfig,
        systemPrompt: String,
        userPrompt: String,
        temperature: Double = 0.2,
        maxTokens: Int? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val url = config.chatCompletionsUrl()
            require(url.isNotBlank() && config.hasValidEndpointScheme()) {
                "Invalid AI endpoint URL"
            }
            val model = config.model.trim()
            require(model.isNotBlank()) { "Model name is required" }

            val payload = JSONObject().apply {
                put("model", model)
                put("temperature", temperature)
                if (maxTokens != null && maxTokens > 0) {
                    put("max_tokens", maxTokens)
                }
                put(
                    "messages",
                    JSONArray().apply {
                        if (systemPrompt.isNotBlank()) {
                            put(
                                JSONObject().apply {
                                    put("role", "system")
                                    put("content", systemPrompt)
                                },
                            )
                        }
                        put(
                            JSONObject().apply {
                                put("role", "user")
                                put("content", userPrompt)
                            },
                        )
                    },
                )
            }

            val response = client.post(url) {
                timeout {
                    requestTimeoutMillis = REQUEST_TIMEOUT_MS
                    connectTimeoutMillis = CONNECT_TIMEOUT_MS
                    socketTimeoutMillis = REQUEST_TIMEOUT_MS
                }
                contentType(ContentType.Application.Json)
                headers {
                    val key = config.apiKey.trim()
                    if (key.isNotEmpty()) {
                        append(HttpHeaders.Authorization, "Bearer $key")
                    }
                    append(HttpHeaders.Accept, "application/json")
                }
                setBody(payload.toString())
            }

            val rawBody = response.bodyAsText()
            if (!response.status.isSuccess()) {
                return@withContext Result.failure(
                    IllegalStateException(extractErrorMessage(response.status.value, rawBody)),
                )
            }

            val content = parseChatCompletionContent(rawBody)
                ?: return@withContext Result.failure(
                    IllegalStateException("AI response did not contain message content"),
                )
            Result.success(content)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchModels(config: AiProviderConfig): Result<List<String>> =
        withContext(Dispatchers.IO) {
            try {
                val url = config.modelsUrl()
                require(url.isNotBlank() && config.hasValidEndpointScheme()) {
                    "Invalid AI endpoint URL"
                }

                val response = client.get(url) {
                    timeout {
                        requestTimeoutMillis = MODELS_TIMEOUT_MS
                        connectTimeoutMillis = CONNECT_TIMEOUT_MS
                        socketTimeoutMillis = MODELS_TIMEOUT_MS
                    }
                    headers {
                        val key = config.apiKey.trim()
                        if (key.isNotEmpty()) {
                            append(HttpHeaders.Authorization, "Bearer $key")
                        }
                        append(HttpHeaders.Accept, "application/json")
                    }
                }

                val rawBody = response.bodyAsText()
                if (!response.status.isSuccess()) {
                    return@withContext Result.failure(
                        IllegalStateException(extractErrorMessage(response.status.value, rawBody)),
                    )
                }

                val models = parseModelsResponse(rawBody)
                if (models.isEmpty()) {
                    Result.failure(IllegalStateException("No models returned by endpoint"))
                } else {
                    Result.success(models)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun testConnection(config: AiProviderConfig): Result<AiConnectionTestResult> {
        val startMs = System.currentTimeMillis()
        return chatCompletion(
            config = config,
            systemPrompt = "Respond briefly with OK.",
            userPrompt = "Ping",
            temperature = 0.0,
            maxTokens = 16,
        ).map { reply ->
            AiConnectionTestResult(
                latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
                replyPreview = reply.lineSequence().firstOrNull().orEmpty().take(60),
            )
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 20_000L
        private const val MODELS_TIMEOUT_MS = 25_000L
        private const val REQUEST_TIMEOUT_MS = 90_000L

        val defaultClient: HttpClient by lazy { HttpClient(OkHttp) }

        internal fun parseChatCompletionContent(rawJson: String): String? {
            val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
            val choices = root.optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            val firstChoice = choices.optJSONObject(0) ?: return null
            val message = firstChoice.optJSONObject("message")
            val rawContent = message?.opt("content")
            val text = when (rawContent) {
                is String -> rawContent
                is JSONArray -> buildString {
                    for (i in 0 until rawContent.length()) {
                        val part = rawContent.optJSONObject(i) ?: continue
                        if (part.optString("type").isBlank() || part.optString("type") == "text") {
                            append(part.optString("text"))
                        }
                    }
                }
                else -> firstChoice.optString("text")
            }
            return text.trim().takeIf { it.isNotEmpty() }
        }

        internal fun parseModelsResponse(rawJson: String): List<String> {
            val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
            val data = root.optJSONArray("data") ?: return emptyList()
            val result = ArrayList<String>(data.length())
            for (i in 0 until data.length()) {
                val id = data.optJSONObject(i)?.optString("id")?.trim().orEmpty()
                if (id.isNotEmpty()) {
                    result.add(id)
                }
            }
            return result.distinct().sortedBy { it.lowercase() }
        }

        internal fun extractErrorMessage(statusCode: Int, rawBody: String): String {
            val trimmed = rawBody.trim()
            val parsed = runCatching {
                val json = JSONObject(trimmed)
                when (val err = json.opt("error")) {
                    is JSONObject -> err.optString("message").takeIf { it.isNotBlank() }
                        ?: err.optString("code").takeIf { it.isNotBlank() }
                    is String -> err.takeIf { it.isNotBlank() }
                    else -> json.optString("message").takeIf { it.isNotBlank() }
                }
            }.getOrNull()
            return if (!parsed.isNullOrBlank()) {
                "HTTP $statusCode: $parsed"
            } else if (trimmed.isNotEmpty()) {
                "HTTP $statusCode: ${trimmed.take(200)}"
            } else {
                "HTTP $statusCode"
            }
        }
    }
}
