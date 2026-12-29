package com.yoroz.agent.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yoroz.agent.domain.model.ApprovalDecision
import com.yoroz.agent.domain.model.RiskLevel
import com.yoroz.agent.domain.model.ToolApprovalRequest
import com.yoroz.agent.presentation.components.BiometricGuard
import com.yoroz.agent.presentation.components.YorozPupAvatar
import com.yoroz.agent.presentation.components.YorozPupState
import com.yoroz.agent.presentation.theme.LocalReducedMotion
import com.yoroz.agent.presentation.theme.YorozStandardMotionScope

/**
 * HITL Approval Bottom Sheet (Section 3.2).
 * Applies MotionScheme.standard(), SplitButtonLayout for Approve Once / Approve Session,
 * diff preview, risk badge, and BiometricPrompt confirmation for HIGH-risk operations.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HitlApprovalSheet(
    request: ToolApprovalRequest,
    requireBiometricForHighRisk: Boolean,
    onDecision: (ApprovalDecision) -> Unit,
    onBiometricError: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val reducedMotion = LocalReducedMotion.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var splitMenuExpanded by remember { mutableStateOf(false) }

    fun confirmWithOptionalBiometric(decision: ApprovalDecision) {
        if (request.riskLevel == RiskLevel.HIGH && decision != ApprovalDecision.DENIED) {
            BiometricGuard.requestHighRiskConfirmation(
                context = context,
                title = "Yoroz 高リスク操作の承認",
                subtitle = "${request.botName}: ${request.commandSummary}",
                onAuthorized = { onDecision(decision) },
                onDenied = onBiometricError
            )
        } else {
            onDecision(decision)
        }
    }

    YorozStandardMotionScope {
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        YorozPupAvatar(
                            state = YorozPupState.THINKING,
                            size = 44.dp,
                            reducedMotion = reducedMotion
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "実行承認リクエスト（HITL）",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "ボット: ${request.botName} • ツール: ${request.toolName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    RiskBadge(level = request.riskLevel)
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "実行内容",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = request.commandSummary,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "引数 (JSON)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = request.argumentsJson,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "影響範囲・差分プレビュー",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = request.diffPreview,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (request.riskLevel == RiskLevel.HIGH) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "HIGHリスク操作のため、許可時に端末の生体認証（BiometricPrompt）を要求します。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onDecision(ApprovalDecision.DENIED) },
                        modifier = Modifier.weight(0.9f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Block,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("拒否")
                    }

                    if (request.riskLevel == RiskLevel.HIGH) {
                        androidx.compose.material3.Button(
                            onClick = { confirmWithOptionalBiometric(ApprovalDecision.APPROVED_ONCE) },
                            modifier = Modifier.weight(1.4f)
                        ) { Text("今回のみ許可") }
                    } else Box(modifier = Modifier.weight(1.4f)) {
                        SplitButtonLayout(
                            leadingButton = {
                                SplitButtonDefaults.LeadingButton(
                                    onClick = { confirmWithOptionalBiometric(ApprovalDecision.APPROVED_ONCE) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("1回のみ許可")
                                }
                            },
                            trailingButton = {
                                SplitButtonDefaults.TrailingButton(
                                    checked = splitMenuExpanded,
                                    onCheckedChange = { splitMenuExpanded = it }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.KeyboardArrowDown,
                                        contentDescription = "他の許可オプション",
                                        modifier = Modifier.size(SplitButtonDefaults.TrailingIconSize)
                                    )
                                }
                            }
                        )
                        DropdownMenu(
                            expanded = splitMenuExpanded,
                            onDismissRequest = { splitMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("1回のみ許可（推奨）") },
                                leadingIcon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null) },
                                onClick = {
                                    splitMenuExpanded = false
                                    confirmWithOptionalBiometric(ApprovalDecision.APPROVED_ONCE)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("このセッション中ずっと許可") },
                                leadingIcon = { Icon(Icons.Outlined.Shield, contentDescription = null) },
                                onClick = {
                                    splitMenuExpanded = false
                                    confirmWithOptionalBiometric(ApprovalDecision.APPROVED_SESSION)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RiskBadge(level: RiskLevel) {
    val (bg, fg, label) = when (level) {
        RiskLevel.HIGH -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            "HIGH RISK"
        )
        RiskLevel.MEDIUM -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            "MEDIUM"
        )
        RiskLevel.LOW -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            "LOW"
        )
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg
        )
    }
}
