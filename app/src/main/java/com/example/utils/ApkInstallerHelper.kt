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
    val errorMessage: String? = null,
    val activeSessionId: Int = -1,
    val installProgress: Float = 0f,
    val statusDetail: String = "",
    val androidVersionInfo: String = "",
    val systemInstallerPackage: String = "",
    val apkMinSdk: Int = 0,
    val isCompatibleWithDevice: Boolean = true
) {
    val canDeleteOriginal: Boolean
        get() = (!filePath.isNullOrBlank() && !isTemporaryCopy) ||
            !mediaStoreUriString.isNullOrBlank() ||
            !sourceUriString.isNullOrBlank()
}

object ApkInstallerHelper {

    const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    const val EXTRA_INTERNAL_INSTALL_LAUNCH = "com.example.filez.EXTRA_INTERNAL_INSTALL_LAUNCH"

    private val KNOWN_SYSTEM_INSTALLER_PACKAGES = listOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.miui.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.oplus.packageinstaller",
        "com.coloros.packageinstaller",
        "com.huawei.packageinstaller",
        "com.vivo.packageinstaller"
    )

    fun isApkFileName(name: String): Boolean =
        name.trim().endsWith(".apk", ignoreCase = true)

    fun getAndroidVersionLabel(): String =
        "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    fun detectSystemInstallerPackage(context: Context): String {
        val pm = context.packageManager
        val probe = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("content://probe/app.apk"), APK_MIME_TYPE)
        }
        val candidates = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(probe, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(probe, 0)
            }
        }.getOrDefault(emptyList())
            .filter { it.activityInfo != null && it.activityInfo.packageName != context.packageName }

        val preferred = candidates.firstOrNull {
            val pkg = it.activityInfo.packageName.lowercase()
            pkg in KNOWN_SYSTEM_INSTALLER_PACKAGES || pkg.contains("packageinstaller")
        } ?: candidates.firstOrNull()

        if (preferred != null) return preferred.activityInfo.packageName

        for (pkg in KNOWN_SYSTEM_INSTALLER_PACKAGES) {
            val installed = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
            if (installed) return pkg
        }
        return "PackageInstaller Sistem"
    }

    fun isOwnFileProviderUri(context: Context, uri: Uri?): Boolean {
        val authority = uri?.authority ?: return false
        return authority.equals("${context.packageName}.fileprovider", ignoreCase = true)
    }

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
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    /**
     * Resolves an external (non-self) Android system package installer activity so launching an
     * install intent never loops back into File Z Manager's own ACTION_VIEW filter.
     */
    fun buildInstallIntent(
        context: Context,
        apkFile: File,
        forResult: Boolean = false
    ): Intent {
        require(apkFile.exists() && apkFile.length() > 0L) {
            "Fail APK kosong (0 B) atau tidak dapat dibaca."
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val baseIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (forResult) {
                putExtra(Intent.EXTRA_RETURN_RESULT, true)
            } else {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            putExtra(EXTRA_INTERNAL_INSTALL_LAUNCH, true)
        }

        val pm = context.packageManager
        val candidates = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(baseIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(baseIntent, 0)
            }
        }.getOrDefault(emptyList())
            .filter { it.activityInfo != null && it.activityInfo.packageName != context.packageName }

        val chosen = candidates
            .sortedWith(
                compareByDescending<android.content.pm.ResolveInfo> {
                    val pkg = it.activityInfo.packageName.lowercase()
                    pkg in KNOWN_SYSTEM_INSTALLER_PACKAGES
                }.thenByDescending {
                    val pkg = it.activityInfo.packageName.lowercase()
                    pkg.contains("packageinstaller")
                }.thenByDescending {
                    val flags = it.activityInfo.applicationInfo?.flags ?: 0
                    (flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                }
            )
            .firstOrNull()

        if (chosen != null) {
            val targetPkg = chosen.activityInfo.packageName
            val targetCls = chosen.activityInfo.name
            baseIntent.setClassName(targetPkg, targetCls)
            runCatching {
                context.grantUriPermission(targetPkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            return baseIntent
        }

        // Secondary fallback: probe known system installer packages directly via ACTION_VIEW
        for (pkg in KNOWN_SYSTEM_INSTALLER_PACKAGES) {
            val probe = Intent(baseIntent).apply { setPackage(pkg) }
            val resolved = probe.resolveActivity(pm)
            if (resolved != null && resolved.packageName != context.packageName) {
                probe.setClassName(resolved.packageName, resolved.className)
                runCatching {
                    context.grantUriPermission(resolved.packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                return probe
            }
        }

        // Tertiary fallback: ACTION_INSTALL_PACKAGE for OEM builds that prefer it
        @Suppress("DEPRECATION")
        val legacyInstallIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setData(uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (forResult) {
                putExtra(Intent.EXTRA_RETURN_RESULT, true)
            } else {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            putExtra(EXTRA_INTERNAL_INSTALL_LAUNCH, true)
        }
        val legacyCandidates = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(legacyInstallIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(legacyInstallIntent, 0)
            }
        }.getOrDefault(emptyList())
            .filter { it.activityInfo != null && it.activityInfo.packageName != context.packageName }

        val chosenLegacy = legacyCandidates.firstOrNull {
            val pkg = it.activityInfo.packageName.lowercase()
            pkg in KNOWN_SYSTEM_INSTALLER_PACKAGES || pkg.contains("packageinstaller")
        } ?: legacyCandidates.firstOrNull()

        if (chosenLegacy != null) {
            val targetPkg = chosenLegacy.activityInfo.packageName
            val targetCls = chosenLegacy.activityInfo.name
            legacyInstallIntent.setClassName(targetPkg, targetCls)
            runCatching {
                context.grantUriPermission(targetPkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            return legacyInstallIntent
        }

        error(
            "Pemasang sistem Android tidak ditemui. Sila pastikan pemasang pakej sistem diaktifkan pada peranti ini."
        )
    }

    fun inspectApkFile(
        context: Context,
        apkFile: File,
        displayName: String = apkFile.name,
        mediaStoreUriString: String? = null,
        sourceUriString: String? = null,
        isTemporaryCopy: Boolean = false
    ): ApkInstallSession {
        val fileLength = if (apkFile.exists()) apkFile.length() else 0L
        val androidLabel = getAndroidVersionLabel()
        val installerPkg = detectSystemInstallerPackage(context)
        if (!apkFile.exists() || fileLength <= 0L) {
            return ApkInstallSession(
                fileName = displayName,
                filePath = apkFile.absolutePath,
                mediaStoreUriString = mediaStoreUriString,
                sourceUriString = sourceUriString,
                isTemporaryCopy = isTemporaryCopy,
                fileSizeBytes = fileLength,
                appLabel = displayName.removeSuffix(".apk").removeSuffix(".APK").ifBlank { "Fail APK" },
                stage = ApkInstallStage.FAILED,
                errorMessage = "Fail APK ini kosong (0 B) atau tidak dapat dibaca. Sila buka semula fail APK asal.",
                androidVersionInfo = androidLabel,
                systemInstallerPackage = installerPkg
            )
        }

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
        val apkMinSdk = archiveInfo?.applicationInfo?.minSdkVersion ?: 0
        val isCompatible = apkMinSdk <= 0 || Build.VERSION.SDK_INT >= apkMinSdk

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
            fileSizeBytes = fileLength,
            appLabel = appLabel,
            packageName = pkgName,
            versionName = versionName,
            versionCode = versionCode,
            isUpdate = alreadyInstalled,
            stage = initialStage,
            androidVersionInfo = androidLabel,
            systemInstallerPackage = installerPkg,
            apkMinSdk = apkMinSdk,
            isCompatibleWithDevice = isCompatible
        )
    }

    fun copyApkUriToCache(context: Context, uri: Uri): Pair<File, String>? {
        // Never copy our own FileProvider URI onto cache (avoids self-truncating to 0 B)
        if (isOwnFileProviderUri(context, uri)) {
            return null
        }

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
            val uniquePrefix = "${System.currentTimeMillis()}_${System.nanoTime() and 0xFFFF}"
            val tempDest = File(cacheDir, "${uniquePrefix}_${safeName}.tmp")
            val finalDest = File(cacheDir, "${uniquePrefix}_${safeName}")

            val input = resolver.openInputStream(uri) ?: return null
            val bytesCopied = input.use { stream ->
                FileOutputStream(tempDest).use { out ->
                    stream.copyTo(out)
                }
            }
            if (bytesCopied <= 0L || !tempDest.exists() || tempDest.length() <= 0L) {
                tempDest.delete()
                return null
            }
            if (!tempDest.renameTo(finalDest)) {
                tempDest.copyTo(finalDest, overwrite = true)
                tempDest.delete()
            }
            finalDest to displayName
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
