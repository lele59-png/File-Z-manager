package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.CommitStyle
import com.example.data.ai.LlamaCppEngine
import com.example.data.files.StagedFile
import com.example.data.termux.TermuxEngine
import com.example.data.termux.TermuxUiState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiZeroAndTermuxTest {

    @Test
    fun `llama cpp catalog lists gguf models and builds concise commit`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = LlamaCppEngine(context)

        assertTrue(engine.catalogModels.size >= 8)
        assertTrue(engine.catalogModels.all { it.ggufFileName.endsWith(".gguf") })

        val staged = listOf(
            StagedFile(Uri.parse("file:///tmp/Main.kt"), "Main.kt", "src/Main.kt", "text/x-kotlin", 1200L),
            StagedFile(Uri.parse("file:///tmp/PushScreen.kt"), "PushScreen.kt", "src/PushScreen.kt", "text/x-kotlin", 4200L)
        )
        val commit = engine.buildLocalCommitSuggestion(
            stagedFiles = staged,
            repoName = "filez-manager",
            userNote = "add llama.cpp commit helper",
            style = CommitStyle.CONVENTIONAL
        )
        assertTrue(commit.startsWith("feat:"))
        assertTrue(commit.length <= 64)

        val cmd = engine.buildTermuxServerCommand(engine.catalogModels.first())
        assertTrue(cmd.contains("llama-server"))
        assertTrue(cmd.contains("--port 8080"))
    }

    @Test
    fun `termux engine initializes workspace and runs python script`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val llama = LlamaCppEngine(context)
        val termux = TermuxEngine(context, llama)

        termux.ensureStarterWorkspace()
        val files = termux.listWorkspaceFiles(termux.getHomeDir())
        assertTrue(files.any { it.name == "main.py" })
        assertTrue(files.any { it.name == "index.html" })

        val state = TermuxUiState(
            currentDirPath = termux.getHomeDir().absolutePath,
            promptPathLabel = "~",
            workspaceFiles = files
        )
        val outcome = termux.executeCommand(
            rawCommand = "python3 main.py",
            currentState = state,
            llamaEndpoint = "http://127.0.0.1:8080",
            stagedFiles = emptyList()
        )
        assertNotNull(outcome.runResult)
        assertTrue(outcome.appendedLines.any { it.text.contains("Termux x File Z") })

        val pkgOutcome = termux.executeCommand(
            rawCommand = "pkg install llama.cpp",
            currentState = state,
            llamaEndpoint = "http://127.0.0.1:8080",
            stagedFiles = emptyList()
        )
        assertEquals(true, pkgOutcome.installedPackages?.contains("llama.cpp"))
    }
}
