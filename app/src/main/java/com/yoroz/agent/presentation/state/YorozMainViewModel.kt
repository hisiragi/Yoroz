package com.yoroz.agent.presentation.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yoroz.agent.AppContainer
import com.yoroz.agent.domain.model.AgentTaskRun
import com.yoroz.agent.domain.model.ApiProtocol
import com.yoroz.agent.domain.model.AppSettings
import com.yoroz.agent.domain.model.ApprovalDecision
import com.yoroz.agent.domain.model.AuthMode
import com.yoroz.agent.domain.model.AutomationExecutionLog
import com.yoroz.agent.domain.model.AutomationTrigger
import com.yoroz.agent.domain.model.BotAgent
import com.yoroz.agent.domain.model.CustomApiProvider
import com.yoroz.agent.domain.model.ExecutionMode
import com.yoroz.agent.domain.model.GatewayEndpoint
import com.yoroz.agent.domain.model.GatewayTransport
import com.yoroz.agent.domain.model.HarnessAdapterConfig
import com.yoroz.agent.domain.model.HarnessType
import com.yoroz.agent.domain.model.MemoryEntry
import com.yoroz.agent.domain.model.MemoryScope
import com.yoroz.agent.domain.model.MessageItem
import com.yoroz.agent.domain.model.ModelConfig
import com.yoroz.agent.domain.model.SecurityAuditReport
import com.yoroz.agent.domain.model.SkillManifest
import com.yoroz.agent.domain.model.ThemeMode
import com.yoroz.agent.domain.model.ToolApprovalRequest
import com.yoroz.agent.domain.model.TriggerType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class YorozUiState(
    val bots: List<BotAgent> = emptyList(),
    val selectedBotId: String? = null,
    val activeSessionId: String? = null,
    val messages: List<MessageItem> = emptyList(),
    val activeTaskRuns: List<AgentTaskRun> = emptyList(),
    val allTaskRuns: List<AgentTaskRun> = emptyList(),
    val pendingApprovals: List<ToolApprovalRequest> = emptyList(),
    val triggers: List<AutomationTrigger> = emptyList(),
    val executionLogs: List<AutomationExecutionLog> = emptyList(),
    val skills: List<SkillManifest> = emptyList(),
    val memories: List<MemoryEntry> = emptyList(),
    val memorySearchQuery: String = "",
    val memoryScopeFilter: MemoryScope? = null,
    val memoryBotFilter: String? = null,
    val harnesses: List<HarnessAdapterConfig> = emptyList(),
    val customProviders: List<CustomApiProvider> = emptyList(),
    val gateways: List<GatewayEndpoint> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val securityAuditReport: SecurityAuditReport? = null,
    val isTestingConnection: Boolean = false
) {
    val selectedBot: BotAgent?
        get() = bots.firstOrNull { it.id == selectedBotId } ?: bots.firstOrNull()

    val activeApproval: ToolApprovalRequest?
        get() = pendingApprovals.firstOrNull()
}

sealed interface YorozUiEvent {
    data class ShowSnackbar(val message: String) : YorozUiEvent
    data class OpenChatForBot(val botId: String) : YorozUiEvent
    data class OpenAuditReport(val report: SecurityAuditReport) : YorozUiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class YorozMainViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val repo = container.repository

    private val selectedBotIdFlow = MutableStateFlow<String?>(null)
    private val activeSessionIdFlow = MutableStateFlow<String?>(null)
    private val memoryQueryFlow = MutableStateFlow("")
    private val memoryScopeFlow = MutableStateFlow<MemoryScope?>(null)
    private val memoryBotFilterFlow = MutableStateFlow<String?>(null)
    private val auditReportFlow = MutableStateFlow<SecurityAuditReport?>(null)
    private val testingConnectionFlow = MutableStateFlow(false)

    private val _events = MutableSharedFlow<YorozUiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<YorozUiEvent> = _events.asSharedFlow()

    private val workspaceStreamFlow = combine(selectedBotIdFlow, activeSessionIdFlow) { botId, sessId ->
        botId to sessId
    }.flatMapLatest { (botId, sessId) ->
        if (botId != null && sessId != null) {
            container.observeAgentStreamUseCase(botId, sessId)
        } else {
            flowOf(null)
        }
    }

