package com.example.data.repository

import android.util.Base64
import com.example.data.files.SafFileManager
import com.example.data.files.StagedFile
import com.example.data.local.FileZDao
import com.example.data.local.PushFileLogEntity
import com.example.data.local.PushHistoryEntity
import com.example.data.remote.CreateBlobRequest
import com.example.data.remote.CreateCommitRequest
import com.example.data.remote.CreateRefRequest
import com.example.data.remote.CreateRepoRequest
import com.example.data.remote.CreateTreeRequest
import com.example.data.remote.DeleteContentRequest
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubArtifact
import com.example.data.remote.GitHubBranchInfo
import com.example.data.remote.GitHubClient
import com.example.data.remote.GitHubCommitListItem
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubRepo
import com.example.data.remote.GitHubUser
import com.example.data.remote.GitHubWorkflowRun
import com.example.data.remote.GitTreeEntry
import com.example.data.remote.PutContentRequest
import com.example.data.remote.UpdateRefRequest
import com.example.utils.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.net.URLEncoder
import kotlin.coroutines.coroutineContext

data class AuthenticatedAccount(
    val user: GitHubUser,
    val scopes: List<String>,
    val tokenPrefixType: String
) {
    val hasRepoScope: Boolean
        get() = scopes.isEmpty() || scopes.any {
            it.equals("repo", ignoreCase = true) || it.equals("public_repo", ignoreCase = true)
        }

    val hasDeleteRepoScope: Boolean
        get() = scopes.isEmpty() || scopes.any { it.equals("delete_repo", ignoreCase = true) }
}

enum class PushLogLevel {
    INFO, SUCCESS, WARN, ERROR
}

data class PushLogEntry(
    val time: String = FormatUtils.formatLogTime(),
    val level: PushLogLevel,
    val message: String
)

enum class PushStage(val label: String, val stepNumber: Int) {
    IDLE("Sedia", 0),
    PREPARING_REPO("Sediakan Repo", 1),
    FETCHING_BRANCH("Semak Branch", 2),
    UPLOADING_BLOBS("Muat Naik Fail", 3),
    CREATING_TREE("Bina Struktur Folder", 4),
    CREATING_COMMIT("Cipta Commit", 5),
    UPDATING_REF("Push ke GitHub", 6),
    DONE("Berjaya", 6)
}

data class PushRequestConfig(
    val createNewRepo: Boolean,
    val newRepoName: String,
    val newRepoDescription: String,
    val isPrivate: Boolean,
    val existingRepo: GitHubRepo?,
    val branch: String,
    val remotePrefix: String,
    val commitMessage: String,
    val sourceFolderName: String,
    val files: List<StagedFile>
)

data class PushProgressSnapshot(
    val stage: PushStage,
    val fraction: Float,
    val uploadedFiles: Int,
    val totalFiles: Int,
    val currentFile: String
)

data class PushSuccessResult(
    val repoFullName: String,
    val repoUrl: String,
    val branch: String,
    val commitSha: String,
    val fileCount: Int,
    val skippedCount: Int,
    val totalBytes: Long
)

data class RepoLanguageStat(
    val language: String,
    val bytes: Long,
    val percentage: Float
)

data class RepoExtensionStat(
    val extension: String,
    val fileCount: Int,
    val totalBytes: Long
)

data class RepoFileRank(
    val path: String,
    val sizeBytes: Long
)

data class RepoStatisticsResult(
    val repoFullName: String,
    val branch: String,
    val totalStorageBytes: Long,
    val totalTreeFileBytes: Long,
    val fileCount: Int,
    val folderCount: Int,
    val primaryLanguage: String,
    val languages: List<RepoLanguageStat>,
    val extensionStats: List<RepoExtensionStat>,
    val largestFiles: List<RepoFileRank>,
    val isTreeTruncated: Boolean
)

data class RemoteTextFileData(
    val text: String,
    val sha: String,
    val size: Long
)

data class RemoteEditSuccess(
    val path: String,
    val updatedSha: String?,
    val updatedSize: Long?,
    val commitSha: String
)

