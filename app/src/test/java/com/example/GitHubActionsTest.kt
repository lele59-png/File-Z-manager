package com.example

import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.files.SafFileManager
import com.example.data.local.AppDatabase
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubArtifact
import com.example.data.remote.GitHubArtifactDownloader
import com.example.data.remote.GitHubArtifactsResponse
import com.example.data.remote.GitHubWorkflowRun
import com.example.data.remote.GitHubWorkflowRunsResponse
import com.example.data.repository.GitHubPushRepository
import com.example.utils.GitHubActionsNotifier
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.io.File
import java.io.FileOutputStream
import java.lang.reflect.Proxy
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitHubActionsTest {

    private lateinit var context: Context
    private lateinit var tempDir: File
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "actions_test_${System.nanoTime()}").apply { mkdirs() }
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun `repository fetches workflow runs and artifacts and detects completed success`() = runBlocking {
        val sampleRun = GitHubWorkflowRun(
            id = 9001L,
            name = "Build APK & Windows EXE",
            headBranch = "main",
            headSha = "1234567abcdef",
            event = "push",
            status = "completed",
            conclusion = "success",
            runNumber = 12
        )
        val failedRun = sampleRun.copy(id = 9002L, conclusion = "failure", runNumber = 11)
        val sampleArtifact = GitHubArtifact(
            id = 501L,
            name = "file-z-release-apk",
            sizeInBytes = 12_345_678L,
            expired = false,
            archiveDownloadUrl = "https://api.github.com/repos/octocat/demo/actions/artifacts/501/zip"
        )

        val fakeApi = Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "listWorkflowRuns" -> Response.success(
                    GitHubWorkflowRunsResponse(
                        totalCount = 2,
                        workflowRuns = listOf(sampleRun, failedRun)
                    )
                )
                "listRunArtifacts", "listRepoArtifacts" -> Response.success(
                    GitHubArtifactsResponse(
                        totalCount = 1,
                        artifacts = listOf(sampleArtifact)
                    )
                )
                else -> error("Unexpected API call: ${method.name}")
            }
        } as GitHubApiService

        val repo = GitHubPushRepository(fakeApi, SafFileManager(context), database.dao())

        val runsRes = repo.fetchWorkflowRuns("octocat", "demo")
        assertTrue(runsRes.isSuccess)
        val runs = runsRes.getOrThrow()
        assertEquals(2, runs.size)
        assertTrue(runs[0].isCompletedSuccess)
        assertFalse(runs[1].isCompletedSuccess)

        val artifactsRes = repo.fetchRunArtifacts("octocat", "demo", 9001L)
        assertTrue(artifactsRes.isSuccess)
        assertEquals("file-z-release-apk", artifactsRes.getOrThrow().first().name)
    }

    @Test
    fun `extractZipSafely unpacks apk and exe files and rejects zip slip traversal`() {
        val validZip = File(tempDir, "valid.zip")
        ZipOutputStream(FileOutputStream(validZip)).use { zos ->
            zos.putNextEntry(ZipEntry("app-debug.apk"))
            zos.write("FAKEAPK".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("windows/tool.exe"))
            zos.write("FAKEEXE".toByteArray())
            zos.closeEntry()
        }

        val outDir = File(tempDir, "extracted")
        val extracted = GitHubArtifactDownloader.extractZipSafely(validZip, outDir)
        assertEquals(2, extracted.size)
        assertTrue(extracted.any { it.name == "app-debug.apk" })
        assertTrue(extracted.any { it.name == "tool.exe" })
        assertEquals(
            "application/vnd.android.package-archive",
            GitHubArtifactDownloader.detectMimeType("app-debug.apk")
        )
        assertEquals(
            "application/octet-stream",
            GitHubArtifactDownloader.detectMimeType("tool.exe")
        )

        val maliciousZip = File(tempDir, "evil.zip")
        ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../escape.sh"))
            zos.write("echo bad".toByteArray())
            zos.closeEntry()
        }

        val zipSlipBlocked = runCatching {
            GitHubArtifactDownloader.extractZipSafely(maliciousZip, File(tempDir, "safe_out"))
        }.isFailure
        assertTrue(zipSlipBlocked)
    }

    @Test
    fun `notifier creates github actions notification channel`() {
        GitHubActionsNotifier.ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        assertNotNull(manager.getNotificationChannel(GitHubActionsNotifier.CHANNEL_ID))
    }
}