    private val filteredMemoriesFlow = combine(
        memoryBotFilterFlow,
        memoryQueryFlow,
        memoryScopeFlow
    ) { botId, query, scope ->
        Triple(botId, query, scope)
    }.flatMapLatest { (botId, query, scope) ->
        container.syncMemoryUseCase.observeFiltered(botId, query, scope)
    }

    private val coreCollectionsFlow = combine(
        repo.observeBots(),
        repo.observePendingApprovals(),
        repo.observeAllTaskRuns(),
        repo.observeTriggers(),
        repo.observeExecutionLogs()
    ) { bots, approvals, allRuns, triggers, logs ->
        CoreCollections(bots, approvals, allRuns, triggers, logs)
    }

    private val ecosystemCollectionsFlow = combine(
        repo.observeSkills(),
        filteredMemoriesFlow,
        repo.observeHarnesses(),
        repo.observeCustomProviders(),
        repo.observeGateways()
    ) { skills, memories, harnesses, providers, gateways ->
        EcosystemCollections(skills, memories, harnesses, providers, gateways)
    }

    private val uiFiltersFlow = combine(
        selectedBotIdFlow,
        activeSessionIdFlow,
        memoryQueryFlow,
        memoryScopeFlow,
        memoryBotFilterFlow
    ) { botId, sessId, q, scope, memBot ->
        UiSelectionFilters(botId, sessId, q, scope, memBot)
    }

