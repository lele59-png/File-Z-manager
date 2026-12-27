package com.example.data.remote

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import kotlin.coroutines.coroutineContext

data class DownloadedArtifactFile(
    val name: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val mimeType: String,
    val mediaStoreUri: String? = null
)

data class ArtifactDownloadResult(
    val artifactId: Long,
    val artifactName: String,
    val repoFullName: String,
    val zipFile: DownloadedArtifactFile,
    val extractedFiles: List<DownloadedArtifactFile>,
    val outputDirectoryPath: String,
    val displayLocation: String
)

class GitHubArtifactDownloader(
    private val context: Context,
    private val tokenProvider: () -> String?,
    private val httpClient: OkHttpClient = defaultClient()
) {

    suspend fun downloadArtifact(
        repoFullName: String,
        artifact: GitHubArtifact,
        autoExtractZip: Boolean = true,
        onProgress: (downloadedBytes: Long, totalBytes: Long, statusText: String) -> Unit
    ): Result<ArtifactDownloadResult> = withContext(Dispatchers.IO) {
        runCatching {
            val initialUrl = artifact.archiveDownloadUrl.trim()
            if (initialUrl.isEmpty()) {
                error("URL muat turun artifact kosong.")
            }

            onProgress(0L, artifact.sizeInBytes, "Menghubungi GitHub Actions...")

            val targetDir = resolveArtifactDirectory(repoFullName, artifact.name)
            val safeZipName = sanitizeFileName(artifact.name).let { base ->
                if (base.endsWith(".zip", ignoreCase = true)) base else "$base.zip"
            }
            val zipFile = File(targetDir, safeZipName)

            val response = executeWithSafeRedirects(initialUrl, tokenProvider()?.trim().orEmpty())
            response.use { resp ->
                if (!resp.isSuccessful) {
                    when (resp.code) {
                        401 -> error("Token tidak sah atau tamat tempoh (HTTP 401).")
                        403 -> error("Akses ditolak (HTTP 403). Pastikan token mempunyai skop 'repo' atau 'actions:read'.")
                        404 -> error("Artifact tidak ditemui atau telah tamat tempoh (HTTP 404).")
                        410 -> error("Artifact telah tamat tempoh (HTTP 410).")
                        else -> error("Gagal memuat turun artifact (HTTP ${resp.code}).")
                    }
                }
                val body = resp.body ?: error("Respons fail kosong dari GitHub.")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: artifact.sizeInBytes

                body.byteStream().use { input ->
                    saveStreamWithProgress(
                        input = input,
                        destination = zipFile,
                        totalBytes = totalBytes,
                        onProgress = onProgress
                    )
                }
            }

            val zipMime = "application/zip"
            val zipMediaUri = saveToMediaStoreDownloadsIfSupported(
                source = zipFile,
                repoFullName = repoFullName,
                artifactFolder = sanitizeSegment(artifact.name),
                mimeType = zipMime
            )

            val extracted = if (autoExtractZip) {
                onProgress(zipFile.length(), zipFile.length(), "Mengekstrak fail dari arkib ZIP...")
                val extractDir = File(targetDir, "extracted").apply { mkdirs() }
                extractZipSafely(zipFile, extractDir).map { file ->
                    val mime = detectMimeType(file.name)
                    val msUri = saveToMediaStoreDownloadsIfSupported(
                        source = file,
                        repoFullName = repoFullName,
                        artifactFolder = "${sanitizeSegment(artifact.name)}/extracted",
                        mimeType = mime
                    )
                    DownloadedArtifactFile(
                        name = file.name,
                        absolutePath = file.absolutePath,
                        sizeBytes = file.length(),
                        mimeType = mime,
                        mediaStoreUri = msUri
                    )
                }
            } else {
                emptyList()
            }

            val displayLoc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "Download/FileZManager/Actions/${sanitizeRepoFolder(repoFullName)}/${sanitizeSegment(artifact.name)}"
            } else {
                targetDir.absolutePath
            }

            ArtifactDownloadResult(
                artifactId = artifact.id,
                artifactName = artifact.name,
                repoFullName = repoFullName,
                zipFile = DownloadedArtifactFile(
                    name = zipFile.name,
                    absolutePath = zipFile.absolutePath,
                    sizeBytes = zipFile.length(),
                    mimeType = zipMime,
                    mediaStoreUri = zipMediaUri
                ),
                extractedFiles = extracted,
                outputDirectoryPath = if (extracted.isNotEmpty()) {
                    File(targetDir, "extracted").absolutePath
                } else {
                    targetDir.absolutePath
                },
                displayLocation = displayLoc
            )
        }
    }

    private suspend fun executeWithSafeRedirects(
        startUrl: String,
        token: String,
        maxHops: Int = 5
    ): okhttp3.Response {
        var currentUrl = startUrl
        repeat(maxHops) {
            coroutineContext.ensureActive()
            val parsedUrl = currentUrl.toHttpUrlOrNull()
                ?: error("URL muat turun tidak sah: $currentUrl")
            if (!parsedUrl.isHttps) {
                error("Hanya pautan HTTPS dibenarkan untuk muat turun artifact.")
            }

            val isGitHubApiHost = parsedUrl.host.equals("api.github.com", ignoreCase = true)
            val requestBuilder = Request.Builder()
                .url(parsedUrl)
                .header("User-Agent", "FileZManager-Android/1.0")
            if (isGitHubApiHost) {
                requestBuilder.header("Accept", "application/vnd.github+json")
                requestBuilder.header("X-GitHub-Api-Version", "2022-11-28")
                if (token.isNotEmpty()) {
                    requestBuilder.header("Authorization", "Bearer $token")
                }
            }

            val response = httpClient.newCall(requestBuilder.build()).execute()
            if (response.code in listOf(301, 302, 303, 307, 308)) {
                val location = response.header("Location")
                response.close()
                if (location.isNullOrBlank()) {
                    error("Redirect tanpa header Location dari GitHub.")
                }
                val resolved = parsedUrl.resolve(location)
                    ?: error("Pautan redirect tidak sah.")
                currentUrl = resolved.toString()
            } else {
                return response
            }
        }
        error("Terlalu banyak redirect semasa memuat turun artifact.")
    }

    private suspend fun saveStreamWithProgress(
        input: InputStream,
        destination: File,
        totalBytes: Long,
        onProgress: (Long, Long, String) -> Unit
    ) {
        val tempFile = File(destination.parentFile, "${destination.name}.part")
        var downloaded = 0L
        var lastReportAt = 0L
        try {
            FileOutputStream(tempFile).use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                    downloaded += read
                    val now = System.currentTimeMillis()
                    if (now - lastReportAt >= 120L || (totalBytes > 0L && downloaded >= totalBytes)) {
                        lastReportAt = now
                        onProgress(downloaded, totalBytes, "Memuat turun...")
                    }
                }
                output.flush()
            }
            if (destination.exists()) {
                destination.delete()
            }
            if (!tempFile.renameTo(destination)) {
                tempFile.copyTo(destination, overwrite = true)
                tempFile.delete()
            }
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    private fun resolveArtifactDirectory(repoFullName: String, artifactName: String): File {
        val repoFolder = sanitizeRepoFolder(repoFullName)
        val artifactFolder = sanitizeSegment(artifactName)
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "downloads")
        return File(base, "Actions/$repoFolder/$artifactFolder").apply { mkdirs() }
    }

    private fun saveToMediaStoreDownloadsIfSupported(
        source: File,
        repoFullName: String,
        artifactFolder: String,
        mimeType: String
    ): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val resolver = context.contentResolver
            val relPath = "${Environment.DIRECTORY_DOWNLOADS}/FileZManager/Actions/${sanitizeRepoFolder(repoFullName)}/$artifactFolder"
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, source.name)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, relPath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri: Uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching null
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input ->
                    input.copyTo(out)
                }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri.toString()
        }.getOrNull()
    }

    companion object {
        private const val MAX_EXTRACTED_ENTRIES = 500
        private const val MAX_EXTRACTED_BYTES = 512L * 1024L * 1024L

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun extractZipSafely(zipFile: File, targetDir: File): List<File> {
            targetDir.mkdirs()
            val canonicalTarget = targetDir.canonicalPath
            val extracted = mutableListOf<File>()
            var totalBytes = 0L
            var entryCount = 0

            ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    if (entryCount > MAX_EXTRACTED_ENTRIES) {
                        error("Arkib ZIP mempunyai terlalu banyak fail (> $MAX_EXTRACTED_ENTRIES).")
                    }
                    val outFile = File(targetDir, entry.name)
                    val canonicalOut = outFile.canonicalPath
                    if (!canonicalOut.startsWith(canonicalTarget + File.separator)) {
                        error("Arkib ZIP tidak selamat (laluan keluar folder): ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { out ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = zis.read(buffer)
                                if (read == -1) break
                                totalBytes += read
                                if (totalBytes > MAX_EXTRACTED_BYTES) {
                                    error("Saiz fail selepas ekstrak melebihi had 512 MB.")
                                }
                                out.write(buffer, 0, read)
                            }
                        }
                        extracted += outFile
                    }
                    zis.closeEntry()
                }
            }
            return extracted.sortedBy { it.name.lowercase() }
        }

        fun detectMimeType(fileName: String): String {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "apk" -> "application/vnd.android.package-archive"
                "aab" -> "application/octet-stream"
                "exe", "msi", "dmg", "appimage", "bin" -> "application/octet-stream"
                "zip" -> "application/zip"
                "tar" -> "application/x-tar"
                "gz", "tgz" -> "application/gzip"
                "json" -> "application/json"
                "txt", "log", "md" -> "text/plain"
                "pdf" -> "application/pdf"
                else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
            }
        }

        private fun sanitizeRepoFolder(repoFullName: String): String =
            repoFullName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "repo" }

        private fun sanitizeSegment(raw: String): String =
            raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").trim('_').ifBlank { "artifact" }

        private fun sanitizeFileName(raw: String): String =
            raw.replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim().ifBlank { "artifact" }
    }
}
