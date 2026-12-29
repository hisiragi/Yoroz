package com.yoroz.agent.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class ExecutionMode {
    GATEWAY,
    SANDBOX,
    DIRECT

}

@Serializable
enum class BotStatus {
    IDLE,
    RUNNING,
    WAITING_APPROVAL,
    DONE
}

@Serializable
data class ModelConfig(
    val providerId: String,
    val providerLabel: String,
    val modelId: String,
    val webSearchEnabled: Boolean = true,
    val temperature: Float = 0.4f
)

@Serializable
data class BotAgent(
    val id: String,
    val name: String,
    val roleSubtitle: String,
    val personaPrompt: String,
    val executionMode: ExecutionMode,
    val gatewayEndpointId: String? = null,
    val modelConfig: ModelConfig,
    val enabledSkillIds: List<String> = emptyList(),
    val status: BotStatus = BotStatus.IDLE,
    val lastTaskSummary: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
enum class MessageRole {
    USER,
    ASSISTANT,
    TOOL,
    SYSTEM
}

@Serializable
enum class ArtifactType {
    HTML,
    PDF,
    ZIP,
    MARKDOWN,
    CODE,
    IMAGE
}

@Serializable
data class ArtifactAttachment(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val type: ArtifactType,
    val sizeBytes: Long,
    val previewContent: String,
    val urlOrPath: String = ""
)

@Serializable
enum class ToolTraceStatus {
    RUNNING,
    SUCCESS,
    WAITING_APPROVAL,
    FAILED
}

@Serializable
data class ToolTraceEntry(
    val id: String,
    val toolName: String,
    val summary: String,
    val commandOrArgs: String,
    val outputSnippet: String = "",
    val status: ToolTraceStatus = ToolTraceStatus.SUCCESS,
    val durationMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class ChatSession(
    val sessionId: String,
    val botId: String,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class MessageItem(
    val id: String,
    val sessionId: String,
    val botId: String,
    val role: MessageRole,
    val contentMarkdown: String,
    val attachments: List<ArtifactAttachment> = emptyList(),
    val toolTrace: List<ToolTraceEntry> = emptyList(),
    val isStreaming: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
