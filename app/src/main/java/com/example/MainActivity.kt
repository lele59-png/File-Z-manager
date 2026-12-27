package com.example

import android.content.Intent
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
import com.example.utils.GitHubActionsNotifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val deepLinkRepo = intent?.getStringExtra(GitHubActionsNotifier.EXTRA_OPEN_ACTIONS_REPO)
        val deepLinkRunId = intent?.getLongExtra(GitHubActionsNotifier.EXTRA_OPEN_ACTIONS_RUN_ID, -1L)
            ?.takeIf { it > 0L }
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(deepLinkRepo, deepLinkRunId) {
                if (!deepLinkRepo.isNullOrBlank()) {
                    viewModel.handleActionsNotificationIntent(deepLinkRepo, deepLinkRunId)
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
        val repoFullName = intent.getStringExtra(GitHubActionsNotifier.EXTRA_OPEN_ACTIONS_REPO)
        val runId = intent.getLongExtra(GitHubActionsNotifier.EXTRA_OPEN_ACTIONS_RUN_ID, -1L)
            .takeIf { it > 0L }
        if (!repoFullName.isNullOrBlank()) {
            val viewModel = ViewModelProvider(this)[MainViewModel::class.java]
            viewModel.handleActionsNotificationIntent(repoFullName, runId)
        }
    }
}
