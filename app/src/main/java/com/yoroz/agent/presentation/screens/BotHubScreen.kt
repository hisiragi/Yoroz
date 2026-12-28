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
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "並列稼働 $runningWorkerCount/3",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Text(
                        text = "自律型AIエージェントをスマホから安全に指揮",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

            item(key = "section_label") {
                Text(
                    text = "ボット一覧 (${uiState.bots.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(uiState.bots, key = { it.id }) { bot ->
                val harness = uiState.harnesses.firstOrNull { it.botId == bot.id }
                val isSelected = bot.id == uiState.selectedBotId
                BotHubCard(
                    bot = bot,
                    harnessLabel = harness?.harnessType?.name ?: "BUILTIN",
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
                    showCreateBotDialog = true
                },
                icon = { Icon(Icons.Outlined.SmartToy, contentDescription = null) },
                text = { Text("新規ボット作成") }
            )
            FloatingActionButtonMenuItem(
                onClick = {
                    fabExpanded = false
                    showQuickTaskDialog = true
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
    harnessLabel: String,
    isSelected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = containerColor,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = if (isSelected) 3.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        YorozPupAvatar(
                            state = bot.status.toPupState(),
                            size = 44.dp,
                            reducedMotion = reducedMotion
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bot.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = bot.roleSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BotStatusPill(status = bot.status)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val envIcon = if (bot.executionMode == ExecutionMode.GATEWAY) {
                    Icons.Outlined.Dns
                } else {
                    Icons.Outlined.CloudQueue
                }
                val envLabel = if (bot.executionMode == ExecutionMode.GATEWAY) {
                    "Self-Hosted Gateway"
                } else {
                    "Cloud Sandbox"
                }
                TagPill(icon = envIcon, text = envLabel)
                TagPill(icon = Icons.Outlined.AutoAwesome, text = "${bot.modelConfig.modelId} • $harnessLabel")
            }

            if (bot.lastTaskSummary.isNotBlank()) {
                Text(
                    text = bot.lastTaskSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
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
private fun TagPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
    var mode by remember { mutableStateOf(ExecutionMode.SANDBOX) }
    var selectedProvider by remember { mutableStateOf(providers.first()) }
    var selectedHarness by remember { mutableStateOf(HarnessType.ANTIGRAVITY) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新規ボットを作成") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                Text("実行環境", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == ExecutionMode.SANDBOX,
                        onClick = { mode = ExecutionMode.SANDBOX },
                        label = { Text("Cloud Sandbox") }
                    )
                    FilterChip(
                        selected = mode == ExecutionMode.GATEWAY,
                        onClick = { mode = ExecutionMode.GATEWAY },
                        label = { Text("Self-Hosted Gateway") }
                    )
                }
                Text("エージェントハーネス", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(HarnessType.BUILTIN, HarnessType.ANTIGRAVITY, HarnessType.CODEX, HarnessType.CLAUDE_CODE).forEach { h ->
                        FilterChip(
                            selected = selectedHarness == h,
                            onClick = { selectedHarness = h },
                            label = { Text(h.name.take(6)) }
                        )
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
                onClick = {
                    onCreate(
                        name,
                        role,
                        prompt,
                        mode,
                        selectedProvider,
                        selectedHarness,
                        gateways.firstOrNull()?.endpointId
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("送信先ボット", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    bots.take(3).forEach { bot ->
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
