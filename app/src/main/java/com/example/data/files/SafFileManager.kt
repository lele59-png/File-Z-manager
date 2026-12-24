package com.example.data.files

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.utils.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.coroutines.coroutineContext

data class SafNode(
    val documentId: String,
    val uri: Uri,
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long
)

data class StagedFile(
    val uri: Uri,
    val name: String,
    val relativePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val isStandalone: Boolean = false
)

data class BreadcrumbItem(
    val documentId: String,
    val name: String
)

enum class FileSortOption(val label: String) {
    NAME("Nama"),
    SIZE("Saiz"),
    DATE("Tarikh"),
    TYPE("Jenis")
}

sealed interface FilePreviewResult {
    data class TextPreview(val content: String, val truncated: Boolean) : FilePreviewResult
    data class BinaryInfo(val mimeType: String, val sizeBytes: Long) : FilePreviewResult
    data class Error(val message: String) : FilePreviewResult
}

data class IgnoreRules(
    val excludeGit: Boolean = true,
    val excludeBuild: Boolean = false,
    val excludeNodeModules: Boolean = false,
    val includeHidden: Boolean = true
)

class SafFileManager(private val context: Context) {

    private val resolver = context.contentResolver

    fun takePersistablePermission(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            resolver.takePersistableUriPermission(uri, flags)
        }.onFailure {
            runCatching {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    fun getRootDocumentId(treeUri: Uri): String {
        return DocumentsContract.getTreeDocumentId(treeUri)
    }

    fun getTreeDisplayName(treeUri: Uri): String {
        val docId = runCatching { getRootDocumentId(treeUri) }.getOrNull()
        if (docId != null) {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val queried = runCatching {
                resolver.query(
                    docUri,
                    arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull()
            if (!queried.isNullOrBlank()) return queried
            val segment = docId.substringAfter(':').substringAfterLast('/')
            if (segment.isNotBlank()) return segment
        }
        return treeUri.lastPathSegment?.substringAfterLast(':') ?: "Folder"
    }

    suspend fun listChildren(
        treeUri: Uri,
        parentDocumentId: String,
        parentRelativePath: String,
        sortOption: FileSortOption = FileSortOption.NAME
    ): List<SafNode> = withContext(Dispatchers.IO) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        val items = mutableListOf<SafNode>()
        runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    coroutineContext.ensureActive()
                    val id = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: continue else continue
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "application/octet-stream" else "application/octet-stream"
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                    val relPath = if (parentRelativePath.isEmpty()) name else "$parentRelativePath/$name"
                    items += SafNode(
                        documentId = id,
                        uri = docUri,
                        name = name,
                        relativePath = relPath,
                        isDirectory = isDir,
                        mimeType = mime,
                        sizeBytes = size,
                        lastModified = modified
                    )
                }
            }
        }

        val comparator = when (sortOption) {
            FileSortOption.NAME -> compareByDescending<SafNode> { it.isDirectory }
                .thenBy { it.name.lowercase(Locale.US) }
            FileSortOption.SIZE -> compareByDescending<SafNode> { it.isDirectory }
                .thenByDescending { it.sizeBytes }
                .thenBy { it.name.lowercase(Locale.US) }
            FileSortOption.DATE -> compareByDescending<SafNode> { it.isDirectory }
                .thenByDescending { it.lastModified }
                .thenBy { it.name.lowercase(Locale.US) }
            FileSortOption.TYPE -> compareByDescending<SafNode> { it.isDirectory }
                .thenBy { FormatUtils.fileExtension(it.name) }
                .thenBy { it.name.lowercase(Locale.US) }
        }
        items.sortedWith(comparator)
    }

    suspend fun collectAllFilesRecursively(
        treeUri: Uri,
        rules: IgnoreRules,
        onProgress: ((scannedCount: Int, currentPath: String) -> Unit)? = null
    ): List<StagedFile> = withContext(Dispatchers.IO) {
        val result = mutableListOf<StagedFile>()
        val rootId = getRootDocumentId(treeUri)
        walkDirectory(treeUri, rootId, "", rules, result, onProgress)
        result
    }

