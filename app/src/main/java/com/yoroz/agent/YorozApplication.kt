package com.yoroz.agent

import android.app.Application
import android.content.Context
import com.yoroz.agent.data.local.AppSettingsDataStore
import com.yoroz.agent.data.local.YorozDatabase
import com.yoroz.agent.data.remote.YorozRemoteClient
import com.yoroz.agent.data.repository.YorozRepositoryImpl
import com.yoroz.agent.data.security.KeystoreSecretVault
import com.yoroz.agent.data.security.SecretVault
import com.yoroz.agent.domain.repository.YorozRepository
import com.yoroz.agent.domain.usecase.ObserveAgentStreamUseCase
import com.yoroz.agent.domain.usecase.ResolveApprovalUseCase
import com.yoroz.agent.domain.usecase.RunSecurityAuditUseCase
import com.yoroz.agent.domain.usecase.SendPromptUseCase
import com.yoroz.agent.domain.usecase.SyncMemoryUseCase

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database: YorozDatabase by lazy { YorozDatabase.create(appContext) }
    val settingsDataStore: AppSettingsDataStore by lazy { AppSettingsDataStore(appContext) }
    val secretVault: SecretVault by lazy { KeystoreSecretVault(appContext) }
    val remoteClient: YorozRemoteClient by lazy { YorozRemoteClient() }

    val repository: YorozRepository by lazy {
        YorozRepositoryImpl(
            context = appContext,
            dao = database.yorozDao(),
            settingsDataStore = settingsDataStore,
            secretVault = secretVault,
            remoteClient = remoteClient
        )
    }

    val sendPromptUseCase: SendPromptUseCase by lazy { SendPromptUseCase(repository) }
    val observeAgentStreamUseCase: ObserveAgentStreamUseCase by lazy { ObserveAgentStreamUseCase(repository) }
    val resolveApprovalUseCase: ResolveApprovalUseCase by lazy { ResolveApprovalUseCase(repository) }
    val runSecurityAuditUseCase: RunSecurityAuditUseCase by lazy { RunSecurityAuditUseCase(repository) }
    val syncMemoryUseCase: SyncMemoryUseCase by lazy { SyncMemoryUseCase(repository) }
}

class YorozApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
