package com.yoroz.agent.data.local

import com.yoroz.agent.domain.model.AgentTaskRun
import com.yoroz.agent.domain.model.ApiProtocol
import com.yoroz.agent.domain.model.ArtifactAttachment
import com.yoroz.agent.domain.model.ArtifactType
import com.yoroz.agent.domain.model.AuditStatus
import com.yoroz.agent.domain.model.AuthMode
import com.yoroz.agent.domain.model.AutomationExecutionLog
import com.yoroz.agent.domain.model.AutomationTrigger
import com.yoroz.agent.domain.model.BotAgent
import com.yoroz.agent.domain.model.BotStatus
import com.yoroz.agent.domain.model.ChatSession
import com.yoroz.agent.domain.model.CustomApiProvider
import com.yoroz.agent.domain.model.ExecutionMode
import com.yoroz.agent.domain.model.GatewayEndpoint
import com.yoroz.agent.domain.model.GatewayTransport
import com.yoroz.agent.domain.model.HarnessAdapterConfig
import com.yoroz.agent.domain.model.HarnessType
import com.yoroz.agent.domain.model.MemoryEntry
import com.yoroz.agent.domain.model.MemoryScope
import com.yoroz.agent.domain.model.MessageItem
import com.yoroz.agent.domain.model.MessageRole
import com.yoroz.agent.domain.model.ModelConfig
import com.yoroz.agent.domain.model.PermissionScope
import com.yoroz.agent.domain.model.RiskLevel
import com.yoroz.agent.domain.model.SkillManifest
import com.yoroz.agent.domain.model.TaskRunState
import com.yoroz.agent.domain.model.ToolApprovalRequest
import com.yoroz.agent.domain.model.ToolTraceEntry
import com.yoroz.agent.domain.model.ToolTraceStatus
import com.yoroz.agent.domain.model.TriggerRunStatus
import com.yoroz.agent.domain.model.TriggerType

object YorozSeedData {
    private val now = System.currentTimeMillis()
    private const val MIN = 60_000L
    private const val HOUR = 3_600_000L

    val gateways = listOf(
        GatewayEndpoint(
            endpointId = "gw-home-cf",
            displayName = "自宅Mac Studio Gateway",
            baseUrl = "https://gw-home.yoroz.example.trycloudflare.com",
            transport = GatewayTransport.CLOUDFLARE_TUNNEL,
            ownerSubject = "owner@yoroz.local (mTLS Verified)",
            singleOwnerVerified = true,
            mtlsEnabled = true,
            lastHealthyAt = now - 3 * MIN,
            isOnline = true
        ),
        GatewayEndpoint(
            endpointId = "gw-vps-ts",
            displayName = "VPS Sandbox Node (Tokyo)",
            baseUrl = "https://tokyo-node.tailnet.ts.net:8443",
            transport = GatewayTransport.TAILSCALE,
            ownerSubject = "owner@yoroz.local",
            singleOwnerVerified = true,
            mtlsEnabled = true,
            lastHealthyAt = now - 12 * MIN,
            isOnline = true
        )
    )

    val providers = listOf(
        CustomApiProvider(
            providerId = "prov-gemini",
            displayName = "Google Gemini API",
            protocol = ApiProtocol.GEMINI_COMPAT,
            baseUrl = "https://generativelanguage.googleapis.com/v1beta",
            authHeaderKey = "x-goog-api-key",
            authMode = AuthMode.API_KEY,
            encryptedCredentialRef = "secret_prov_gemini",
            modelId = "gemini-2.5-pro",
            maxContextTokens = 1_000_000,
            supportsTools = true,
            supportsVision = true
        ),
        CustomApiProvider(
            providerId = "prov-openai",
            displayName = "OpenAI API / OpenRouter",
            protocol = ApiProtocol.OPENAI_COMPAT,
            baseUrl = "https://api.openai.com/v1",
            authHeaderKey = "Authorization",
            authMode = AuthMode.API_KEY,
            encryptedCredentialRef = "secret_prov_openai",
            modelId = "gpt-5.2",
            maxContextTokens = 256_000,
            supportsTools = true,
            supportsVision = true
        ),
        CustomApiProvider(
            providerId = "prov-anthropic",
            displayName = "Anthropic Messages API",
            protocol = ApiProtocol.ANTHROPIC_COMPAT,
            baseUrl = "https://api.anthropic.com/v1",
            authHeaderKey = "x-api-key",
            authMode = AuthMode.API_KEY,
            encryptedCredentialRef = "secret_prov_anthropic",
            modelId = "claude-sonnet-4-6",
            maxContextTokens = 200_000,
            supportsTools = true,
            supportsVision = true
        ),
        CustomApiProvider(
            providerId = "prov-ollama",
            displayName = "Ollama ローカル推論 (自宅GPU)",
            protocol = ApiProtocol.OPENAI_COMPAT,
            baseUrl = "http://127.0.0.1:11434/v1",
            authHeaderKey = "Authorization",
            authMode = AuthMode.NONE,
            encryptedCredentialRef = "",
            modelId = "qwen3:32b-q4",
            maxContextTokens = 65_536,
            supportsTools = true,
            supportsVision = false
        )
    )

