package com.yoroz.agent.data.remote

import com.yoroz.agent.domain.model.ApiProtocol
import com.yoroz.agent.domain.model.AuthMode
import com.yoroz.agent.domain.model.CustomApiProvider
import com.yoroz.agent.domain.model.GatewayEndpoint
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * LLM Router & Gateway HTTP/WebSocket Client (Section 4.3).
 * Supports OpenAI-compatible, Anthropic Messages-compatible, and Gemini-compatible custom endpoints,
 * as well as Self-Hosted Gateway health checks.
 */
class YorozRemoteClient(
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true }
) {
    private val client = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(json)
        }
        install(WebSockets)
        install(HttpTimeout) {
            requestTimeoutMillis = 45_000
            connectTimeoutMillis = 12_000
            socketTimeoutMillis = 45_000
        }
    }

    suspend fun chatCompletion(
        provider: CustomApiProvider,
        apiKey: String?,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = runCatching {
        val base = provider.baseUrl.trimEnd('/')
        when (provider.protocol) {
            ApiProtocol.OPENAI_COMPAT -> {
                val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
                val payload = buildJsonObject {
                    put("model", provider.modelId)
                    put("messages", buildJsonArray {
                        add(buildJsonObject {
                            put("role", "system")
                            put("content", systemPrompt)
                        })
                        add(buildJsonObject {
                            put("role", "user")
                            put("content", userPrompt)
                        })
                    })
                }
                val response = client.post(url) {
                    contentType(ContentType.Application.Json)
                    if (provider.authMode == AuthMode.API_KEY && !apiKey.isNullOrBlank()) {
                        val headerVal = if (provider.authHeaderKey.equals("Authorization", ignoreCase = true) &&
                            !apiKey.startsWith("Bearer ", ignoreCase = true)
                        ) "Bearer $apiKey" else apiKey
                        header(provider.authHeaderKey, headerVal)
                    }
                    setBody(payload.toString())
                }
                val body = response.bodyAsText()
                if (!response.status.isSuccess()) {
                    error("HTTP ${response.status.value}: ${body.take(200)}")
                }
                parseOpenAiResponse(body)
            }

            ApiProtocol.ANTHROPIC_COMPAT -> {
                val url = if (base.endsWith("/messages")) base else "$base/messages"
                val payload = buildJsonObject {
                    put("model", provider.modelId)
                    put("max_tokens", 1024)
                    put("system", systemPrompt)
                    put("messages", buildJsonArray {
                        add(buildJsonObject {
                            put("role", "user")
                            put("content", userPrompt)
                        })
                    })
                }
                val response = client.post(url) {
                    contentType(ContentType.Application.Json)
                    header("anthropic-version", "2023-06-01")
                    if (!apiKey.isNullOrBlank()) {
                        header(provider.authHeaderKey.ifBlank { "x-api-key" }, apiKey)
                    }
                    setBody(payload.toString())
                }
                val body = response.bodyAsText()
                if (!response.status.isSuccess()) {
                    error("HTTP ${response.status.value}: ${body.take(200)}")
                }
                parseAnthropicResponse(body)
            }

            ApiProtocol.GEMINI_COMPAT -> {
                val url = "$base/models/${provider.modelId}:generateContent"
                val payload = buildJsonObject {
                    put("systemInstruction", buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", systemPrompt) })
                        })
                    })
                    put("contents", buildJsonArray {
                        add(buildJsonObject {
                            put("role", "user")
                            put("parts", buildJsonArray {
                                add(buildJsonObject { put("text", userPrompt) })
                            })
                        })
                    })
                }
                val response = client.post(url) {
                    contentType(ContentType.Application.Json)
                    if (!apiKey.isNullOrBlank()) {
                        header(provider.authHeaderKey.ifBlank { "x-goog-api-key" }, apiKey)
                    }
                    setBody(payload.toString())
                }
                val body = response.bodyAsText()
                if (!response.status.isSuccess()) {
                    error("HTTP ${response.status.value}: ${body.take(200)}")
                }
                parseGeminiResponse(body)
            }
        }
    }

    suspend fun testConnection(provider: CustomApiProvider, apiKey: String?): Result<String> = runCatching {
        if (provider.authMode == AuthMode.API_KEY && apiKey.isNullOrBlank()) {
            error("APIキーが未設定です。Keystoreへ保存してから接続テストを実行してください。")
        }
        val started = System.currentTimeMillis()
        val reply = chatCompletion(
            provider = provider,
            apiKey = apiKey,
            systemPrompt = "You are a connectivity probe. Reply with OK.",
            userPrompt = "Ping"
        ).getOrThrow()
        val elapsed = System.currentTimeMillis() - started
        "接続成功 (${elapsed}ms): ${reply.take(60)}"
    }

    suspend fun checkGatewayHealth(endpoint: GatewayEndpoint, token: String?): Result<String> = runCatching {
        val url = endpoint.baseUrl.trimEnd('/') + "/health"
        val started = System.currentTimeMillis()
        val response = client.get(url) {
            if (!token.isNullOrBlank()) {
                header("Authorization", "Bearer $token")
            }
        }
        val elapsed = System.currentTimeMillis() - started
        if (!response.status.isSuccess()) {
            error("Gateway応答エラー: HTTP ${response.status.value}")
        }
        "Gateway 正常応答 (${elapsed}ms, HTTP ${response.status.value})"
    }

    fun parseOpenAiResponse(rawJson: String): String {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val choices = root["choices"]?.jsonArray ?: return rawJson
        val first = choices.firstOrNull()?.jsonObject ?: return rawJson
        return first["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
            ?: first["text"]?.jsonPrimitive?.contentOrNull
            ?: rawJson
    }

    fun parseAnthropicResponse(rawJson: String): String {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val content = root["content"] as? JsonArray ?: return rawJson
        return content.mapNotNull { elem ->
            (elem as? JsonObject)?.get("text")?.let { (it as? JsonPrimitive)?.contentOrNull }
        }.joinToString("\n").ifBlank { rawJson }
    }

    fun parseGeminiResponse(rawJson: String): String {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val candidates = root["candidates"]?.jsonArray ?: return rawJson
        val parts = candidates.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray ?: return rawJson
        return parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
            .joinToString("\n").ifBlank { rawJson }
    }
}