    val uiState: StateFlow<YorozUiState> = combine(
        coreCollectionsFlow,
        ecosystemCollectionsFlow,
        workspaceStreamFlow,
        uiFiltersFlow,
        combine(repo.observeSettings(), auditReportFlow, testingConnectionFlow) { s, a, t -> Triple(s, a, t) }
    ) { core, eco, ws, filters, (settings, audit, testing) ->
        val effectiveBotId = filters.selectedBotId?.takeIf { id -> core.bots.any { it.id == id } }
            ?: core.bots.firstOrNull()?.id
        YorozUiState(
            bots = core.bots,
            selectedBotId = effectiveBotId,
            activeSessionId = filters.activeSessionId,
            messages = ws?.messages.orEmpty().filter { it.botId == effectiveBotId && it.sessionId == filters.activeSessionId },
            activeTaskRuns = ws?.activeRuns.orEmpty().filter { it.botId == effectiveBotId },
            allTaskRuns = core.allRuns,
            pendingApprovals = core.approvals,
            triggers = core.triggers,
            executionLogs = core.logs,
            skills = eco.skills,
            memories = eco.memories,
            memorySearchQuery = filters.memoryQuery,
            memoryScopeFilter = filters.memoryScope,
            memoryBotFilter = filters.memoryBotFilter,
            harnesses = eco.harnesses,
            customProviders = eco.providers,
            gateways = eco.gateways,
            settings = settings,
            securityAuditReport = audit,
            isTestingConnection = testing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = YorozUiState()
    )

    fun selectBot(botId: String) {
        activeSessionIdFlow.value = null
        selectedBotIdFlow.value = botId
        viewModelScope.launch {
            val session = repo.ensureDefaultSession(botId)
            if (selectedBotIdFlow.value == botId) activeSessionIdFlow.value = session.sessionId
        }
    }

    fun openBotChat(botId: String) {
        selectBot(botId)
        _events.tryEmit(YorozUiEvent.OpenChatForBot(botId))
    }

    fun sendPrompt(prompt: String, attachmentNames: List<String> = emptyList()) {
        val botId = uiState.value.selectedBotId ?: return
        sendToBot(botId, prompt)
    }

    fun sendToBot(botId: String, prompt: String) {
        viewModelScope.launch {
            val bot = repo.getBot(botId) ?: return@launch
            val session = repo.ensureDefaultSession(botId)
            if (selectedBotIdFlow.value == botId) activeSessionIdFlow.value = session.sessionId
            container.sendPromptUseCase(bot.id, session.sessionId, prompt, bot.modelConfig.webSearchEnabled)
        }
    }

    fun toggleBotWebSearch(botId: String) {
        viewModelScope.launch {
            val bot = repo.getBot(botId) ?: return@launch
            repo.upsertBot(
                bot.copy(
                    modelConfig = bot.modelConfig.copy(webSearchEnabled = !bot.modelConfig.webSearchEnabled),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun switchBotModel(botId: String, provider: CustomApiProvider) {
        viewModelScope.launch {
            val bot = repo.getBot(botId) ?: return@launch
            repo.upsertBot(
                bot.copy(
                    modelConfig = bot.modelConfig.copy(
                        providerId = provider.providerId,
                        providerLabel = provider.displayName,
                        modelId = provider.modelId
                    ),
                    updatedAt = System.currentTimeMillis()
                )
            )
            _events.tryEmit(YorozUiEvent.ShowSnackbar("${bot.name} のモデルを ${provider.modelId} に切替えました"))
        }
    }

    fun createBot(
        name: String,
        roleSubtitle: String,
        personaPrompt: String,
        executionMode: ExecutionMode,
        provider: CustomApiProvider,
        harnessType: HarnessType,
        gatewayEndpointId: String?
    ) {
        viewModelScope.launch {
            val id = "bot-${UUID.randomUUID().toString().take(8)}"
            val bot = BotAgent(
                id = id,
                name = name.trim().ifBlank { "新規エージェント" },
                roleSubtitle = roleSubtitle.trim().ifBlank { "自律タスク実行ボット" },
                personaPrompt = personaPrompt.trim().ifBlank { "ユーザーの依頼を安全かつ自律的に遂行してください。" },
                executionMode = executionMode,
                gatewayEndpointId = gatewayEndpointId,
                modelConfig = ModelConfig(
                    providerId = provider.providerId,
                    providerLabel = provider.displayName,
                    modelId = provider.modelId,
                    webSearchEnabled = false
                ),
                enabledSkillIds = if (executionMode == ExecutionMode.GATEWAY) listOf("export-md") else emptyList(),
                lastTaskSummary = "作成完了 — 指示を待機中"
            )
            repo.upsertBot(bot)
            repo.upsertHarness(
                HarnessAdapterConfig(
                    adapterId = "harness-${id.takeLast(6)}",
                    botId = id,
                    harnessType = harnessType,
                    authMode = AuthMode.API_KEY,
                    workingDirectory = "/workspace/$id",
                    fallbackProviderId = provider.providerId
                )
            )
            val session = repo.ensureDefaultSession(id)
            selectedBotIdFlow.value = id
            activeSessionIdFlow.value = session.sessionId
            _events.tryEmit(YorozUiEvent.ShowSnackbar("ボット「${bot.name}」を作成しました"))
            _events.tryEmit(YorozUiEvent.OpenChatForBot(id))
        }
    }

    fun spawnParallelSubAgent(taskTitle: String, instructions: String) {
        val state = uiState.value
        val bot = state.selectedBot ?: return
        viewModelScope.launch {
            val sessionId = repo.ensureDefaultSession(bot.id).sessionId
            val result = repo.spawnParallelSubAgent(bot.id, sessionId, taskTitle, instructions)
            result.onSuccess { run ->
                _events.tryEmit(YorozUiEvent.ShowSnackbar("並列サブエージェント Slot ${run.workerSlot} を起動しました"))
            }.onFailure { err ->
                _events.tryEmit(YorozUiEvent.ShowSnackbar(err.message ?: "並列タスクを起動できませんでした"))
            }
        }
    }

    fun resolveApproval(approvalId: String, decision: ApprovalDecision) {
        viewModelScope.launch {
            val resolved = runCatching { container.resolveApprovalUseCase(approvalId, decision) }.getOrNull()
            if (resolved == null) _events.tryEmit(YorozUiEvent.ShowSnackbar("承認を更新できません。期限と接続を確認してください"))
            if (resolved != null) {
                val msg = when (decision) {
                    ApprovalDecision.APPROVED_ONCE -> "今回の操作を許可しました"
                    ApprovalDecision.APPROVED_SESSION -> "セッション中の実行を許可しました"
                    ApprovalDecision.DENIED -> "操作を拒否しキャンセルしました"
                    ApprovalDecision.PENDING -> "保留中"
                }
                _events.tryEmit(YorozUiEvent.ShowSnackbar(msg))
            }
        }
    }

    // Automation Triggers
    fun createTrigger(
        botId: String,
        name: String,
        type: TriggerType,
        scheduleSpec: String,
        promptTemplate: String
    ) {
        viewModelScope.launch {
            val session = repo.ensureDefaultSession(botId)
            val trigger = AutomationTrigger(
                triggerId = "trg-${UUID.randomUUID().toString().take(8)}",
                botId = botId,
                name = name.trim().ifBlank { "自律トリガー" },
                triggerType = type,
                scheduleSpec = scheduleSpec.trim(),
                promptTemplate = promptTemplate.trim(),
                enabled = true,
                linkedSessionId = session.sessionId
            )
            repo.upsertTrigger(trigger)
            _events.tryEmit(YorozUiEvent.ShowSnackbar("トリガー「${trigger.name}」を登録しました"))
        }
    }

    fun toggleTrigger(triggerId: String, enabled: Boolean) {
        viewModelScope.launch { repo.toggleTrigger(triggerId, enabled) }
    }

    fun runTriggerNow(triggerId: String) {
        viewModelScope.launch {
            repo.triggerManualAutomation(triggerId)
            _events.tryEmit(YorozUiEvent.ShowSnackbar("トリガーを即時実行しました"))
        }
    }

    fun deleteTrigger(triggerId: String) {
        viewModelScope.launch { repo.deleteTrigger(triggerId) }
    }

    // Skills & Security Audit
    fun toggleSkill(skillId: String, enabled: Boolean) {
        viewModelScope.launch { repo.toggleSkill(skillId, enabled) }
    }

    fun toggleSkillSandboxOnly(skillId: String, sandboxOnly: Boolean) {
        viewModelScope.launch { repo.updateSkillSandboxOnly(skillId, sandboxOnly) }
    }

    fun runSecurityAudit() {
        viewModelScope.launch {
            val report = container.runSecurityAuditUseCase()
            auditReportFlow.value = report
            _events.tryEmit(YorozUiEvent.OpenAuditReport(report))
        }
    }

    fun dismissAuditReport() {
        auditReportFlow.value = null
    }

    // Long-Term & Daily Memory
    fun setMemoryQuery(query: String) {
        memoryQueryFlow.value = query
    }

    fun setMemoryScopeFilter(scope: MemoryScope?) {
        memoryScopeFlow.value = scope
    }

    fun setMemoryBotFilter(botId: String?) {
        memoryBotFilterFlow.value = botId
    }

    fun saveMemory(
        botId: String,
        scope: MemoryScope,
        title: String,
        contentMarkdown: String,
        tags: List<String>,
        existingId: String? = null
    ) {
        viewModelScope.launch {
            container.syncMemoryUseCase.save(botId, scope, title, contentMarkdown, tags, existingId)
            _events.tryEmit(YorozUiEvent.ShowSnackbar("メモリを保存しました"))
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            container.syncMemoryUseCase.delete(memoryId)
            _events.tryEmit(YorozUiEvent.ShowSnackbar("メモリを削除しました"))
        }
    }

    // Harnesses, Custom Providers & Gateways
    fun updateHarness(config: HarnessAdapterConfig) {
        viewModelScope.launch {
            repo.upsertHarness(config)
            _events.tryEmit(YorozUiEvent.ShowSnackbar("ハーネス設定（${config.harnessType.name}）を保存しました"))
        }
    }

    fun saveCustomProvider(
        displayName: String,
        protocol: ApiProtocol,
        baseUrl: String,
        authHeaderKey: String,
        modelId: String,
        supportsTools: Boolean,
        rawApiKey: String
    ) {
        viewModelScope.launch {
            val id = "prov-${UUID.randomUUID().toString().take(8)}"
            val provider = CustomApiProvider(
                providerId = id,
                displayName = displayName.trim().ifBlank { "Custom API" },
                protocol = protocol,
                baseUrl = baseUrl.trim(),
                authHeaderKey = authHeaderKey.trim().ifBlank { "Authorization" },
                authMode = if (rawApiKey.isBlank()) AuthMode.NONE else AuthMode.API_KEY,
                encryptedCredentialRef = "secret_$id",
                modelId = modelId.trim().ifBlank { "gpt-5.2" },
                supportsTools = supportsTools
            )
            repo.upsertCustomProvider(provider, rawApiKey.takeIf { it.isNotBlank() })
            _events.tryEmit(YorozUiEvent.ShowSnackbar("カスタムAPI「${provider.displayName}」をKeystore暗号化保存しました"))
        }
    }

    suspend fun loadModels(provider: CustomApiProvider): List<String> {
        val key = container.secretVault.getSecret(provider.encryptedCredentialRef)
        return container.remoteClient.listModels(provider, key)
    }

    fun changeModel(provider: CustomApiProvider, model: String, protocol: ApiProtocol) {
        viewModelScope.launch {
            val updated = provider.copy(modelId = model.trim(), protocol = protocol)
            repo.upsertCustomProvider(updated, null)
            for (entry in uiState.value.bots) {
                val bot = repo.getBot(entry.id) ?: continue
                if (bot.modelConfig.providerId == provider.providerId) {
                    repo.upsertBot(bot.copy(modelConfig = bot.modelConfig.copy(modelId = updated.modelId)))
                }
            }
            _events.tryEmit(YorozUiEvent.ShowSnackbar("モデルを ${updated.modelId} に変更しました"))
        }
    }

    fun testProviderConnection(provider: CustomApiProvider) {
        viewModelScope.launch {
            testingConnectionFlow.value = true
            val result = repo.testProviderConnection(provider)
            testingConnectionFlow.value = false
            val message = result.getOrElse { "接続テスト失敗: ${it.message}" }
            _events.tryEmit(YorozUiEvent.ShowSnackbar(message))
        }
    }

    fun saveGateway(
        displayName: String,
        baseUrl: String,
        transport: GatewayTransport,
        ownerSubject: String,
        authToken: String
    ) {
        viewModelScope.launch {
            val endpoint = GatewayEndpoint(
                endpointId = "gw-${UUID.randomUUID().toString().take(8)}",
                displayName = displayName.trim().ifBlank { "Self-Hosted Gateway" },
                baseUrl = baseUrl.trim(),
                transport = transport,
                ownerSubject = ownerSubject.trim().ifBlank { "owner@yoroz.local" },
                singleOwnerVerified = false,
                mtlsEnabled = false,
                lastHealthyAt = null,
                isOnline = false
            )
            repo.upsertGateway(endpoint, authToken.takeIf { it.isNotBlank() })
            _events.tryEmit(YorozUiEvent.ShowSnackbar("Gateway「${endpoint.displayName}」を登録しました"))
        }
    }

    fun checkGatewayHealth(endpoint: GatewayEndpoint) {
        viewModelScope.launch {
            testingConnectionFlow.value = true
            val result = repo.checkGatewayHealth(endpoint)
            testingConnectionFlow.value = false
            val msg = result.getOrElse { "ヘルスチェック失敗: ${it.message}" }
            _events.tryEmit(YorozUiEvent.ShowSnackbar(msg))
        }
    }

    // Appearance & Security Settings
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch {
        repo.updateSettings { it.copy(useDynamicColor = enabled) }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        repo.updateSettings { it.copy(themeMode = mode) }
    }

    fun setReducedMotion(enabled: Boolean) = viewModelScope.launch {
        repo.updateSettings { it.copy(reducedMotion = enabled) }
    }

    fun setBiometricRequired(enabled: Boolean) = viewModelScope.launch {
        repo.updateSettings { it.copy(requireBiometricForHighRisk = enabled) }
    }

    fun hasStoredSecret(ref: String): Boolean = container.secretVault.hasSecret(ref)

    private data class CoreCollections(
        val bots: List<BotAgent>,
        val approvals: List<ToolApprovalRequest>,
        val allRuns: List<AgentTaskRun>,
        val triggers: List<AutomationTrigger>,
        val logs: List<AutomationExecutionLog>
    )

    private data class EcosystemCollections(
        val skills: List<SkillManifest>,
        val memories: List<MemoryEntry>,
        val harnesses: List<HarnessAdapterConfig>,
        val providers: List<CustomApiProvider>,
        val gateways: List<GatewayEndpoint>
    )

    private data class UiSelectionFilters(
        val selectedBotId: String?,
        val activeSessionId: String?,
        val memoryQuery: String,
        val memoryScope: MemoryScope?,
        val memoryBotFilter: String?
    )

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    YorozMainViewModel(container) as T
            }
    }
}
