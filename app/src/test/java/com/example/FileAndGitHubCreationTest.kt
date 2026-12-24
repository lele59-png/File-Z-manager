package com.example

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.files.LocalStorageManager
import com.example.data.files.SafFileManager
import com.example.data.files.StagedFile
import com.example.data.local.AppDatabase
import com.example.data.local.PushHistoryEntity
import com.example.data.remote.CreateBlobResponse
import com.example.data.remote.CreateCommitResponse
import com.example.data.remote.CreateTreeRequest
import com.example.data.remote.CreateTreeResponse
import com.example.data.remote.GitCommitObject
import com.example.data.remote.GitCommitSummary
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubRepo
import com.example.data.remote.GitRefObject
import com.example.data.remote.GitRefResponse
import com.example.data.remote.GitShaRef
import com.example.data.remote.PutContentRequest
import com.example.data.remote.PutContentResponse
import com.example.data.remote.RepoOwner
import com.example.data.repository.GitHubPushRepository
import com.example.data.repository.PushRequestConfig
import com.example.ui.screens.RemoteCodePreviewDialog
import com.example.ui.theme.FileZManagerTheme
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.io.File
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FileAndGitHubCreationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var tempRoot: File
    private lateinit var localManager: LocalStorageManager
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempRoot = File(context.cacheDir, "filez_test_${System.nanoTime()}").apply { mkdirs() }
        localManager = LocalStorageManager(context)
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
        tempRoot.deleteRecursively()
    }

    @Test
    fun `local storage creates single and nested folders and files while rejecting traversal`() = runBlocking {
        // Single folder
        val singleFolderRes = localManager.createFolder(tempRoot, "docs")
        assertTrue(singleFolderRes.isSuccess)
        assertTrue(File(tempRoot, "docs").isDirectory)

        // Nested folder
        val nestedFolderRes = localManager.createFolder(tempRoot, "src/utils/helpers")
        assertTrue(nestedFolderRes.isSuccess)
        assertTrue(File(tempRoot, "src/utils/helpers").isDirectory)

        // Nested file creation auto-creates parent directories and writes UTF-8 content
        val nestedFileRes = localManager.createFile(tempRoot, "app/kotlin/Main.kt", "fun main() = println(\"Hello\")")
        assertTrue(nestedFileRes.isSuccess)
        val createdFile = File(tempRoot, "app/kotlin/Main.kt")
        assertTrue(createdFile.isFile)
        assertEquals("fun main() = println(\"Hello\")", createdFile.readText())

        // Traversal rejection
        val traversalFolderRes = localManager.createFolder(tempRoot, "../escape")
        assertTrue(traversalFolderRes.isFailure)

        val traversalFileRes = localManager.createFile(tempRoot, "a/../evil.txt", "nope")
        assertTrue(traversalFileRes.isFailure)
    }

    @Test
    fun `github repository creates remote folder, creates remote file, and edits file with sha`() = runBlocking {
        data class RecordedPut(
            val owner: String,
            val repo: String,
            val path: String,
            val body: PutContentRequest
        )

        val recordedPuts = mutableListOf<RecordedPut>()
        val fakeApi = Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java)
        ) { _, method, args ->
            if (method.name == "putFileContent") {
                val owner = args[0] as String
                val repo = args[1] as String
                val path = args[2] as String
                val body = args[3] as PutContentRequest
                recordedPuts += RecordedPut(owner, repo, path, body)
                Response.success(PutContentResponse(commit = GitCommitSummary(sha = "abc1234567890")))
            } else {
                error("Unexpected API call: ${method.name}")
            }
        } as GitHubApiService

        val repository = GitHubPushRepository(
            api = fakeApi,
            safManager = SafFileManager(context),
            dao = database.dao()
        )

        // 1. Create folder in current remote subdir "packages"
        val folderResult = repository.createRemoteFolder(
            owner = "octocat",
            repo = "file-z-demo",
            currentPath = "packages",
            rawFolderName = "core/net",
            rawInitFileName = ".gitkeep",
            initContent = "",
            branch = "main"
        )
        assertTrue(folderResult.isSuccess)
        assertEquals("packages/core/net", folderResult.getOrNull())
        assertEquals(1, recordedPuts.size)
        assertEquals("packages/core/net/.gitkeep", recordedPuts[0].path)
        assertNull(recordedPuts[0].body.sha)
        assertEquals("main", recordedPuts[0].body.branch)

        // 2. Create file with nested relative path inside "packages"
        val fileResult = repository.createOrUpdateRemoteFile(
            owner = "octocat",
            repo = "file-z-demo",
            currentPath = "packages",
            rawFilePath = "cli/hello.py",
            content = "print('Salam File Z')",
            branch = "main"
        )
        assertTrue(fileResult.isSuccess)
        assertEquals("packages/cli/hello.py", fileResult.getOrNull())
        assertEquals(2, recordedPuts.size)
        assertEquals("packages/cli/hello.py", recordedPuts[1].path)
        assertNull(recordedPuts[1].body.sha)
        val decodedCreated = String(Base64.decode(recordedPuts[1].body.content, Base64.DEFAULT), Charsets.UTF_8)
        assertEquals("print('Salam File Z')", decodedCreated)

        // 3. Update existing file with non-null sha
        val editResult = repository.createOrUpdateRemoteFile(
            owner = "octocat",
            repo = "file-z-demo",
            currentPath = "",
            rawFilePath = "packages/cli/hello.py",
            content = "print('Kemaskini')",
            branch = "main",
            commitMessage = "Update hello.py",
            existingSha = "deadbeef1234"
        )
        assertTrue(editResult.isSuccess)
        assertEquals(3, recordedPuts.size)
        assertEquals("deadbeef1234", recordedPuts[2].body.sha)
        assertEquals("Update hello.py", recordedPuts[2].body.message)

        // Verify Room history records action types
        val history = database.dao().observePushHistory().first()
        val actionTypes = history.map { it.actionType }.toSet()
        assertTrue(PushHistoryEntity.ACTION_CREATE_FOLDER in actionTypes)
        assertTrue(PushHistoryEntity.ACTION_CREATE_FILE in actionTypes)
        assertTrue(PushHistoryEntity.ACTION_EDIT_FILE in actionTypes)
    }

    @Test
    fun `github push places staged files under chosen remotePrefix folder location`() = runBlocking {
        val sampleFile = File(tempRoot, "Main.kt").apply {
            writeText("fun main() {}")
        }
        val staged = StagedFile(
            uri = Uri.fromFile(sampleFile),
            name = "Main.kt",
            relativePath = "src/Main.kt",
            mimeType = "text/plain",
            sizeBytes = sampleFile.length()
        )
        var capturedTreePaths: List<String> = emptyList()

        val fakeApi = Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getBranchRef" -> Response.success(
                    GitRefResponse(ref = "refs/heads/main", refObject = GitRefObject(sha = "basecommit123"))
                )
                "getCommit" -> Response.success(
                    GitCommitObject(sha = "basecommit123", tree = GitShaRef(sha = "basetree123"))
                )
                "createBlob" -> Response.success(CreateBlobResponse(sha = "blobsha123"))
                "createTree" -> {
                    val req = args[2] as CreateTreeRequest
                    capturedTreePaths = req.tree.map { it.path }
                    Response.success(CreateTreeResponse(sha = "newtree123"))
                }
                "createCommit" -> Response.success(CreateCommitResponse(sha = "newcommit123"))
                "updateBranchRef" -> Response.success(
                    GitRefResponse(ref = "refs/heads/main", refObject = GitRefObject(sha = "newcommit123"))
                )
                else -> error("Unexpected API call: ${method.name}")
            }
        } as GitHubApiService

        val repository = GitHubPushRepository(
            api = fakeApi,
            safManager = SafFileManager(context),
            dao = database.dao()
        )

        val targetRepo = GitHubRepo(
            id = 42L,
            name = "file-z-demo",
            fullName = "octocat/file-z-demo",
            htmlUrl = "https://github.com/octocat/file-z-demo",
            defaultBranch = "main",
            owner = RepoOwner(login = "octocat")
        )

        val pushResult = repository.executeOneProcessPush(
            config = PushRequestConfig(
                createNewRepo = false,
                newRepoName = "",
                newRepoDescription = "",
                isPrivate = false,
                existingRepo = targetRepo,
                branch = "main",
                remotePrefix = "/apps/release/",
                commitMessage = "Push to chosen folder",
                sourceFolderName = "temp",
                files = listOf(staged)
            ),
            onProgress = {},
            onLog = {}
        )

        assertTrue(pushResult.isSuccess)
        assertEquals(listOf("apps/release/src/Main.kt"), capturedTreePaths)
    }

    @Test
    fun `fetchRemoteFileTextPreview supports zero-byte files and saveRemoteFileEdit handles sha updates and 409 conflicts`() = runBlocking {
        var returnConflict = false
        val fakeApi = Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getFileContent" -> Response.success(
                    GitHubContentItem(
                        name = "empty.py",
                        path = "scripts/empty.py",
                        sha = "sha_empty_001",
                        size = 0L,
                        type = "file",
                        content = null
                    )
                )
                "putFileContent" -> {
                    if (returnConflict) {
                        Response.error<PutContentResponse>(
                            409,
                            """{"message":"scripts/empty.py does not match sha_empty_001"}"""
                                .toResponseBody("application/json".toMediaTypeOrNull())
                        )
                    } else {
                        val body = args[3] as PutContentRequest
                        val decodedLen = Base64.decode(body.content, Base64.DEFAULT).size.toLong()
                        Response.success(
                            PutContentResponse(
                                content = GitHubContentItem(
                                    name = "empty.py",
                                    path = "scripts/empty.py",
                                    sha = "sha_updated_002",
                                    size = decodedLen,
                                    type = "file"
                                ),
                                commit = GitCommitSummary(sha = "commit_edit_002")
                            )
                        )
                    }
                }
                else -> error("Unexpected API call: ${method.name}")
            }
        } as GitHubApiService

        val repository = GitHubPushRepository(
            api = fakeApi,
            safManager = SafFileManager(context),
            dao = database.dao()
        )

        // 1. Fetch 0-byte empty file cleanly
        val previewRes = repository.fetchRemoteFileTextPreview(
            owner = "octocat",
            repo = "file-z-demo",
            path = "scripts/empty.py",
            branch = "main"
        )
        assertTrue(previewRes.isSuccess)
        val previewData = previewRes.getOrThrow()
        assertEquals("", previewData.text)
        assertEquals("sha_empty_001", previewData.sha)
        assertEquals(0L, previewData.size)

        // 2. Save edit returns updated SHA and updated size for consecutive edits
        val newCode = "print('Hello GitHub')"
        val editRes = repository.saveRemoteFileEdit(
            owner = "octocat",
            repo = "file-z-demo",
            filePath = "scripts/empty.py",
            content = newCode,
            branch = "main",
            commitMessage = "Add greeting",
            existingSha = previewData.sha
        )
        assertTrue(editRes.isSuccess)
        val editSuccess = editRes.getOrThrow()
        assertEquals("scripts/empty.py", editSuccess.path)
        assertEquals("sha_updated_002", editSuccess.updatedSha)
        assertEquals(newCode.toByteArray(Charsets.UTF_8).size.toLong(), editSuccess.updatedSize)
        assertEquals("commit_edit_002", editSuccess.commitSha)

        // 3. 409 conflict surfaces friendly SHA conflict error
        returnConflict = true
        val conflictRes = repository.saveRemoteFileEdit(
            owner = "octocat",
            repo = "file-z-demo",
            filePath = "scripts/empty.py",
            content = "print('conflict')",
            branch = "main",
            commitMessage = "Conflicting update",
            existingSha = "stale_sha"
        )
        assertTrue(conflictRes.isFailure)
        val errMsg = conflictRes.exceptionOrNull()?.localizedMessage.orEmpty()
        assertTrue(errMsg.contains("konflik SHA", ignoreCase = true))
    }

    @Test
    fun `remote code preview save requires typing exact github file name to approve change`() {
        var savedContent: String? = null
        var savedMessage: String? = null
        val remoteItem = GitHubContentItem(
            name = "Main.kt",
            path = "src/Main.kt",
            sha = "sha12345",
            size = 20L,
            type = "file"
        )
        val remoteRepo = GitHubRepo(
            id = 1L,
            name = "demo-repo",
            fullName = "octocat/demo-repo",
            htmlUrl = "https://github.com/octocat/demo-repo",
            defaultBranch = "main",
            owner = RepoOwner(login = "octocat")
        )

        composeTestRule.setContent {
            FileZManagerTheme {
                RemoteCodePreviewDialog(
                    repo = remoteRepo,
                    branch = "main",
                    item = remoteItem,
                    content = "fun main() {}",
                    isEditable = true,
                    isEditing = true,
                    editError = null,
                    isLoading = false,
                    isMutating = false,
                    onDismiss = {},
                    onToggleEditMode = {},
                    onOpenCommitHistory = {},
                    onCopyCode = {},
                    onOpenUrl = {},
                    onSaveEdit = { newContent, msg ->
                        savedContent = newContent
                        savedMessage = msg
                    },
                    onRequestDelete = {}
                )
            }
        }

        // Edit code content and tap Save
        composeTestRule.onNodeWithTag("code_preview_edit_content_input")
            .performTextClearance()
        composeTestRule.onNodeWithTag("code_preview_edit_content_input")
            .performTextInput("fun main() { println(\"OK\") }")

        composeTestRule.onNodeWithTag("code_preview_save_edit_button")
            .performClick()

        // Confirmation dialog appears with Save button disabled until exact filename is typed
        composeTestRule.onNodeWithTag("code_editor_confirm_filename_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("code_editor_confirm_save_button").assertIsNotEnabled()

        // Wrong filename keeps button disabled
        composeTestRule.onNodeWithTag("code_editor_confirm_filename_input")
            .performTextInput("Wrong.kt")
        composeTestRule.onNodeWithTag("code_editor_confirm_save_button").assertIsNotEnabled()

        // Exact GitHub filename enables Save and triggers callback
        composeTestRule.onNodeWithTag("code_editor_confirm_filename_input")
            .performTextClearance()
        composeTestRule.onNodeWithTag("code_editor_confirm_filename_input")
            .performTextInput("Main.kt")
        composeTestRule.onNodeWithTag("code_editor_confirm_save_button").assertIsEnabled()
        composeTestRule.onNodeWithTag("code_editor_confirm_save_button").performClick()

        assertEquals("fun main() { println(\"OK\") }", savedContent)
        assertTrue(!savedMessage.isNullOrBlank())
    }
}