class GitHubPushRepository(
    private val api: GitHubApiService,
    private val safManager: SafFileManager,
    private val dao: FileZDao
) {

    suspend fun verifyToken(rawToken: String): Result<AuthenticatedAccount> {
        return runCatching {
            val response = api.getAuthenticatedUser()
            if (!response.isSuccessful) {
                error(GitHubClient.parseErrorMessage(response))
            }
            val user = response.body() ?: error("Respons pengguna GitHub kosong.")
            val scopesHeader = response.headers()["X-OAuth-Scopes"].orEmpty()
            val scopes = scopesHeader.split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val prefixType = when {
                rawToken.trim().startsWith("ghp_") -> "Classic (ghp_)"
                rawToken.trim().startsWith("github_pat_") -> "Fine-grained (github_pat_)"
                else -> "Token Tersuai"
            }
            AuthenticatedAccount(user = user, scopes = scopes, tokenPrefixType = prefixType)
        }
    }

    suspend fun fetchRepos(): Result<List<GitHubRepo>> {
        return runCatching {
            val all = mutableListOf<GitHubRepo>()
            for (page in 1..3) {
                val response = api.listUserRepos(perPage = 100, page = page)
                if (!response.isSuccessful) {
                    error(GitHubClient.parseErrorMessage(response))
                }
                val batch = response.body().orEmpty()
                all += batch
                if (batch.size < 100) break
            }
            all.distinctBy { it.id }
        }
    }

    suspend fun createRepositoryDirectly(
        rawName: String,
        description: String,
        isPrivate: Boolean,
        autoInit: Boolean,
        gitignoreTemplate: String? = null
    ): Result<GitHubRepo> {
        return runCatching {
            val cleanName = FormatUtils.sanitizeRepoName(rawName)
            if (!FormatUtils.isValidRepoName(cleanName)) {
                error("Nama repositori tidak sah. Gunakan huruf, nombor, '-', '_' atau '.'.")
            }
            val response = api.createRepo(
                CreateRepoRequest(
                    name = cleanName,
                    description = description.trim().ifEmpty { null },
                    private = isPrivate,
                    autoInit = autoInit,
                    gitignoreTemplate = gitignoreTemplate?.trim()?.ifEmpty { null }
                )
            )
            if (!response.isSuccessful) {
                error(GitHubClient.parseErrorMessage(response))
            }
            response.body() ?: error("GitHub tidak memulangkan data repositori baharu.")
        }
    }

    suspend fun executeOneProcessPush(
        config: PushRequestConfig,
        onProgress: (PushProgressSnapshot) -> Unit,
        onLog: (PushLogEntry) -> Unit
    ): Result<PushSuccessResult> {
        val targetBranch = config.branch.trim().ifEmpty { "main" }
        val commitMessage = config.commitMessage.trim().ifEmpty {
            "Push ${config.files.size} fail melalui File Z Manager"
        }
        val cleanPrefix = FormatUtils.sanitizeRemotePrefix(config.remotePrefix)
        var repoFullNameForHistory = config.existingRepo?.fullName ?: config.newRepoName
        var repoUrlForHistory = config.existingRepo?.htmlUrl ?: ""
        val fileLogRecords = mutableListOf<PushFileLogEntity>()
        val loggedPaths = mutableSetOf<String>()

        return runCatching {
            if (config.files.isEmpty()) {
                error("Tiada fail dipilih untuk di-push.")
            }

            // STEP 1: Create new repo or use existing repo
            onProgress(PushProgressSnapshot(PushStage.PREPARING_REPO, 0.05f, 0, config.files.size, ""))
            val targetRepo: GitHubRepo = if (config.createNewRepo) {
                val repoName = FormatUtils.sanitizeRepoName(config.newRepoName)
                if (!FormatUtils.isValidRepoName(repoName)) {
                    error("Nama repositori tidak sah. Gunakan huruf, nombor, '-', '_' atau '.'.")
                }
                val visibilityLabel = if (config.isPrivate) "Peribadi (Private)" else "Awam (Public)"
                onLog(PushLogEntry(level = PushLogLevel.INFO, message = "Mencipta repo baharu '$repoName' [$visibilityLabel]..."))
                val createResp = api.createRepo(
                    CreateRepoRequest(
                        name = repoName,
                        description = config.newRepoDescription.trim().ifEmpty { null },
                        private = config.isPrivate,
                        autoInit = true
                    )
                )
                if (!createResp.isSuccessful) {
                    error(GitHubClient.parseErrorMessage(createResp))
                }
                val created = createResp.body() ?: error("GitHub tidak memulangkan maklumat repo baharu.")
                repoFullNameForHistory = created.fullName
                repoUrlForHistory = created.htmlUrl
                onLog(PushLogEntry(level = PushLogLevel.SUCCESS, message = "Repo berjaya dicipta: ${created.fullName}"))
                created
            } else {
                val selected = config.existingRepo ?: error("Sila pilih repositori sedia ada.")
                repoFullNameForHistory = selected.fullName
                repoUrlForHistory = selected.htmlUrl
                onLog(PushLogEntry(level = PushLogLevel.INFO, message = "Menggunakan repo sedia ada: ${selected.fullName}"))
                selected
            }

            val owner = targetRepo.owner.login
            val repo = targetRepo.name

            // Normalize remote paths and deduplicate collisions
            val seenPaths = mutableSetOf<String>()
            val preparedFiles = config.files.map { staged ->
                val rawRel = staged.relativePath.replace('\\', '/').trimStart('/')
                val combined = if (cleanPrefix.isEmpty()) rawRel else "$cleanPrefix/$rawRel"
                var candidate = combined
                var counter = 1
                while (!seenPaths.add(candidate)) {
                    val dot = combined.lastIndexOf('.')
                    val slash = combined.lastIndexOf('/')
                    candidate = if (dot > slash) {
                        "${combined.substring(0, dot)}_$counter${combined.substring(dot)}"
                    } else {
                        "${combined}_$counter"
                    }
                    counter++
                }
                staged to candidate
            }

            // STEP 2: Resolve base branch commit & tree (handles newly initialized & empty repos!)
            onProgress(PushProgressSnapshot(PushStage.FETCHING_BRANCH, 0.12f, 0, preparedFiles.size, targetBranch))
            var baseCommitSha: String? = null
            var baseTreeSha: String? = null
            var remainingFiles = preparedFiles
            var uploadedBytes = 0L
            var uploadedCount = 0
            var skippedCount = 0

            val refResult = resolveBranchWithRetry(
                owner = owner,
                repo = repo,
                requestedBranch = targetBranch,
                defaultBranch = targetRepo.defaultBranch,
                isNewlyCreated = config.createNewRepo,
                onLog = onLog
            )

            if (refResult != null) {
                baseCommitSha = refResult
                val commitResp = api.getCommit(owner, repo, baseCommitSha)
                if (!commitResp.isSuccessful) {
                    error(GitHubClient.parseErrorMessage(commitResp))
                }
                baseTreeSha = commitResp.body()?.tree?.sha
                    ?: error("Tidak dapat membaca base tree untuk commit $baseCommitSha.")
                onLog(PushLogEntry(level = PushLogLevel.INFO, message = "Branch '$targetBranch' sedia (base: ${baseCommitSha.take(7)})"))
            } else {
                // Repo is completely empty (0 commits) — bootstrap with Contents API using first valid file
                onLog(PushLogEntry(level = PushLogLevel.WARN, message = "Repo kosong dikesan. Memulakan commit pertama..."))
                val bootstrapIndex = preparedFiles.indexOfFirst { it.first.sizeBytes <= MAX_SINGLE_FILE_BYTES }
                if (bootstrapIndex < 0) {
                    error("Semua fail melebihi had saiz muat naik (${FormatUtils.formatBytes(MAX_SINGLE_FILE_BYTES)}).")
                }
                val (firstFile, firstRemotePath) = preparedFiles[bootstrapIndex]
                val firstBytes = safManager.readAllBytesWithLimit(firstFile.uri, MAX_SINGLE_FILE_BYTES)
                    ?: error("Fail pertama '${firstFile.name}' melebihi had saiz selamat.")
                val firstB64 = Base64.encodeToString(firstBytes, Base64.NO_WRAP)
                val encodedPath = encodeGitHubPath(firstRemotePath)
                val putResp = api.putFileContent(
                    owner = owner,
                    repo = repo,
                    path = encodedPath,
                    body = PutContentRequest(
                        message = commitMessage,
                        content = firstB64,
                        branch = targetBranch
                    )
                )
                if (!putResp.isSuccessful) {
                    error(GitHubClient.parseErrorMessage(putResp))
                }
                baseCommitSha = putResp.body()?.commit?.sha
                    ?: api.getBranchRef(owner, repo, targetBranch).body()?.refObject?.sha
                    ?: error("Gagal mendapatkan commit permulaan.")
                val commitResp = api.getCommit(owner, repo, baseCommitSha)
                if (!commitResp.isSuccessful) {
                    error(GitHubClient.parseErrorMessage(commitResp))
                }
                baseTreeSha = commitResp.body()?.tree?.sha
                    ?: error("Tidak dapat membaca tree selepas commit permulaan.")
                uploadedCount = 1
                uploadedBytes += firstBytes.size.toLong()
                fileLogRecords += PushFileLogEntity(
                    historyId = 0L,
                    relativePath = firstRemotePath,
                    sizeBytes = firstBytes.size.toLong(),
                    blobSha = baseCommitSha,
                    status = "SUCCESS",
                    detailMessage = "Commit permulaan repo kosong"
                )
                loggedPaths += firstRemotePath
                onLog(PushLogEntry(level = PushLogLevel.SUCCESS, message = "[INIT] $firstRemotePath (${FormatUtils.formatBytes(firstBytes.size.toLong())})"))
                remainingFiles = preparedFiles.filterIndexed { index, _ -> index != bootstrapIndex }
            }

            // STEP 3: Upload ALL remaining files as Base64 blobs (safe for all file types!)
            val treeEntries = mutableListOf<GitTreeEntry>()
            val totalFiles = preparedFiles.size

            for ((stagedFile, remotePath) in remainingFiles) {
                coroutineContext.ensureActive()
                val progressFraction = 0.15f + (0.65f * uploadedCount / totalFiles.coerceAtLeast(1))
                onProgress(
                    PushProgressSnapshot(
                        stage = PushStage.UPLOADING_BLOBS,
                        fraction = progressFraction,
                        uploadedFiles = uploadedCount,
                        totalFiles = totalFiles,
                        currentFile = remotePath
                    )
                )

                if (stagedFile.sizeBytes > MAX_SINGLE_FILE_BYTES) {
                    skippedCount++
                    fileLogRecords += PushFileLogEntity(
                        historyId = 0L,
                        relativePath = remotePath,
                        sizeBytes = stagedFile.sizeBytes,
                        status = "SKIPPED",
                        detailMessage = "Melebihi had saiz 35 MB"
                    )
                    loggedPaths += remotePath
                    onLog(
                        PushLogEntry(
                            level = PushLogLevel.WARN,
                            message = "[LANGKAU] $remotePath terlalu besar (${FormatUtils.formatBytes(stagedFile.sizeBytes)} > 35 MB)"
                        )
                    )
                    continue
                }

                val rawBytes = runCatching {
                    safManager.readAllBytesWithLimit(stagedFile.uri, MAX_SINGLE_FILE_BYTES)
                }.getOrElse { ex ->
                    skippedCount++
                    fileLogRecords += PushFileLogEntity(
                        historyId = 0L,
                        relativePath = remotePath,
                        sizeBytes = stagedFile.sizeBytes,
                        status = "FAILED",
                        detailMessage = ex.localizedMessage ?: "Gagal membaca fail"
                    )
                    loggedPaths += remotePath
                    onLog(
                        PushLogEntry(
                            level = PushLogLevel.WARN,
                            message = "[RALAT BACA] $remotePath: ${ex.localizedMessage}"
                        )
                    )
                    continue
                }

                if (rawBytes == null) {
                    skippedCount++
                    fileLogRecords += PushFileLogEntity(
                        historyId = 0L,
                        relativePath = remotePath,
                        sizeBytes = stagedFile.sizeBytes,
                        status = "SKIPPED",
                        detailMessage = "Melebihi had saiz 35 MB"
                    )
                    loggedPaths += remotePath
                    onLog(
                        PushLogEntry(
                            level = PushLogLevel.WARN,
                            message = "[LANGKAU] $remotePath melebihi had 35 MB."
                        )
                    )
                    continue
                }

                val base64Content = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                val blobResp = uploadBlobWithRetry(owner, repo, base64Content)
                if (!blobResp.isSuccessful) {
                    val errText = GitHubClient.parseErrorMessage(blobResp)
                    fileLogRecords += PushFileLogEntity(
                        historyId = 0L,
                        relativePath = remotePath,
                        sizeBytes = rawBytes.size.toLong(),
                        status = "FAILED",
                        detailMessage = errText
                    )
                    loggedPaths += remotePath
                    error("Gagal muat naik '$remotePath': $errText")
                }
                val blobSha = blobResp.body()?.sha ?: error("SHA blob kosong untuk '$remotePath'.")
                treeEntries += GitTreeEntry(
                    path = remotePath,
                    mode = "100644",
                    type = "blob",
                    sha = blobSha
                )
                uploadedCount++
                uploadedBytes += rawBytes.size.toLong()
                fileLogRecords += PushFileLogEntity(
                    historyId = 0L,
                    relativePath = remotePath,
                    sizeBytes = rawBytes.size.toLong(),
                    blobSha = blobSha,
                    status = "SUCCESS",
                    detailMessage = "Berjaya dimuat naik"
                )
                loggedPaths += remotePath
                onLog(
                    PushLogEntry(
                        level = PushLogLevel.INFO,
                        message = "[BLOB $uploadedCount/$totalFiles] $remotePath (${FormatUtils.formatBytes(rawBytes.size.toLong())})"
                    )
                )
            }

            var finalCommitSha = baseCommitSha

            // STEP 4-6: Only create tree/commit/ref update if there are blobs to add
            if (treeEntries.isNotEmpty()) {
                onProgress(PushProgressSnapshot(PushStage.CREATING_TREE, 0.84f, uploadedCount, totalFiles, "${treeEntries.size} fail"))
                onLog(PushLogEntry(level = PushLogLevel.INFO, message = "Membina Git Tree untuk ${treeEntries.size} fail..."))
                val treeResp = api.createTree(
                    owner = owner,
                    repo = repo,
                    body = CreateTreeRequest(
                        baseTree = baseTreeSha,
                        tree = treeEntries
                    )
                )
                if (!treeResp.isSuccessful) {
                    error("Gagal membina tree: ${GitHubClient.parseErrorMessage(treeResp)}")
                }
                val newTreeSha = treeResp.body()?.sha ?: error("Tree SHA kosong.")

                onProgress(PushProgressSnapshot(PushStage.CREATING_COMMIT, 0.90f, uploadedCount, totalFiles, commitMessage))
                onLog(PushLogEntry(level = PushLogLevel.INFO, message = "Mencipta commit: \"$commitMessage\""))
                val commitResp = api.createCommit(
                    owner = owner,
                    repo = repo,
                    body = CreateCommitRequest(
                        message = commitMessage,
                        tree = newTreeSha,
                        parents = listOf(baseCommitSha)
                    )
                )
                if (!commitResp.isSuccessful) {
                    error("Gagal mencipta commit: ${GitHubClient.parseErrorMessage(commitResp)}")
                }
                finalCommitSha = commitResp.body()?.sha ?: error("Commit SHA kosong.")

                onProgress(PushProgressSnapshot(PushStage.UPDATING_REF, 0.96f, uploadedCount, totalFiles, targetBranch))
                val refUpdate = api.updateBranchRef(
                    owner = owner,
                    repo = repo,
                    branch = encodeBranchPath(targetBranch),
                    body = UpdateRefRequest(sha = finalCommitSha, force = false)
                )
                if (!refUpdate.isSuccessful) {
                    error("Gagal mengemas kini branch '$targetBranch': ${GitHubClient.parseErrorMessage(refUpdate)}")
                }
            }

            if (uploadedCount == 0) {
                error("Tiada fail berjaya dimuat naik ($skippedCount dilangkau).")
            }

            onProgress(PushProgressSnapshot(PushStage.DONE, 1f, uploadedCount, totalFiles, "Selesai"))
            onLog(
                PushLogEntry(
                    level = PushLogLevel.SUCCESS,
                    message = "[SELESAI] $uploadedCount fail di-push ke ${targetRepo.fullName}@$targetBranch (${finalCommitSha.take(7)})"
                )
            )

            val historyId = dao.insertPushHistory(
                PushHistoryEntity(
                    repoFullName = targetRepo.fullName,
                    repoUrl = targetRepo.htmlUrl,
                    branch = targetBranch,
                    commitSha = finalCommitSha,
                    commitMessage = commitMessage,
                    isNewRepo = config.createNewRepo,
                    isPrivate = targetRepo.private,
                    fileCount = uploadedCount,
                    totalBytes = uploadedBytes,
                    skippedCount = skippedCount,
                    sourceFolderName = config.sourceFolderName,
                    status = "SUCCESS"
                )
            )
            if (fileLogRecords.isNotEmpty()) {
                dao.insertPushFileLogs(fileLogRecords.map { it.copy(historyId = historyId) })
            }

            PushSuccessResult(
                repoFullName = targetRepo.fullName,
                repoUrl = targetRepo.htmlUrl,
                branch = targetBranch,
                commitSha = finalCommitSha,
                fileCount = uploadedCount,
                skippedCount = skippedCount,
                totalBytes = uploadedBytes
            )
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Ralat tidak diketahui semasa push."
            onLog(PushLogEntry(level = PushLogLevel.ERROR, message = "[GAGAL] $msg"))
            val failedHistoryId = dao.insertPushHistory(
                PushHistoryEntity(
                    repoFullName = repoFullNameForHistory,
                    repoUrl = repoUrlForHistory,
                    branch = targetBranch,
                    commitSha = "",
                    commitMessage = commitMessage,
                    isNewRepo = config.createNewRepo,
                    isPrivate = config.isPrivate,
                    fileCount = fileLogRecords.count { it.status == "SUCCESS" },
                    totalBytes = fileLogRecords.filter { it.status == "SUCCESS" }.sumOf { it.sizeBytes },
                    skippedCount = fileLogRecords.count { it.status == "SKIPPED" },
                    sourceFolderName = config.sourceFolderName,
                    status = "FAILED",
                    errorMessage = msg
                )
            )
            config.files.forEach { sf ->
                val rawPath = sf.relativePath.replace('\\', '/').trimStart('/')
                val combined = if (cleanPrefix.isEmpty()) rawPath else "$cleanPrefix/$rawPath"
                if (combined !in loggedPaths) {
                    fileLogRecords += PushFileLogEntity(
                        historyId = failedHistoryId,
                        relativePath = combined,
                        sizeBytes = sf.sizeBytes,
                        status = "SKIPPED",
                        detailMessage = "Proses dihentikan sebelum fail dimuat naik"
                    )
                }
            }
            if (fileLogRecords.isNotEmpty()) {
                dao.insertPushFileLogs(fileLogRecords.map { it.copy(historyId = failedHistoryId) })
            }
        }
    }

    private suspend fun resolveBranchWithRetry(
        owner: String,
        repo: String,
        requestedBranch: String,
        defaultBranch: String,
        isNewlyCreated: Boolean,
        onLog: (PushLogEntry) -> Unit
    ): String? {
        val attempts = if (isNewlyCreated) 6 else 1
        val encodedReq = encodeBranchPath(requestedBranch)
        val encodedDefault = encodeBranchPath(defaultBranch)

        repeat(attempts) { attempt ->
            coroutineContext.ensureActive()
            val reqResp = api.getBranchRef(owner, repo, encodedReq)
            if (reqResp.isSuccessful) {
                return reqResp.body()?.refObject?.sha
            }
            if (reqResp.code() == 409) {
                return null // Completely empty repo
            }
            if (reqResp.code() == 404 && requestedBranch != defaultBranch) {
                val defResp = api.getBranchRef(owner, repo, encodedDefault)
                if (defResp.isSuccessful) {
                    val baseSha = defResp.body()?.refObject?.sha ?: return null
                    onLog(PushLogEntry(level = PushLogLevel.INFO, message = "Mencipta branch baharu '$requestedBranch' dari '$defaultBranch'..."))
                    val createRefResp = api.createRef(
                        owner,
                        repo,
                        CreateRefRequest(ref = "refs/heads/$requestedBranch", sha = baseSha)
                    )
                    if (createRefResp.isSuccessful) {
                        return baseSha
                    }
                } else if (defResp.code() == 409) {
                    return null
                }
            }
            if (isNewlyCreated && attempt < attempts - 1) {
                delay(850L)
            }
        }
        return null
    }

    private suspend fun uploadBlobWithRetry(
        owner: String,
        repo: String,
        base64Content: String
    ) = run {
        var lastResp = api.createBlob(owner, repo, CreateBlobRequest(content = base64Content))
        if (!lastResp.isSuccessful && lastResp.code() in setOf(500, 502, 503, 504)) {
            delay(1000L)
            lastResp = api.createBlob(owner, repo, CreateBlobRequest(content = base64Content))
        }
        lastResp
    }

    private fun encodeGitHubPath(path: String): String {
        return path.split('/')
            .joinToString("/") { segment ->
                URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
            }
    }

    private fun encodeBranchPath(branch: String): String {
        return branch.split('/')
            .joinToString("/") { segment ->
                URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
            }
    }

    // ---- Existing Repo Explorer & Delete Operations ----

    suspend fun fetchRepoBranches(owner: String, repo: String): Result<List<String>> {
        return runCatching {
            val response = api.listBranches(owner, repo)
            if (!response.isSuccessful) {
                error(GitHubClient.parseErrorMessage(response))
            }
            response.body().orEmpty().map(GitHubBranchInfo::name)
        }
    }

    suspend fun fetchRepoContents(
        owner: String,
        repo: String,
        path: String,
        branch: String
    ): Result<List<GitHubContentItem>> {
        return runCatching {
            val cleanPath = path.trim('/')
            val response = if (cleanPath.isEmpty()) {
                api.listRootContents(owner, repo, branch)
            } else {
                api.listContentsAtPath(owner, repo, encodeGitHubPath(cleanPath), branch)
            }
            if (response.code() == 404) {
                // Empty repo or empty path returns 404 on Contents API
                val errRaw = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
                if (errRaw.contains("empty", ignoreCase = true)) {
                    return@runCatching emptyList()
                }
                error(GitHubClient.parseErrorMessage(response))
            }
            if (!response.isSuccessful) {
                error(GitHubClient.parseErrorMessage(response))
            }
            response.body().orEmpty().sortedWith(
                compareByDescending<GitHubContentItem> { it.type == "dir" }
                    .thenBy { it.name.lowercase() }
            )
        }
    }

    suspend fun fetchRemoteFileTextPreview(
        owner: String,
        repo: String,
        path: String,
        branch: String
    ): Result<RemoteTextFileData> {
        return runCatching {
            val response = api.getFileContent(owner, repo, encodeGitHubPath(path.trim('/')), branch)
            if (!response.isSuccessful) {
                error(GitHubClient.parseErrorMessage(response))
            }
            val item = response.body() ?: error("Fail kosong atau tidak ditemui.")
            if (item.size > 512 * 1024L) {
                error("Fail terlalu besar untuk pratonton & suntingan (${FormatUtils.formatBytes(item.size)}).")
            }
            if (item.size == 0L && item.content.isNullOrBlank()) {
                return@runCatching RemoteTextFileData(text = "", sha = item.sha, size = 0L)
            }
            val encoded = item.content?.replace("\n", "")?.replace("\r", "")
                ?: error("Kandungan fail tidak tersedia untuk pratonton teks.")
            val bytes = if (encoded.isEmpty()) ByteArray(0) else Base64.decode(encoded, Base64.DEFAULT)
            if (bytes.any { it == 0.toByte() }) {
                error("Fail binari / media (${FormatUtils.formatBytes(bytes.size.toLong())}). Pratonton teks tidak disokong.")
            }
            RemoteTextFileData(
                text = String(bytes, Charsets.UTF_8),
                sha = item.sha,
                size = item.size
            )
        }
    }

    suspend fun deleteRemoteFile(
        owner: String,
        repo: String,
        item: GitHubContentItem,
        branch: String,
        repoUrl: String = "https://github.com/$owner/$repo",
        isPrivate: Boolean = false,
        commitMessage: String = "Delete ${item.path} via File Z Manager"
    ): Result<Unit> {
        val repoFullName = "$owner/$repo"
        return runCatching {
            val response = api.deleteFileContent(
                owner = owner,
                repo = repo,
                path = encodeGitHubPath(item.path.trim('/')),
                body = DeleteContentRequest(
                    message = commitMessage,
                    sha = item.sha,
                    branch = branch
                )
            )
            if (!response.isSuccessful) {
                error(GitHubClient.parseErrorMessage(response))
            }
            val commitSha = response.body()?.commit?.sha.orEmpty()
            val historyId = dao.insertPushHistory(
                PushHistoryEntity(
                    repoFullName = repoFullName,
                    repoUrl = repoUrl,
                    branch = branch,
                    commitSha = commitSha,
                    commitMessage = commitMessage,
                    isNewRepo = false,
                    isPrivate = isPrivate,
                    fileCount = 1,
                    totalBytes = item.size,
                    skippedCount = 0,
                    sourceFolderName = item.path,
                    status = "SUCCESS",
                    actionType = PushHistoryEntity.ACTION_DELETE_FILE
                )
            )
            dao.insertPushFileLogs(
                listOf(
                    PushFileLogEntity(
                        historyId = historyId,
                        relativePath = item.path,
                        sizeBytes = item.size,
                        blobSha = item.sha,
                        status = "SUCCESS",
                        detailMessage = "Dipadam daripada GitHub"
                    )
                )
            )
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Gagal memadam fail."
            val historyId = dao.insertPushHistory(
                PushHistoryEntity(
                    repoFullName = repoFullName,
                    repoUrl = repoUrl,
                    branch = branch,
                    commitSha = "",
                    commitMessage = commitMessage,
                    isNewRepo = false,
                    isPrivate = isPrivate,
                    fileCount = 0,
                    totalBytes = item.size,
                    skippedCount = 0,
                    sourceFolderName = item.path,
                    status = "FAILED",
                    errorMessage = msg,
                    actionType = PushHistoryEntity.ACTION_DELETE_FILE
                )
            )
            dao.insertPushFileLogs(
                listOf(
                    PushFileLogEntity(
                        historyId = historyId,
                        relativePath = item.path,
                        sizeBytes = item.size,
                        blobSha = item.sha,
                        status = "FAILED",
                        detailMessage = msg
                    )
                )
            )
        }
    }

    suspend fun deleteRemoteFolderAtomic(
        owner: String,
        repo: String,
        folderPath: String,
        branch: String,
        repoUrl: String = "https://github.com/$owner/$repo",
        isPrivate: Boolean = false,
        commitMessage: String = "Delete folder $folderPath via File Z Manager"
    ): Result<Int> {
        val repoFullName = "$owner/$repo"
        val deletedLogs = mutableListOf<PushFileLogEntity>()
        var deletedBytes = 0L
        var finalCommitSha = ""
        return runCatching {
            val cleanPrefix = folderPath.trim('/')
            if (cleanPrefix.isEmpty()) error("Laluan folder tidak sah.")

            val refResp = api.getBranchRef(owner, repo, encodeBranchPath(branch))
            if (!refResp.isSuccessful) error(GitHubClient.parseErrorMessage(refResp))
            val baseCommitSha = refResp.body()?.refObject?.sha ?: error("SHA branch tidak dijumpai.")

            val commitResp = api.getCommit(owner, repo, baseCommitSha)
            if (!commitResp.isSuccessful) error(GitHubClient.parseErrorMessage(commitResp))
            val baseTreeSha = commitResp.body()?.tree?.sha ?: error("Tree SHA tidak dijumpai.")

            val treeResp = api.getTreeRecursive(owner, repo, baseTreeSha, recursive = 1)
            if (!treeResp.isSuccessful) error(GitHubClient.parseErrorMessage(treeResp))
            val fullTree = treeResp.body() ?: error("Struktur tree kosong.")
            if (fullTree.truncated) {
                error("Repositori terlalu besar untuk pemadaman folder automatik. Padam fail secara individu.")
            }

            val targetBlobs = fullTree.tree.filter {
                it.type == "blob" && (it.path == cleanPrefix || it.path.startsWith("$cleanPrefix/"))
            }
            val removedCount = targetBlobs.size
            if (removedCount == 0) {
                error("Tiada fail ditemui dalam folder '$cleanPrefix'.")
            }

            deletedBytes = targetBlobs.sumOf { it.size ?: 0L }
            targetBlobs.forEach { blob ->
                deletedLogs += PushFileLogEntity(
                    historyId = 0L,
                    relativePath = blob.path,
                    sizeBytes = blob.size ?: 0L,
                    blobSha = blob.sha,
                    status = "SUCCESS",
                    detailMessage = "Dipadam daripada folder '$cleanPrefix'"
                )
            }

            val remainingEntries = fullTree.tree
                .filter { entry ->
                    entry.type != "tree" &&
                        entry.path != cleanPrefix &&
                        !entry.path.startsWith("$cleanPrefix/")
                }
                .map { entry ->
                    GitTreeEntry(
                        path = entry.path,
                        mode = entry.mode,
                        type = entry.type,
                        sha = entry.sha
                    )
                }

            if (remainingEntries.isEmpty()) {
                for (blob in targetBlobs) {
                    coroutineContext.ensureActive()
                    val delResp = api.deleteFileContent(
                        owner = owner,
                        repo = repo,
                        path = encodeGitHubPath(blob.path),
                        body = DeleteContentRequest(
                            message = commitMessage,
                            sha = blob.sha,
                            branch = branch
                        )
                    )
                    if (!delResp.isSuccessful) {
                        error(GitHubClient.parseErrorMessage(delResp))
                    }
                    delResp.body()?.commit?.sha?.let { finalCommitSha = it }
                }
            } else {
                val newTreeResp = api.createTree(
                    owner = owner,
                    repo = repo,
                    body = CreateTreeRequest(
                        baseTree = null,
                        tree = remainingEntries
                    )
                )
                if (!newTreeResp.isSuccessful) error(GitHubClient.parseErrorMessage(newTreeResp))
                val newTreeSha = newTreeResp.body()?.sha ?: error("Gagal membina tree baharu.")

                val newCommitResp = api.createCommit(
                    owner = owner,
                    repo = repo,
                    body = CreateCommitRequest(
                        message = commitMessage,
                        tree = newTreeSha,
                        parents = listOf(baseCommitSha)
                    )
                )
                if (!newCommitResp.isSuccessful) error(GitHubClient.parseErrorMessage(newCommitResp))
                finalCommitSha = newCommitResp.body()?.sha ?: error("Gagal mencipta commit pemadaman.")

                val updateRef = api.updateBranchRef(
                    owner = owner,
                    repo = repo,
                    branch = encodeBranchPath(branch),
                    body = UpdateRefRequest(sha = finalCommitSha, force = false)
                )
                if (!updateRef.isSuccessful) error(GitHubClient.parseErrorMessage(updateRef))
            }

            val historyId = dao.insertPushHistory(
                PushHistoryEntity(
                    repoFullName = repoFullName,
                    repoUrl = repoUrl,
                    branch = branch,
                    commitSha = finalCommitSha,
                    commitMessage = commitMessage,
                    isNewRepo = false,
                    isPrivate = isPrivate,
                    fileCount = removedCount,
                    totalBytes = deletedBytes,
                    skippedCount = 0,
                    sourceFolderName = cleanPrefix,
                    status = "SUCCESS",
                    actionType = PushHistoryEntity.ACTION_DELETE_FOLDER
                )
            )
            if (deletedLogs.isNotEmpty()) {
                dao.insertPushFileLogs(deletedLogs.map { it.copy(historyId = historyId) })
            }

            removedCount
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Gagal memadam folder."
            dao.insertPushHistory(
                PushHistoryEntity(
                    repoFullName = repoFullName,
                    repoUrl = repoUrl,
                    branch = branch,
                    commitSha = "",
                    commitMessage = commitMessage,
                    isNewRepo = false,
                    isPrivate = isPrivate,
                    fileCount = 0,
                    totalBytes = deletedBytes,
                    skippedCount = 0,
                    sourceFolderName = folderPath.trim('/'),
                    status = "FAILED",
                    errorMessage = msg,
                    actionType = PushHistoryEntity.ACTION_DELETE_FOLDER
                )
            )
        }
    }

    suspend fun fetchCommits(
        owner: String,
        repo: String,
        branch: String,
        path: String? = null
    ): Result<List<GitHubCommitListItem>> {
        return runCatching {
            val cleanPath = path?.trim('/')?.ifBlank { null }
            val response = api.listCommits(
                owner = owner,
                repo = repo,
                sha = branch.ifBlank { "main" },
                path = cleanPath
            )
            if (response.code() == 409) {
                // Empty repository has no commits
                return@runCatching emptyList()
            }
            if (!response.isSuccessful) {
                error(GitHubClient.parseErrorMessage(response))
            }
            response.body().orEmpty()
        }
    }

    suspend fun fetchRepoStatistics(
        repo: GitHubRepo,
        branch: String
    ): Result<RepoStatisticsResult> {
        return runCatching {
            val owner = repo.owner.login
            val repoName = repo.name
            val targetBranch = branch.ifBlank { repo.defaultBranch.ifBlank { "main" } }

            val langMap: Map<String, Long> = runCatching {
                val langResp = api.getRepoLanguages(owner, repoName)
                if (langResp.isSuccessful) langResp.body().orEmpty() else emptyMap()
            }.getOrDefault(emptyMap())

            val totalLangBytes = langMap.values.sum().coerceAtLeast(1L)
            val languages = langMap.entries
                .sortedByDescending { it.value }
                .map { (lang, bytes) ->
                    RepoLanguageStat(
                        language = lang,
                        bytes = bytes,
                        percentage = (bytes.toFloat() / totalLangBytes.toFloat()) * 100f
                    )
                }

            val refResp = api.getBranchRef(owner, repoName, encodeBranchPath(targetBranch))
            if (refResp.code() == 409 || refResp.code() == 404) {
                return@runCatching RepoStatisticsResult(
                    repoFullName = repo.fullName,
                    branch = targetBranch,
                    totalStorageBytes = repo.size * 1024L,
                    totalTreeFileBytes = 0L,
                    fileCount = 0,
                    folderCount = 0,
                    primaryLanguage = languages.firstOrNull()?.language ?: "Tiada",
                    languages = languages,
                    extensionStats = emptyList(),
                    largestFiles = emptyList(),
                    isTreeTruncated = false
                )
            }
            if (!refResp.isSuccessful) error(GitHubClient.parseErrorMessage(refResp))
            val commitSha = refResp.body()?.refObject?.sha ?: error("SHA branch tidak ditemui.")

            val commitResp = api.getCommit(owner, repoName, commitSha)
            if (!commitResp.isSuccessful) error(GitHubClient.parseErrorMessage(commitResp))
            val treeSha = commitResp.body()?.tree?.sha ?: error("Tree SHA tidak ditemui.")

            val treeResp = api.getTreeRecursive(owner, repoName, treeSha, recursive = 1)
            if (!treeResp.isSuccessful) error(GitHubClient.parseErrorMessage(treeResp))
            val tree = treeResp.body() ?: error("Struktur repositori kosong.")

            val blobs = tree.tree.filter { it.type == "blob" }
            val folders = tree.tree.count { it.type == "tree" }
            val treeBytes = blobs.sumOf { it.size ?: 0L }
            val storageBytes = maxOf(repo.size * 1024L, treeBytes)

            val extStats = blobs
                .groupBy { entry ->
                    val name = entry.path.substringAfterLast('/')
                    val ext = FormatUtils.fileExtension(name)
                    if (ext.isBlank()) "lain" else ".$ext"
                }
                .map { (ext, items) ->
                    RepoExtensionStat(
                        extension = ext,
                        fileCount = items.size,
                        totalBytes = items.sumOf { it.size ?: 0L }
                    )
                }
                .sortedWith(compareByDescending<RepoExtensionStat> { it.totalBytes }.thenByDescending { it.fileCount })
                .take(8)

            val largest = blobs
                .sortedByDescending { it.size ?: 0L }
                .take(5)
                .map { RepoFileRank(path = it.path, sizeBytes = it.size ?: 0L) }

            RepoStatisticsResult(
                repoFullName = repo.fullName,
                branch = targetBranch,
                totalStorageBytes = storageBytes,
                totalTreeFileBytes = treeBytes,
                fileCount = blobs.size,
                folderCount = folders,
                primaryLanguage = languages.firstOrNull()?.language ?: "Tiada",
                languages = languages,
                extensionStats = extStats,
                largestFiles = largest,
                isTreeTruncated = tree.truncated
            )
        }
    }

    suspend fun deleteRemoteRepository(repoObj: GitHubRepo): Result<Unit> {
        val owner = repoObj.owner.login
        val repo = repoObj.name
        return runCatching {
            val response = api.deleteRepo(owner, repo)
            if (!response.isSuccessful) {
                if (response.code() == 403) {
                    error("Akses ditolak (HTTP 403). Pastikan token ghp_ anda mempunyai skop 'delete_repo'.")
                }
                error(GitHubClient.parseErrorMessage(response))
            }
            dao.insertPushHistory(
                PushHistoryEntity(
                    repoFullName = repoObj.fullName,
                    repoUrl = repoObj.htmlUrl,
                    branch = repoObj.defaultBranch,
                    commitSha = "",
                    commitMessage = "Padam repositori ${repoObj.fullName} melalui File Z Manager",
                    isNewRepo = false,
                    isPrivate = repoObj.private,
                    fileCount = 1,
                    totalBytes = repoObj.size * 1024L,
                    skippedCount = 0,
                    sourceFolderName = repoObj.fullName,
                    status = "SUCCESS",
                    actionType = PushHistoryEntity.ACTION_DELETE_REPO
                )
            )
            Unit
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Gagal memadam repositori."
            dao.insertPushHistory(
                PushHistoryEntity(
                    repoFullName = repoObj.fullName,
                    repoUrl = repoObj.htmlUrl,
                    branch = repoObj.defaultBranch,
                    commitSha = "",
                    commitMessage = "Gagal padam repositori ${repoObj.fullName}",
                    isNewRepo = false,
                    isPrivate = repoObj.private,
                    fileCount = 0,
                    totalBytes = repoObj.size * 1024L,
                    skippedCount = 0,
                    sourceFolderName = repoObj.fullName,
                    status = "FAILED",
                    errorMessage = msg,
                    actionType = PushHistoryEntity.ACTION_DELETE_REPO
                )
            )
        }
    }

    suspend fun createOrUpdateRemoteFile(
        owner: String,
        repo: String,
        currentPath: String,
        rawFilePath: String,
        content: String,
        branch: String,
        commitMessage: String = "",
        existingSha: String? = null,
        repoUrl: String = "https://github.com/$owner/$repo",
        isPrivate: Boolean = false
    ): Result<String> = saveRemoteFileInternal(
        owner = owner,
        repo = repo,
        currentPath = currentPath,
        rawFilePath = rawFilePath,
        content = content,
        branch = branch,
        commitMessage = commitMessage,
        existingSha = existingSha,
        repoUrl = repoUrl,
        isPrivate = isPrivate
    ).map { it.path }

    suspend fun saveRemoteFileEdit(
        owner: String,
        repo: String,
        filePath: String,
        content: String,
        branch: String,
        commitMessage: String = "",
        existingSha: String,
        repoUrl: String = "https://github.com/$owner/$repo",
        isPrivate: Boolean = false
    ): Result<RemoteEditSuccess> = saveRemoteFileInternal(
        owner = owner,
        repo = repo,
        currentPath = "",
        rawFilePath = filePath,
        content = content,
        branch = branch,
        commitMessage = commitMessage,
        existingSha = existingSha,
        repoUrl = repoUrl,
        isPrivate = isPrivate
    )

    private suspend fun saveRemoteFileInternal(
        owner: String,
        repo: String,
        currentPath: String,
        rawFilePath: String,
        content: String,
        branch: String,
        commitMessage: String,
        existingSha: String?,
        repoUrl: String,
        isPrivate: Boolean
    ): Result<RemoteEditSuccess> {
        val repoFullName = "$owner/$repo"
        val cleanCurrent = FormatUtils.sanitizeRemotePrefix(currentPath)
        val cleanRelative = sanitizeStrictRemotePath(rawFilePath)
        val fullPath = listOf(cleanCurrent, cleanRelative)
            .filter { it.isNotEmpty() }
            .joinToString("/")
        val isUpdate = !existingSha.isNullOrBlank()
        val actionType = if (isUpdate) PushHistoryEntity.ACTION_EDIT_FILE else PushHistoryEntity.ACTION_CREATE_FILE
        val finalCommitMessage = commitMessage.trim().ifEmpty {
            if (isUpdate) "Update $fullPath via File Z Manager" else "Create $fullPath via File Z Manager"
        }
        val contentBytes = content.toByteArray(Charsets.UTF_8)

        return runCatching {
            if (cleanRelative.isEmpty()) {
                error("Nama fail tidak sah. Elakkan aksara '.' atau '..'.")
            }
            if (contentBytes.size.toLong() > MAX_SINGLE_FILE_BYTES) {
                error("Fail melebihi had saiz muat naik (${FormatUtils.formatBytes(MAX_SINGLE_FILE_BYTES)}).")
            }

            val targetBranch = branch.trim().ifEmpty { "main" }
            val encodedBase64 = Base64.encodeToString(contentBytes, Base64.NO_WRAP)
            val response = api.putFileContent(
                owner = owner,
                repo = repo,
                path = encodeGitHubPath(fullPath),
                body = PutContentRequest(
                    message = finalCommitMessage,
                    content = encodedBase64,
                    branch = targetBranch,
                    sha = existingSha
                )
            )
            if (!response.isSuccessful) {
                val baseErr = GitHubClient.parseErrorMessage(response)
                if (response.code() == 409) {
                    error("Fail telah berubah di GitHub (konflik SHA). Muat semula fail sebelum menyimpan. ($baseErr)")
                }
                if (response.code() == 422 && !isUpdate) {
                    error("Fail '$fullPath' mungkin sudah wujud pada branch '$targetBranch'. ($baseErr)")
                }
                error(baseErr)
            }

            val body = response.body()
            val commitSha = body?.commit?.sha.orEmpty()
            val updatedContent = body?.content
            val historyId = dao.insertPushHistory(
                PushHistoryEntity(
                    repoFullName = repoFullName,
                    repoUrl = repoUrl,
                    branch = targetBranch,
                    commitSha = commitSha,
                    commitMessage = finalCommitMessage,
                    isNewRepo = false,
                    isPrivate = isPrivate,
                    fileCount = 1,
                    totalBytes = contentBytes.size.toLong(),
                    skippedCount = 0,
                    sourceFolderName = fullPath,
                    status = "SUCCESS",
                    actionType = actionType
                )
            )
            dao.insertPushFileLogs(
                listOf(
                    PushFileLogEntity(
                        historyId = historyId,
                        relativePath = fullPath,
                        sizeBytes = contentBytes.size.toLong(),
                        blobSha = commitSha,
                        status = "SUCCESS",
                        detailMessage = if (isUpdate) "Dikemas kini di GitHub" else "Dicipta di GitHub"
                    )
                )
            )
            RemoteEditSuccess(
                path = fullPath,
                updatedSha = updatedContent?.sha,
                updatedSize = updatedContent?.size ?: contentBytes.size.toLong(),
                commitSha = commitSha
            )
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Gagal menyimpan fail ke GitHub."
            if (fullPath.isNotEmpty()) {
                val historyId = dao.insertPushHistory(
                    PushHistoryEntity(
                        repoFullName = repoFullName,
                        repoUrl = repoUrl,
                        branch = branch.ifBlank { "main" },
                        commitSha = "",
                        commitMessage = finalCommitMessage,
                        isNewRepo = false,
                        isPrivate = isPrivate,
                        fileCount = 0,
                        totalBytes = contentBytes.size.toLong(),
                        skippedCount = 0,
                        sourceFolderName = fullPath,
                        status = "FAILED",
                        errorMessage = msg,
                        actionType = actionType
                    )
                )
                dao.insertPushFileLogs(
                    listOf(
                        PushFileLogEntity(
                            historyId = historyId,
                            relativePath = fullPath,
                            sizeBytes = contentBytes.size.toLong(),
                            status = "FAILED",
                            detailMessage = msg
                        )
                    )
                )
            }
        }
    }

    suspend fun createRemoteFolder(
        owner: String,
        repo: String,
        currentPath: String,
        rawFolderName: String,
        rawInitFileName: String = ".gitkeep",
        initContent: String = "",
        branch: String,
        commitMessage: String = "",
        repoUrl: String = "https://github.com/$owner/$repo",
        isPrivate: Boolean = false
    ): Result<String> {
        val repoFullName = "$owner/$repo"
        val cleanCurrent = FormatUtils.sanitizeRemotePrefix(currentPath)
        val cleanFolder = sanitizeStrictRemotePath(rawFolderName)
        val cleanInitFile = sanitizeStrictRemotePath(rawInitFileName.ifBlank { ".gitkeep" })
            .substringAfterLast('/')
            .ifBlank { ".gitkeep" }
        val folderPath = listOf(cleanCurrent, cleanFolder)
            .filter { it.isNotEmpty() }
            .joinToString("/")
        val fullInitPath = if (folderPath.isNotEmpty()) "$folderPath/$cleanInitFile" else ""
        val finalCommitMessage = commitMessage.trim().ifEmpty {
            "Create folder $folderPath via File Z Manager"
        }
        val contentBytes = initContent.toByteArray(Charsets.UTF_8)

        return runCatching {
            if (cleanFolder.isEmpty()) {
                error("Nama folder tidak sah. Elakkan aksara '.' atau '..'.")
            }

            val targetBranch = branch.trim().ifEmpty { "main" }
            val encodedBase64 = Base64.encodeToString(contentBytes, Base64.NO_WRAP)
            val response = api.putFileContent(
                owner = owner,
                repo = repo,
                path = encodeGitHubPath(fullInitPath),
                body = PutContentRequest(
                    message = finalCommitMessage,
                    content = encodedBase64,
                    branch = targetBranch,
                    sha = null
                )
            )
            if (!response.isSuccessful) {
                val baseErr = GitHubClient.parseErrorMessage(response)
                if (response.code() == 422) {
                    error("Folder atau fail '$fullInitPath' mungkin sudah wujud pada branch '$targetBranch'. ($baseErr)")
                }
                error(baseErr)
            }

            val commitSha = response.body()?.commit?.sha.orEmpty()
            val historyId = dao.insertPushHistory(
                PushHistoryEntity(
                    repoFullName = repoFullName,
                    repoUrl = repoUrl,
                    branch = targetBranch,
                    commitSha = commitSha,
                    commitMessage = finalCommitMessage,
                    isNewRepo = false,
                    isPrivate = isPrivate,
                    fileCount = 1,
                    totalBytes = contentBytes.size.toLong(),
                    skippedCount = 0,
                    sourceFolderName = folderPath,
                    status = "SUCCESS",
                    actionType = PushHistoryEntity.ACTION_CREATE_FOLDER
                )
            )
            dao.insertPushFileLogs(
                listOf(
                    PushFileLogEntity(
                        historyId = historyId,
                        relativePath = fullInitPath,
                        sizeBytes = contentBytes.size.toLong(),
                        blobSha = commitSha,
                        status = "SUCCESS",
                        detailMessage = "Folder '$folderPath' dicipta di GitHub"
                    )
                )
            )
            folderPath
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Gagal mencipta folder di GitHub."
            if (fullInitPath.isNotEmpty()) {
                val historyId = dao.insertPushHistory(
                    PushHistoryEntity(
                        repoFullName = repoFullName,
                        repoUrl = repoUrl,
                        branch = branch.ifBlank { "main" },
                        commitSha = "",
                        commitMessage = finalCommitMessage,
                        isNewRepo = false,
                        isPrivate = isPrivate,
                        fileCount = 0,
                        totalBytes = contentBytes.size.toLong(),
                        skippedCount = 0,
                        sourceFolderName = folderPath,
                        status = "FAILED",
                        errorMessage = msg,
                        actionType = PushHistoryEntity.ACTION_CREATE_FOLDER
                    )
                )
                dao.insertPushFileLogs(
                    listOf(
                        PushFileLogEntity(
                            historyId = historyId,
                            relativePath = fullInitPath,
                            sizeBytes = contentBytes.size.toLong(),
                            status = "FAILED",
                            detailMessage = msg
                        )
                    )
                )
            }
        }
    }

    private fun sanitizeStrictRemotePath(raw: String): String {
        val cleaned = raw.trim().replace('\\', '/').trim('/')
        if (cleaned.isEmpty()) return ""
        val segments = cleaned.split('/').map { it.trim() }
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) return ""
        return segments.joinToString("/")
    }

    suspend fun fetchWorkflowRuns(
        owner: String,
        repo: String,
        perPage: Int = 25
    ): Result<List<GitHubWorkflowRun>> {
        return runCatching {
            val response = api.listWorkflowRuns(owner, repo, perPage)
            if (!response.isSuccessful) {
                error(GitHubClient.parseErrorMessage(response))
            }
            response.body()?.workflowRuns.orEmpty()
        }
    }

    suspend fun fetchRunArtifacts(
        owner: String,
        repo: String,
        runId: Long
    ): Result<List<GitHubArtifact>> {
        return runCatching {
            val response = api.listRunArtifacts(owner, repo, runId)
            if (!response.isSuccessful) {
                error(GitHubClient.parseErrorMessage(response))
            }
            response.body()?.artifacts.orEmpty()
        }
    }

    suspend fun fetchRepoArtifacts(
        owner: String,
        repo: String
    ): Result<List<GitHubArtifact>> {
        return runCatching {
            val response = api.listRepoArtifacts(owner, repo)
            if (!response.isSuccessful) {
                error(GitHubClient.parseErrorMessage(response))
            }
            response.body()?.artifacts.orEmpty()
        }
    }

    companion object {
        // 35 MB safe mobile limit per blob (GitHub API base64 adds ~33% overhead)
        const val MAX_SINGLE_FILE_BYTES = 35L * 1024L * 1024L
    }
}
