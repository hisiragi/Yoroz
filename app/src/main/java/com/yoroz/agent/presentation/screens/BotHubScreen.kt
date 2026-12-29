package com.yoroz.agent.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yoroz.agent.domain.model.BotAgent
import com.yoroz.agent.domain.model.BotStatus
import com.yoroz.agent.domain.model.CustomApiProvider
import com.yoroz.agent.domain.model.ExecutionMode
import com.yoroz.agent.domain.model.GatewayEndpoint
import com.yoroz.agent.domain.model.HarnessType
import com.yoroz.agent.domain.model.TaskRunState
import com.yoroz.agent.presentation.components.YorozBrandLogo
import com.yoroz.agent.presentation.components.YorozPupAvatar
import com.yoroz.agent.presentation.components.toPupState
import com.yoroz.agent.presentation.state.YorozUiState
import com.yoroz.agent.presentation.theme.LocalReducedMotion

/**
 * Bot Hub Screen (Section 3.2).
 * Displays bot roster with status badges, Gateway/Sandbox tags, active worker summary,
 * pending HITL banner, and Material 3 1.5.0 FloatingActionButtonMenu.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BotHubScreen(
    uiState: YorozUiState,
    onSelectBot: (String) -> Unit,
    onOpenApproval: () -> Unit,
    onSettings: () -> Unit,
    onNavigateToSkills: () -> Unit,
    onCreateBot: (
        name: String,
        roleSubtitle: String,
        personaPrompt: String,
        executionMode: ExecutionMode,
        provider: CustomApiProvider,
        harnessType: HarnessType,
        gatewayEndpointId: String?
    ) -> Unit,
    onQuickTask: (botId: String, prompt: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    var fabExpanded by remember { mutableStateOf(false) }
    var showCreateBotDialog by remember { mutableStateOf(false) }
    var showQuickTaskDialog by remember { mutableStateOf(false) }

    val runningWorkerCount = uiState.allTaskRuns.count { it.state == TaskRunState.RUNNING }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        YorozBrandLogo(
                            height = 30.dp,
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(onClick = onSettings) { Text("接続設定") }
                    }
                    if (uiState.bots.isNotEmpty()) {
                        Text("ボット", style = MaterialTheme.typography.headlineLarge)
                        Text("${uiState.bots.size} 件　・　実行中 $runningWorkerCount / 3",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (uiState.bots.isEmpty()) {
                item {
                    val needsModel = uiState.customProviders.isEmpty()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 42.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        YorozPupAvatar(state = BotStatus.IDLE.toPupState(), size = 92.dp, reducedMotion = reducedMotion)
                        Text(if (needsModel) "モデルを接続" else "最初のボットを作成",
                            style = MaterialTheme.typography.headlineMedium)
                        Text(if (needsModel) "設定で API の URL、モデル名、必要に応じてキーを登録してください。"
                             else "モデルと役割を選ぶと、専用のチャットが開きます。",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = { if (needsModel) onSettings() else showCreateBotDialog = true }) {
                            Text(if (needsModel) "API を設定する" else "ボットを作成")
                        }
                    }
                }
            }

            if (uiState.pendingApprovals.isNotEmpty()) {
                item(key = "hitl_banner") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenApproval),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "HITL承認待ち (${uiState.pendingApprovals.size}件)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = uiState.pendingApprovals.first().commandSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "確認",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            items(uiState.bots, key = { it.id }) { bot ->
                val isSelected = bot.id == uiState.selectedBotId
                BotHubCard(
                    bot = bot,
                    isSelected = isSelected,
                    reducedMotion = reducedMotion,
                    onClick = { onSelectBot(bot.id) }
                )
            }
        }

        // Material 3 1.5.0 FloatingActionButtonMenu (Section 3.2)
        FloatingActionButtonMenu(
            expanded = fabExpanded,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 12.dp),
            button = {
                ToggleFloatingActionButton(
                    checked = fabExpanded,
                    onCheckedChange = { fabExpanded = it }
                ) {
                    Icon(
                        imageVector = if (fabExpanded) Icons.Outlined.Close else Icons.Outlined.Add,
                        contentDescription = if (fabExpanded) "メニューを閉じる" else "クイックアクションを開く"
                    )
                }
            }
        ) {
            FloatingActionButtonMenuItem(
                onClick = {
                    fabExpanded = false
                    if (uiState.customProviders.isEmpty()) onSettings() else showCreateBotDialog = true
                },
                icon = { Icon(Icons.Outlined.SmartToy, contentDescription = null) },
                text = { Text("新規ボット作成") }
            )
            FloatingActionButtonMenuItem(
                onClick = {
                    fabExpanded = false
                    if (uiState.customProviders.isEmpty()) onSettings() else if (uiState.bots.isEmpty()) showCreateBotDialog = true else showQuickTaskDialog = true
                },
                icon = { Icon(Icons.Outlined.Bolt, contentDescription = null) },
                text = { Text("クイックタスク指示") }
            )
            FloatingActionButtonMenuItem(
                onClick = {
                    fabExpanded = false
                    onNavigateToSkills()
                },
                icon = { Icon(Icons.Outlined.Extension, contentDescription = null) },
                text = { Text("スキル追加") }
            )
        }
    }

    if (showCreateBotDialog && uiState.customProviders.isNotEmpty()) {
        CreateBotDialog(
            providers = uiState.customProviders,
            gateways = uiState.gateways,
            onDismiss = { showCreateBotDialog = false },
            onCreate = { name, role, prompt, mode, prov, harness, gwId ->
                showCreateBotDialog = false
                onCreateBot(name, role, prompt, mode, prov, harness, gwId)
            }
        )
    }

    if (showQuickTaskDialog && uiState.bots.isNotEmpty()) {
        QuickTaskDialog(
            bots = uiState.bots,
            defaultBotId = uiState.selectedBotId ?: uiState.bots.first().id,
            onDismiss = { showQuickTaskDialog = false },
            onSend = { botId, prompt ->
                showQuickTaskDialog = false
                onQuickTask(botId, prompt)
            }
        )
    }
}

@Composable
private fun BotHubCard(
    bot: BotAgent,
    isSelected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit
) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
        .background(if (isSelected) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface)
        .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        YorozPupAvatar(state = bot.status.toPupState(), size = 44.dp, reducedMotion = reducedMotion)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(bot.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                BotStatusPill(bot.status)
            }
            Text(bot.lastTaskSummary.ifBlank { bot.roleSubtitle }, maxLines = 2,
                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            Text("${bot.executionMode.label()}  ·  ${bot.modelConfig.modelId}",
                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

internal fun ExecutionMode.label() = when (this) {
    ExecutionMode.DIRECT -> "API 直接接続"
    ExecutionMode.GATEWAY -> "Gateway"
    ExecutionMode.SANDBOX -> "Cloud Sandbox"
}

@Composable
fun BotStatusPill(status: BotStatus) {
    val (bg, fg, label) = when (status) {
        BotStatus.IDLE -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "待機中"
        )
        BotStatus.RUNNING -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            "実行中"
        )
        BotStatus.WAITING_APPROVAL -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            "承認待ち"
        )
        BotStatus.DONE -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            "完了"
        )
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg
        )
    }
}

@Composable
private fun CreateBotDialog(
    providers: List<CustomApiProvider>,
    gateways: List<GatewayEndpoint>,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, ExecutionMode, CustomApiProvider, HarnessType, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(ExecutionMode.DIRECT) }
    var selectedProvider by remember { mutableStateOf(providers.first()) }
    var gatewayId by remember { mutableStateOf(gateways.firstOrNull()?.endpointId) }
    var selectedHarness by remember { mutableStateOf(HarnessType.BUILTIN) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新規ボットを作成") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ボット名") },
                    placeholder = { Text("例: DevOps Guard") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("役割・肩書") },
                    placeholder = { Text("例: PRレビュー＆自動デプロイ担当") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("モデル")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    providers.forEach { provider ->
                        FilterChip(selected = selectedProvider == provider, onClick = { selectedProvider = provider },
                            label = { Text("${provider.displayName} · ${provider.modelId}") })
                    }
                }
                Text("このボットの直近の会話と長期メモも接続先へ送信します。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("実行環境")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExecutionMode.entries.forEach { target ->
                        FilterChip(selected = mode == target, onClick = { mode = target },
                            label = { Text(target.label()) })
                    }
                }
                if (mode != ExecutionMode.DIRECT) {
                    Text(if (gateways.isEmpty()) "設定から Gateway を登録してください" else "接続先（認証とモデルの設定はサーバー側）")
                    gateways.forEach { gw ->
                        FilterChip(selected = gatewayId == gw.endpointId, onClick = { gatewayId = gw.endpointId },
                            label = { Text(gw.displayName) })
                    }
                    Text("同梱の Gateway では Gateway と BUILTIN を選択してください。ほかの構成には対応サーバーが必要です。",
                        style = MaterialTheme.typography.bodySmall)
                    Text("ランタイム")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HarnessType.entries.forEach { h ->
                            FilterChip(selected = selectedHarness == h, onClick = { selectedHarness = h },
                                label = { Text(h.name.replace('_', ' ')) })
                        }
                    }
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("システムプロンプト") },
                    placeholder = { Text("口調や自律判断のルールを入力...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && (mode == ExecutionMode.DIRECT || gatewayId != null),
                onClick = {
                    onCreate(
                        name,
                        role,
                        prompt,
                        mode,
                        selectedProvider,
                        if (mode == ExecutionMode.DIRECT) HarnessType.BUILTIN else selectedHarness,
                        if (mode == ExecutionMode.DIRECT) null else gatewayId
                    )
                }
            ) {
                Text("作成")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
}

@Composable
private fun QuickTaskDialog(
    bots: List<BotAgent>,
    defaultBotId: String,
    onDismiss: () -> Unit,
    onSend: (String, String) -> Unit
) {
    var selectedBotId by remember { mutableStateOf(defaultBotId) }
    var prompt by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("クイックタスク指示") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("送信先ボット", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    bots.forEach { bot ->
                        FilterChip(
                            selected = bot.id == selectedBotId,
                            onClick = { selectedBotId = bot.id },
                            label = { Text(bot.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("タスク内容") },
                    placeholder = { Text("例: 最新のAndroid 16変更点をHTMLレポートにまとめて") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = prompt.isNotBlank(),
                onClick = { onSend(selectedBotId, prompt) }
            ) {
                Text("実行")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
}
