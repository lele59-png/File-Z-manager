package com.example.data.files

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import com.example.utils.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.Locale
import kotlin.coroutines.coroutineContext

data class LocalFileNode(
    val file: File,
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val childCount: Int,
    val sizeBytes: Long,
    val lastModified: Long,
    val mimeType: String,
    val isHidden: Boolean
)

data class StorageStats(
    val totalBytes: Long,
    val freeBytes: Long
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0L)
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class QuickStorageFolder(
    val label: String,
    val path: String
)

class LocalStorageManager(private val context: Context) {

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun buildManageAllFilesIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    fun buildFallbackManageAllFilesIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    fun getStorageRoot(): File = Environment.getExternalStorageDirectory()

    fun getStorageStats(): StorageStats {
        return runCatching {
            val root = getStorageRoot()
            val stat = StatFs(root.path)
            StorageStats(
                totalBytes = stat.totalBytes,
                freeBytes = stat.availableBytes
            )
        }.getOrDefault(StorageStats(0L, 0L))
    }

    fun getQuickFolders(): List<QuickStorageFolder> {
        val root = getStorageRoot()
        val shortcuts = mutableListOf(
            QuickStorageFolder("Storan", root.absolutePath)
        )
        val candidates = listOf(
            "Download" to Environment.DIRECTORY_DOWNLOADS,
            "Documents" to Environment.DIRECTORY_DOCUMENTS,
            "DCIM" to Environment.DIRECTORY_DCIM,
            "Pictures" to Environment.DIRECTORY_PICTURES,
            "Movies" to Environment.DIRECTORY_MOVIES,
            "Music" to Environment.DIRECTORY_MUSIC
        )
        candidates.forEach { (label, dirType) ->
            val dir = File(root, dirType)
            if (dir.exists() && dir.isDirectory) {
                shortcuts += QuickStorageFolder(label, dir.absolutePath)
            }
        }
        return shortcuts
    }

    fun buildBreadcrumbs(currentDir: File): List<BreadcrumbItem> {
        val root = getStorageRoot()
        val rootPath = root.absolutePath.trimEnd('/')
        val currentPath = currentDir.absolutePath.trimEnd('/')
        if (!currentPath.startsWith(rootPath)) {
            return listOf(BreadcrumbItem(currentDir.absolutePath, currentDir.name.ifBlank { "Storan" }))
        }
        val crumbs = mutableListOf(BreadcrumbItem(rootPath, "Storan"))
        val relative = currentPath.removePrefix(rootPath).trim('/')
        if (relative.isNotEmpty()) {
            var running = rootPath
            relative.split('/').forEach { segment ->
                running = "$running/$segment"
                crumbs += BreadcrumbItem(running, segment)
            }
        }
        return crumbs
    }

    suspend fun listDirectory(
        directory: File,
        sortOption: FileSortOption = FileSortOption.NAME,
        showHidden: Boolean = true
    ): List<LocalFileNode> = withContext(Dispatchers.IO) {
        val rawFiles = runCatching { directory.listFiles() }.getOrNull() ?: return@withContext emptyList()
        val nodes = rawFiles.mapNotNull { file ->
            coroutineContext.ensureActive()
            val name = file.name
            val hidden = file.isHidden || name.startsWith(".")
            if (!showHidden && hidden) return@mapNotNull null
            val isDir = file.isDirectory
            val count = if (isDir) {
                runCatching {
                    file.listFiles()?.count { child -> showHidden || (!child.isHidden && !child.name.startsWith(".")) } ?: 0
                }.getOrDefault(0)
            } else {
                0
            }
            val size = if (isDir) 0L else runCatching { file.length() }.getOrDefault(0L)
            LocalFileNode(
                file = file,
                path = file.absolutePath,
                name = name,
                isDirectory = isDir,
                childCount = count,
                sizeBytes = size,
                lastModified = runCatching { file.lastModified() }.getOrDefault(0L),
                mimeType = if (isDir) "inode/directory" else guessMimeType(name),
                isHidden = hidden
            )
        }

        val comparator = when (sortOption) {
            FileSortOption.NAME -> compareByDescending<LocalFileNode> { it.isDirectory }
                .thenBy { it.name.lowercase(Locale.US) }
            FileSortOption.SIZE -> compareByDescending<LocalFileNode> { it.isDirectory }
                .thenByDescending { it.sizeBytes }
                .thenBy { it.name.lowercase(Locale.US) }
            FileSortOption.DATE -> compareByDescending<LocalFileNode> { it.isDirectory }
                .thenByDescending { it.lastModified }
                .thenBy { it.name.lowercase(Locale.US) }
            FileSortOption.TYPE -> compareByDescending<LocalFileNode> { it.isDirectory }
                .thenBy { FormatUtils.fileExtension(it.name) }
                .thenBy { it.name.lowercase(Locale.US) }
        }
        nodes.sortedWith(comparator)
    }

    suspend fun collectFilesRecursively(
        selectedPaths: Set<String>,
        baseDirectory: File,
        rules: IgnoreRules,
        onProgress: ((scannedCount: Int, currentPath: String) -> Unit)? = null
    ): List<StagedFile> = withContext(Dispatchers.IO) {
        val out = mutableListOf<StagedFile>()
        val targets = if (selectedPaths.isEmpty()) {
            listOf(baseDirectory)
        } else {
            selectedPaths.map { File(it) }.filter { it.exists() }
        }

        val basePrefix = if (selectedPaths.isEmpty()) {
            baseDirectory.absolutePath.trimEnd('/')
        } else {
            baseDirectory.absolutePath.trimEnd('/')
        }

        for (target in targets) {
            coroutineContext.ensureActive()
            walkFile(target, basePrefix, rules, out, onProgress)
        }
        out.distinctBy { it.uri.toString() }
    }

