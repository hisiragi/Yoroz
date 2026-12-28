package com.yoroz.agent

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yoroz.agent.presentation.navigation.YorozAppShell
import com.yoroz.agent.presentation.state.YorozMainViewModel

/**
 * Single-Activity Compose-first entry point extending FragmentActivity to support
 * AndroidX BiometricPrompt for HIGH-risk HITL approvals, Edge-to-Edge rendering,
 * Predictive Back, and yoroz://approval deep links.
 */
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val openApprovalFromDeepLink = intent?.data?.let { uri ->
            uri.scheme == "yoroz" && uri.host == "approval"
        } ?: false

        val app = application as YorozApplication
        setContent {
            val mainViewModel: YorozMainViewModel = viewModel(
                factory = YorozMainViewModel.factory(app.container)
            )
            YorozAppShell(
                viewModel = mainViewModel,
                initialOpenApproval = openApprovalFromDeepLink
            )
        }
    }
}
