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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.yoroz.agent.domain.model.TriggerType
import com.yoroz.agent.domain.model.PermissionScope
import com.yoroz.agent.domain.model.AuditStatus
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

    private val agentEngine = AutonomousAgentEngine(this, remoteClient, secretVault)
    private val sessionLock = Mutex()
    private val approvalLock = Mutex()
    private val demoBots = YorozSeedData.bots.map { it.id }.toSet()
    private val demoTriggers = YorozSeedData.triggers.map { it.triggerId }.toSet()

    init {
        repoScope.launch {
            if (dao.getSkill("export-md") == null) {
                upsertSkill(SkillManifest("export-md", "Markdown 保存", "Gateway",
                    "依頼の先頭に /save と半角スペースを付けると、回答を確認してから Gateway に保存できます。",
                    "1.0", "", false, listOf(PermissionScope.FILESYSTEM_WRITE),
                    sandboxOnly = false, enabled = false, auditStatus = AuditStatus.UNVERIFIED))
            }
            demoTriggers.forEach { AutomationTriggerWorker.cancel(context, it) }
        }
    }

    override fun observeBots(): Flow<List<BotAgent>> =
        dao.observeBots().map { list -> list.filterNot { it.id in demoBots }.map { json.decodeFromString(it.payloadJson) } }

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

    override suspend fun ensureDefaultSession(botId: String): ChatSession = sessionLock.withLock {
        dao.getLatestSession(botId)?.let { return@withLock json.decodeFromString(it.payloadJson) }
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
        created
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
            list.filterNot { it.botId in demoBots }.map { json.decodeFromString<AgentTaskRun>(it.payloadJson) }
        }

    override suspend fun upsertTaskRun(run: AgentTaskRun) {
        dao.upsertTaskRun(TaskRunEntity(run.runId, run.botId, json.encodeToString(run), run.updatedAt))
    }

    override fun observePendingApprovals(): Flow<List<ToolApprovalRequest>> =
        dao.observePendingApprovals().map { list ->
            list.filterNot { it.botId in demoBots }.map { json.decodeFromString<ToolApprovalRequest>(it.payloadJson) }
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
    ): ToolApprovalRequest? = approvalLock.withLock {
        val existing = dao.getApproval(approvalId)?.let {
            json.decodeFromString<ToolApprovalRequest>(it.payloadJson)
        } ?: return@withLock null
        if (existing.decision != ApprovalDecision.PENDING || decision == ApprovalDecision.PENDING) return@withLock null
        val expired = existing.expiresAt <= System.currentTimeMillis()
        val result = if (expired) "承認期限が切れました。再度依頼してください。"
            else agentEngine.decide(existing, decision)
        val updated = existing.copy(decision = if (expired) ApprovalDecision.DENIED else decision)
        createApprovalRequest(updated)
        val session = ensureDefaultSession(updated.botId)
        saveMessage(MessageItem(UUID.randomUUID().toString(), session.sessionId, updated.botId,
            MessageRole.TOOL, result))
        observeActiveTaskRuns(updated.botId).first().find { it.runId == updated.runId }?.let {
            upsertTaskRun(it.copy(state = if (expired) TaskRunState.FAILED else TaskRunState.COMPLETED,
                progress = 1f, currentStep = result, updatedAt = System.currentTimeMillis()))
        }
        updateBotStatus(updated.botId, BotStatus.IDLE, result.take(100))
        if (expired) null else updated
    }

    override fun observeTriggers(): Flow<List<AutomationTrigger>> =
        dao.observeTriggers().map { list -> list.filterNot { it.triggerId in demoTriggers }.map { json.decodeFromString(it.payloadJson) } }

    override fun observeExecutionLogs(): Flow<List<AutomationExecutionLog>> =
        dao.observeTriggerLogs().map { list -> list.filterNot { it.triggerId in demoTriggers }.map { json.decodeFromString(it.payloadJson) } }

    override suspend fun upsertTrigger(trigger: AutomationTrigger) {
        dao.upsertTrigger(TriggerEntity(trigger.triggerId, trigger.botId, json.encodeToString(trigger)))
        if (trigger.enabled && trigger.triggerType == TriggerType.CRON) {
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
        dao.observeSkills().map { list -> list.filterNot { row -> YorozSeedData.skills.any { it.skillId == row.skillId } }.map { json.decodeFromString(it.payloadJson) } }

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
            .map { list -> list.filterNot { it.botId in demoBots }.map { json.decodeFromString(it.payloadJson) } }

    override suspend fun upsertMemory(entry: MemoryEntry) {
        dao.upsertMemory(MemoryEntity(entry.memoryId, entry.botId, json.encodeToString(entry), entry.updatedAt))
    }

    override suspend fun deleteMemory(memoryId: String) = dao.deleteMemory(memoryId)

    override fun observeHarnesses(): Flow<List<HarnessAdapterConfig>> =
        dao.observeHarnesses().map { list -> list.filterNot { it.botId in demoBots }.map { json.decodeFromString(it.payloadJson) } }

    override suspend fun upsertHarness(config: HarnessAdapterConfig) {
        dao.upsertHarness(HarnessEntity(config.adapterId, config.botId, json.encodeToString(config)))
    }

    override fun observeCustomProviders(): Flow<List<CustomApiProvider>> =
        dao.observeCustomProviders().map { list -> list.filterNot { it.providerId in setOf("prov-gemini", "prov-openai", "prov-anthropic", "prov-ollama") }.map { json.decodeFromString(it.payloadJson) } }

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
        dao.observeGateways().map { list -> list.filterNot { it.endpointId in setOf("gw-home-cf", "gw-vps-ts") }.map { json.decodeFromString(it.payloadJson) } }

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
        botId: String, sessionId: String, prompt: String,
        webSearchEnabled: Boolean, attachmentNames: List<String>
    ) {
        val bot = getBot(botId) ?: return
        if (ensureDefaultSession(botId).sessionId != sessionId) return
        val run = runCatching { agentEngine.reserve(bot, sessionId, prompt.take(60)) }.getOrElse {
            saveMessage(MessageItem(UUID.randomUUID().toString(), sessionId, botId, MessageRole.SYSTEM,
                "送信できませんでした。実行中のタスクが終了してから再送してください。"))
            return
        }
        repoScope.launch { agentEngine.execute(bot, run, prompt, false) }
    }

    override suspend fun spawnParallelSubAgent(
        botId: String, sessionId: String, taskTitle: String, instructions: String
    ): Result<AgentTaskRun> = runCatching {
        val bot = getBot(botId) ?: error("ボットが見つかりません")
        check(ensureDefaultSession(botId).sessionId == sessionId)
        val run = agentEngine.reserve(bot, sessionId, taskTitle)
        repoScope.launch { agentEngine.execute(bot, run, instructions, true) }
        run
    }

    override suspend fun triggerManualAutomation(triggerId: String) {
        val trigger = observeTriggers().first().find { it.triggerId == triggerId } ?: return
        val bot = getBot(trigger.botId) ?: return
        val session = ensureDefaultSession(bot.id)
        val now = System.currentTimeMillis()
        val state = runCatching {
            val run = agentEngine.reserve(bot, session.sessionId, trigger.name)
            agentEngine.execute(bot, run, trigger.promptTemplate, false)
        }.getOrDefault(TaskRunState.FAILED)
        val (status, summary) = when (state) {
            TaskRunState.COMPLETED -> TriggerRunStatus.SUCCESS to "チャットに結果を保存しました"
            TaskRunState.WAITING_APPROVAL -> TriggerRunStatus.PAUSED_WAITING_APPROVAL to "承認待ち"
            else -> TriggerRunStatus.FAILED to "実行できませんでした"
        }
        val latest = observeTriggers().first().find { it.triggerId == triggerId } ?: return
        val updated = latest.copy(lastRunStatus = status, lastRunAt = now, linkedSessionId = session.sessionId)
        dao.upsertTrigger(TriggerEntity(triggerId, bot.id, json.encodeToString(updated)))
        appendExecutionLog(AutomationExecutionLog(UUID.randomUUID().toString(), triggerId, trigger.name,
            bot.id, status, summary, "使用量未取得", session.sessionId, now))
    }
}
