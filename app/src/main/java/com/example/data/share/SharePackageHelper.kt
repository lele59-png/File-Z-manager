package com.example.data.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import com.example.data.files.IgnoreRules
import com.example.data.files.SafFileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SharePackageHelper(
    private val context: Context,
    private val safManager: SafFileManager
) {
    private val authority: String
        get() = "${context.packageName}.fileprovider"

    private fun ensureExportDir(): File {
        val dir = File(context.cacheDir, "shared_exports")
        if (!dir.exists()) dir.mkdirs()
        cleanupOldCache(dir)
        return dir
    }

    private fun cleanupOldCache(dir: File) {
        val cutoff = System.currentTimeMillis() - 6L * 60L * 60L * 1000L
        dir.listFiles()?.forEach { child ->
            if (child.isFile && child.lastModified() < cutoff) {
                runCatching { child.delete() }
            }
        }
    }

    suspend fun buildShareIntent(
        items: List<ShareQueueItem>,
        forceZipAll: Boolean,
        onProgress: (String) -> Unit
    ): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            require(items.isNotEmpty()) { "Tiada fail atau folder dalam senarai kongsi." }
            val hasDirectories = items.any { it.isDirectory }
            if (forceZipAll || (hasDirectories && items.size > 1)) {
                val bundleName = if (items.size == 1) {
                    "${sanitizeArchiveName(items.first().name)}.zip"
                } else {
                    "FileZShare_${items.size}_item_${System.currentTimeMillis() % 100000}.zip"
                }
                val zipFile = createZipForItems(items, bundleName, onProgress)
                val uri = FileProvider.getUriForFile(context, authority, zipFile)
                createSingleSendIntent(uri, "application/zip", items.joinToString(", ") { it.name })
            } else if (items.size == 1 && items.first().isDirectory) {
                val dirItem = items.first()
                val zipFile = createZipForItems(
                    items = listOf(dirItem),
                    zipFileName = "${sanitizeArchiveName(dirItem.name)}.zip",
                    onProgress = onProgress
                )
                val uri = FileProvider.getUriForFile(context, authority, zipFile)
                createSingleSendIntent(uri, "application/zip", dirItem.name)
            } else if (items.size == 1) {
                val single = items.first()
                onProgress("Menyediakan ${single.name}...")
                val uri = resolveShareableUri(single)
                    ?: error("Tidak dapat mengakses '${single.name}'. Pastikan fail masih wujud.")
                val mime = single.mimeType.ifBlank { "*/*" }
                createSingleSendIntent(uri, mime, single.name)
            } else {
                val uris = ArrayList<Uri>()
                val mimeTypes = mutableSetOf<String>()
                items.forEachIndexed { idx, item ->
                    onProgress("Menyediakan (${idx + 1}/${items.size}): ${item.name}")
                    val uri = resolveShareableUri(item)
                    if (uri != null) {
                        uris.add(uri)
                        mimeTypes.add(item.mimeType.ifBlank { "*/*" })
                    }
                }
                require(uris.isNotEmpty()) { "Tiada fail yang sah dapat diakses untuk dikongsi." }
                val commonMime = resolveCommonMimeType(mimeTypes)
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = commonMime
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    putExtra(
                        Intent.EXTRA_SUBJECT,
                        "Dikongsi daripada File Z Manager (${uris.size} fail)"
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }.let { sendIntent ->
                    Intent.createChooser(sendIntent, "Kongsi ${uris.size} fail melalui...")
                }
            }
        }
    }

    private fun createSingleSendIntent(uri: Uri, mimeType: String, title: String): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Kongsi '$title' melalui...")
    }

    private fun resolveShareableUri(item: ShareQueueItem): Uri? {
        if (!item.isSaf) {
            val file = File(item.pathOrUri)
            if (!file.exists() || !file.isFile) return null
            val direct = runCatching {
                FileProvider.getUriForFile(context, authority, file)
            }.getOrNull()
            if (direct != null) return direct

            val cacheCopy = File(ensureExportDir(), "${System.currentTimeMillis()}_${sanitizeArchiveName(file.name)}")
            file.inputStream().use { input ->
                cacheCopy.outputStream().use { output -> input.copyTo(output) }
            }
            return FileProvider.getUriForFile(context, authority, cacheCopy)
        } else {
            val docUri = Uri.parse(item.pathOrUri)
            val cacheCopy = uniqueCacheFile(item.name)
            val copied = runCatching {
                context.contentResolver.openInputStream(docUri)?.use { input ->
                    cacheCopy.outputStream().use { output -> input.copyTo(output) }
                    true
                } ?: false
            }.getOrDefault(false)
            if (!copied) return null
            return FileProvider.getUriForFile(context, authority, cacheCopy)
        }
    }

    suspend fun createZipForItems(
        items: List<ShareQueueItem>,
        zipFileName: String,
        onProgress: (String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val exportDir = ensureExportDir()
        val targetZip = uniqueCacheFile(zipFileName, exportDir)
        var addedEntries = 0
        val seenPaths = mutableSetOf<String>()

        ZipOutputStream(BufferedOutputStream(FileOutputStream(targetZip))).use { zos ->
            val buffer = ByteArray(32 * 1024)
            for (item in items) {
                if (!item.isSaf) {
                    val file = File(item.pathOrUri)
                    if (!file.exists()) continue
                    if (file.isDirectory) {
                        val rootPrefix = sanitizeZipSegment(file.name)
                        addedEntries += addLocalDirectoryToZip(
                            zos = zos,
                            dir = file,
                            entryPrefix = rootPrefix,
                            seenPaths = seenPaths,
                            buffer = buffer,
                            onFileAdded = { rel -> onProgress("Memampatkan $rel...") }
                        )
                    } else {
                        val entryName = deduplicateEntryName(sanitizeZipSegment(file.name), seenPaths)
                        onProgress("Memampatkan $entryName...")
                        addLocalFileToZip(zos, file, entryName, buffer)
                        addedEntries++
                    }
                } else {
                    val uri = Uri.parse(item.pathOrUri)
                    if (item.isDirectory) {
                        val treeUri = Uri.parse(item.safTreeUri ?: item.pathOrUri)
                        val docId = runCatching {
                            DocumentsContract.getDocumentId(uri)
                        }.getOrElse {
                            DocumentsContract.getTreeDocumentId(treeUri)
                        }
                        val collected = safManager.collectNodeRecursively(
                            treeUri = treeUri,
                            node = com.example.data.files.SafNode(
                                documentId = docId,
                                uri = uri,
                                name = item.name,
                                relativePath = item.name,
                                isDirectory = true,
                                sizeBytes = 0L,
                                lastModified = 0L,
                                mimeType = DocumentsContract.Document.MIME_TYPE_DIR
                            ),
                            rules = IgnoreRules(
                                excludeGit = false,
                                excludeBuild = false,
                                excludeNodeModules = false,
                                includeHidden = true
                            )
                        )
                        collected.forEach { sf ->
                            val entryName = deduplicateEntryName(sf.relativePath.trimStart('/'), seenPaths)
                            onProgress("Memampatkan $entryName...")
                            runCatching {
                                context.contentResolver.openInputStream(sf.uri)?.use { input ->
                                    zos.putNextEntry(ZipEntry(entryName))
                                    var read: Int
                                    while (input.read(buffer).also { read = it } != -1) {
                                        zos.write(buffer, 0, read)
                                    }
                                    zos.closeEntry()
                                    addedEntries++
                                }
                            }
                        }
                    } else {
                        val entryName = deduplicateEntryName(sanitizeZipSegment(item.name), seenPaths)
                        onProgress("Memampatkan $entryName...")
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                zos.putNextEntry(ZipEntry(entryName))
                                var read: Int
                                while (input.read(buffer).also { read = it } != -1) {
                                    zos.write(buffer, 0, read)
                                }
                                zos.closeEntry()
                                addedEntries++
                            }
                        }
                    }
                }
            }
        }
        require(addedEntries > 0) { "Tiada kandungan yang dapat dimampatkan." }
        targetZip
    }

    private fun addLocalDirectoryToZip(
        zos: ZipOutputStream,
        dir: File,
        entryPrefix: String,
        seenPaths: MutableSet<String>,
        buffer: ByteArray,
        onFileAdded: (String) -> Unit
    ): Int {
        var count = 0
        val children = runCatching { dir.listFiles() }.getOrNull().orEmpty()
        if (children.isEmpty()) {
            val emptyDirName = deduplicateEntryName("$entryPrefix/", seenPaths)
            runCatching {
                zos.putNextEntry(ZipEntry(emptyDirName))
                zos.closeEntry()
            }
            return 0
        }
        for (child in children) {
            val rel = "$entryPrefix/${child.name}"
            if (child.isDirectory) {
                count += addLocalDirectoryToZip(zos, child, rel, seenPaths, buffer, onFileAdded)
            } else if (child.isFile) {
                val entryName = deduplicateEntryName(rel, seenPaths)
                onFileAdded(entryName)
                runCatching {
                    addLocalFileToZip(zos, child, entryName, buffer)
                    count++
                }
            }
        }
        return count
    }

    private fun addLocalFileToZip(
        zos: ZipOutputStream,
        file: File,
        entryName: String,
        buffer: ByteArray
    ) {
        zos.putNextEntry(ZipEntry(entryName))
        BufferedInputStream(FileInputStream(file)).use { bis ->
            var read: Int
            while (bis.read(buffer).also { read = it } != -1) {
                zos.write(buffer, 0, read)
            }
        }
        zos.closeEntry()
    }

    private fun deduplicateEntryName(candidate: String, seen: MutableSet<String>): String {
        if (seen.add(candidate)) return candidate
        val dot = candidate.lastIndexOf('.')
        val base = if (dot > 0) candidate.substring(0, dot) else candidate
        val ext = if (dot > 0) candidate.substring(dot) else ""
        var counter = 2
        while (true) {
            val next = "${base}_$counter$ext"
            if (seen.add(next)) return next
            counter++
        }
    }

    private fun uniqueCacheFile(name: String, dir: File = ensureExportDir()): File {
        val safe = sanitizeArchiveName(name)
        var target = File(dir, safe)
        if (!target.exists()) return target
        val dot = safe.lastIndexOf('.')
        val base = if (dot > 0) safe.substring(0, dot) else safe
        val ext = if (dot > 0) safe.substring(dot) else ""
        return File(dir, "${base}_${System.currentTimeMillis() % 100000}$ext")
    }

    private fun sanitizeArchiveName(raw: String): String {
        return raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "file" }
    }

    private fun sanitizeZipSegment(raw: String): String {
        return raw.replace(Regex("[\\\\:*?\"<>|]"), "_").trim('/').ifBlank { "item" }
    }

    private fun resolveCommonMimeType(mimes: Set<String>): String {
        if (mimes.size == 1) return mimes.first()
        val prefixes = mimes.map { it.substringBefore('/') }.toSet()
        return if (prefixes.size == 1 && prefixes.first() != "*") {
            "${prefixes.first()}/*"
        } else {
            "*/*"
        }
    }

    companion object {
        fun serializeQueue(items: List<ShareQueueItem>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("pathOrUri", item.pathOrUri)
                        put("isDirectory", item.isDirectory)
                        put("isSaf", item.isSaf)
                        put("safTreeUri", item.safTreeUri ?: "")
                        put("sizeBytes", item.sizeBytes)
                        put("itemCount", item.itemCount)
                        put("mimeType", item.mimeType)
                    }
                )
            }
            return arr.toString()
        }

        fun deserializeQueue(rawJson: String): List<ShareQueueItem> {
            return runCatching {
                val arr = JSONArray(rawJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        add(
                            ShareQueueItem(
                                id = obj.optString("id"),
                                name = obj.optString("name"),
                                pathOrUri = obj.optString("pathOrUri"),
                                isDirectory = obj.optBoolean("isDirectory"),
                                isSaf = obj.optBoolean("isSaf"),
                                safTreeUri = obj.optString("safTreeUri").ifBlank { null },
                                sizeBytes = obj.optLong("sizeBytes"),
                                itemCount = obj.optInt("itemCount", 1),
                                mimeType = obj.optString("mimeType", "*/*")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
