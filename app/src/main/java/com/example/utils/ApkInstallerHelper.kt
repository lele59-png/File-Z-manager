package com.example.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

enum class ApkInstallStage {
    READY,
    NEEDS_PERMISSION,
    INSTALLING,
    INSTALLED_ASK_DELETE,
    DELETED,
    KEPT,
    FAILED
}

data class ApkInstallSession(
    val fileName: String,
    val filePath: String? = null,
    val mediaStoreUriString: String? = null,
    val sourceUriString: String? = null,
    val isTemporaryCopy: Boolean = false,
    val fileSizeBytes: Long = 0L,
    val appLabel: String = "",
    val packageName: String = "",
    val versionName: String = "-",
    val versionCode: Long = 0L,
    val isUpdate: Boolean = false,
    val stage: ApkInstallStage = ApkInstallStage.READY,
    val errorMessage: String? = null
) {
    val canDeleteOriginal: Boolean
        get() = (!filePath.isNullOrBlank() && !isTemporaryCopy) ||
            !mediaStoreUriString.isNullOrBlank() ||
            !sourceUriString.isNullOrBlank()
}

object ApkInstallerHelper {

    fun isApkFileName(name: String): Boolean =
        name.trim().endsWith(".apk", ignoreCase = true)

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun buildUnknownSourcesSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun inspectApkFile(
        context: Context,
        apkFile: File,
        displayName: String = apkFile.name,
        mediaStoreUriString: String? = null,
        sourceUriString: String? = null,
        isTemporaryCopy: Boolean = false
    ): ApkInstallSession {
        val pm = context.packageManager
        val archiveInfo: PackageInfo? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
        }.getOrNull()

        val pkgName = archiveInfo?.packageName.orEmpty()
        val appLabel = archiveInfo?.applicationInfo?.let { appInfo ->
            appInfo.sourceDir = apkFile.absolutePath
            appInfo.publicSourceDir = apkFile.absolutePath
            runCatching { appInfo.loadLabel(pm).toString() }.getOrNull()
        }?.takeIf { it.isNotBlank() }
            ?: displayName.removeSuffix(".apk").removeSuffix(".APK").ifBlank { "Aplikasi Android" }

        val versionName = archiveInfo?.versionName?.takeIf { it.isNotBlank() } ?: "-"
        val versionCode = archiveInfo?.let { info ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
            else @Suppress("DEPRECATION") info.versionCode.toLong()
        } ?: 0L

        val alreadyInstalled = pkgName.isNotBlank() && isPackageInstalled(context, pkgName)
        val initialStage = if (canRequestPackageInstalls(context)) {
            ApkInstallStage.READY
        } else {
            ApkInstallStage.NEEDS_PERMISSION
        }

        return ApkInstallSession(
            fileName = displayName,
            filePath = apkFile.absolutePath,
            mediaStoreUriString = mediaStoreUriString,
            sourceUriString = sourceUriString,
            isTemporaryCopy = isTemporaryCopy,
            fileSizeBytes = apkFile.length(),
            appLabel = appLabel,
            packageName = pkgName,
            versionName = versionName,
            versionCode = versionCode,
            isUpdate = alreadyInstalled,
            stage = initialStage
        )
    }

    fun copyApkUriToCache(context: Context, uri: Uri): Pair<File, String>? {
        return runCatching {
            val resolver = context.contentResolver
            var displayName = "app.apk"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val candidate = cursor.getString(idx)
                        if (!candidate.isNullOrBlank()) {
                            displayName = candidate
                        }
                    }
                }
            }
            if (!isApkFileName(displayName)) {
                displayName = "$displayName.apk"
            }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val cacheDir = File(context.cacheDir, "apk_installer").apply { mkdirs() }
            val dest = File(cacheDir, safeName)
            val input = resolver.openInputStream(uri) ?: return null
            input.use { stream ->
                FileOutputStream(dest).use { out ->
                    stream.copyTo(out)
                }
            }
            dest to displayName
        }.getOrNull()
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return false
        return runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun deleteApkFileAndReferences(context: Context, session: ApkInstallSession): Result<Long> {
        return runCatching {
            var freedBytes = session.fileSizeBytes
            var deletedAny = false

            val localPath = session.filePath
            if (!localPath.isNullOrBlank()) {
                val file = File(localPath)
                if (file.exists()) {
                    val len = file.length()
                    if (file.delete()) {
                        freedBytes = len
                        deletedAny = true
                    }
                }
            }

            session.mediaStoreUriString?.let { uriStr ->
                val count = runCatching {
                    context.contentResolver.delete(Uri.parse(uriStr), null, null)
                }.getOrDefault(0)
                if (count > 0) deletedAny = true
            }

            session.sourceUriString?.let { srcStr ->
                val uri = Uri.parse(srcStr)
                val deletedSource = runCatching {
                    if (DocumentsContract.isDocumentUri(context, uri)) {
                        DocumentsContract.deleteDocument(context.contentResolver, uri)
                    } else {
                        context.contentResolver.delete(uri, null, null) > 0
                    }
                }.getOrDefault(false)
                if (deletedSource) deletedAny = true
            }

            if (!deletedAny && !localPath.isNullOrBlank() && File(localPath).exists()) {
                error("Tidak dapat memadam fail APK '${session.fileName}'. Semak kebenaran storan.")
            }
            freedBytes
        }
    }

    fun buildLaunchAppIntent(context: Context, packageName: String): Intent? {
        if (packageName.isBlank()) return null
        return context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
