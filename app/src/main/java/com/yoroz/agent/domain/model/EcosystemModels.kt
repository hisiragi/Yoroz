package com.yoroz.agent.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class PermissionScope {
    READ_ONLY,
    WRITE_EXTERNAL,
    SHELL_EXEC,
    FILESYSTEM_READ,
    FILESYSTEM_WRITE,
    NETWORK_OUTBOUND
}

@Serializable
enum class AuditStatus {
    VERIFIED,
    WARNING,
    UNVERIFIED
}

@Serializable
data class SkillManifest(
    val skillId: String,
    val name: String,
    val category: String,
    val description: String,
    val version: String,
    val authorSignature: String,
    val signatureVerified: Boolean,
    val requiredPermissions: List<PermissionScope>,
    val sandboxOnly: Boolean = true,
    val enabled: Boolean = true,
    val auditStatus: AuditStatus = AuditStatus.VERIFIED,
    val isMcpServer: Boolean = false
)

@Serializable
enum class MemoryScope {
    LONG_TERM,
    DAILY
}

@Serializable
data class MemoryEntry(
    val memoryId: String,
    val botId: String,
    val scope: MemoryScope,
    val title: String,
    val contentMarkdown: String,
    val tags: List<String> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
enum class HarnessType {
    BUILTIN,
    ANTIGRAVITY,
    CODEX,
    CLAUDE_CODE
}

@Serializable
enum class AuthMode {
    OAUTH,
    API_KEY,
    NONE
}

@Serializable
data class HarnessAdapterConfig(
    val adapterId: String,
    val botId: String,
    val harnessType: HarnessType,
    val authMode: AuthMode,
    val workingDirectory: String,
    val fallbackProviderId: String? = null,
    val sandboxPolicy: String = "strict-container",
    val approvalPolicy: String = "hitl-high-medium"
)

@Serializable
enum class ApiProtocol {
    OPENAI_COMPAT,
    RESPONSES,
    ANTHROPIC_COMPAT,
    GEMINI_COMPAT
}

@Serializable
data class CustomApiProvider(
    val providerId: String,
    val displayName: String,
    val protocol: ApiProtocol,
    val baseUrl: String,
    val authHeaderKey: String = "Authorization",
    val authMode: AuthMode = AuthMode.API_KEY,
    val encryptedCredentialRef: String = "",
    val modelId: String,
    val maxContextTokens: Int = 128_000,
    val supportsTools: Boolean = true,
    val supportsVision: Boolean = true,
    val timeoutSeconds: Int = 60
)

@Serializable
enum class GatewayTransport {
    CLOUDFLARE_TUNNEL,
    TAILSCALE,
    DIRECT_TLS,
    LOCAL_LAN
}

@Serializable
data class GatewayEndpoint(
    val endpointId: String,
    val displayName: String,
    val baseUrl: String,
    val transport: GatewayTransport,
    val ownerSubject: String,
    val singleOwnerVerified: Boolean = true,
    val mtlsEnabled: Boolean = true,
    val lastHealthyAt: Long? = null,
    val isOnline: Boolean = true
)

@Serializable
enum class AuditSeverity {
    PASS,
    INFO,
    WARNING,
    CRITICAL
}

@Serializable
data class SecurityAuditFinding(
    val id: String,
    val title: String,
    val description: String,
    val severity: AuditSeverity,
    val remediation: String,
    val category: String
)

@Serializable
data class SecurityAuditReport(
    val score: Int,
    val generatedAt: Long = System.currentTimeMillis(),
    val findings: List<SecurityAuditFinding>
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class AppSettings(
    val useDynamicColor: Boolean = false, // Defaults to Yoroz brand #20266E palette; user can toggle Dynamic Color
    val useBrandSeedPalette: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val reducedMotion: Boolean = false,
    val requireBiometricForHighRisk: Boolean = true,
    val singleOwnerGatewayOnly: Boolean = true
)