    val bots = listOf(
        BotAgent(
            id = "bot-yoroz-ops",
            name = "Yoroz Ops",
            roleSubtitle = "自律リサーチ＆開発エンジニア",
            personaPrompt = "あなたはYorozの中核自律エージェントです。調査・コード生成・レポート作成をサンドボックス上で安全に完結させ、高リスク操作の前には必ずHITL承認を要求してください。",
            executionMode = ExecutionMode.SANDBOX,
            gatewayEndpointId = null,
            modelConfig = ModelConfig(
                providerId = "prov-gemini",
                providerLabel = "Gemini API",
                modelId = "gemini-2.5-pro",
                webSearchEnabled = true
            ),
            enabledSkillIds = listOf("skill-web", "skill-github", "skill-shell", "skill-mcp-docs"),
            status = BotStatus.WAITING_APPROVAL,
            lastTaskSummary = "週次競合レポートHTMLを生成完了・PRマージの承認待ち",
            updatedAt = now - 2 * MIN
        ),
        BotAgent(
            id = "bot-home-gw",
            name = "Home Gateway",
            roleSubtitle = "ローカル主権パーソナル秘書（OpenClaw型）",
            personaPrompt = "自宅Gatewayに接続し、Gmail・Google Calendar・ローカルMEMORY.mdを参照して機密データを外部に出さずに業務支援を行います。",
            executionMode = ExecutionMode.GATEWAY,
            gatewayEndpointId = "gw-home-cf",
            modelConfig = ModelConfig(
                providerId = "prov-ollama",
                providerLabel = "Ollama Local",
                modelId = "qwen3:32b-q4",
                webSearchEnabled = false
            ),
            enabledSkillIds = listOf("skill-gmail", "skill-calendar", "skill-mcp-fs"),
            status = BotStatus.IDLE,
            lastTaskSummary = "今朝のメール14件を要約・請求書PDFを整理済み",
            updatedAt = now - 28 * MIN
        ),
        BotAgent(
            id = "bot-research-swarm",
            name = "Research Swarm",
            roleSubtitle = "並列調査＆ドキュメント制作（NuboBot型）",
            personaPrompt = "最大3並列のサブエージェントに調査と資料作成を委譲し、根拠リンク付きのHTML/Markdown成果物を作成します。",
            executionMode = ExecutionMode.SANDBOX,
            gatewayEndpointId = null,
            modelConfig = ModelConfig(
                providerId = "prov-anthropic",
                providerLabel = "Anthropic API",
                modelId = "claude-sonnet-4-6",
                webSearchEnabled = true
            ),
            enabledSkillIds = listOf("skill-web", "skill-slack", "skill-mcp-docs"),
            status = BotStatus.RUNNING,
            lastTaskSummary = "サブエージェント2基が稼働中（Android 16 API調査・比較表生成）",
            updatedAt = now - 5 * MIN
        )
    )

