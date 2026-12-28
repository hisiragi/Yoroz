package com.yoroz.agent.domain.usecase

import com.yoroz.agent.data.local.YorozSeedData
import com.yoroz.agent.domain.model.AppSettings
import com.yoroz.agent.domain.model.AuditSeverity
import com.yoroz.agent.domain.model.AuditStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RunSecurityAuditUseCaseTest {

    private val auditUseCase = RunSecurityAuditUseCase(
        repository = object : com.yoroz.agent.domain.repository.YorozRepository by ThrowingRepository {}
    )

    @Test
    fun `seed data flags unverified host-privileged MCP skill`() {
        val report = auditUseCase.evaluate(
            skills = YorozSeedData.skills,
            gateways = YorozSeedData.gateways,
            providers = YorozSeedData.providers,
            bots = YorozSeedData.bots,
            settings = AppSettings(requireBiometricForHighRisk = true)
        )
        assertTrue("Expected score below 100 when unverified host skill is enabled", report.score < 100)
        assertTrue(
            "Expected CRITICAL finding for unverified skill",
            report.findings.any { it.severity == AuditSeverity.CRITICAL && it.id == "audit-unverified-skills" }
        )
        assertTrue(
            "Expected CRITICAL finding for sandbox escape",
            report.findings.any { it.severity == AuditSeverity.CRITICAL && it.id == "audit-sandbox-escape" }
        )
    }

    @Test
    fun `remediating skills and enabling biometric guard reaches 100 score`() {
        val hardenedSkills = YorozSeedData.skills.map {
            it.copy(
                signatureVerified = true,
                sandboxOnly = true,
                auditStatus = AuditStatus.VERIFIED
            )
        }
        val report = auditUseCase.evaluate(
            skills = hardenedSkills,
            gateways = YorozSeedData.gateways,
            providers = YorozSeedData.providers,
            bots = YorozSeedData.bots,
            settings = AppSettings(requireBiometricForHighRisk = true)
        )
        assertEquals(100, report.score)
        assertTrue(report.findings.none { it.severity == AuditSeverity.CRITICAL || it.severity == AuditSeverity.WARNING })
    }

    @Test
    fun `disabling biometric high-risk guard produces warning`() {
        val hardenedSkills = YorozSeedData.skills.map {
            it.copy(signatureVerified = true, sandboxOnly = true, auditStatus = AuditStatus.VERIFIED)
        }
        val report = auditUseCase.evaluate(
            skills = hardenedSkills,
            gateways = YorozSeedData.gateways,
            providers = YorozSeedData.providers,
            bots = YorozSeedData.bots,
            settings = AppSettings(requireBiometricForHighRisk = false)
        )
        assertEquals(85, report.score)
        assertTrue(report.findings.any { it.id == "audit-biometric-off" && it.severity == AuditSeverity.WARNING })
    }
}

private object ThrowingRepository : com.yoroz.agent.domain.repository.YorozRepository {
    private fun unsupported(): Nothing = error("Not used in pure evaluate() unit tests")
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
    override fun observeMemories(botId: String?) = unsupported()
    override suspend fun upsertMemory(entry: com.yoroz.agent.domain.model.MemoryEntry) = unsupported()
    override suspend fun deleteMemory(memoryId: String) = unsupported()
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
    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) = unsupported()
    override suspend fun sendPrompt(botId: String, sessionId: String, prompt: String, webSearchEnabled: Boolean, attachmentNames: List<String>) = unsupported()
    override suspend fun spawnParallelSubAgent(botId: String, sessionId: String, taskTitle: String, instructions: String) = unsupported()
    override suspend fun triggerManualAutomation(triggerId: String) = unsupported()
}
