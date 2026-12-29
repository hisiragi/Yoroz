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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GppGood
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yoroz.agent.domain.model.AuditSeverity
import com.yoroz.agent.domain.model.BotAgent
import com.yoroz.agent.domain.model.MemoryEntry
import com.yoroz.agent.domain.model.MemoryScope
import com.yoroz.agent.domain.model.SecurityAuditReport
import com.yoroz.agent.domain.model.SkillManifest
import com.yoroz.agent.presentation.components.YorozMarkdownText
import com.yoroz.agent.presentation.state.YorozUiState

/**
 * Skills, Tools & Long-Term Memory Screen (Section 3.2).
 * - One-tap Security Audit (Doctor / Audit) header action
 * - Segmented ButtonGroup switching between Skills/MCP and MEMORY.md / Daily Logs
 * - Skill toggle, sandboxOnly isolation guard, permission scope & signature badges
 * - Memory incremental full-text search, create, edit, and delete
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun SkillsAndMemoryScreen(
    uiState: YorozUiState,
    onToggleSkill: (String, Boolean) -> Unit,
    onToggleSkillSandbox: (String, Boolean) -> Unit,
    onRunSecurityAudit: () -> Unit,
    onDismissAudit: () -> Unit,
    onMemoryQueryChange: (String) -> Unit,
    onMemoryScopeChange: (MemoryScope?) -> Unit,
    onMemoryBotFilterChange: (String?) -> Unit,
    onSaveMemory: (botId: String, scope: MemoryScope, title: String, content: String, tags: List<String>, existingId: String?) -> Unit,
    onDeleteMemory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Skills & MCP, 1 = Memory
    var editingMemory by remember { mutableStateOf<MemoryEntry?>(null) }
    var showCreateMemoryDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "skills_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "スキル・MCP・長期メモリ",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "権限スコープ制御と MEMORY.md 管理",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(onClick = onRunSecurityAudit) {
                        Icon(Icons.Outlined.HealthAndSafety, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("監査 (Audit)")
                    }
                }

                // Material 3 1.5.0 ButtonGroup tab switcher
                ButtonGroup(
                    overflowIndicator = {},
                    modifier = Modifier.fillMaxWidth()
                ) {
                    toggleableItem(
                        checked = selectedTab == 0,
                        label = "スキル＆MCP (${uiState.skills.size})",
                        onCheckedChange = { if (it) selectedTab = 0 },
                        weight = 1f
                    )
                    toggleableItem(
                        checked = selectedTab == 1,
                        label = "長期メモリ (${uiState.memories.size})",
                        onCheckedChange = { if (it) selectedTab = 1 },
                        weight = 1f
                    )
                }
            }
        }

        if (selectedTab == 0) {
            items(uiState.skills, key = { it.skillId }) { skill ->
                SkillManifestCard(
                    skill = skill,
                    onToggleEnabled = { onToggleSkill(skill.skillId, it) },
                    onToggleSandboxOnly = { onToggleSkillSandbox(skill.skillId, it) }
                )
            }
        } else {
            item(key = "memory_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.memorySearchQuery,
                            onValueChange = onMemoryQueryChange,
                            placeholder = { Text("MEMORY.md・日次ログを全文検索...") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(enabled = uiState.bots.isNotEmpty(), onClick = { showCreateMemoryDialog = true }) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("追加")
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = uiState.memoryScopeFilter == null,
                            onClick = { onMemoryScopeChange(null) },
                            label = { Text("すべて") }
                        )
                        FilterChip(
                            selected = uiState.memoryScopeFilter == MemoryScope.LONG_TERM,
                            onClick = { onMemoryScopeChange(MemoryScope.LONG_TERM) },
                            label = { Text("MEMORY.md") }
                        )
                        FilterChip(
                            selected = uiState.memoryScopeFilter == MemoryScope.DAILY,
                            onClick = { onMemoryScopeChange(MemoryScope.DAILY) },
                            label = { Text("日次ログ") }
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = uiState.memoryBotFilter == null,
                            onClick = { onMemoryBotFilterChange(null) },
                            label = { Text("全ボット") }
                        )
                        uiState.bots.forEach { bot ->
                            FilterChip(
                                selected = uiState.memoryBotFilter == bot.id,
                                onClick = { onMemoryBotFilterChange(bot.id) },
                                label = { Text(bot.name) }
                            )
                        }
                    }
                }
            }

            items(uiState.memories, key = { it.memoryId }) { entry ->
                val botName = uiState.bots.firstOrNull { it.id == entry.botId }?.name ?: entry.botId
                MemoryEntryCard(
                    entry = entry,
                    botName = botName,
                    onEdit = { editingMemory = entry },
                    onDelete = { onDeleteMemory(entry.memoryId) }
                )
            }
        }
    }

    uiState.securityAuditReport?.let { report ->
        SecurityAuditDialog(
            report = report,
            onDismiss = onDismissAudit,
            onHardenAll = {
                uiState.skills.filter { !it.sandboxOnly }.forEach { onToggleSkillSandbox(it.skillId, true) }
                uiState.skills.filter { !it.signatureVerified && it.enabled }.forEach { onToggleSkill(it.skillId, false) }
                onRunSecurityAudit()
            }
        )
    }

    if (showCreateMemoryDialog && uiState.bots.isNotEmpty()) {
        MemoryEditorDialog(
            bots = uiState.bots,
            existing = null,
            onDismiss = { showCreateMemoryDialog = false },
            onSave = { botId, scope, title, content, tags ->
                showCreateMemoryDialog = false
                onSaveMemory(botId, scope, title, content, tags, null)
            }
        )
    }

    editingMemory?.let { current ->
        MemoryEditorDialog(
            bots = uiState.bots,
            existing = current,
            onDismiss = { editingMemory = null },
            onSave = { botId, scope, title, content, tags ->
                editingMemory = null
                onSaveMemory(botId, scope, title, content, tags, current.memoryId)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SkillManifestCard(
    skill: SkillManifest,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleSandboxOnly: (Boolean) -> Unit
) {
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
                    imageVector = if (skill.signatureVerified) Icons.Outlined.VerifiedUser else Icons.Outlined.GppMaybe,
                    contentDescription = null,
                    tint = if (skill.signatureVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = skill.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${skill.category} • v${skill.version} • ${if (skill.skillId == "export-md") "組み込み" else if (skill.signatureVerified) "署名検証済" else "未署名注意"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (skill.signatureVerified) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                    )
                }
                Switch(checked = skill.enabled, onCheckedChange = onToggleEnabled)
            }

            Text(
                text = skill.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                skill.requiredPermissions.forEach { perm ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = perm.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (skill.skillId != "export-md") Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = if (skill.sandboxOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (skill.sandboxOnly) "サンドボックス隔離 (sandboxOnly=true)" else "ホスト権限警告 (sandboxOnly=false)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (skill.sandboxOnly) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                    )
                }
                TextButton(onClick = { onToggleSandboxOnly(!skill.sandboxOnly) }) {
                    Text(if (skill.sandboxOnly) "設定済" else "隔離ON")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryEntryCard(
    entry: MemoryEntry,
    botName: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Memory,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "$botName • ${if (entry.scope == MemoryScope.LONG_TERM) "長期メモリ (MEMORY.md)" else "日次ログ"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = "編集")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "削除")
                }
            }

            YorozMarkdownText(markdown = entry.contentMarkdown)

            if (entry.tags.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    entry.tags.forEach { tag ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SecurityAuditDialog(
    report: SecurityAuditReport,
    onDismiss: () -> Unit,
    onHardenAll: () -> Unit
) {
    val hasIssues = report.findings.any { it.severity == AuditSeverity.CRITICAL || it.severity == AuditSeverity.WARNING }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("セキュリティ監査（Doctor）")
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (report.score >= 90) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.errorContainer
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${report.score} / 100",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                report.findings.forEach { finding ->
                    val bg = when (finding.severity) {
                        AuditSeverity.CRITICAL -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                        AuditSeverity.WARNING -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                        AuditSeverity.INFO -> MaterialTheme.colorScheme.surfaceContainerHigh
                        AuditSeverity.PASS -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    }
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (finding.severity == AuditSeverity.PASS) Icons.Outlined.GppGood else Icons.Outlined.GppMaybe,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = finding.title,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Text(finding.description, style = MaterialTheme.typography.bodySmall)
                            if (finding.severity != AuditSeverity.PASS) {
                                Text(
                                    text = "修正ガイド: ${finding.remediation}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (hasIssues) {
                Button(onClick = onHardenAll) {
                    Text("一括ハードニング")
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("OK")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("閉じる") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryEditorDialog(
    bots: List<BotAgent>,
    existing: MemoryEntry?,
    onDismiss: () -> Unit,
    onSave: (String, MemoryScope, String, String, List<String>) -> Unit
) {
    var selectedBotId by remember { mutableStateOf(existing?.botId ?: bots.first().id) }
    var scope by remember { mutableStateOf(existing?.scope ?: MemoryScope.LONG_TERM) }
    var title by remember { mutableStateOf(existing?.title ?: "MEMORY.md — 新規メモ") }
    var content by remember { mutableStateOf(existing?.contentMarkdown ?: "") }
    var tagsText by remember { mutableStateOf(existing?.tags?.joinToString(", ") ?: "policy, context") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "メモリを追加" else "メモリを編集") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    bots.forEach { bot ->
                        FilterChip(
                            selected = bot.id == selectedBotId,
                            onClick = { selectedBotId = bot.id },
                            label = { Text(bot.name) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = scope == MemoryScope.LONG_TERM,
                        onClick = { scope = MemoryScope.LONG_TERM },
                        label = { Text("MEMORY.md") }
                    )
                    FilterChip(
                        selected = scope == MemoryScope.DAILY,
                        onClick = { scope = MemoryScope.DAILY },
                        label = { Text("日次ログ") }
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("タイトル") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("本文 (Markdown)") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text("タグ（カンマ区切り）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && content.isNotBlank(),
                onClick = {
                    val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(selectedBotId, scope, title, content, tags)
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
}