    val harnesses = listOf(
        HarnessAdapterConfig(
            adapterId = "harness-ops",
            botId = "bot-yoroz-ops",
            harnessType = HarnessType.ANTIGRAVITY,
            authMode = AuthMode.OAUTH,
            workingDirectory = "/workspace/yoroz-ops",
            fallbackProviderId = "prov-gemini",
            sandboxPolicy = "isolated-linux-container",
            approvalPolicy = "hitl-medium-and-high"
        ),
        HarnessAdapterConfig(
            adapterId = "harness-home",
            botId = "bot-home-gw",
            harnessType = HarnessType.CLAUDE_CODE,
            authMode = AuthMode.API_KEY,
            workingDirectory = "/Users/owner/vault",
            fallbackProviderId = "prov-ollama",
            sandboxPolicy = "gateway-readonly-default",
            approvalPolicy = "hitl-strict"
        ),
        HarnessAdapterConfig(
            adapterId = "harness-swarm",
            botId = "bot-research-swarm",
            harnessType = HarnessType.CODEX,
            authMode = AuthMode.API_KEY,
            workingDirectory = "/sandbox/research-swarm",
            fallbackProviderId = "prov-openai",
            sandboxPolicy = "isolated-linux-container",
            approvalPolicy = "hitl-high-only"
        )
    )

    val sessions = listOf(
        ChatSession(
            sessionId = "sess-ops-main",
            botId = "bot-yoroz-ops",
            title = "週次リリース＆リサーチ作業",
            createdAt = now - 3 * HOUR,
            updatedAt = now - 2 * MIN
        ),
        ChatSession(
            sessionId = "sess-home-main",
            botId = "bot-home-gw",
            title = "朝のブリーフィング",
            createdAt = now - 5 * HOUR,
            updatedAt = now - 28 * MIN
        ),
        ChatSession(
            sessionId = "sess-swarm-main",
            botId = "bot-research-swarm",
            title = "Material 3 Expressive 導入調査",
            createdAt = now - 2 * HOUR,
            updatedAt = now - 5 * MIN
        )
    )

