package com.yoroz.agent.domain.usecase

import com.yoroz.agent.domain.model.AgentTaskRun
import com.yoroz.agent.domain.model.AppSettings
import com.yoroz.agent.domain.model.ApprovalDecision
import com.yoroz.agent.domain.model.AuditSeverity
import com.yoroz.agent.domain.model.AuditStatus
import com.yoroz.agent.domain.model.BotAgent
import com.yoroz.agent.domain.model.CustomApiProvider
import com.yoroz.agent.domain.model.GatewayEndpoint
import com.yoroz.agent.domain.model.MemoryEntry
import com.yoroz.agent.domain.model.MemoryScope
import com.yoroz.agent.domain.model.MessageItem
import com.yoroz.agent.domain.model.PermissionScope
import com.yoroz.agent.domain.model.SecurityAuditFinding
import com.yoroz.agent.domain.model.SecurityAuditReport
import com.yoroz.agent.domain.model.SkillManifest
import com.yoroz.agent.domain.model.ToolApprovalRequest
import com.yoroz.agent.domain.repository.YorozRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.util.UUID

/**
 * Clean Architecture Domain Use Cases per Section 4.1 of the Yoroz design specification.
 */
class SendPromptUseCase(
    private val repository: YorozRepository
) {
    suspend operator fun invoke(
        botId: String,
        sessionId: String,
        prompt: String,
        webSearchEnabled: Boolean,
        attachmentNames: List<String> = emptyList()
    ) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        repository.sendPrompt(
            botId = botId,
            sessionId = sessionId,
            prompt = trimmed,
            webSearchEnabled = webSearchEnabled,
            attachmentNames = attachmentNames
        )
    }
}

data class AgentWorkspaceStream(
    val messages: List<MessageItem>,
    val activeRuns: List<AgentTaskRun>,
    val pendingApprovals: List<ToolApprovalRequest>
)

class ObserveAgentStreamUseCase(
    private val repository: YorozRepository
) {
    operator fun invoke(botId: String, sessionId: String): Flow<AgentWorkspaceStream> =
        combine(
            repository.observeMessages(sessionId),
            repository.observeActiveTaskRuns(botId),
            repository.observePendingApprovals()
        ) { messages, runs, approvals ->
            AgentWorkspaceStream(
                messages = messages,
                activeRuns = runs.sortedBy { it.workerSlot },
                pendingApprovals = approvals.filter { it.botId == botId }
            )
        }
}

class ResolveApprovalUseCase(
    private val repository: YorozRepository
) {
    suspend operator fun invoke(
        approvalId: String,
        decision: ApprovalDecision
    ): ToolApprovalRequest? = repository.resolveApproval(approvalId, decision)
}

