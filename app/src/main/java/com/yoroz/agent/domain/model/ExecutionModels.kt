package com.yoroz.agent.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class TaskRunState {
    QUEUED,
    RUNNING,
    WAITING_APPROVAL,
    COMPLETED,
    FAILED
}

@Serializable
data class AgentTaskRun(
    val runId: String,
    val botId: String,
    val parentSessionId: String,
    val title: String,
    val workerSlot: Int, // 1..3
    val state: TaskRunState,
    val progress: Float, // 0f..1f
    val currentStep: String,
    val artifactUrls: List<ArtifactAttachment> = emptyList(),
    val startedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
enum class RiskLevel {
    LOW,
    MEDIUM,
    HIGH
}

@Serializable
enum class ApprovalDecision {
    PENDING,
    APPROVED_ONCE,
    APPROVED_SESSION,
    DENIED
}

@Serializable
data class ToolApprovalRequest(
    val approvalId: String,
    val runId: String,
    val botId: String,
    val botName: String,
    val toolName: String,
    val commandSummary: String,
    val argumentsJson: String,
    val riskLevel: RiskLevel,
    val diffPreview: String,
    val expiresAt: Long,
    val decision: ApprovalDecision = ApprovalDecision.PENDING,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
enum class TriggerType {
    CRON,
    EMAIL,
    WEB_WATCH,
    WEBHOOK
}

@Serializable
enum class TriggerRunStatus {
    IDLE,
    SUCCESS,
    PAUSED_WAITING_APPROVAL,
    FAILED
}

@Serializable
data class AutomationTrigger(
    val triggerId: String,
    val botId: String,
    val name: String,
    val triggerType: TriggerType,
    val scheduleSpec: String,
    val promptTemplate: String,
    val enabled: Boolean = true,
    val lastRunStatus: TriggerRunStatus = TriggerRunStatus.IDLE,
    val lastRunAt: Long? = null,
    val estimatedCostLabel: String = "~2.4k tokens",
    val linkedSessionId: String = ""
)

@Serializable
data class AutomationExecutionLog(
    val logId: String,
    val triggerId: String,
    val triggerName: String,
    val botId: String,
    val status: TriggerRunStatus,
    val summary: String,
    val resourceEstimate: String,
    val linkedSessionId: String,
    val executedAt: Long = System.currentTimeMillis()
)