    val messages = listOf(
        MessageItem(
            id = "msg-1",
            sessionId = "sess-ops-main",
            botId = "bot-yoroz-ops",
            role = MessageRole.USER,
            contentMarkdown = "最新の競合エージェント動向を調査して、共有用のHTMLレポートと改善タスクリストを作って。できたら古いキャッシュも削除して。",
            createdAt = now - 15 * MIN
        ),
        MessageItem(
            id = "msg-2",
            sessionId = "sess-ops-main",
            botId = "bot-yoroz-ops",
            role = MessageRole.ASSISTANT,
            contentMarkdown = """
                ## 週次競合エージェント分析レポートを作成しました

                隔離された **Cloud Sandbox** 内でWeb調査とドキュメント生成を完了しました。主なポイントは以下の通りです：

                - **ハイブリッド実行需要の拡大**: Self-Hosted Gateway（データ主権）と Cloud Sandbox（スマホ単体完結）の両立が最重要トレンド
                - **HITLガードレール**: シェル実行や外部送信前の差分プレビュー＋生体認証が標準要件化
                - **並列ワーカー**: 最大3並列のサブエージェントで調査時間を約62%短縮

                生成したレポートをインラインプレビューで確認できます。また、キャッシュ削除コマンドは **HIGHリスク操作** のため承認リクエストを発行しました。
            """.trimIndent(),
            toolTrace = listOf(
                ToolTraceEntry(
                    id = "tr-1",
                    toolName = "web_search",
                    summary = "自律型AIエージェント基盤 2026 比較調査",
                    commandOrArgs = """{"query": "autonomous agent mobile gateway sandbox 2026", "limit": 8}""",
                    outputSnippet = "8 sources indexed (OpenClaw, NuboBot, Material 3 Expressive)",
                    status = ToolTraceStatus.SUCCESS,
                    durationMs = 1420,
                    timestamp = now - 13 * MIN
                ),
                ToolTraceEntry(
                    id = "tr-2",
                    toolName = "sandbox_write_artifact",
                    summary = "weekly-agent-report.html を生成",
                    commandOrArgs = """{"path": "/sandbox/out/weekly-agent-report.html", "bytes": 4820}""",
                    outputSnippet = "Artifact packaged & SHA-256 verified",
                    status = ToolTraceStatus.SUCCESS,
                    durationMs = 640,
                    timestamp = now - 10 * MIN
                ),
                ToolTraceEntry(
                    id = "tr-3",
                    toolName = "sandbox_shell_exec",
                    summary = "古いビルドキャッシュ削除（HITL承認待ち）",
                    commandOrArgs = """{"cmd": "rm -rf /workspace/.cache/stale-artifacts/*"}""",
                    outputSnippet = "Paused by Gateway Policy Engine — awaiting user approval",
                    status = ToolTraceStatus.WAITING_APPROVAL,
                    durationMs = 120,
                    timestamp = now - 2 * MIN
                )
            ),
            attachments = listOf(
                ArtifactAttachment(
                    id = "art-html-1",
                    fileName = "weekly-agent-report.html",
                    mimeType = "text/html",
                    type = ArtifactType.HTML,
                    sizeBytes = 4820,
                    previewContent = """
                        <!DOCTYPE html>
                        <html lang="ja">
                        <head><meta charset="utf-8"><title>Yoroz 週次レポート</title>
                        <style>body{font-family:sans-serif;padding:24px;background:#f7f5f0;color:#142447}
                        .card{background:#fff;border-radius:16px;padding:20px;margin:12px 0;box-shadow:0 2px 10px rgba(20,36,71,.08)}
                        .badge{display:inline-block;background:#ff963e;color:#fff;padding:4px 10px;border-radius:999px;font-size:12px;font-weight:700}</style>
                        </head><body>
                        <span class="badge">Yoroz Autonomous Report</span>
                        <h1>2026年 週次エージェント動向レポート</h1>
                        <div class="card"><h3>1. ハイブリッド実行基盤</h3><p>Self-Hosted Gateway + Managed Cloud Sandbox の切替運用により、機密業務とモバイル即応性を両立。</p></div>
                        <div class="card"><h3>2. 推奨アクション</h3><ul><li>HITL生体認証ポリシーを全ボットで有効化</li><li>並列調査ワーカーを3スロットまで開放</li></ul></div>
                        </body></html>
                    """.trimIndent()
                ),
                ArtifactAttachment(
                    id = "art-md-1",
                    fileName = "action-items.md",
                    mimeType = "text/markdown",
                    type = ArtifactType.MARKDOWN,
                    sizeBytes = 1280,
                    previewContent = """
                        # 改善タスクリスト
                        - [x] Material 3 Expressive テーマ基盤（#20266E シード）適用
                        - [x] Yoroz Pup アニメーション状態遷移（idle / thinking / done）
                        - [ ] 古いビルドキャッシュのクリーンアップ承認
                        - [ ] 週次レポート自動送信トリガーの本番有効化
                    """.trimIndent()
                )
            ),
            createdAt = now - 9 * MIN
        ),
        MessageItem(
            id = "msg-home-1",
            sessionId = "sess-home-main",
            botId = "bot-home-gw",
            role = MessageRole.ASSISTANT,
            contentMarkdown = "おはようございます。自宅Gateway（Ollama `qwen3:32b-q4`）経由で今朝のGmail 14件とGoogleカレンダーを確認しました。\n\n- **10:30** 設計レビュー（資料リンクをMEMORY.mdへ保存済み）\n- **要対応メール**: クラウド利用明細PDF（2件）をローカルフォルダに分類しました。",
            createdAt = now - 28 * MIN
        ),
        MessageItem(
            id = "msg-swarm-1",
            sessionId = "sess-swarm-main",
            botId = "bot-research-swarm",
            role = MessageRole.ASSISTANT,
            contentMarkdown = "並列ワーカーを起動しました。Slot 1 で **Compose Material 3 1.5.0 Expressive API**、Slot 2 で **Navigation 3 Adaptive 2ペイン構成** を同時調査中です。完了次第、成果物をまとめて報告します。",
            createdAt = now - 5 * MIN
        )
    )

    val taskRuns = listOf(
        AgentTaskRun(
            runId = "run-ops-1",
            botId = "bot-yoroz-ops",
            parentSessionId = "sess-ops-main",
            title = "依存ライブラリ脆弱性チェック",
            workerSlot = 1,
            state = TaskRunState.RUNNING,
            progress = 0.68f,
            currentStep = "Gradle依存ツリーのCVE照合を実行中 (42/62)"
        ),
        AgentTaskRun(
            runId = "run-swarm-1",
            botId = "bot-research-swarm",
            parentSessionId = "sess-swarm-main",
            title = "Material 3 1.5.0 API互換性調査",
            workerSlot = 1,
            state = TaskRunState.RUNNING,
            progress = 0.74f,
            currentStep = "MotionScheme と ButtonGroup 仕様を抽出中"
        ),
        AgentTaskRun(
            runId = "run-swarm-2",
            botId = "bot-research-swarm",
            parentSessionId = "sess-swarm-main",
            title = "Navigation 3 適応レイアウト比較",
            workerSlot = 2,
            state = TaskRunState.RUNNING,
            progress = 0.42f,
            currentStep = "WideNavigationRail + 2ペイン実装例を集約中"
        )
    )

