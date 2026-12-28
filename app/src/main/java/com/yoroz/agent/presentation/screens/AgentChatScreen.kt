package com.yoroz.agent.presentation.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yoroz.agent.domain.model.AgentTaskRun
import com.yoroz.agent.domain.model.ArtifactAttachment
import com.yoroz.agent.domain.model.CustomApiProvider
import com.yoroz.agent.domain.model.ExecutionMode
import com.yoroz.agent.domain.model.MessageItem
import com.yoroz.agent.domain.model.MessageRole
import com.yoroz.agent.domain.model.TaskRunState
import com.yoroz.agent.presentation.components.ArtifactCardItem
import com.yoroz.agent.presentation.components.ArtifactPreviewDialog
import com.yoroz.agent.presentation.components.ToolTraceTimelineCard
import com.yoroz.agent.presentation.components.YorozLoadingIndicator
import com.yoroz.agent.presentation.components.YorozMarkdownText
import com.yoroz.agent.presentation.components.YorozPupAvatar
import com.yoroz.agent.presentation.components.toPupState
import com.yoroz.agent.presentation.state.YorozUiState
import com.yoroz.agent.presentation.theme.LocalReducedMotion

/**
 * Agent Chat & Live Workspace Screen (Section 3.2).
 * Features:
 * - Tappable Top Bar opening Sandbox Terminal / Tool Trace Console
 * - Collapsible 3-slot parallel sub-agent status card with LinearWavyProgressIndicator
 * - Streaming Markdown + Tool Trace timeline + inline Artifact preview/share cards
 * - HorizontalFloatingToolbar (Model switcher, Web Search toggle, Parallel Worker spawn, HITL alert)
 * - Connected input bar with attachment, voice stub, and send action
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AgentChatScreen(
    uiState: YorozUiState,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSendPrompt: (String, List<String>) -> Unit,
    onToggleWebSearch: (String) -> Unit,
    onSwitchModel: (String, CustomApiProvider) -> Unit,
    onSpawnParallelTask: (title: String, instructions: String) -> Unit,
    onOpenApproval: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bot = uiState.selectedBot
    if (bot == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("ボットを選択してください", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }

    val reducedMotion = LocalReducedMotion.current
    var inputText by remember { mutableStateOf("") }
    var attachedFiles by remember { mutableStateOf(emptyList<String>()) }
    var parallelCardExpanded by remember { mutableStateOf(true) }
    var showConsoleSheet by remember { mutableStateOf(false) }
    var showModelMenu by remember { mutableStateOf(false) }
    var showSpawnDialog by remember { mutableStateOf(false) }
    var previewArtifact by remember { mutableStateOf<ArtifactAttachment?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    val activeRuns = uiState.activeTaskRuns.filter {
        it.state == TaskRunState.RUNNING || it.state == TaskRunState.QUEUED || it.state == TaskRunState.WAITING_APPROVAL
    }
    val botApprovals = uiState.pendingApprovals.filter { it.botId == bot.id }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Top workspace header — tap to open Sandbox Terminal / Tool Trace Console
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showConsoleSheet = true }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "戻る")
                    }
                }
                YorozPupAvatar(
                    state = bot.status.toPupState(),
                    size = 42.dp,
                    reducedMotion = reducedMotion
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = bot.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(8.dp))
                        BotStatusPill(status = bot.status)
                    }
                    val envLabel = if (bot.executionMode == ExecutionMode.GATEWAY) "Gateway接続" else "Cloud Sandbox稼働"
                    Text(
                        text = "${bot.modelConfig.modelId} • $envLabel（タップでコンソール）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { showConsoleSheet = true }) {
                    Icon(Icons.Outlined.Terminal, contentDescription = "実行コンソールを開く")
                }
            }
        }

        // Collapsible Parallel Sub-Agent Status Bar (max 3 slots) with LinearWavyProgressIndicator
        if (activeRuns.isNotEmpty()) {
            ParallelSubAgentsCard(
                runs = activeRuns,
                expanded = parallelCardExpanded,
                onToggleExpanded = { parallelCardExpanded = !parallelCardExpanded },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        // Chat & Artifact Timeline
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(uiState.messages, key = { it.id }) { msg ->
                ChatMessageBubble(
                    message = msg,
                    onPreviewArtifact = { previewArtifact = it }
                )
            }
        }

        // Material 3 1.5.0 HorizontalFloatingToolbar (Section 3.2)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            HorizontalFloatingToolbar(
                expanded = true
            ) {
                Box {
                    TextButton(onClick = { showModelMenu = true }) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = bot.modelConfig.modelId.take(14),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                    DropdownMenu(
                        expanded = showModelMenu,
                        onDismissRequest = { showModelMenu = false }
                    ) {
                        uiState.customProviders.forEach { provider ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(provider.modelId, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            provider.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = {
                                    showModelMenu = false
                                    onSwitchModel(bot.id, provider)
                                }
                            )
                        }
                    }
                }

                FilledTonalIconToggleButton(
                    checked = bot.modelConfig.webSearchEnabled,
                    onCheckedChange = { onToggleWebSearch(bot.id) }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = "Web検索切替"
                    )
                }

                IconButton(onClick = { showSpawnDialog = true }) {
                    Icon(
                        imageVector = Icons.Outlined.AccountTree,
                        contentDescription = "並列サブエージェントを起動"
                    )
                }

                if (botApprovals.isNotEmpty() || uiState.pendingApprovals.isNotEmpty()) {
                    FilledIconButton(onClick = onOpenApproval) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = "HITL承認シートを開く"
                        )
                    }
                }
            }
        }

        // Connected Input Area (Attach + Voice + TextField + Send)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                if (attachedFiles.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        attachedFiles.forEach { fileName ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "📎 $fileName",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            val nextIdx = attachedFiles.size + 1
                            attachedFiles = attachedFiles + "spec-note-$nextIdx.md"
                        }
                    ) {
                        Icon(Icons.Outlined.AttachFile, contentDescription = "ファイル添付")
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("指示を入力（例: レポート作成 / キャッシュ削除）") },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (inputText.isBlank()) {
                                inputText = "最新の進捗レポートをHTMLで生成してまとめて"
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = "音声テンプレート入力")
                    }
                    FilledIconButton(
                        enabled = inputText.isNotBlank(),
                        onClick = {
                            val text = inputText.trim()
                            val files = attachedFiles
                            inputText = ""
                            attachedFiles = emptyList()
                            onSendPrompt(text, files)
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "送信")
                    }
                }
            }
        }
    }

    if (showConsoleSheet) {
        SandboxConsoleSheet(
            botName = bot.name,
            mode = bot.executionMode,
            messages = uiState.messages,
            taskRuns = uiState.activeTaskRuns,
            onDismiss = { showConsoleSheet = false }
        )
    }

    if (showSpawnDialog) {
        SpawnSubAgentDialog(
            activeSlotCount = activeRuns.size,
            onDismiss = { showSpawnDialog = false },
            onSpawn = { title, instructions ->
                showSpawnDialog = false
                onSpawnParallelTask(title, instructions)
            }
        )
    }

    previewArtifact?.let { artifact ->
        ArtifactPreviewDialog(
            artifact = artifact,
            onDismiss = { previewArtifact = null }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ParallelSubAgentsCard(
    runs: List<AgentTaskRun>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.AccountTree,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "並列サブエージェント稼働中 (${runs.size}/3スロット)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    runs.forEach { run ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Slot ${run.workerSlot}: ${run.title}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${(run.progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearWavyProgressIndicator(
                                progress = { run.progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = run.currentStep,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: MessageItem,
    onPreviewArtifact: (ArtifactAttachment) -> Unit
) {
    val isUser = message.role == MessageRole.USER
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp
            ),
            tonalElevation = if (isUser) 0.dp else 1.dp,
            modifier = Modifier.fillMaxWidth(if (isUser) 0.86f else 0.96f)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (message.toolTrace.isNotEmpty()) {
                    ToolTraceTimelineCard(traces = message.toolTrace)
                }

                YorozMarkdownText(markdown = message.contentMarkdown)

                if (message.isStreaming) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        YorozLoadingIndicator(size = 22.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ストリーミング受信中...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (message.attachments.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        message.attachments.forEach { artifact ->
                            ArtifactCardItem(
                                artifact = artifact,
                                onPreview = { onPreviewArtifact(artifact) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SandboxConsoleSheet(
    botName: String,
    mode: ExecutionMode,
    messages: List<MessageItem>,
    taskRuns: List<AgentTaskRun>,
    onDismiss: () -> Unit
) {
    val allTraces = remember(messages) { messages.flatMap { it.toolTrace }.reversed() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "実行コンソール — $botName",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "モード: ${mode.name} • 履歴トレース ${allTraces.size}件 • ワーカー履歴 ${taskRuns.size}件",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (allTraces.isEmpty()) {
                        Text(
                            text = "$ sandbox ready — waiting for tool execution...",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                        )
                    } else {
                        allTraces.take(8).forEach { tr ->
                            Text(
                                text = "$ ${tr.toolName} (${tr.durationMs}ms) -> ${tr.status.name}\n  ${tr.summary}\n  ${tr.outputSnippet}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpawnSubAgentDialog(
    activeSlotCount: Int,
    onDismiss: () -> Unit,
    onSpawn: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("市場トレンド深掘り調査") }
    var instructions by remember { mutableStateOf("主要ソースを比較し、Markdownレポートを生成してください。") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("並列サブエージェント起動 ($activeSlotCount/3)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "専用セッションの隔離サンドボックスで並列実行し、完了時に成果物をチャットへ返却します。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("タスク名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("委譲する詳細指示") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && activeSlotCount < 3,
                onClick = { onSpawn(title, instructions) }
            ) {
                Text("バックグラウンド起動")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
}
