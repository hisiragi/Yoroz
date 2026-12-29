package com.yoroz.agent.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class YorozRemoteClientParserTest {
    private val client = YorozRemoteClient()

    @Test
    fun `parses OpenAI compatible chat completion JSON`() {
        val raw = """
            {
              "id": "chatcmpl-123",
              "choices": [
                { "index": 0, "message": { "role": "assistant", "content": "OpenAI互換レスポンスOK" } }
              ]
            }
        """.trimIndent()
        assertEquals("OpenAI互換レスポンスOK", client.parseOpenAiResponse(raw))
    }

    @Test
    fun `parses Anthropic Messages compatible JSON`() {
        val raw = """
            {
              "id": "msg_01",
              "content": [
                { "type": "text", "text": "Anthropic互換レスポンスOK" }
              ]
            }
        """.trimIndent()
        assertEquals("Anthropic互換レスポンスOK", client.parseAnthropicResponse(raw))
    }

    @Test
    fun `parses Gemini compatible generateContent JSON`() {
        val raw = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": "Gemini互換レスポンスOK" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        assertEquals("Gemini互換レスポンスOK", client.parseGeminiResponse(raw))
    }

    @Test fun responsesSkipsReasoning() {
        val raw = """{"output":[{"type":"reasoning"},{"content":[{"type":"output_text","text":"回答"}]}]}"""
        assertEquals("回答", client.parseResponses(raw))
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsUnknownResponse() {
        client.parseOpenAiResponse("""{"error":"invalid model"}""")
    }

    @Test fun endpointKeepsPortAndPrefix() {
        val base = "https://server.example:10000/v1"
        assertEquals("$base/chat/completions", client.openAiEndpoint("$base/", "/chat/completions"))
        assertEquals("$base/models", client.openAiEndpoint("$base/chat/completions", "/models"))
        assertEquals("$base/responses", client.openAiEndpoint("$base/models", "/responses"))
    }

    @Test fun preservesExactModelIds() {
        assertEquals(listOf("org/Flash:Q4", "test"), client.modelIds(
            """{"data":[{"id":"test"},{"id":"org/Flash:Q4"},{"id":"test"}]}"""))
    }

    @Test fun modelErrorIsActionableWithoutEchoingBody() {
        val hint = client.notFound("https://server.example:10000/v1/chat/completions",
            """{"error":{"code":"model_not_found","message":"private"}}""")
        check("モデルが見つかりません" in hint && "private" !in hint && "/v1/chat/completions" in hint)
    }
}
