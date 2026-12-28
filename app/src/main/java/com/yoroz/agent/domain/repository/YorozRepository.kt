package com.yoroz.agent.domain.repository

import com.yoroz.agent.domain.model.AgentTaskRun
import com.yoroz.agent.domain.model.AppSettings
import com.yoroz.agent.domain.model.ApprovalDecision
import com.yoroz.agent.domain.model.AutomationExecutionLog
import com.yoroz.agent.domain.model.AutomationTrigger
import com.yoroz.agent.domain.model.BotAgent
import com.yoroz.agent.domain.model.BotStatus
import com.yoroz.agent.domain.model.ChatSession
import com.yoroz.agent.domain.model.CustomApiProvider
import com.yoroz.agent.domain.model.GatewayEndpoint
import com.yoroz.agent.domain.model.HarnessAdapterConfig
import com.yoroz.agent.domain.model.MemoryEntry
import com.yoroz.agent.domain.model.MessageItem
import com.yoroz.agent.domain.model.SkillManifest
import com.yoroz.agent.domain.model.ToolApprovalRequest
import kotlinx.coroutines.flow.Flow

interface YorozRepository {
    // Bots
    fun observeBots(): Flow<List<BotAgent>>
    suspend fun getBot(botId: String): BotAgent?
    suspend fun upsertBot(bot: BotAgent)
    suspend fun updateBotStatus(botId: String, status: BotStatus, lastSummary: String? = null)
    suspend fun deleteBot(botId: String)

    // Sessions & Messages
    fun observeSessions(botId: String): Flow<List<ChatSession>>
    fun observeMessages(sessionId: String): Flow<List<MessageItem>>
    suspend fun ensureDefaultSession(botId: String): ChatSession
    suspend fun saveMessage(message: MessageItem)

    // Parallel Sub-Agent Runs (1..3 slots)
    fun observeActiveTaskRuns(botId: String): Flow<List<AgentTaskRun>>
    fun observeAllTaskRuns(): Flow<List<AgentTaskRun>>
    suspend fun upsertTaskRun(run: AgentTaskRun)

    // HITL Approvals
    fun observePendingApprovals(): Flow<List<ToolApprovalRequest>>
    suspend fun createApprovalRequest(request: ToolApprovalRequest)
    suspend fun resolveApproval(approvalId: String, decision: ApprovalDecision): ToolApprovalRequest?

    // Automation & Triggers
    fun observeTriggers(): Flow<List<AutomationTrigger>>
    fun observeExecutionLogs(): Flow<List<AutomationExecutionLog>>
    suspend fun upsertTrigger(trigger: AutomationTrigger)
    suspend fun toggleTrigger(triggerId: String, enabled: Boolean)
    suspend fun deleteTrigger(triggerId: String)
    suspend fun appendExecutionLog(log: AutomationExecutionLog)

    // Skills & MCP
    fun observeSkills(): Flow<List<SkillManifest>>
    suspend fun upsertSkill(skill: SkillManifest)
    suspend fun toggleSkill(skillId: String, enabled: Boolean)
    suspend fun updateSkillSandboxOnly(skillId: String, sandboxOnly: Boolean)

    // Long-Term & Daily Memory
    fun observeMemories(botId: String? = null): Flow<List<MemoryEntry>>
    suspend fun upsertMemory(entry: MemoryEntry)
    suspend fun deleteMemory(memoryId: String)

    // Harnesses, Custom API Providers & Gateways
    fun observeHarnesses(): Flow<List<HarnessAdapterConfig>>
    suspend fun upsertHarness(config: HarnessAdapterConfig)

    fun observeCustomProviders(): Flow<List<CustomApiProvider>>
    suspend fun upsertCustomProvider(provider: CustomApiProvider, rawSecret: String? = null)
    suspend fun deleteCustomProvider(providerId: String)
    suspend fun testProviderConnection(provider: CustomApiProvider): Result<String>

    fun observeGateways(): Flow<List<GatewayEndpoint>>
    suspend fun upsertGateway(endpoint: GatewayEndpoint, authToken: String? = null)
    suspend fun deleteGateway(endpointId: String)
    suspend fun checkGatewayHealth(endpoint: GatewayEndpoint): Result<String>

    // Settings
    fun observeSettings(): Flow<AppSettings>
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings)

    // Agent Execution & Streaming
    suspend fun sendPrompt(
        botId: String,
        sessionId: String,
        prompt: String,
        webSearchEnabled: Boolean,
        attachmentNames: List<String> = emptyList()
    )

    suspend fun spawnParallelSubAgent(
        botId: String,
        sessionId: String,
        taskTitle: String,
        instructions: String
    ): Result<AgentTaskRun>

    suspend fun triggerManualAutomation(triggerId: String)
}
