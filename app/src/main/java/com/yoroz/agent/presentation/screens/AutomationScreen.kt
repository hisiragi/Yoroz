package com.yoroz.agent.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Webhook
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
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
import com.yoroz.agent.domain.model.AutomationExecutionLog
import com.yoroz.agent.domain.model.AutomationTrigger
import com.yoroz.agent.domain.model.BotAgent
import com.yoroz.agent.domain.model.TriggerRunStatus
import com.yoroz.agent.domain.model.TriggerType
import com.yoroz.agent.presentation.state.YorozUiState

/**
 * Automation & Triggers Screen (Section 3.2).
 * Supports Cron & Event triggers (EMAIL / WEB_WATCH / WEBHOOK) with Material 3 TimePicker,
 * Expressive Chips, WorkManager scheduling, and execution logs linked to bot chat sessions.
 */
@Composable
fun AutomationScreen(
    uiState: YorozUiState,
    onCreateTrigger: (botId: String, name: String, type: TriggerType, scheduleSpec: String, promptTemplate: String) -> Unit,
    onToggleTrigger: (String, Boolean) -> Unit,
    onRunTriggerNow: (String) -> Unit,
    onDeleteTrigger: (String) -> Unit,
    onOpenBotChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "automation_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "自動化",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = if (uiState.bots.isEmpty()) "先にボットを作成してください" else "端末の省電力設定により実行時刻が前後します",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(enabled = uiState.bots.isNotEmpty(), onClick = { showCreateSheet = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("作成")
                }
            }
        }

        item(key = "triggers_title") {
            Text(
                text = "登録済みトリガー (${uiState.triggers.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(uiState.triggers, key = { it.triggerId }) { trigger ->
            val botName = uiState.bots.firstOrNull { it.id == trigger.botId }?.name ?: trigger.botId
            TriggerCard(
                trigger = trigger,
                botName = botName,
                onToggle = { onToggleTrigger(trigger.triggerId, it) },
                onRunNow = { onRunTriggerNow(trigger.triggerId) },
                onDelete = { onDeleteTrigger(trigger.triggerId) }
            )
        }

        item(key = "logs_title") {
            Text(
                text = "実行履歴 (${uiState.executionLogs.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        items(uiState.executionLogs, key = { it.logId }) { log ->
            val botName = uiState.bots.firstOrNull { it.id == log.botId }?.name ?: log.botId
            ExecutionLogCard(
                log = log,
                botName = botName,
                onOpenChat = { onOpenBotChat(log.botId) }
            )
        }
    }

    if (showCreateSheet && uiState.bots.isNotEmpty()) {
        CreateTriggerSheet(
            bots = uiState.bots,
            onDismiss = { showCreateSheet = false },
            onCreate = { botId, name, type, spec, prompt ->
                showCreateSheet = false
                onCreateTrigger(botId, name, type, spec, prompt)
            }
        )
    }
}

@Composable
private fun TriggerCard(
    trigger: AutomationTrigger,
    botName: String,
    onToggle: (Boolean) -> Unit,
    onRunNow: () -> Unit,
    onDelete: () -> Unit
) {
    val icon = when (trigger.triggerType) {
        TriggerType.CRON -> Icons.Outlined.Schedule
        TriggerType.EMAIL -> Icons.Outlined.Email
        TriggerType.WEB_WATCH -> Icons.Outlined.Public
        TriggerType.WEBHOOK -> Icons.Outlined.Webhook
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trigger.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "$botName • ${trigger.scheduleSpec}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = trigger.enabled, onCheckedChange = onToggle)
            }

            Text(
                text = trigger.promptTemplate,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TriggerStatusChip(status = trigger.lastRunStatus)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(
                        onClick = onRunNow,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("今すぐ実行", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "削除")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExecutionLogCard(
    log: AutomationExecutionLog,
    botName: String,
    onOpenChat: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.triggerName,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TriggerStatusChip(status = log.status)
            }
            Text(
                text = log.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$botName • ${log.resourceEstimate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onOpenChat,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Text("チャットへ", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
private fun TriggerStatusChip(status: TriggerRunStatus) {
    val (bg, fg, label) = when (status) {
        TriggerRunStatus.SUCCESS -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            "成功"
        )
        TriggerRunStatus.PAUSED_WAITING_APPROVAL -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            "承認待ち停止"
        )
        TriggerRunStatus.FAILED -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            "失敗"
        )
        TriggerRunStatus.IDLE -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "待機中"
        )
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = fg)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CreateTriggerSheet(
    bots: List<BotAgent>,
    onDismiss: () -> Unit,
    onCreate: (String, String, TriggerType, String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("毎朝のブリーフィング生成") }
    var selectedBotId by remember { mutableStateOf(bots.first().id) }
    var triggerType by remember { mutableStateOf(TriggerType.CRON) }
    var eventFilter by remember { mutableStateOf("毎日") }
    var promptTemplate by remember { mutableStateOf("") }
    val timePickerState = rememberTimePickerState(initialHour = 8, initialMinute = 0, is24Hour = true)
    var useCompactTimeInput by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "自律トリガーを作成",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("トリガー名") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("実行ボット", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                bots.forEach { bot ->
                    FilterChip(
                        selected = bot.id == selectedBotId,
                        onClick = { selectedBotId = bot.id },
                        label = { Text(bot.name) }
                    )
                }
            }
            Text("起動条件", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(TriggerType.CRON).forEach { type ->
                    val label = when (type) {
                        TriggerType.CRON -> "Cron定期"
                        TriggerType.EMAIL -> "Gmail新着"
                        TriggerType.WEB_WATCH -> "Web更新監視"
                        TriggerType.WEBHOOK -> "Webhook"
                    }
                    FilterChip(
                        selected = triggerType == type,
                        onClick = { triggerType = type },
                        label = { Text(label) }
                    )
                }
            }

            if (triggerType == TriggerType.CRON) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("実行時刻", style = MaterialTheme.typography.labelMedium)
                    FilterChip(
                        selected = !useCompactTimeInput,
                        onClick = { useCompactTimeInput = !useCompactTimeInput },
                        label = { Text(if (useCompactTimeInput) "ダイヤル表示" else "入力表示") }
                    )
                }
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (useCompactTimeInput) {
                        TimeInput(state = timePickerState)
                    } else {
                        TimePicker(state = timePickerState)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("毎日", "平日のみ", "毎週月曜").forEach { cadence ->
                        FilterChip(
                            selected = eventFilter == cadence,
                            onClick = { eventFilter = cadence },
                            label = { Text(cadence) }
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = eventFilter,
                    onValueChange = { eventFilter = it },
                    label = { Text("監視条件 / URL / クエリ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = promptTemplate,
                onValueChange = { promptTemplate = it },
                label = { Text("自律実行プロンプト") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                enabled = promptTemplate.isNotBlank() && name.isNotBlank(),
                onClick = {
                    val hh = timePickerState.hour.toString().padStart(2, '0')
                    val mm = timePickerState.minute.toString().padStart(2, '0')
                    val spec = if (triggerType == TriggerType.CRON) {
                        "$eventFilter $hh:$mm"
                    } else {
                        "${triggerType.name}: $eventFilter"
                    }
                    onCreate(selectedBotId, name, triggerType, spec, promptTemplate)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("スケジュールを保存")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