    private suspend fun walkFile(
        file: File,
        basePrefix: String,
        rules: IgnoreRules,
        out: MutableList<StagedFile>,
        onProgress: ((Int, String) -> Unit)?
    ) {
        coroutineContext.ensureActive()
        val name = file.name
        if (file.absolutePath != basePrefix && !rules.includeHidden && (file.isHidden || name.startsWith("."))) {
            return
        }
        if (file.isDirectory) {
            if (rules.excludeGit && name == ".git") return
            if (rules.excludeBuild && name == "build") return
            if (rules.excludeNodeModules && name == "node_modules") return
            val children = runCatching { file.listFiles() }.getOrNull().orEmpty()
                .sortedBy { it.name.lowercase(Locale.US) }
            for (child in children) {
                walkFile(child, basePrefix, rules, out, onProgress)
            }
        } else if (file.isFile && file.canRead()) {
            val abs = file.absolutePath
            val rel = if (abs.startsWith("$basePrefix/")) {
                abs.removePrefix("$basePrefix/")
            } else {
                file.name
            }
            out += StagedFile(
                uri = Uri.fromFile(file),
                name = file.name,
                relativePath = rel.replace('\\', '/'),
                mimeType = guessMimeType(file.name),
                sizeBytes = file.length()
            )
            onProgress?.invoke(out.size, rel)
        }
    }

    suspend fun createFolder(parentDir: File, name: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = File(parentDir, name.trim())
                if (target.exists()) error("Folder '$name' sudah wujud.")
                if (!target.mkdirs()) error("Gagal mencipta folder '$name'. Pastikan kebenaran storan dibenarkan.")
            }
        }

    suspend fun createFile(parentDir: File, name: String, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = File(parentDir, name.trim())
                if (target.exists()) error("Fail '$name' sudah wujud.")
                target.writeText(content, Charsets.UTF_8)
            }
        }

    suspend fun renameFile(file: File, newName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val parent = file.parentFile ?: error("Folder induk tidak dijumpai.")
                val target = File(parent, newName.trim())
                if (target.exists()) error("Nama '$newName' sudah wujud.")
                if (!file.renameTo(target)) error("Gagal menukar nama '${file.name}'.")
            }
        }

    suspend fun deleteFileOrDir(file: File): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val ok = if (file.isDirectory) file.deleteRecursively() else file.delete()
                if (!ok) error("Gagal memadam '${file.name}'.")
            }
        }

    suspend fun readPreview(node: LocalFileNode): FilePreviewResult = withContext(Dispatchers.IO) {
        if (isProbablyBinary(node.name, node.mimeType)) {
            return@withContext FilePreviewResult.BinaryInfo(node.mimeType, node.sizeBytes)
        }
        runCatching {
            val maxBytes = 128 * 1024
            val buffer = ByteArray(maxBytes)
            var total = 0
            var truncated = false
            FileInputStream(node.file).use { input ->
                while (total < maxBytes) {
                    val read = input.read(buffer, total, maxBytes - total)
                    if (read <= 0) break
                    total += read
                }
                if (total == maxBytes && input.read() != -1) {
                    truncated = true
                }
            }
            val slice = buffer.copyOf(total)
            if (slice.any { it == 0.toByte() }) {
                FilePreviewResult.BinaryInfo(node.mimeType, node.sizeBytes)
            } else {
                FilePreviewResult.TextPreview(String(slice, Charsets.UTF_8), truncated)
            }
        }.getOrElse {
            FilePreviewResult.Error(it.localizedMessage ?: "Gagal membaca fail.")
        }
    }

    private fun guessMimeType(name: String): String {
        val ext = FormatUtils.fileExtension(name)
        if (ext.isNotEmpty()) {
            val mapped = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            if (!mapped.isNullOrBlank()) return mapped
        }
        return when (ext) {
            "md", "kt", "kts", "java", "js", "ts", "tsx", "jsx", "py", "html", "css",
            "json", "xml", "yaml", "yml", "gradle", "sh", "toml", "ini", "csv",
            "sql", "c", "cpp", "h", "rs", "go", "php", "rb", "swift", "dart", "env",
            "gitignore", "properties", "pro", "txt", "log" -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    private fun isProbablyBinary(name: String, mimeType: String): Boolean {
        if (mimeType.startsWith("image/") || mimeType.startsWith("video/") ||
            mimeType.startsWith("audio/") || mimeType == "application/pdf" ||
            mimeType == "application/zip" || mimeType == "application/vnd.android.package-archive"
        ) {
            return true
        }
        return FormatUtils.fileExtension(name) in BINARY_EXTENSIONS
    }

    companion object {
        private val BINARY_EXTENSIONS = setOf(
            "png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "heic",
            "mp4", "mkv", "mov", "avi", "webm",
            "mp3", "wav", "ogg", "flac", "m4a", "aac",
            "zip", "rar", "7z", "tar", "gz", "apk", "aab", "jar", "dex", "so", "class",
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "ttf", "otf", "woff", "woff2", "db", "sqlite", "keystore", "jks", "bin"
        )
    }
}