    val approvals = listOf(
        ToolApprovalRequest(
            approvalId = "apr-cache-clean",
            runId = "run-ops-cache",
            botId = "bot-yoroz-ops",
            botName = "Yoroz Ops",
            toolName = "sandbox_shell_exec",
            commandSummary = "古いビルドキャッシュ（1.8GB）を削除",
            argumentsJson = """{"command": "rm -rf /workspace/.cache/stale-artifacts/*", "sandbox": "yoroz-ops-c1", "dryRunDeletedCount": 47}""",
            riskLevel = RiskLevel.HIGH,
            diffPreview = """
                --- /workspace/.cache/stale-artifacts/ (47 files, 1.82 GB)
                +++ (deleted)
                - build-2026-11-18.tar.gz (612 MB)
                - gradle-transform-old/ (890 MB)
                - tmp-html-renders/ (318 MB)
            """.trimIndent(),
            expiresAt = now + 25 * MIN,
            createdAt = now - 2 * MIN
        )
    )

    val triggers = listOf(
        AutomationTrigger(
            triggerId = "trg-weekly-report",
            botId = "bot-yoroz-ops",
            name = "週次競合＆リリースレポート生成",
            triggerType = TriggerType.CRON,
            scheduleSpec = "毎週月曜 08:00 (0 8 * * 1)",
            promptTemplate = "過去7日間の主要AIエージェント動向とGitHubリリースを調査し、HTMLレポートを作成して要約を通知してください。",
            enabled = true,
            lastRunStatus = TriggerRunStatus.SUCCESS,
            lastRunAt = now - 14 * HOUR,
            estimatedCostLabel = "~4.8k tokens",
            linkedSessionId = "sess-ops-main"
        ),
        AutomationTrigger(
            triggerId = "trg-gmail-invoice",
            botId = "bot-home-gw",
            name = "Gmail 請求書・領収書の自動仕分け",
            triggerType = TriggerType.EMAIL,
            scheduleSpec = "Gmail新着: subject:(請求書 OR Invoice)",
            promptTemplate = "添付PDFの金額・支払期日を抽出し、日次メモリへ記録してください。外部転送は必ずHITL承認を要求すること。",
            enabled = true,
            lastRunStatus = TriggerRunStatus.PAUSED_WAITING_APPROVAL,
            lastRunAt = now - 3 * HOUR,
            estimatedCostLabel = "Local Ollama (¥0)",
            linkedSessionId = "sess-home-main"
        ),
        AutomationTrigger(
            triggerId = "trg-web-watch",
            botId = "bot-research-swarm",
            name = "AndroidX Compose リリース監視",
            triggerType = TriggerType.WEB_WATCH,
            scheduleSpec = "6時間ごと: developer.android.com/jetpack/androidx/releases/compose",
            promptTemplate = "Material 3 / Navigation 3 の更新差分を検出し、破壊的変更があれば速報を作成してください。",
            enabled = true,
            lastRunStatus = TriggerRunStatus.SUCCESS,
            lastRunAt = now - 6 * HOUR,
            estimatedCostLabel = "~1.9k tokens",
            linkedSessionId = "sess-swarm-main"
        )
    )