    suspend fun collectNodeRecursively(
        treeUri: Uri,
        node: SafNode,
        rules: IgnoreRules,
        onProgress: ((scannedCount: Int, currentPath: String) -> Unit)? = null
    ): List<StagedFile> = withContext(Dispatchers.IO) {
        if (!node.isDirectory) {
            return@withContext listOf(
                StagedFile(
                    uri = node.uri,
                    name = node.name,
                    relativePath = node.relativePath,
                    mimeType = node.mimeType,
                    sizeBytes = node.sizeBytes
                )
            )
        }
        val result = mutableListOf<StagedFile>()
        walkDirectory(treeUri, node.documentId, node.relativePath, rules, result, onProgress)
        result
    }

    private suspend fun walkDirectory(
        treeUri: Uri,
        dirDocId: String,
        prefix: String,
        rules: IgnoreRules,
        out: MutableList<StagedFile>,
        onProgress: ((Int, String) -> Unit)?
    ) {
        val children = listChildren(treeUri, dirDocId, prefix, FileSortOption.NAME)
        for (child in children) {
            coroutineContext.ensureActive()
            if (!rules.includeHidden && child.name.startsWith(".")) continue
            if (child.isDirectory) {
                if (rules.excludeGit && child.name == ".git") continue
                if (rules.excludeBuild && child.name == "build") continue
                if (rules.excludeNodeModules && child.name == "node_modules") continue
                walkDirectory(treeUri, child.documentId, child.relativePath, rules, out, onProgress)
            } else {
                out += StagedFile(
                    uri = child.uri,
                    name = child.name,
                    relativePath = child.relativePath,
                    mimeType = child.mimeType,
                    sizeBytes = child.sizeBytes
                )
                onProgress?.invoke(out.size, child.relativePath)
            }
        }
    }

    suspend fun inspectStandaloneUri(uri: Uri): StagedFile? = withContext(Dispatchers.IO) {
        runCatching {
            var name = uri.lastPathSegment?.substringAfterLast('/') ?: "fail"
            var size = 0L
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            StagedFile(
                uri = uri,
                name = name,
                relativePath = name,
                mimeType = mime,
                sizeBytes = size,
                isStandalone = true
            )
        }.getOrNull()
    }

