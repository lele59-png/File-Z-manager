package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GitHubUser(
    val login: String,
    val name: String? = null,
    val email: String? = null,
    @Json(name = "avatar_url") val avatarUrl: String? = null,
    @Json(name = "public_repos") val publicRepos: Int = 0,
    @Json(name = "total_private_repos") val totalPrivateRepos: Int? = null,
    @Json(name = "html_url") val htmlUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubRepo(
    val id: Long,
    val name: String,
    @Json(name = "full_name") val fullName: String,
    val private: Boolean = false,
    val description: String? = null,
    @Json(name = "html_url") val htmlUrl: String,
    @Json(name = "default_branch") val defaultBranch: String = "main",
    val owner: RepoOwner,
    @Json(name = "updated_at") val updatedAt: String? = null,
    val size: Long = 0L
)

@JsonClass(generateAdapter = true)
data class RepoOwner(
    val login: String
)

@JsonClass(generateAdapter = true)
data class CreateRepoRequest(
    val name: String,
    val description: String? = null,
    val private: Boolean = false,
    @Json(name = "auto_init") val autoInit: Boolean = true,
    @Json(name = "gitignore_template") val gitignoreTemplate: String? = null,
    @Json(name = "license_template") val licenseTemplate: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateBlobRequest(
    val content: String,
    val encoding: String = "base64"
)

@JsonClass(generateAdapter = true)
data class CreateBlobResponse(
    val sha: String,
    val url: String? = null
)

@JsonClass(generateAdapter = true)
data class GitTreeEntry(
    val path: String,
    val mode: String = "100644",
    val type: String = "blob",
    val sha: String
)

@JsonClass(generateAdapter = true)
data class CreateTreeRequest(
    @Json(name = "base_tree") val baseTree: String? = null,
    val tree: List<GitTreeEntry>
)

@JsonClass(generateAdapter = true)
data class CreateTreeResponse(
    val sha: String
)

@JsonClass(generateAdapter = true)
data class GitCommitObject(
    val sha: String,
    val tree: GitShaRef
)

@JsonClass(generateAdapter = true)
data class GitShaRef(
    val sha: String
)

@JsonClass(generateAdapter = true)
data class CreateCommitRequest(
    val message: String,
    val tree: String,
    val parents: List<String>
)

@JsonClass(generateAdapter = true)
data class CreateCommitResponse(
    val sha: String,
    @Json(name = "html_url") val htmlUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GitRefResponse(
    val ref: String,
    @Json(name = "object") val refObject: GitRefObject
)

@JsonClass(generateAdapter = true)
data class GitRefObject(
    val sha: String,
    val type: String? = null
)

@JsonClass(generateAdapter = true)
data class UpdateRefRequest(
    val sha: String,
    val force: Boolean = false
)

@JsonClass(generateAdapter = true)
data class CreateRefRequest(
    val ref: String,
    val sha: String
)

@JsonClass(generateAdapter = true)
data class PutContentRequest(
    val message: String,
    val content: String,
    val branch: String,
    val sha: String? = null
)

@JsonClass(generateAdapter = true)
data class PutContentResponse(
    val content: GitHubContentItem? = null,
    val commit: GitCommitSummary? = null
)

@JsonClass(generateAdapter = true)
data class GitCommitSummary(
    val sha: String
)

@JsonClass(generateAdapter = true)
data class GitHubErrorBody(
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubContentItem(
    val name: String,
    val path: String,
    val sha: String,
    val size: Long = 0L,
    val type: String, // "file", "dir", "symlink", "submodule"
    @Json(name = "html_url") val htmlUrl: String? = null,
    @Json(name = "download_url") val downloadUrl: String? = null,
    val content: String? = null,
    val encoding: String? = null
)

@JsonClass(generateAdapter = true)
data class DeleteContentRequest(
    val message: String,
    val sha: String,
    val branch: String
)

@JsonClass(generateAdapter = true)
data class GitHubTreeReadResponse(
    val sha: String,
    val tree: List<GitHubTreeReadEntry> = emptyList(),
    val truncated: Boolean = false
)

@JsonClass(generateAdapter = true)
data class GitHubTreeReadEntry(
    val path: String,
    val mode: String = "100644",
    val type: String, // "blob", "tree", "commit"
    val sha: String,
    val size: Long? = null
)

@JsonClass(generateAdapter = true)
data class GitHubBranchInfo(
    val name: String
)

@JsonClass(generateAdapter = true)
data class GitHubCommitListItem(
    val sha: String,
    @Json(name = "html_url") val htmlUrl: String? = null,
    val commit: GitHubCommitDetail,
    val author: GitHubCommitUser? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCommitDetail(
    val message: String,
    val author: GitHubCommitAuthor? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCommitAuthor(
    val name: String? = null,
    val email: String? = null,
    val date: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCommitUser(
    val login: String,
    @Json(name = "avatar_url") val avatarUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubWorkflowRunsResponse(
    @Json(name = "total_count") val totalCount: Int = 0,
    @Json(name = "workflow_runs") val workflowRuns: List<GitHubWorkflowRun> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubWorkflowRun(
    val id: Long,
    val name: String? = null,
    @Json(name = "display_title") val displayTitle: String? = null,
    @Json(name = "head_branch") val headBranch: String? = null,
    @Json(name = "head_sha") val headSha: String = "",
    val event: String = "",
    val status: String = "", // "queued", "in_progress", "completed"
    val conclusion: String? = null, // "success", "failure", "cancelled", "skipped", etc.
    @Json(name = "run_number") val runNumber: Int = 0,
    @Json(name = "html_url") val htmlUrl: String? = null,
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "updated_at") val updatedAt: String? = null,
    val actor: GitHubWorkflowActor? = null
) {
    val label: String
        get() = name?.takeIf { it.isNotBlank() }
            ?: displayTitle?.takeIf { it.isNotBlank() }
            ?: "Workflow #$runNumber"

    val isCompletedSuccess: Boolean
        get() = status.equals("completed", ignoreCase = true) &&
            conclusion.equals("success", ignoreCase = true)
}

@JsonClass(generateAdapter = true)
data class GitHubWorkflowActor(
    val login: String,
    @Json(name = "avatar_url") val avatarUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubArtifactsResponse(
    @Json(name = "total_count") val totalCount: Int = 0,
    val artifacts: List<GitHubArtifact> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubArtifactWorkflowRef(
    val id: Long? = null,
    @Json(name = "head_branch") val headBranch: String? = null,
    @Json(name = "head_sha") val headSha: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubArtifact(
    val id: Long,
    val name: String,
    @Json(name = "size_in_bytes") val sizeInBytes: Long = 0L,
    val expired: Boolean = false,
    @Json(name = "archive_download_url") val archiveDownloadUrl: String,
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "updated_at") val updatedAt: String? = null,
    @Json(name = "expires_at") val expiresAt: String? = null,
    @Json(name = "workflow_run") val workflowRun: GitHubArtifactWorkflowRef? = null
)
