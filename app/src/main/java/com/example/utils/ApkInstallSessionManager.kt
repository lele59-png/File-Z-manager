package com.example.utils

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.IntentCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

sealed interface ApkInstallCallbackEvent {
    data class PendingUserAction(
        val sessionId: Int,
        val confirmIntent: Intent
    ) : ApkInstallCallbackEvent

    data class ProgressChanged(
        val sessionId: Int,
        val progress: Float,
        val statusText: String
    ) : ApkInstallCallbackEvent

    data class Success(
        val sessionId: Int,
        val packageName: String
    ) : ApkInstallCallbackEvent

    data class Aborted(
        val sessionId: Int,
        val message: String
    ) : ApkInstallCallbackEvent

    data class Failure(
        val sessionId: Int,
        val statusCode: Int,
        val message: String
    ) : ApkInstallCallbackEvent
}

object ApkInstallEventBus {
    private val _events = MutableSharedFlow<ApkInstallCallbackEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<ApkInstallCallbackEvent> = _events.asSharedFlow()

    fun emit(event: ApkInstallCallbackEvent) {
        _events.tryEmit(event)
    }
}

class ApkInstallStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ApkInstallSessionManager.ACTION_INSTALL_STATUS) return

        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val rawMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        val pkgName = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME).orEmpty()

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java
                )
                if (confirmIntent != null) {
                    ApkInstallEventBus.emit(
                        ApkInstallCallbackEvent.PendingUserAction(
                            sessionId = sessionId,
                            confirmIntent = confirmIntent
                        )
                    )
                } else {
                    ApkInstallEventBus.emit(
                        ApkInstallCallbackEvent.Failure(
                            sessionId = sessionId,
                            statusCode = status,
                            message = "Sistem Android tidak menyediakan skrin pengesahan pemasangan."
                        )
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                ApkInstallEventBus.emit(
                    ApkInstallCallbackEvent.Success(
                        sessionId = sessionId,
                        packageName = pkgName
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                ApkInstallEventBus.emit(
                    ApkInstallCallbackEvent.Aborted(
                        sessionId = sessionId,
                        message = "Pemasangan dibatalkan oleh pengguna."
                    )
                )
            }

            else -> {
                val friendlyMessage = ApkInstallSessionManager.mapFailureMessage(status, rawMessage)
                ApkInstallEventBus.emit(
                    ApkInstallCallbackEvent.Failure(
                        sessionId = sessionId,
                        statusCode = status,
                        message = friendlyMessage
                    )
                )
            }
        }
    }
}

object ApkInstallSessionManager {

    const val ACTION_INSTALL_STATUS = "com.example.filez.ACTION_APK_INSTALL_STATUS"

    fun mapFailureMessage(status: Int, rawMessage: String): String {
        val detail = rawMessage.trim()
        val base = when (status) {
            PackageInstaller.STATUS_FAILURE_BLOCKED ->
                "Pemasangan disekat oleh keselamatan sistem Android."
            PackageInstaller.STATUS_FAILURE_CONFLICT ->
                "Konflik tandatangan/versi: aplikasi dengan nama pakej sama tetapi tandatangan berbeza telah dipasang. Nyahpasang versi lama dahulu."
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                "APK ini tidak serasi dengan versi Android atau seni bina CPU peranti anda."
            PackageInstaller.STATUS_FAILURE_INVALID ->
                "Fail APK rosak, tidak sah, atau tidak lengkap."
            PackageInstaller.STATUS_FAILURE_STORAGE ->
                "Ruang storan peranti tidak mencukupi untuk memasang APK ini."
            PackageInstaller.STATUS_FAILURE_TIMEOUT ->
                "Masa pemasangan tamat sebelum selesai. Sila cuba lagi."
            PackageInstaller.STATUS_FAILURE_ABORTED ->
                "Pemasangan dibatalkan oleh pengguna."
            else ->
                "Pemasangan gagal diselesaikan oleh sistem Android."
        }
        return if (detail.isNotBlank() && !base.contains(detail, ignoreCase = true)) {
            "$base ($detail)"
        } else {
            base
        }
    }

    /**
     * Streams the APK directly into Android's official PackageInstaller.Session API so installation
     * runs natively on the user's Android version without self-looping ACTION_VIEW intents.
     */
    suspend fun startSessionInstall(
        context: Context,
        apkFile: File,
        packageName: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(apkFile.exists() && apkFile.length() > 0L) {
                "Fail APK kosong (0 B) atau tidak ditemui."
            }

            val packageInstaller = context.packageManager.packageInstaller
            val totalBytes = apkFile.length()
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                setSize(totalBytes)
                if (packageName.isNotBlank()) {
                    setAppPackageName(packageName)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    setInstallReason(PackageManager.INSTALL_REASON_USER)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    setPackageSource(PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE)
                }
            }

            val sessionId = packageInstaller.createSession(params)
            ApkInstallEventBus.emit(
                ApkInstallCallbackEvent.ProgressChanged(
                    sessionId = sessionId,
                    progress = 0.05f,
                    statusText = "Menyediakan sesi PackageInstaller Android ${Build.VERSION.RELEASE}..."
                )
            )

            try {
                val session = packageInstaller.openSession(sessionId)
                session.use { activeSession ->
                    FileInputStream(apkFile).use { input ->
                        activeSession.openWrite("base.apk", 0L, totalBytes).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var copied = 0L
                            var lastReportedPercent = -1
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                copied += read
                                val pct = ((copied * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastReportedPercent && (pct % 4 == 0 || pct == 100)) {
                                    lastReportedPercent = pct
                                    val fraction = 0.05f + (pct / 100f) * 0.80f
                                    ApkInstallEventBus.emit(
                                        ApkInstallCallbackEvent.ProgressChanged(
                                            sessionId = sessionId,
                                            progress = fraction,
                                            statusText = "Menghantar pakej APK ke sistem ($pct%)..."
                                        )
                                    )
                                }
                            }
                            activeSession.fsync(output)
                        }
                    }

                    ApkInstallEventBus.emit(
                        ApkInstallCallbackEvent.ProgressChanged(
                            sessionId = sessionId,
                            progress = 0.90f,
                            statusText = "Menunggu pengesahan sistem Android ${Build.VERSION.RELEASE}..."
                        )
                    )

                    val callbackIntent = Intent(context, ApkInstallStatusReceiver::class.java).apply {
                        setPackage(context.packageName)
                        action = ACTION_INSTALL_STATUS
                    }
                    val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    } else {
                        PendingIntent.FLAG_UPDATE_CURRENT
                    }
                    val pendingIntent = PendingIntent.getBroadcast(
                        context,
                        sessionId,
                        callbackIntent,
                        piFlags
                    )
                    activeSession.commit(pendingIntent.intentSender)
                }
                sessionId
            } catch (t: Throwable) {
                runCatching { packageInstaller.abandonSession(sessionId) }
                throw t
            }
        }
    }

    fun abandonSessionQuietly(context: Context, sessionId: Int) {
        if (sessionId <= 0) return
        runCatching {
            context.packageManager.packageInstaller.abandonSession(sessionId)
        }
    }
}