    val executionLogs = listOf(
        AutomationExecutionLog(
            logId = "log-1",
            triggerId = "trg-weekly-report",
            triggerName = "週次競合＆リリースレポート生成",
            botId = "bot-yoroz-ops",
            status = TriggerRunStatus.SUCCESS,
            summary = "HTMLレポート生成完了（成果物2件をチャットへ返却）",
            resourceEstimate = "4,620 tokens / Sandbox 38s",
            linkedSessionId = "sess-ops-main",
            executedAt = now - 14 * HOUR
        ),
        AutomationExecutionLog(
            logId = "log-2",
            triggerId = "trg-gmail-invoice",
            triggerName = "Gmail 請求書・領収書の自動仕分け",
            botId = "bot-home-gw",
            status = TriggerRunStatus.PAUSED_WAITING_APPROVAL,
            summary = "経理宛メール下書き送信前でHITL停止中",
            resourceEstimate = "Ollama Local / 12s",
            linkedSessionId = "sess-home-main",
            executedAt = now - 3 * HOUR
        ),
        AutomationExecutionLog(
            logId = "log-3",
            triggerId = "trg-web-watch",
            triggerName = "AndroidX Compose リリース監視",
            botId = "bot-research-swarm",
            status = TriggerRunStatus.SUCCESS,
            summary = "Compose Material 3 1.5.0 Stable 変更なしを確認",
            resourceEstimate = "1,740 tokens / Sandbox 14s",
            linkedSessionId = "sess-swarm-main",
            executedAt = now - 6 * HOUR
        )
    )

    val skills = listOf(
        SkillManifest(
            skillId = "skill-web",
            name = "Web Search & Reader",
            category = "リサーチ",
            description = "最新Web検索・ページ要約・引用URL抽出をサンドボックス内で実行",
            version = "2.4.0",
            authorSignature = "yoroz-official-ed25519:9a8c...41f2",
            signatureVerified = true,
            requiredPermissions = listOf(PermissionScope.READ_ONLY, PermissionScope.NETWORK_OUTBOUND),
            sandboxOnly = true,
            enabled = true,
            auditStatus = AuditStatus.VERIFIED
        ),
        SkillManifest(
            skillId = "skill-github",
            name = "GitHub Issues & PR",
            category = "開発連携",
            description = "リポジトリ検索、PR差分レビュー、Issue作成（マージはHITL必須）",
            version = "1.9.2",
            authorSignature = "yoroz-official-ed25519:5b1e...88a0",
            signatureVerified = true,
            requiredPermissions = listOf(PermissionScope.READ_ONLY, PermissionScope.WRITE_EXTERNAL),
            sandboxOnly = true,
            enabled = true,
            auditStatus = AuditStatus.VERIFIED
        ),
        SkillManifest(
            skillId = "skill-shell",
            name = "Sandbox Shell Runner",
            category = "実行環境",
            description = "隔離Linuxコンテナ内でのシェル・Python・ビルドコマンド実行",
            version = "3.1.0",
            authorSignature = "yoroz-official-ed25519:7c42...09d1",
            signatureVerified = true,
            requiredPermissions = listOf(PermissionScope.SHELL_EXEC, PermissionScope.FILESYSTEM_WRITE),
            sandboxOnly = true,
            enabled = true,
            auditStatus = AuditStatus.VERIFIED
        ),
        SkillManifest(
            skillId = "skill-gmail",
            name = "Gmail Connector",
            category = "Google Workspace",
            description = "受信トレイ検索・スレッド要約・下書き作成（外部送信はHITL必須）",
            version = "1.5.0",
            authorSignature = "yoroz-official-ed25519:3f90...22bc",
            signatureVerified = true,
            requiredPermissions = listOf(PermissionScope.READ_ONLY, PermissionScope.WRITE_EXTERNAL),
            sandboxOnly = true,
            enabled = true,
            auditStatus = AuditStatus.VERIFIED
        ),
        SkillManifest(
            skillId = "skill-calendar",
            name = "Google Calendar",
            category = "Google Workspace",
            description = "予定の空き時間照会・リマインダー調整・イベント作成",
            version = "1.4.1",
            authorSignature = "yoroz-official-ed25519:8d14...67ee",
            signatureVerified = true,
            requiredPermissions = listOf(PermissionScope.READ_ONLY, PermissionScope.WRITE_EXTERNAL),
            sandboxOnly = true,
            enabled = true,
            auditStatus = AuditStatus.VERIFIED
        ),
        SkillManifest(
            skillId = "skill-slack",
            name = "Slack / Discord Bridge",
            category = "コミュニケーション",
            description = "指定チャンネルの要約と完了レポートのWebhook投稿",
            version = "1.2.0",
            authorSignature = "yoroz-official-ed25519:2e01...ab19",
            signatureVerified = true,
            requiredPermissions = listOf(PermissionScope.READ_ONLY, PermissionScope.WRITE_EXTERNAL),
            sandboxOnly = true,
            enabled = true,
            auditStatus = AuditStatus.VERIFIED
        ),
        SkillManifest(
            skillId = "skill-mcp-docs",
            name = "MCP: Android & Cloud Docs",
            category = "MCPサーバー",
            description = "公式ドキュメントをRAG検索する読み取り専用MCPサーバー",
            version = "1.0.4",
            authorSignature = "mcp-registry-verified:4412...cd03",
            signatureVerified = true,
            requiredPermissions = listOf(PermissionScope.READ_ONLY),
            sandboxOnly = true,
            enabled = true,
            auditStatus = AuditStatus.VERIFIED,
            isMcpServer = true
        ),
        SkillManifest(
            skillId = "skill-mcp-fs",
            name = "MCP: Local Community Shell",
            category = "MCPサーバー",
            description = "サードパーティ製ファイル操作MCP（監査デモ用：未署名・ホスト権限注意）",
            version = "0.8.1-beta",
            authorSignature = "unsigned-community-build",
            signatureVerified = false,
            requiredPermissions = listOf(PermissionScope.FILESYSTEM_READ, PermissionScope.FILESYSTEM_WRITE, PermissionScope.SHELL_EXEC),
            sandboxOnly = false,
            enabled = true,
            auditStatus = AuditStatus.UNVERIFIED,
            isMcpServer = true
        )
    )