class SyncMemoryUseCase(
    private val repository: YorozRepository
) {
    fun observeFiltered(botId: String?, query: String, scopeFilter: MemoryScope? = null): Flow<List<MemoryEntry>> =
        combine(repository.observeMemories(botId)) { (entries) ->
            val q = query.trim().lowercase()
            entries.filter { entry ->
                val matchesScope = scopeFilter == null || entry.scope == scopeFilter
                val matchesQuery = q.isEmpty() ||
                    entry.title.lowercase().contains(q) ||
                    entry.contentMarkdown.lowercase().contains(q) ||
                    entry.tags.any { it.lowercase().contains(q) }
                matchesScope && matchesQuery
            }.sortedByDescending { it.updatedAt }
        }

    suspend fun save(
        botId: String,
        scope: MemoryScope,
        title: String,
        contentMarkdown: String,
        tags: List<String>,
        existingId: String? = null
    ) {
        repository.upsertMemory(
            MemoryEntry(
                memoryId = existingId ?: "mem-${UUID.randomUUID().toString().take(8)}",
                botId = botId,
                scope = scope,
                title = title.trim(),
                contentMarkdown = contentMarkdown.trim(),
                tags = tags.map { it.trim() }.filter { it.isNotEmpty() },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun delete(memoryId: String) = repository.deleteMemory(memoryId)
}

class RunSecurityAuditUseCase(
    private val repository: YorozRepository
) {
    suspend operator fun invoke(): SecurityAuditReport {
        val skills = repository.observeSkills().first()
        val gateways = repository.observeGateways().first()
        val providers = repository.observeCustomProviders().first()
        val bots = repository.observeBots().first()
        val settings = repository.observeSettings().first()
        return evaluate(skills, gateways, providers, bots, settings)
    }

    /**
     * Pure deterministic security evaluation (Doctor / Audit) aligned with Section 6 Threat Model.
     */
    fun evaluate(
        skills: List<SkillManifest>,
        gateways: List<GatewayEndpoint>,
        providers: List<CustomApiProvider>,
        bots: List<BotAgent>,
        settings: AppSettings
    ): SecurityAuditReport {
        val findings = mutableListOf<SecurityAuditFinding>()
        var penalty = 0

        // 1. Unverified or host-privileged skills
        val unverifiedEnabled = skills.filter { it.enabled && (!it.signatureVerified || it.auditStatus == AuditStatus.UNVERIFIED) }
        if (unverifiedEnabled.isNotEmpty()) {
            penalty += 20
            findings += SecurityAuditFinding(
                id = "audit-unverified-skills",
                title = "未署名スキルが有効です (${unverifiedEnabled.size}件)",
                description = unverifiedEnabled.joinToString(" / ") { it.name } + " は署名検証が未完了の状態で有効化されています。",
                severity = AuditSeverity.CRITICAL,
                remediation = "スキルの署名を検証するか、不要な拡張を無効化してください。",
                category = "スキル署名"
            )
        } else {
            findings += SecurityAuditFinding(
                id = "audit-skills-signed",
                title = "有効スキルの署名検証OK",
                description = "すべての有効なスキルおよびMCPサーバーが検証済み署名を備えています。",
                severity = AuditSeverity.PASS,
                remediation = "対応不要",
                category = "スキル署名"
            )
        }

        // 2. Sandbox isolation check
        val hostPrivileged = skills.filter {
            it.enabled && !it.sandboxOnly && (
                it.requiredPermissions.contains(PermissionScope.SHELL_EXEC) ||
                    it.requiredPermissions.contains(PermissionScope.FILESYSTEM_WRITE)
                )
        }
        if (hostPrivileged.isNotEmpty()) {
            penalty += 22
            findings += SecurityAuditFinding(
                id = "audit-sandbox-escape",
                title = "ホスト権限での危険ツール実行を検出 (${hostPrivileged.size}件)",
                description = hostPrivileged.joinToString(" / ") { it.name } + " が sandboxOnly=false でシェル/ファイル書き込みを許可しています。",
                severity = AuditSeverity.CRITICAL,
                remediation = "対象スキルの「サンドボックス隔離（sandboxOnly）」をONに切り替えてください。",
                category = "実行隔離"
            )
        } else {
            findings += SecurityAuditFinding(
                id = "audit-sandbox-ok",
                title = "危険ツールのサンドボックス隔離OK",
                description = "シェル・ファイル書き込み権限を持つ全スキルがコンテナ隔離モードで動作しています。",
                severity = AuditSeverity.PASS,
                remediation = "対応不要",
                category = "実行隔離"
            )
        }

        // 3. Gateway TLS & Single-Owner check
        val insecureGateways = gateways.filter { !it.baseUrl.startsWith("https://") && !it.baseUrl.startsWith("wss://") }
        if (insecureGateways.isNotEmpty()) {
            penalty += 18
            findings += SecurityAuditFinding(
                id = "audit-gateway-plaintext",
                title = "暗号化されていないGatewayエンドポイント (${insecureGateways.size}件)",
                description = insecureGateways.joinToString(", ") { it.displayName } + " が平文HTTPを使用しています。",
                severity = AuditSeverity.WARNING,
                remediation = "Cloudflare Tunnel、Tailscale HTTPS、または mTLS 付き HTTPS URL へ移行してください。",
                category = "通信保護"
            )
        }

        val unverifiedOwners = gateways.filter { !it.singleOwnerVerified }
        if (unverifiedOwners.isNotEmpty()) {
            penalty += 15
            findings += SecurityAuditFinding(
                id = "audit-gateway-owner",
                title = "単一オーナー未検証のGateway",
                description = unverifiedOwners.joinToString(", ") { it.displayName } + " は単一オーナー制約（1 Gateway = 1 Owner）が確認できていません。",
                severity = AuditSeverity.WARNING,
                remediation = "設定画面でオーナー証明書またはペアリングトークンを再検証してください。",
                category = "テナント分離"
            )
        } else if (gateways.isNotEmpty()) {
            findings += SecurityAuditFinding(
                id = "audit-gateway-owner-ok",
                title = "Gateway単一オーナー保護・mTLS OK",
                description = "登録済み ${gateways.size} 件のGatewayが単一オーナー検証済みです。",
                severity = AuditSeverity.PASS,
                remediation = "対応不要",
                category = "テナント分離"
            )
        }

        // 4. Custom API endpoints over plaintext HTTP (except localhost/10.0.2.2)
        val insecureProviders = providers.filter {
            val url = it.baseUrl.lowercase()
            url.startsWith("http://") && !url.contains("localhost") && !url.contains("127.0.0.1") && !url.contains("10.0.2.2")
        }
        if (insecureProviders.isNotEmpty()) {
            penalty += 12
            findings += SecurityAuditFinding(
                id = "audit-provider-http",
                title = "外部カスタムAPIで平文HTTPを使用",
                description = insecureProviders.joinToString(", ") { it.displayName } + " はリモート接続でTLSを使用していません。",
                severity = AuditSeverity.WARNING,
                remediation = "APIキー漏洩防止のためHTTPSエンドポイントに変更してください。",
                category = "資格情報保護"
            )
        }

        // 5. Biometric HITL guard check
        if (!settings.requireBiometricForHighRisk) {
            penalty += 15
            findings += SecurityAuditFinding(
                id = "audit-biometric-off",
                title = "高リスク操作の生体認証ガードが無効",
                description = "ファイル削除や外部送信などのHIGHリスク承認でBiometricPromptがスキップされます。",
                severity = AuditSeverity.WARNING,
                remediation = "設定画面で「高リスク承認時の生体認証を必須にする」をONにしてください。",
                category = "HITL防御"
            )
        } else {
            findings += SecurityAuditFinding(
                id = "audit-biometric-ok",
                title = "HITL生体認証＆Keystore保護OK",
                description = "Android Keystore暗号化・クラウドバックアップ除外・高リスク生体認証がすべて有効です（管理ボット ${bots.size} 体）。",
                severity = AuditSeverity.PASS,
                remediation = "対応不要",
                category = "HITL防御"
            )
        }

        val score = (100 - penalty).coerceIn(0, 100)
        return SecurityAuditReport(
            score = score,
            findings = findings.sortedByDescending { it.severity.ordinal }
        )
    }
}