    suspend fun createFolder(treeUri: Uri, parentDocId: String, name: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val segments = parseSafRelativeSegments(name)
                    ?: error("Nama folder tidak sah.")
                var currentParentId = parentDocId
                segments.forEachIndexed { idx, segment ->
                    val existing = listChildren(treeUri, currentParentId, "", FileSortOption.NAME)
                        .firstOrNull { it.name.equals(segment, ignoreCase = false) }
                    currentParentId = when {
                        existing != null && existing.isDirectory -> {
                            if (idx == segments.lastIndex) {
                                error("Folder '$segment' sudah wujud.")
                            }
                            existing.documentId
                        }
                        existing != null -> error("'$segment' sudah wujud sebagai fail.")
                        else -> {
                            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, currentParentId)
                            val createdUri = DocumentsContract.createDocument(
                                resolver,
                                parentUri,
                                DocumentsContract.Document.MIME_TYPE_DIR,
                                segment
                            ) ?: error("Tidak dapat mencipta folder '$segment'. Pastikan kebenaran tulis dibenarkan.")
                            DocumentsContract.getDocumentId(createdUri)
                        }
                    }
                }
            }
        }

    suspend fun createFile(
        treeUri: Uri,
        parentDocId: String,
        name: String,
        content: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val segments = parseSafRelativeSegments(name)
                ?: error("Nama fail tidak sah.")
            var currentParentId = parentDocId
            if (segments.size > 1) {
                for (folderSegment in segments.dropLast(1)) {
                    val existing = listChildren(treeUri, currentParentId, "", FileSortOption.NAME)
                        .firstOrNull { it.name.equals(folderSegment, ignoreCase = false) }
                    currentParentId = when {
                        existing != null && existing.isDirectory -> existing.documentId
                        existing != null -> error("'$folderSegment' sudah wujud sebagai fail.")
                        else -> {
                            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, currentParentId)
                            val createdDirUri = DocumentsContract.createDocument(
                                resolver,
                                parentUri,
                                DocumentsContract.Document.MIME_TYPE_DIR,
                                folderSegment
                            ) ?: error("Tidak dapat mencipta folder '$folderSegment'.")
                            DocumentsContract.getDocumentId(createdDirUri)
                        }
                    }
                }
            }
            val fileName = segments.last()
            val existingFile = listChildren(treeUri, currentParentId, "", FileSortOption.NAME)
                .firstOrNull { it.name.equals(fileName, ignoreCase = false) }
            if (existingFile != null) {
                error("Fail '$fileName' sudah wujud.")
            }
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, currentParentId)
            val mime = guessMimeType(fileName)
            val docUri = DocumentsContract.createDocument(resolver, parentUri, mime, fileName)
                ?: error("Tidak dapat mencipta fail '$fileName'. Pastikan kebenaran tulis dibenarkan.")
            if (content.isNotEmpty()) {
                resolver.openOutputStream(docUri, "wt")?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    private fun parseSafRelativeSegments(raw: String): List<String>? {
        val normalized = raw.trim().replace('\\', '/').trim('/')
        if (normalized.isEmpty()) return null
        val segments = normalized.split('/')
        if (segments.any { it.isBlank() || it == "." || it == ".." }) return null
        return segments
    }

    suspend fun renameNode(treeUri: Uri, node: SafNode, newName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, node.documentId)
                val renamed = DocumentsContract.renameDocument(resolver, docUri, newName.trim())
                    ?: error("Gagal menukar nama '${node.name}'.")
                check(renamed.toString().isNotEmpty())
            }
        }

    suspend fun deleteNode(node: SafNode): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val ok = DocumentsContract.deleteDocument(resolver, node.uri)
            if (!ok) error("Gagal memadam '${node.name}'.")
        }
    }

    suspend fun readPreview(node: SafNode): FilePreviewResult = withContext(Dispatchers.IO) {
        if (isProbablyBinary(node.name, node.mimeType)) {
            return@withContext FilePreviewResult.BinaryInfo(node.mimeType, node.sizeBytes)
        }
        runCatching {
            val maxBytes = 128 * 1024
            val buffer = ByteArray(8192)
            val out = ByteArrayOutputStream()
            var total = 0
            var truncated = false
            resolver.openInputStream(node.uri)?.use { stream ->
                while (true) {
                    val remaining = maxBytes - total
                    if (remaining <= 0) {
                        truncated = true
                        break
                    }
                    val read = stream.read(buffer, 0, minOf(buffer.size, remaining))
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    total += read
                }
            } ?: return@withContext FilePreviewResult.Error("Fail tidak boleh dibuka.")

            val bytes = out.toByteArray()
            if (bytes.any { it == 0.toByte() }) {
                FilePreviewResult.BinaryInfo(node.mimeType, node.sizeBytes)
            } else {
                FilePreviewResult.TextPreview(String(bytes, Charsets.UTF_8), truncated)
            }
        }.getOrElse {
            FilePreviewResult.Error(it.localizedMessage ?: "Gagal membaca fail.")
        }
    }

    suspend fun readAllBytesWithLimit(uri: Uri, maxBytes: Long): ByteArray? =
        withContext(Dispatchers.IO) {
            val streamProvider = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                java.io.File(uri.path!!).inputStream()
            } else {
                resolver.openInputStream(uri)
            }
            streamProvider?.use { stream ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    coroutineContext.ensureActive()
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        return@withContext null
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: error("Tidak dapat membuka aliran fail.")
        }

    private fun guessMimeType(name: String): String {
        return when (FormatUtils.fileExtension(name)) {
            "md", "txt", "kt", "java", "js", "ts", "tsx", "jsx", "py", "html", "css",
            "json", "xml", "yaml", "yml", "gradle", "kts", "sh", "toml", "ini", "csv",
            "sql", "c", "cpp", "h", "rs", "go", "php", "rb", "swift", "dart", "env",
            "gitignore", "properties", "pro" -> "text/plain"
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
        val ext = FormatUtils.fileExtension(name)
        return ext in BINARY_EXTENSIONS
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