    val memories = listOf(
        MemoryEntry(
            memoryId = "mem-ops-lt-1",
            botId = "bot-yoroz-ops",
            scope = MemoryScope.LONG_TERM,
            title = "MEMORY.md — Yoroz プロジェクト方針",
            contentMarkdown = """
                ## アーキテクチャ規約
                - UIは **Jetpack Compose 1.13 + Material 3 1.5.0 Expressive** を採用（XML View禁止）
                - ブランドシードカラーは `#20266E`、アクセントに Yoroz Pup オレンジ `#FF963E`
                - 高リスク操作（ファイル削除・外部メール送信・本番デプロイ）は必ず HITL + 生体認証を要求する
                - 並列サブエージェントは最大3スロットまで
            """.trimIndent(),
            tags = listOf("architecture", "material3", "policy"),
            updatedAt = now - 2 * HOUR
        ),
        MemoryEntry(
            memoryId = "mem-ops-daily-1",
            botId = "bot-yoroz-ops",
            scope = MemoryScope.DAILY,
            title = "2026-12-29 日次作業ログ",
            contentMarkdown = """
                - 09:15 週次競合レポート（weekly-agent-report.html）を生成しチャットへ返却
                - 09:42 古いビルドキャッシュ 1.82GB を検出。安全ポリシーに従い削除前のHITL承認リクエストを作成
                - 10:05 依存ライブラリ脆弱性チェックをサブエージェント Slot 1 で開始
            """.trimIndent(),
            tags = listOf("daily", "report", "cache"),
            updatedAt = now - 10 * MIN
        ),
        MemoryEntry(
            memoryId = "mem-home-lt-1",
            botId = "bot-home-gw",
            scope = MemoryScope.LONG_TERM,
            title = "MEMORY.md — パーソナル設定と連絡ルール",
            contentMarkdown = """
                ## 秘匿データ保護ルール
                - 請求書・個人予定・契約書は自宅GatewayのローカルOllama（`qwen3:32b-q4`）のみで処理する
                - 外部クラウドAPIへ転送しないこと
                - 平日朝 08:30 に当日の予定と重要メールを3行で要約する
            """.trimIndent(),
            tags = listOf("privacy", "ollama", "routine"),
            updatedAt = now - 18 * HOUR
        ),
        MemoryEntry(
            memoryId = "mem-swarm-daily-1",
            botId = "bot-research-swarm",
            scope = MemoryScope.DAILY,
            title = "2026-12-29 並列調査メモ",
            contentMarkdown = """
                - Slot 1: `MaterialExpressiveTheme`, `ButtonGroup`, `SplitButton`, `ShortNavigationBar`, `WideNavigationRail`, `FloatingActionButtonMenu` は Compose Material 3 1.5.0 で安定版
                - Slot 2: `LoadingIndicator` と `MaterialShapes` は専用ラッパーComposableに隔離する方針を確認
            """.trimIndent(),
            tags = listOf("research", "compose", "navigation3"),
            updatedAt = now - 6 * MIN
        )
    )
}
