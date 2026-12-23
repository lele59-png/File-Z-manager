package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.CommitStyle
import com.example.data.ai.LlamaCppEngine
import com.example.data.ai.LocalLlamaServer
import com.example.data.files.StagedFile
import com.example.data.termux.TermuxEngine
import com.example.data.termux.TermuxUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

        assertTrue(engine.catalogModels.size >= 10)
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

        val summary = engine.buildInApkServerSummary(engine.catalogModels.first(), "http://127.0.0.1:8080")
        assertTrue(summary.contains("http://127.0.0.1:8080"))
    }

    @Test
    fun `in-apk local llama server serves health wakes on demand and sleeps when idle`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = LlamaCppEngine(context)
        val server = LocalLlamaServer()

        try {
            val started = server.startHttpServer(preferredPort = 18080).getOrThrow()
            assertTrue(started.isServerRunning)

            val health = engine.checkServerHealth(started.endpointUrl)
            assertTrue(health.isOnline)
            assertTrue(health.isInApkServer)
            assertFalse(health.isModelLoaded)

            // Trigger short idle auto-sleep to verify RAM-saving shutdown
            server.configureIdleAutoSleep(enabled = true, timeoutSeconds = 1)
            server.scheduleIdleSleep(customDelayMs = 150L)

            var slept = false
            repeat(20) {
                if (!server.currentState.isServerRunning) {
                    slept = true
                    return@repeat
                }
                delay(50L)
            }
            assertTrue("Expected idle auto-sleep to stop local server", slept)
            assertTrue(server.currentState.autoSleepCount >= 1)

            // Verify on-demand wake brings server back online
            val woken = server.ensureRunningAndLoaded(preferredPort = 18080).getOrThrow()
            assertTrue(woken.isServerRunning)
            val healthAfterWake = engine.checkServerHealth(woken.endpointUrl)
            assertTrue(healthAfterWake.isOnline)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `termux engine initializes workspace runs python and reports in-apk llama server`() = runTest {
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
        assertTrue(outcome.appendedLines.any { it.text.contains("Proot-Distro") || it.text.contains("Ubuntu") })

        val pkgOutcome = termux.executeCommand(
            rawCommand = "pkg install llama.cpp",
            currentState = state,
            llamaEndpoint = "http://127.0.0.1:8080",
            stagedFiles = emptyList()
        )
        assertEquals(true, pkgOutcome.installedPackages?.contains("llama.cpp"))

        val standbyOutcome = termux.executeCommand(
            rawCommand = "llama-server",
            currentState = state,
            llamaEndpoint = "http://127.0.0.1:19999",
            stagedFiles = emptyList()
        )
        assertTrue(standbyOutcome.appendedLines.any { it.text.contains("jimat RAM", ignoreCase = true) })

        val distroOutcome = termux.executeCommand(
            rawCommand = "proot-distro install archlinux",
            currentState = state,
            llamaEndpoint = "http://127.0.0.1:8080",
            stagedFiles = emptyList()
        )
        val loginOutcome = termux.executeCommand(
            rawCommand = "proot-distro login archlinux",
            currentState = state.copy(installedDistros = distroOutcome.installedDistros ?: setOf("ubuntu", "archlinux")),
            llamaEndpoint = "http://127.0.0.1:8080",
            stagedFiles = emptyList()
        )
        assertEquals("archlinux", loginOutcome.activeDistro)
        assertTrue(loginOutcome.installedDistros?.contains("archlinux") == true)
    }
}
