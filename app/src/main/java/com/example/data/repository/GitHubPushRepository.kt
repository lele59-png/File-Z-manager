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
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubClient
import com.example.data.remote.GitHubRepo
import com.example.data.remote.GitHubUser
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
            val response = api.listUserRepos()
            if (!response.isSuccessful) {
                error(GitHubClient.parseErrorMessage(response))
            }
            response.body().orEmpty()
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

    companion object {
        // 35 MB safe mobile limit per blob (GitHub API base64 adds ~33% overhead)
        const val MAX_SINGLE_FILE_BYTES = 35L * 1024L * 1024L
    }
}
