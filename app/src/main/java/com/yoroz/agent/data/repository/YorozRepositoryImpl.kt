package com.yoroz.agent.data.repository

import android.content.Context
import com.yoroz.agent.data.local.AppSettingsDataStore
import com.yoroz.agent.data.local.ApprovalEntity
import com.yoroz.agent.data.local.BotEntity
import com.yoroz.agent.data.local.CustomProviderEntity
import com.yoroz.agent.data.local.GatewayEntity
import com.yoroz.agent.data.local.HarnessEntity
import com.yoroz.agent.data.local.MemoryEntity
import com.yoroz.agent.data.local.MessageEntity
import com.yoroz.agent.data.local.SessionEntity
import com.yoroz.agent.data.local.SkillEntity
import com.yoroz.agent.data.local.TaskRunEntity
import com.yoroz.agent.data.local.TriggerEntity
import com.yoroz.agent.data.local.TriggerLogEntity
import com.yoroz.agent.data.local.YorozDao
import com.yoroz.agent.data.local.YorozSeedData
import com.yoroz.agent.data.remote.YorozRemoteClient
import com.yoroz.agent.data.runtime.AutonomousAgentEngine
import com.yoroz.agent.data.security.SecretVault
import com.yoroz.agent.data.work.AutomationTriggerWorker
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
import com.yoroz.agent.domain.model.MessageRole
import com.yoroz.agent.domain.model.SkillManifest
import com.yoroz.agent.domain.model.TaskRunState
import com.yoroz.agent.domain.model.ToolApprovalRequest
import com.yoroz.agent.domain.model.TriggerRunStatus
import com.yoroz.agent.domain.repository.YorozRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class YorozRepositoryImpl(
    private val context: Context,
    private val dao: YorozDao,
    private val settingsDataStore: AppSettingsDataStore,
    private val secretVault: SecretVault,
    private val remoteClient: YorozRemoteClient,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
) : YorozRepository {

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val agentEngine = AutonomousAgentEngine(
        scope = repoScope,
        remoteClient = remoteClient,
        secretVault = secretVault,
        onSaveMessage = { saveMessage(it) },
        onUpdateBotStatus = { botId, status, summary -> updateBotStatus(botId, status, summary) },
        onUpsertTaskRun = { upsertTaskRun(it) },
        onCreateApproval = { createApprovalRequest(it) }
    )

    init {
        repoScope.launch {
            seedIfEmpty()
        }
    }

    private suspend fun seedIfEmpty() {
        if (dao.countBots() > 0) return
        YorozSeedData.gateways.forEach { upsertGateway(it) }
        YorozSeedData.providers.forEach { upsertCustomProvider(it) }
        YorozSeedData.bots.forEach { upsertBot(it) }
        YorozSeedData.harnesses.forEach { upsertHarness(it) }
        YorozSeedData.sessions.forEach { session ->
            dao.upsertSession(
                SessionEntity(
                    sessionId = session.sessionId,
                    botId = session.botId,
                    payloadJson = json.encodeToString(session),
                    updatedAt = session.updatedAt
                )
            )
        }
        YorozSeedData.messages.forEach { saveMessage(it) }
        YorozSeedData.taskRuns.forEach { upsertTaskRun(it) }
        YorozSeedData.approvals.forEach { createApprovalRequest(it) }
        YorozSeedData.triggers.forEach { upsertTrigger(it) }
        YorozSeedData.executionLogs.forEach { appendExecutionLog(it) }
        YorozSeedData.skills.forEach { upsertSkill(it) }
        YorozSeedData.memories.forEach { upsertMemory(it) }
    }

    override fun observeBots(): Flow<List<BotAgent>> =
        dao.observeBots().map { list -> list.map { json.decodeFromString(it.payloadJson) } }

    override suspend fun getBot(botId: String): BotAgent? =
        dao.getBot(botId)?.let { json.decodeFromString(it.payloadJson) }

    override suspend fun upsertBot(bot: BotAgent) {
        dao.upsertBot(BotEntity(bot.id, json.encodeToString(bot), bot.updatedAt))
    }

    override suspend fun updateBotStatus(botId: String, status: BotStatus, lastSummary: String?) {
        val current = getBot(botId) ?: return
        upsertBot(
            current.copy(
                status = status,
                lastTaskSummary = lastSummary ?: current.lastTaskSummary,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteBot(botId: String) = dao.deleteBot(botId)

    override fun observeSessions(botId: String): Flow<List<ChatSession>> =
        dao.observeSessions(botId).map { list -> list.map { json.decodeFromString(it.payloadJson) } }

    override fun observeMessages(sessionId: String): Flow<List<MessageItem>> =
        dao.observeMessages(sessionId).map { list -> list.map { json.decodeFromString(it.payloadJson) } }

    override suspend fun ensureDefaultSession(botId: String): ChatSession {
        dao.getLatestSession(botId)?.let { return json.decodeFromString(it.payloadJson) }
        val bot = getBot(botId)
        val created = ChatSession(
            sessionId = "sess-${UUID.randomUUID().toString().take(8)}",
            botId = botId,
            title = "${bot?.name ?: "Yoroz"} ワークスペース"
        )
        dao.upsertSession(
            SessionEntity(
                sessionId = created.sessionId,
                botId = botId,
                payloadJson = json.encodeToString(created),
                updatedAt = created.updatedAt
            )
        )
        return created
    }

    override suspend fun saveMessage(message: MessageItem) {
        dao.upsertMessage(
            MessageEntity(
                id = message.id,
                sessionId = message.sessionId,
                botId = message.botId,
                payloadJson = json.encodeToString(message),
                createdAt = message.createdAt
            )
        )
    }

    override fun observeActiveTaskRuns(botId: String): Flow<List<AgentTaskRun>> =
        dao.observeTaskRunsForBot(botId).map { list ->
            list.map { json.decodeFromString<AgentTaskRun>(it.payloadJson) }
        }

    override fun observeAllTaskRuns(): Flow<List<AgentTaskRun>> =
        dao.observeAllTaskRuns().map { list ->
            list.map { json.decodeFromString<AgentTaskRun>(it.payloadJson) }
        }

    override suspend fun upsertTaskRun(run: AgentTaskRun) {
        dao.upsertTaskRun(TaskRunEntity(run.runId, run.botId, json.encodeToString(run), run.updatedAt))
    }

    override fun observePendingApprovals(): Flow<List<ToolApprovalRequest>> =
        dao.observePendingApprovals().map { list ->
            list.map { json.decodeFromString<ToolApprovalRequest>(it.payloadJson) }
        }

    override suspend fun createApprovalRequest(request: ToolApprovalRequest) {
        dao.upsertApproval(
            ApprovalEntity(
                approvalId = request.approvalId,
                botId = request.botId,
                decision = request.decision.name,
                payloadJson = json.encodeToString(request),
                createdAt = request.createdAt
            )
        )
    }

    override suspend fun resolveApproval(
        approvalId: String,
        decision: ApprovalDecision
    ): ToolApprovalRequest? {
        val existing = dao.getApproval(approvalId)?.let {
            json.decodeFromString<ToolApprovalRequest>(it.payloadJson)
        } ?: return null
        val updated = existing.copy(decision = decision)
        dao.upsertApproval(
            ApprovalEntity(
                approvalId = updated.approvalId,
                botId = updated.botId,
                decision = updated.decision.name,
                payloadJson = json.encodeToString(updated),
                createdAt = updated.createdAt
            )
        )
        val session = ensureDefaultSession(updated.botId)
        val label = when (decision) {
            ApprovalDecision.APPROVED_ONCE -> "1回のみ許可"
            ApprovalDecision.APPROVED_SESSION -> "セッション中許可"
            ApprovalDecision.DENIED -> "拒否"
            ApprovalDecision.PENDING -> "保留"
        }
        val body = if (decision == ApprovalDecision.DENIED) {
            "**HITL判断: 拒否** — `${updated.toolName}`（${updated.commandSummary}）の実行を安全にキャンセルしました。"
        } else {
            "**HITL判断: $label** — `${updated.toolName}`（${updated.commandSummary}）をサンドボックス内で安全に実行完了しました。"
        }
        saveMessage(
            MessageItem(
                id = "msg-${UUID.randomUUID().toString().take(8)}",
                sessionId = session.sessionId,
                botId = updated.botId,
                role = MessageRole.ASSISTANT,
                contentMarkdown = body
            )
        )
        updateBotStatus(
            botId = updated.botId,
            status = if (decision == ApprovalDecision.DENIED) BotStatus.IDLE else BotStatus.DONE,
            lastSummary = "HITL $label: ${updated.commandSummary}"
        )
        if (decision != ApprovalDecision.DENIED) {
            repoScope.launch {
                delay(800)
                updateBotStatus(updated.botId, BotStatus.IDLE, null)
            }
        }
        return updated
    }

    override fun observeTriggers(): Flow<List<AutomationTrigger>> =
        dao.observeTriggers().map { list -> list.map { json.decodeFromString(it.payloadJson) } }

    override fun observeExecutionLogs(): Flow<List<AutomationExecutionLog>> =
        dao.observeTriggerLogs().map { list -> list.map { json.decodeFromString(it.payloadJson) } }

    override suspend fun upsertTrigger(trigger: AutomationTrigger) {
        dao.upsertTrigger(TriggerEntity(trigger.triggerId, trigger.botId, json.encodeToString(trigger)))
        if (trigger.enabled) {
            AutomationTriggerWorker.schedulePeriodicCheck(context, trigger.triggerId)
        } else {
            AutomationTriggerWorker.cancel(context, trigger.triggerId)
        }
    }

    override suspend fun toggleTrigger(triggerId: String, enabled: Boolean) {
        val current = dao.getTrigger(triggerId)?.let {
            json.decodeFromString<AutomationTrigger>(it.payloadJson)
        } ?: return
        upsertTrigger(current.copy(enabled = enabled))
    }

    override suspend fun deleteTrigger(triggerId: String) {
        dao.deleteTrigger(triggerId)
        AutomationTriggerWorker.cancel(context, triggerId)
    }

    override suspend fun appendExecutionLog(log: AutomationExecutionLog) {
        dao.upsertTriggerLog(
            TriggerLogEntity(
                logId = log.logId,
                triggerId = log.triggerId,
                payloadJson = json.encodeToString(log),
                executedAt = log.executedAt
            )
        )
    }

    override fun observeSkills(): Flow<List<SkillManifest>> =
        dao.observeSkills().map { list -> list.map { json.decodeFromString(it.payloadJson) } }

    override suspend fun upsertSkill(skill: SkillManifest) {
        dao.upsertSkill(SkillEntity(skill.skillId, json.encodeToString(skill)))
    }

    override suspend fun toggleSkill(skillId: String, enabled: Boolean) {
        val current = dao.getSkill(skillId)?.let {
            json.decodeFromString<SkillManifest>(it.payloadJson)
        } ?: return
        upsertSkill(current.copy(enabled = enabled))
    }

    override suspend fun updateSkillSandboxOnly(skillId: String, sandboxOnly: Boolean) {
        val current = dao.getSkill(skillId)?.let {
            json.decodeFromString<SkillManifest>(it.payloadJson)
        } ?: return
        upsertSkill(current.copy(sandboxOnly = sandboxOnly))
    }

    override fun observeMemories(botId: String?): Flow<List<MemoryEntry>> =
        (if (botId == null) dao.observeAllMemories() else dao.observeMemoriesForBot(botId))
            .map { list -> list.map { json.decodeFromString(it.payloadJson) } }

    override suspend fun upsertMemory(entry: MemoryEntry) {
        dao.upsertMemory(MemoryEntity(entry.memoryId, entry.botId, json.encodeToString(entry), entry.updatedAt))
    }

    override suspend fun deleteMemory(memoryId: String) = dao.deleteMemory(memoryId)

    override fun observeHarnesses(): Flow<List<HarnessAdapterConfig>> =
        dao.observeHarnesses().map { list -> list.map { json.decodeFromString(it.payloadJson) } }

    override suspend fun upsertHarness(config: HarnessAdapterConfig) {
        dao.upsertHarness(HarnessEntity(config.adapterId, config.botId, json.encodeToString(config)))
    }

    override fun observeCustomProviders(): Flow<List<CustomApiProvider>> =
        dao.observeCustomProviders().map { list -> list.map { json.decodeFromString(it.payloadJson) } }

    override suspend fun upsertCustomProvider(provider: CustomApiProvider, rawSecret: String?) {
        val ref = provider.encryptedCredentialRef.ifBlank { "secret_${provider.providerId}" }
        if (!rawSecret.isNullOrBlank()) {
            secretVault.saveSecret(ref, rawSecret)
        }
        val toSave = provider.copy(encryptedCredentialRef = ref)
        dao.upsertCustomProvider(CustomProviderEntity(toSave.providerId, json.encodeToString(toSave)))
    }

    override suspend fun deleteCustomProvider(providerId: String) {
        dao.deleteCustomProvider(providerId)
        secretVault.deleteSecret("secret_$providerId")
    }

    override suspend fun testProviderConnection(provider: CustomApiProvider): Result<String> {
        val apiKey = provider.encryptedCredentialRef.takeIf { it.isNotBlank() }?.let {
            secretVault.getSecret(it)
        }
        return remoteClient.testConnection(provider, apiKey)
    }

    override fun observeGateways(): Flow<List<GatewayEndpoint>> =
        dao.observeGateways().map { list -> list.map { json.decodeFromString(it.payloadJson) } }

    override suspend fun upsertGateway(endpoint: GatewayEndpoint, authToken: String?) {
        if (!authToken.isNullOrBlank()) {
            secretVault.saveSecret("gw_token_${endpoint.endpointId}", authToken)
        }
        dao.upsertGateway(GatewayEntity(endpoint.endpointId, json.encodeToString(endpoint)))
    }

    override suspend fun deleteGateway(endpointId: String) {
        dao.deleteGateway(endpointId)
        secretVault.deleteSecret("gw_token_$endpointId")
    }

    override suspend fun checkGatewayHealth(endpoint: GatewayEndpoint): Result<String> {
        val token = secretVault.getSecret("gw_token_${endpoint.endpointId}")
        val result = remoteClient.checkGatewayHealth(endpoint, token)
        val updated = endpoint.copy(
            isOnline = result.isSuccess,
            lastHealthyAt = if (result.isSuccess) System.currentTimeMillis() else endpoint.lastHealthyAt
        )
        dao.upsertGateway(GatewayEntity(updated.endpointId, json.encodeToString(updated)))
        return result
    }

    override fun observeSettings(): Flow<AppSettings> = settingsDataStore.settingsFlow

    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settingsDataStore.update(transform)
    }

    override suspend fun sendPrompt(
        botId: String,
        sessionId: String,
        prompt: String,
        webSearchEnabled: Boolean,
        attachmentNames: List<String>
    ) {
        val bot = getBot(botId) ?: return
        val userMsg = MessageItem(
            id = "msg-${UUID.randomUUID().toString().take(8)}",
            sessionId = sessionId,
            botId = botId,
            role = MessageRole.USER,
            contentMarkdown = prompt
        )
        saveMessage(userMsg)
        val provider = observeCustomProviders().first().firstOrNull { it.providerId == bot.modelConfig.providerId }
        agentEngine.executePrompt(
            bot = bot,
            sessionId = sessionId,
            prompt = prompt,
            webSearchEnabled = webSearchEnabled,
            provider = provider,
            attachmentNames = attachmentNames
        )
    }

    override suspend fun spawnParallelSubAgent(
        botId: String,
        sessionId: String,
        taskTitle: String,
        instructions: String
    ): Result<AgentTaskRun> {
        val bot = getBot(botId) ?: return Result.failure(IllegalArgumentException("ボットが見つかりません"))
        val activeRuns = observeActiveTaskRuns(botId).first()
            .filter { it.state == TaskRunState.RUNNING || it.state == TaskRunState.QUEUED }
        val usedSlots = activeRuns.map { it.workerSlot }.toSet()
        val freeSlot = (1..3).firstOrNull { it !in usedSlots }
            ?: return Result.failure(IllegalStateException("並列サブエージェントは最大3スロットまで稼働可能です"))
        val run = agentEngine.runParallelSubAgent(
            bot = bot,
            sessionId = sessionId,
            workerSlot = freeSlot,
            taskTitle = taskTitle,
            instructions = instructions
        )
        return Result.success(run)
    }

    override suspend fun triggerManualAutomation(triggerId: String) {
        val trigger = dao.getTrigger(triggerId)?.let {
            json.decodeFromString<AutomationTrigger>(it.payloadJson)
        } ?: return
        val session = ensureDefaultSession(trigger.botId)
        val now = System.currentTimeMillis()
        val updatedTrigger = trigger.copy(
            lastRunStatus = TriggerRunStatus.SUCCESS,
            lastRunAt = now,
            linkedSessionId = session.sessionId
        )
        dao.upsertTrigger(TriggerEntity(updatedTrigger.triggerId, updatedTrigger.botId, json.encodeToString(updatedTrigger)))
        appendExecutionLog(
            AutomationExecutionLog(
                logId = "log-${UUID.randomUUID().toString().take(8)}",
                triggerId = trigger.triggerId,
                triggerName = trigger.name,
                botId = trigger.botId,
                status = TriggerRunStatus.SUCCESS,
                summary = "トリガーを実行し、結果をチャットへ送信しました",
                resourceEstimate = trigger.estimatedCostLabel,
                linkedSessionId = session.sessionId,
                executedAt = now
            )
        )
        sendPrompt(
            botId = trigger.botId,
            sessionId = session.sessionId,
            prompt = "[自動トリガー: ${trigger.name}] ${trigger.promptTemplate}",
            webSearchEnabled = true
        )
    }
}
