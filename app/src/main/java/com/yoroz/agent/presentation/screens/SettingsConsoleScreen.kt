package com.yoroz.agent.presentation.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.yoroz.agent.domain.model.ApiProtocol
import com.yoroz.agent.domain.model.AuthMode
import com.yoroz.agent.domain.model.CustomApiProvider
import com.yoroz.agent.domain.model.GatewayEndpoint
import com.yoroz.agent.domain.model.GatewayTransport
import com.yoroz.agent.domain.model.HarnessAdapterConfig
import com.yoroz.agent.domain.model.HarnessType
import com.yoroz.agent.domain.model.ThemeMode
import com.yoroz.agent.presentation.components.YorozPupAvatar
import com.yoroz.agent.presentation.components.YorozPupState
import com.yoroz.agent.presentation.state.YorozUiState
import com.yoroz.agent.presentation.theme.YorozStandardMotionScope

/**
 * Settings & Gateway Console Screen (Section 3.2 & Section 4.3).
 * - Self-Hosted Gateway registration (QR pairing payload / Cloudflare Tunnel / Tailscale) + health check
 * - External Agent Harnesses (Google Antigravity / OpenAI Codex / Claude Code / Built-in)
 * - Custom API Providers (OpenAI / Anthropic / Gemini compat) with Android Keystore secret vault + live connection test
 * - Appearance & Accessibility (Dynamic Color, #20266E brand palette, Dark theme, Reduced Motion, High-Risk Biometric Guard)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsConsoleScreen(
    uiState: YorozUiState,
    hasStoredSecret: (String) -> Boolean,
    onSaveGateway: (name: String, url: String, transport: GatewayTransport, owner: String, token: String) -> Unit,
    onCheckGatewayHealth: (GatewayEndpoint) -> Unit,
    onUpdateHarness: (HarnessAdapterConfig) -> Unit,
    onSaveCustomProvider: (
        displayName: String,
        protocol: ApiProtocol,
        baseUrl: String,
        authHeaderKey: String,
        modelId: String,
        supportsTools: Boolean,
        rawApiKey: String
    ) -> Unit,
    loadModels: suspend (CustomApiProvider) -> List<String>,
    changeModel: (CustomApiProvider, String, ApiProtocol) -> Unit,
    onTestProvider: (CustomApiProvider) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetBiometricRequired: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var editing by remember { mutableStateOf<CustomApiProvider?>(null) }
    var showAddGatewayDialog by remember { mutableStateOf(false) }
    var showAddProviderDialog by remember { mutableStateOf(false) }

    YorozStandardMotionScope {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "settings_header") {
                Column {
                    Text(
                        text = "設定",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "接続先と外観を管理",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 3. Custom API Providers & Keystore Vault (Section 4.3B)
            item(key = "provider_section") {
                SectionHeader(
                    icon = Icons.Outlined.Api,
                    title = "モデルと API",
                    actionLabel = "API追加",
                    onAction = { showAddProviderDialog = true }
                )
            }

            items(uiState.customProviders, key = { it.providerId }) { provider ->
                val keyStored = provider.encryptedCredentialRef.isNotBlank() && hasStoredSecret(provider.encryptedCredentialRef)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(18.dp),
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
                            Text(provider.displayName, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (keyStored || provider.authMode == AuthMode.NONE) Icons.Outlined.CheckCircle else Icons.Outlined.Key,
                                    contentDescription = null,
                                    tint = if (keyStored || provider.authMode == AuthMode.NONE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = when {
                                        provider.authMode == AuthMode.NONE -> "認証なし"
                                        keyStored -> "Keystore保護済"
                                        else -> "キー未設定"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Text(
                            text = "${provider.protocol.name} • ${provider.modelId} • ${provider.baseUrl}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { editing = provider }) { Text("モデルを変更") }
                            FilledTonalButton(
                                enabled = !uiState.isTestingConnection,
                                onClick = { onTestProvider(provider) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("接続テスト", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // 4. Appearance & Accessibility Settings (Material 3 Expressive + Reduced Motion)
            // 1. Self-Hosted Gateway Section
            item(key = "gw_section") {
                SectionHeader(
                    icon = Icons.Outlined.Dns,
                    title = "Gateway",
                    actionLabel = "追加",
                    onAction = { showAddGatewayDialog = true }
                )
            }

            items(uiState.gateways, key = { it.endpointId }) { gw ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(18.dp),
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
                            Text(gw.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = if (gw.isOnline) "● Online" else "○ Offline",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (gw.isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                        Text(
                            text = gw.baseUrl,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${gw.transport.name} • ${if (gw.mtlsEnabled) "mTLS有効" else "TLS"} • ${gw.ownerSubject}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                enabled = !uiState.isTestingConnection,
                                onClick = { onCheckGatewayHealth(gw) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("ヘルス確認", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // 2. Agent Harnesses Section (Section 4.3A)
            item(key = "harness_section") {
                SectionHeader(
                    icon = Icons.Outlined.Terminal,
                    title = "実行ランタイム",
                    actionLabel = null,
                    onAction = null
                )
            }

            items(uiState.harnesses.filter { h -> uiState.bots.any { it.id == h.botId && it.gatewayEndpointId != null } }, key = { it.adapterId }) { harness ->
                val botName = uiState.bots.firstOrNull { it.id == harness.botId }?.name ?: harness.botId
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(botName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = "Auth: ${harness.authMode.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HarnessType.entries.forEach { type ->
                                val label = when (type) {
                                    HarnessType.BUILTIN -> "組み込み"
                                    HarnessType.ANTIGRAVITY -> "Antigravity"
                                    HarnessType.CODEX -> "Codex"
                                    HarnessType.CLAUDE_CODE -> "Claude Code"
                                }
                                FilterChip(
                                    selected = harness.harnessType == type,
                                    onClick = { onUpdateHarness(harness.copy(harnessType = type)) },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Text(
                            text = "Workdir: ${harness.workingDirectory} • ポリシー: ${harness.approvalPolicy}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "appearance_section") {
                SectionHeader(
                    icon = Icons.Outlined.Palette,
                    title = "外観とセキュリティ",
                    actionLabel = null,
                    onAction = null
                )
            }

            item(key = "appearance_card") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SettingsSwitchRow(
                            title = "壁紙の色を使う",
                            subtitle = "オフにすると Yoroz のネイビーが基調になります",
                            checked = uiState.settings.useDynamicColor,
                            onCheckedChange = onSetDynamicColor
                        )
                        HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("テーマモード", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    ThemeMode.SYSTEM to "システム追従",
                                    ThemeMode.LIGHT to "ライト",
                                    ThemeMode.DARK to "ダーク"
                                ).forEach { (mode, label) ->
                                    FilterChip(
                                        selected = uiState.settings.themeMode == mode,
                                        onClick = { onSetThemeMode(mode) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("視覚負荷軽減（Reduced Motion）", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "マスコットの動きを止め、画面の動きを抑えます",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            YorozPupAvatar(
                                state = YorozPupState.THINKING,
                                size = 36.dp,
                                reducedMotion = uiState.settings.reducedMotion
                            )
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = uiState.settings.reducedMotion,
                                onCheckedChange = onSetReducedMotion
                            )
                        }
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("高リスク操作は端末認証が必須", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "生体認証または画面ロックで本人確認を行います",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = true, enabled = false,
                                onCheckedChange = null
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddGatewayDialog) {
        AddGatewayDialog(
            onDismiss = { showAddGatewayDialog = false },
            onSave = { name, url, transport, owner, token ->
                showAddGatewayDialog = false
                onSaveGateway(name, url, transport, owner, token)
            }
        )
    }

    editing?.let { provider ->
        ModelPicker(provider, loadModels, onDismiss = { editing = null }) { id, protocol ->
            changeModel(provider, id, protocol)
            editing = null
        }
    }

    if (showAddProviderDialog) {
        AddCustomProviderDialog(
            onDismiss = { showAddProviderDialog = false },
            onSave = { name, protocol, url, header, model, tools, key ->
                showAddProviderDialog = false
                onSaveCustomProvider(name, protocol, url, header, model, tools, key)
            }
        )
    }
}

@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
        if (actionLabel != null && onAction != null) {
            FilledTonalButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddGatewayDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, GatewayTransport, String, String) -> Unit
) {
    var displayName by remember { mutableStateOf("自宅Gateway Node") }
    var baseUrl by remember { mutableStateOf("") }
    var transport by remember { mutableStateOf(GatewayTransport.CLOUDFLARE_TUNNEL) }
    var owner by remember { mutableStateOf("owner@yoroz.local") }
    var token by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Dns, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Gateway を登録")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("表示名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("HTTPS Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GatewayTransport.entries.forEach { t ->
                        FilterChip(
                            selected = transport == t,
                            onClick = { transport = t },
                            label = { Text(t.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = owner,
                    onValueChange = { owner = it },
                    label = { Text("単一オーナーID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("ペアリングトークン（Keystore暗号化保存）") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = baseUrl.startsWith("https://") && token.isNotBlank(),
                onClick = { onSave(displayName, baseUrl, transport, owner, token) }
            ) {
                Text("登録")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCustomProviderDialog(
    onDismiss: () -> Unit,
    onSave: (String, ApiProtocol, String, String, String, Boolean, String) -> Unit
) {
    var displayName by remember { mutableStateOf("OpenAI") }
    var protocol by remember { mutableStateOf(ApiProtocol.OPENAI_COMPAT) }
    var baseUrl by remember { mutableStateOf("https://api.openai.com/v1") }
    var authHeader by remember { mutableStateOf("Authorization") }
    var modelId by remember { mutableStateOf("") }
    var supportsTools by remember { mutableStateOf(true) }
    var apiKey by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("カスタムAPIプロバイダを追加") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("プロバイダ名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("プロトコル種別", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ApiProtocol.entries.forEach { p ->
                        FilterChip(
                            selected = protocol == p,
                            onClick = {
                                if (protocol != p) {
                                    apiKey = ""
                                    modelId = ""
                                    displayName = p.name.removeSuffix("_COMPAT")
                                    baseUrl = when (p) {
                                        ApiProtocol.OPENAI_COMPAT, ApiProtocol.RESPONSES -> "https://api.openai.com/v1"
                                        ApiProtocol.ANTHROPIC_COMPAT -> "https://api.anthropic.com/v1"
                                        ApiProtocol.GEMINI_COMPAT -> "https://generativelanguage.googleapis.com/v1beta"
                                    }
                                }
                                protocol = p
                                authHeader = when (p) {
                                    ApiProtocol.OPENAI_COMPAT, ApiProtocol.RESPONSES -> "Authorization"
                                    ApiProtocol.ANTHROPIC_COMPAT -> "x-api-key"
                                    ApiProtocol.GEMINI_COMPAT -> "x-goog-api-key"
                                }
                            },
                            label = { Text(p.name.removeSuffix("_COMPAT")) }
                        )
                    }
                }
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it; apiKey = "" },
                    label = { Text("Base URL（HTTPS）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = authHeader,
                    onValueChange = { authHeader = it },
                    label = { Text("認証ヘッダー名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text("モデルID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("APIキー（Android Keystoreで暗号化）") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tool Calling 対応", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = supportsTools, onCheckedChange = { supportsTools = it })
                }
                Spacer(Modifier.height(4.dp))
            }
        },
        confirmButton = {
            Button(
                enabled = baseUrl.startsWith("https://") && modelId.isNotBlank(),
                onClick = { onSave(displayName, protocol, baseUrl, authHeader, modelId, supportsTools, apiKey) }
            ) {
                Text("暗号化保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
}

@Composable
private fun ModelPicker(
    provider: CustomApiProvider,
    loadModels: suspend (CustomApiProvider) -> List<String>,
    onDismiss: () -> Unit,
    onSave: (String, ApiProtocol) -> Unit
) {
    var model by remember { mutableStateOf(provider.modelId) }
    var protocol by remember { mutableStateOf(provider.protocol) }
    var ids by remember { mutableStateOf(emptyList<String>()) }
    var status by remember { mutableStateOf("") }
    val compatible = protocol == ApiProtocol.OPENAI_COMPAT || protocol == ApiProtocol.RESPONSES
    androidx.compose.runtime.LaunchedEffect(compatible) {
        if (compatible) {
            status = "モデル一覧を取得中…"
            try {
                ids = loadModels(provider)
                status = if (ids.isEmpty()) "一覧は空です。ID を入力してください。" else "サーバーのモデル（${ids.size} 件）"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                status = if (e is IllegalStateException) e.message.orEmpty() else "一覧を取得できません。ID を手入力してください。"
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("モデルを変更") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(provider.baseUrl, style = MaterialTheme.typography.bodySmall)
                Text("この設定を使う全ボットに反映されます。", style = MaterialTheme.typography.bodySmall)
                ApiProtocol.entries.forEach { option ->
                    val path = when (option) {
                        ApiProtocol.OPENAI_COMPAT -> "OpenAI  /chat/completions"
                        ApiProtocol.RESPONSES -> "Responses  /responses"
                        ApiProtocol.ANTHROPIC_COMPAT -> "Anthropic  /messages"
                        ApiProtocol.GEMINI_COMPAT -> "Gemini  :generateContent"
                    }
                    FilterChip(selected = protocol == option, onClick = { protocol = option }, label = { Text(path) })
                }
                OutlinedTextField(value = model, onValueChange = { model = it }, singleLine = true,
                    label = { Text("モデル ID") }, modifier = Modifier.fillMaxWidth())
                if (compatible) {
                    Text(status, style = MaterialTheme.typography.bodySmall)
                    ids.forEach { id ->
                        FilterChip(selected = model == id, onClick = { model = id }, label = { Text(id) })
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = model.isNotBlank(), onClick = { onSave(model, protocol) }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } }
    )
}
