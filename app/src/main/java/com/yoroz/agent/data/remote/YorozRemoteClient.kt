package com.yoroz.agent.data.remote

import com.yoroz.agent.domain.model.ApiProtocol
import com.yoroz.agent.domain.model.AuthMode
import com.yoroz.agent.domain.model.CustomApiProvider
import com.yoroz.agent.domain.model.GatewayEndpoint
import com.yoroz.agent.domain.model.ApprovalDecision
import com.yoroz.agent.domain.model.ToolApprovalRequest
import io.ktor.client.request.preparePost
import io.ktor.client.statement.bodyAsChannel
import io.ktor.utils.io.readUTF8Line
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
        followRedirects = false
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

    internal fun openAiEndpoint(raw: String, path: String): String {
        val base = checkedBase(raw).removeSuffix("/chat/completions")
            .removeSuffix("/responses").removeSuffix("/models")
        return base + path
    }

    internal fun modelIds(raw: String): List<String> {
        val root = json.parseToJsonElement(raw).jsonObject
        val list = (root["data"] ?: root["models"]) as? JsonArray ?: error("モデル一覧の形式を確認してください")
        return list.mapNotNull { row ->
            val id = if (row is JsonObject) row["id"] ?: row["name"] else row
            (id as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        }.distinct().sorted()
    }

    suspend fun listModels(provider: CustomApiProvider, key: String?): List<String> {
        val url = openAiEndpoint(provider.baseUrl, "/models")
        val response = client.get(url) {
            if (provider.authMode == AuthMode.API_KEY) {
                check(!key.isNullOrBlank()) { "API キーを確認してください" }
                val bearer = provider.authHeaderKey.equals("Authorization", true) && !key.startsWith("Bearer ", true)
                header(provider.authHeaderKey, if (bearer) "Bearer $key" else key)
            }
        }
        check(response.status.isSuccess()) {
            "GET ${java.net.URI(url).path}  HTTP ${response.status.value}。一覧を取得できません。手入力も可能です。"
        }
        return modelIds(response.bodyAsText())
    }

    internal fun notFound(url: String, body: String): String {
        val path = java.net.URI(url).path
        val hint = when {
            Regex("model.{0,100}(not.found|not exist|unknown|not loaded|invalid)|unknown model|モデルが見つか", RegexOption.IGNORE_CASE)
                .containsMatchIn(body.take(3000)) -> "モデルが見つかりません。設定の「モデルを変更」でサーバーの ID を選択してください。"
            else -> "設定の「モデルを変更」で API 形式とモデル ID を確認してください。サーバーのルート設定も確認してください。"
        }
        return "HTTP 404 · POST $path\n$hint"
    }

    suspend fun chatCompletion(
        provider: CustomApiProvider,
        apiKey: String?,
        systemPrompt: String,
        userPrompt: String,
        history: List<Pair<String, String>> = emptyList()
    ): Result<String> = runCatching {
        val base = checkedBase(provider.baseUrl)
        check(provider.authMode != AuthMode.API_KEY || !apiKey.isNullOrBlank()) { "API キーを確認してください" }
        when (provider.protocol) {
            ApiProtocol.OPENAI_COMPAT, ApiProtocol.RESPONSES -> {
                val responses = provider.protocol == ApiProtocol.RESPONSES
                val path = if (responses) "/responses" else "/chat/completions"
                val url = openAiEndpoint(base, path)
                val payload = buildJsonObject {
                    put("model", provider.modelId)
                    if (responses) put("store", false)
                    put(if (responses) "input" else "messages", buildJsonArray {
                        add(buildJsonObject {
                            put("role", "system")
                            put("content", systemPrompt)
                        })
                        history.forEach { (role, text) ->
                            add(buildJsonObject {
                                put("role", role)
                                put("content", text)
                            })
                        }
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
                    if (response.status.value == 404) error(notFound(url, body))
                    error("HTTP ${response.status.value}")
                }
                if (responses) parseResponses(body) else parseOpenAiResponse(body)
            }

            ApiProtocol.ANTHROPIC_COMPAT -> {
                val url = if (base.endsWith("/messages")) base else "$base/messages"
                val payload = buildJsonObject {
                    put("model", provider.modelId)
                    put("max_tokens", 1024)
                    put("system", systemPrompt)
                    put("messages", buildJsonArray {
                        history.forEach { (role, text) ->
                            add(buildJsonObject {
                                put("role", role)
                                put("content", text)
                            })
                        }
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
                    if (response.status.value == 404) error(notFound(url, body))
                    error("HTTP ${response.status.value}")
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
                        history.forEach { (role, text) ->
                            add(buildJsonObject {
                                put("role", if (role == "assistant") "model" else "user")
                                put("parts", buildJsonArray { add(buildJsonObject { put("text", text) }) })
                            })
                        }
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
                    if (response.status.value == 404) error(notFound(url, body))
                    error("HTTP ${response.status.value}")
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
        val url = checkedBase(endpoint.baseUrl) + "/health"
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

    fun parseResponses(rawJson: String): String {
        val output = json.parseToJsonElement(rawJson).jsonObject.getValue("output").jsonArray
        return output.flatMap { (it.jsonObject["content"] as? JsonArray).orEmpty() }
            .filter { it.jsonObject["type"]?.jsonPrimitive?.content == "output_text" }
            .joinToString("\n") { it.jsonObject.getValue("text").jsonPrimitive.content }
            .ifBlank { error("本文がありません") }
    }

    fun parseOpenAiResponse(rawJson: String): String {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val choices = root["choices"]?.jsonArray ?: error("応答形式を確認してください")
        val first = choices.firstOrNull()?.jsonObject ?: error("応答形式を確認してください")
        return first["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
            ?: first["text"]?.jsonPrimitive?.contentOrNull
            ?: error("本文がありません")
    }

    fun parseAnthropicResponse(rawJson: String): String {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val content = root["content"] as? JsonArray ?: error("応答形式を確認してください")
        return content.mapNotNull { elem ->
            (elem as? JsonObject)?.get("text")?.let { (it as? JsonPrimitive)?.contentOrNull }
        }.joinToString("\n").ifBlank { error("本文がありません") }
    }

    fun parseGeminiResponse(rawJson: String): String {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val candidates = root["candidates"]?.jsonArray ?: error("応答形式を確認してください")
        val parts = candidates.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray ?: error("応答形式を確認してください")
        return parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
            .joinToString("\n").ifBlank { error("本文がありません") }
    }

    private fun checkedBase(raw: String): String {
        val uri = java.net.URI(raw.trim())
        check(uri.scheme == "https" && uri.host != null && uri.userInfo == null &&
            uri.query == null && uri.fragment == null) { "HTTPS の Base URL を指定してください" }
        return uri.toString().trimEnd('/')
    }

    suspend fun stream(endpoint: GatewayEndpoint, token: String, payload: JsonObject,
                       consume: suspend (JsonObject) -> Unit) {
        client.preparePost(checkedBase(endpoint.baseUrl) + "/v1/runs") {
            header("Authorization", "Bearer $token")
            header("Accept", "text/event-stream")
            contentType(ContentType.Application.Json)
            setBody(payload.toString())
        }.execute { response ->
            check(response.status.isSuccess()) { "Gateway HTTP ${response.status.value}" }
            val channel = response.bodyAsChannel()
            while (true) {
                val line = channel.readUTF8Line(2_000_000) ?: error("応答が途中で終了しました")
                if (!line.startsWith("data:")) continue
                val data = line.substring(5).trim()
                if (data == "[DONE]") break
                val event = json.parseToJsonElement(data).jsonObject
                consume(event)
                if (event["type"]?.jsonPrimitive?.content == "approval") break
            }
        }
    }

    suspend fun decide(endpoint: GatewayEndpoint, token: String, request: ToolApprovalRequest,
                       decision: ApprovalDecision): String {
        val response = client.post(checkedBase(endpoint.baseUrl) + "/v1/approvals") {
            header("Authorization", "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("approvalId", request.approvalId)
                put("runId", request.runId)
                put("botId", request.botId)
                put("decision", decision.name)
            }.toString())
        }
        check(response.status.isSuccess())
        return json.parseToJsonElement(response.bodyAsText()).jsonObject.getValue("result").jsonPrimitive.content
    }
}
