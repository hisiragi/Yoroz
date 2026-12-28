package com.yoroz.agent.domain.usecase

import com.yoroz.agent.data.local.YorozSeedData
import com.yoroz.agent.domain.model.MemoryEntry
import com.yoroz.agent.domain.model.MemoryScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncMemoryUseCaseTest {

    @Test
    fun `filters memories by query and scope across bots`() = runTest {
        val fakeRepo = InMemoryMemoryRepo(YorozSeedData.memories)
        val useCase = SyncMemoryUseCase(fakeRepo)

        val longTermResults = useCase.observeFiltered(
            botId = null,
            query = "Material 3",
            scopeFilter = MemoryScope.LONG_TERM
        ).first()
        assertEquals(1, longTermResults.size)
        assertEquals("mem-ops-lt-1", longTermResults.first().memoryId)

        useCase.save(
            botId = "bot-yoroz-ops",
            scope = MemoryScope.DAILY,
            title = "テスト日次ログ",
            contentMarkdown = "HITL承認フローの単体テストを実施",
            tags = listOf("test", "hitl")
        )

        val hitlEntries = useCase.observeFiltered(
            botId = "bot-yoroz-ops",
            query = "HITL",
            scopeFilter = MemoryScope.DAILY
        ).first()
        assertTrue(hitlEntries.any { it.title == "テスト日次ログ" })
    }
}

private class InMemoryMemoryRepo(initial: List<MemoryEntry>) : com.yoroz.agent.domain.repository.YorozRepository {
    private val state = MutableStateFlow(initial)
    private fun unsupported(): Nothing = error("Unused in test")

    override fun observeMemories(botId: String?): Flow<List<MemoryEntry>> =
        state.map { list -> if (botId == null) list else list.filter { it.botId == botId } }

    override suspend fun upsertMemory(entry: MemoryEntry) {
        state.value = state.value.filterNot { it.memoryId == entry.memoryId } + entry
    }

    override suspend fun deleteMemory(memoryId: String) {
        state.value = state.value.filterNot { it.memoryId == memoryId }
    }

    override fun observeBots() = unsupported()
    override suspend fun getBot(botId: String) = unsupported()
    override suspend fun upsertBot(bot: com.yoroz.agent.domain.model.BotAgent) = unsupported()
    override suspend fun updateBotStatus(botId: String, status: com.yoroz.agent.domain.model.BotStatus, lastSummary: String?) = unsupported()
    override suspend fun deleteBot(botId: String) = unsupported()
    override fun observeSessions(botId: String) = unsupported()
    override fun observeMessages(sessionId: String) = unsupported()
    override suspend fun ensureDefaultSession(botId: String) = unsupported()
    override suspend fun saveMessage(message: com.yoroz.agent.domain.model.MessageItem) = unsupported()
    override fun observeActiveTaskRuns(botId: String) = unsupported()
    override fun observeAllTaskRuns() = unsupported()
    override suspend fun upsertTaskRun(run: com.yoroz.agent.domain.model.AgentTaskRun) = unsupported()
    override fun observePendingApprovals() = unsupported()
    override suspend fun createApprovalRequest(request: com.yoroz.agent.domain.model.ToolApprovalRequest) = unsupported()
    override suspend fun resolveApproval(approvalId: String, decision: com.yoroz.agent.domain.model.ApprovalDecision) = unsupported()
    override fun observeTriggers() = unsupported()
    override fun observeExecutionLogs() = unsupported()
    override suspend fun upsertTrigger(trigger: com.yoroz.agent.domain.model.AutomationTrigger) = unsupported()
    override suspend fun toggleTrigger(triggerId: String, enabled: Boolean) = unsupported()
    override suspend fun deleteTrigger(triggerId: String) = unsupported()
    override suspend fun appendExecutionLog(log: com.yoroz.agent.domain.model.AutomationExecutionLog) = unsupported()
    override fun observeSkills() = unsupported()
    override suspend fun upsertSkill(skill: com.yoroz.agent.domain.model.SkillManifest) = unsupported()
    override suspend fun toggleSkill(skillId: String, enabled: Boolean) = unsupported()
    override suspend fun updateSkillSandboxOnly(skillId: String, sandboxOnly: Boolean) = unsupported()
    override fun observeHarnesses() = unsupported()
    override suspend fun upsertHarness(config: com.yoroz.agent.domain.model.HarnessAdapterConfig) = unsupported()
    override fun observeCustomProviders() = unsupported()
    override suspend fun upsertCustomProvider(provider: com.yoroz.agent.domain.model.CustomApiProvider, rawSecret: String?) = unsupported()
    override suspend fun deleteCustomProvider(providerId: String) = unsupported()
    override suspend fun testProviderConnection(provider: com.yoroz.agent.domain.model.CustomApiProvider) = unsupported()
    override fun observeGateways() = unsupported()
    override suspend fun upsertGateway(endpoint: com.yoroz.agent.domain.model.GatewayEndpoint, authToken: String?) = unsupported()
    override suspend fun deleteGateway(endpointId: String) = unsupported()
    override suspend fun checkGatewayHealth(endpoint: com.yoroz.agent.domain.model.GatewayEndpoint) = unsupported()
    override fun observeSettings() = unsupported()
    override suspend fun updateSettings(transform: (com.yoroz.agent.domain.model.AppSettings) -> com.yoroz.agent.domain.model.AppSettings) = unsupported()
    override suspend fun sendPrompt(botId: String, sessionId: String, prompt: String, webSearchEnabled: Boolean, attachmentNames: List<String>) = unsupported()
    override suspend fun spawnParallelSubAgent(botId: String, sessionId: String, taskTitle: String, instructions: String) = unsupported()
    override suspend fun triggerManualAutomation(triggerId: String) = unsupported()
}
