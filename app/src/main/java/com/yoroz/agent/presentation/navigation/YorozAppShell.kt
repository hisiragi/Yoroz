package com.yoroz.agent.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.yoroz.agent.presentation.screens.AgentChatScreen
import com.yoroz.agent.presentation.screens.AutomationScreen
import com.yoroz.agent.presentation.screens.BotHubScreen
import com.yoroz.agent.presentation.screens.HitlApprovalSheet
import com.yoroz.agent.presentation.screens.SettingsConsoleScreen
import com.yoroz.agent.presentation.screens.SkillsAndMemoryScreen
import com.yoroz.agent.presentation.state.YorozMainViewModel
import com.yoroz.agent.presentation.state.YorozUiEvent
import com.yoroz.agent.presentation.theme.YorozTheme
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/**
 * Navigation 3 type-safe destinations (Section 3.1 & Section 4.1).
 */
sealed interface YorozDestination : NavKey {
    @Serializable
    data object BotHub : YorozDestination

    @Serializable
    data class AgentChat(val botId: String) : YorozDestination

    @Serializable
    data object Automation : YorozDestination

    @Serializable
    data object SkillsMemory : YorozDestination

    @Serializable
    data object Settings : YorozDestination
}

private data class TopLevelTab(
    val route: YorozDestination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopLevelTabs = listOf(
    TopLevelTab(YorozDestination.BotHub, "ボット", Icons.Filled.SmartToy, Icons.Outlined.SmartToy),
    TopLevelTab(YorozDestination.Automation, "自動化", Icons.Filled.Schedule, Icons.Outlined.Schedule),
    TopLevelTab(YorozDestination.SkillsMemory, "スキル", Icons.Filled.Extension, Icons.Outlined.Extension),
    TopLevelTab(YorozDestination.Settings, "設定", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YorozAppShell(
    viewModel: YorozMainViewModel,
    initialOpenApproval: Boolean = false
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.bots.isEmpty()) {
        if (uiState.activeSessionId == null) uiState.selectedBotId?.let(viewModel::selectBot)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val backStack = rememberNavBackStack(YorozDestination.BotHub)
    var showApprovalSheet by remember { mutableStateOf(initialOpenApproval) }

    fun navigateTopLevel(dest: YorozDestination) {
        backStack.clear()
        backStack.add(dest)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is YorozUiEvent.ShowSnackbar -> {
                    coroutineScope.launch { snackbarHostState.showSnackbar(event.message) }
                }
                is YorozUiEvent.OpenChatForBot -> {
                    val current = backStack.lastOrNull()
                    if (current !is YorozDestination.AgentChat || current.botId != event.botId) {
                        backStack.add(YorozDestination.AgentChat(event.botId))
                    }
                }
                is YorozUiEvent.OpenAuditReport -> Unit
            }
        }
    }

    // Auto-surface HITL sheet whenever a newly created pending approval arrives during active chat
    val latestApprovalId = uiState.activeApproval?.approvalId
    var lastNotifiedApprovalId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(latestApprovalId) {
        if (latestApprovalId != null && latestApprovalId != lastNotifiedApprovalId) {
            showApprovalSheet = true
        }
        if (latestApprovalId != null) {
            lastNotifiedApprovalId = latestApprovalId
        }
    }

    YorozTheme(settings = uiState.settings) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedScreen = maxWidth >= 840.dp
            val currentRoute = backStack.lastOrNull() ?: YorozDestination.BotHub
            val showCompactBottomBar = !isExpandedScreen && currentRoute !is YorozDestination.AgentChat

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showCompactBottomBar) {
                        // Material 3 1.5.0 ShortNavigationBar for smartphones (Section 3.1 & 3.2)
                        ShortNavigationBar {
                            TopLevelTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                ShortNavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(tab.route) },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            pendingApprovalCount = if (tab.route == YorozDestination.BotHub) uiState.pendingApprovals.size else 0
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isExpandedScreen) {
                        // Material 3 1.5.0 WideNavigationRail for tablets/desktops (Section 3.1 & 3.2)
                        WideNavigationRail {
                            TopLevelTabs.forEach { tab ->
                                val selected = currentRoute == tab.route ||
                                    (tab.route == YorozDestination.BotHub && currentRoute is YorozDestination.AgentChat)
                                WideNavigationRailItem(
                                    railExpanded = false,
                                    selected = selected,
                                    onClick = { navigateTopLevel(tab.route) },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            pendingApprovalCount = if (tab.route == YorozDestination.BotHub) uiState.pendingApprovals.size else 0
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                        VerticalDivider()
                    }

                    // Navigation 3 NavDisplay with Adaptive 2-Pane support on wide screens
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        NavDisplay(
                            backStack = backStack,
                            onBack = {
                                if (backStack.size > 1) {
                                    backStack.removeAt(backStack.lastIndex)
                                }
                            },
                            entryProvider = entryProvider {
                                entry<YorozDestination.BotHub> {
                                    if (isExpandedScreen) {
                                        // Adaptive 2-pane List-Detail workspace on large screens
                                        Row(modifier = Modifier.fillMaxSize()) {
                                            BotHubScreen(
                                                uiState = uiState,
                                                onSelectBot = { botId -> viewModel.selectBot(botId) },
                                                onOpenApproval = { showApprovalSheet = true },
                                                onNavigateToSkills = { navigateTopLevel(YorozDestination.SkillsMemory) },
                                                onSettings = { navigateTopLevel(YorozDestination.Settings) },
                                                onCreateBot = viewModel::createBot,
                                                onQuickTask = { botId, prompt ->
                                                    viewModel.selectBot(botId)
                                                    viewModel.sendToBot(botId, prompt)
                                                },
                                                modifier = Modifier.width(380.dp).fillMaxHeight()
                                            )
                                            VerticalDivider()
                                            AgentChatScreen(
                                                uiState = uiState,
                                                showBackButton = false,
                                                onBack = {},
                                                onSendPrompt = viewModel::sendPrompt,
                                                onToggleWebSearch = viewModel::toggleBotWebSearch,
                                                onSwitchModel = viewModel::switchBotModel,
                                                onSpawnParallelTask = viewModel::spawnParallelSubAgent,
                                                onOpenApproval = { showApprovalSheet = true },
                                                modifier = Modifier.weight(1f).fillMaxHeight()
                                            )
                                        }
                                    } else {
                                        BotHubScreen(
                                            uiState = uiState,
                                            onSelectBot = { botId -> viewModel.openBotChat(botId) },
                                            onOpenApproval = { showApprovalSheet = true },
                                            onNavigateToSkills = { navigateTopLevel(YorozDestination.SkillsMemory) },
                                                onSettings = { navigateTopLevel(YorozDestination.Settings) },
                                            onCreateBot = viewModel::createBot,
                                            onQuickTask = { botId, prompt ->
                                                viewModel.openBotChat(botId)
                                                viewModel.sendToBot(botId, prompt)
                                            }
                                        )
                                    }
                                }

                                entry<YorozDestination.AgentChat> { key ->
                                    LaunchedEffect(key.botId) {
                                        viewModel.selectBot(key.botId)
                                    }
                                    AgentChatScreen(
                                        uiState = uiState,
                                        showBackButton = !isExpandedScreen,
                                        onBack = {
                                            if (backStack.size > 1) {
                                                backStack.removeAt(backStack.lastIndex)
                                            } else {
                                                navigateTopLevel(YorozDestination.BotHub)
                                            }
                                        },
                                        onSendPrompt = viewModel::sendPrompt,
                                        onToggleWebSearch = viewModel::toggleBotWebSearch,
                                        onSwitchModel = viewModel::switchBotModel,
                                        onSpawnParallelTask = viewModel::spawnParallelSubAgent,
                                        onOpenApproval = { showApprovalSheet = true }
                                    )
                                }

                                entry<YorozDestination.Automation> {
                                    AutomationScreen(
                                        uiState = uiState,
                                        onCreateTrigger = viewModel::createTrigger,
                                        onToggleTrigger = viewModel::toggleTrigger,
                                        onRunTriggerNow = viewModel::runTriggerNow,
                                        onDeleteTrigger = viewModel::deleteTrigger,
                                        onOpenBotChat = { botId ->
                                            if (isExpandedScreen) {
                                                viewModel.selectBot(botId)
                                                navigateTopLevel(YorozDestination.BotHub)
                                            } else {
                                                viewModel.openBotChat(botId)
                                            }
                                        }
                                    )
                                }

                                entry<YorozDestination.SkillsMemory> {
                                    SkillsAndMemoryScreen(
                                        uiState = uiState,
                                        onToggleSkill = viewModel::toggleSkill,
                                        onToggleSkillSandbox = viewModel::toggleSkillSandboxOnly,
                                        onRunSecurityAudit = viewModel::runSecurityAudit,
                                        onDismissAudit = viewModel::dismissAuditReport,
                                        onMemoryQueryChange = viewModel::setMemoryQuery,
                                        onMemoryScopeChange = viewModel::setMemoryScopeFilter,
                                        onMemoryBotFilterChange = viewModel::setMemoryBotFilter,
                                        onSaveMemory = viewModel::saveMemory,
                                        onDeleteMemory = viewModel::deleteMemory
                                    )
                                }

                                entry<YorozDestination.Settings> {
                                    SettingsConsoleScreen(
                                        uiState = uiState,
                                        hasStoredSecret = viewModel::hasStoredSecret,
                                        onSaveGateway = viewModel::saveGateway,
                                        onCheckGatewayHealth = viewModel::checkGatewayHealth,
                                        onUpdateHarness = viewModel::updateHarness,
                                        onSaveCustomProvider = viewModel::saveCustomProvider,
                                        loadModels = viewModel::loadModels,
                                        changeModel = viewModel::changeModel,
                                        onTestProvider = viewModel::testProviderConnection,
                                        onSetDynamicColor = viewModel::setDynamicColor,
                                        onSetThemeMode = viewModel::setThemeMode,
                                        onSetReducedMotion = viewModel::setReducedMotion,
                                        onSetBiometricRequired = viewModel::setBiometricRequired
                                    )
                                }
                            }
                        )
                    }
                }
            }

            // Global HITL Approval Bottom Sheet
            val pending = uiState.activeApproval
            if (showApprovalSheet && pending != null) {
                HitlApprovalSheet(
                    request = pending,
                    requireBiometricForHighRisk = uiState.settings.requireBiometricForHighRisk,
                    onDecision = { decision ->
                        showApprovalSheet = false
                        viewModel.resolveApproval(pending.approvalId, decision)
                    },
                    onBiometricError = { err ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(err) }
                    },
                    onDismiss = { showApprovalSheet = false }
                )
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: TopLevelTab,
    selected: Boolean,
    pendingApprovalCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (pendingApprovalCount > 0) {
        BadgedBox(badge = { Badge { Text(pendingApprovalCount.toString()) } }) {
            Icon(icon, contentDescription = tab.label)
        }
    } else {
        Icon(icon, contentDescription = tab.label)
    }
}
