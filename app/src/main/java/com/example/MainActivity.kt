package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.FileZApp
import com.example.ui.MainViewModel
import com.example.ui.theme.FileZManagerTheme
import com.example.utils.ApkInstallerHelper
import com.example.utils.GitHubActionsNotifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val deepLinkRepo = intent?.getStringExtra(GitHubActionsNotifier.EXTRA_OPEN_ACTIONS_REPO)
        val deepLinkRunId = intent?.getLongExtra(GitHubActionsNotifier.EXTRA_OPEN_ACTIONS_RUN_ID, -1L)
            ?.takeIf { it > 0L }
        val incomingApkUri = extractIncomingApkUri(intent)
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(deepLinkRepo, deepLinkRunId) {
                if (!deepLinkRepo.isNullOrBlank()) {
                    viewModel.handleActionsNotificationIntent(deepLinkRepo, deepLinkRunId)
                }
            }
            LaunchedEffect(incomingApkUri) {
                if (incomingApkUri != null) {
                    viewModel.openApkInstallerForUri(incomingApkUri)
                }
            }
            FileZManagerTheme(darkTheme = uiState.isDarkMode) {
                FileZApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val viewModel = ViewModelProvider(this)[MainViewModel::class.java]
        val repoFullName = intent.getStringExtra(GitHubActionsNotifier.EXTRA_OPEN_ACTIONS_REPO)
        val runId = intent.getLongExtra(GitHubActionsNotifier.EXTRA_OPEN_ACTIONS_RUN_ID, -1L)
            .takeIf { it > 0L }
        if (!repoFullName.isNullOrBlank()) {
            viewModel.handleActionsNotificationIntent(repoFullName, runId)
        }
        val apkUri = extractIncomingApkUri(intent)
        if (apkUri != null) {
            viewModel.openApkInstallerForUri(apkUri)
        }
    }

    private fun extractIncomingApkUri(intent: Intent?): Uri? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        if (intent.getBooleanExtra(ApkInstallerHelper.EXTRA_INTERNAL_INSTALL_LAUNCH, false)) {
            return null
        }
        val uri = intent.data ?: return null
        if (ApkInstallerHelper.isOwnFileProviderUri(this, uri)) {
            return null
        }
        val isApkMime = intent.type.equals(ApkInstallerHelper.APK_MIME_TYPE, ignoreCase = true)
        val isApkExt = uri.lastPathSegment?.let(ApkInstallerHelper::isApkFileName) == true
        return if (isApkMime || isApkExt) uri else null
    }
}
