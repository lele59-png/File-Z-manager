package com.example.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.remote.GitHubWorkflowRun

object GitHubActionsNotifier {

    const val CHANNEL_ID = "github_actions_builds"
    const val EXTRA_OPEN_ACTIONS_REPO = "extra_open_actions_repo"
    const val EXTRA_OPEN_ACTIONS_RUN_ID = "extra_open_actions_run_id"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Build GitHub Actions",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Pemberitahuan apabila workflow atau build GitHub Actions berjaya dan fail sedia dimuat turun."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun notifySuccessfulBuild(
        context: Context,
        repoFullName: String,
        run: GitHubWorkflowRun,
        artifactCount: Int
    ): Boolean {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return false

        val repoName = repoFullName.substringAfter('/', repoFullName)
        val branch = run.headBranch?.takeIf { it.isNotBlank() } ?: "main"
        val artifactLine = when {
            artifactCount > 0 -> "$artifactCount fail artifact tersedia untuk dimuat turun (APK/EXE/dll)."
            else -> "Buka untuk semak status dan muat turun fail workflow."
        }
        val contentText = "${run.label} #${run.runNumber} ($branch) · $artifactLine"

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ACTIONS_REPO, repoFullName)
            putExtra(EXTRA_OPEN_ACTIONS_RUN_ID, run.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            (run.id and 0x7FFFFFFFL).toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Build Berjaya · $repoName")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context)
                .notify((run.id and 0x7FFFFFFFL).toInt(), notification)
            true
        }.getOrDefault(false)
    }

    fun notifyArtifactDownloaded(
        context: Context,
        repoFullName: String,
        artifactName: String,
        extractedCount: Int
    ): Boolean {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return false

        val repoName = repoFullName.substringAfter('/', repoFullName)
        val body = if (extractedCount > 0) {
            "'$artifactName' dimuat turun & $extractedCount fail diekstrak ke Downloads."
        } else {
            "'$artifactName.zip' selesai dimuat turun ke Downloads."
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ACTIONS_REPO, repoFullName)
        }
        val notifId = (artifactName.hashCode() and 0x7FFFFFFF) + 1000
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Muat Turun Selesai · $repoName")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        }.getOrDefault(false)
    }
}
