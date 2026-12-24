package com.example.utils

import com.example.data.local.PushFileLogEntity
import com.example.data.local.PushHistoryEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LogExporter {

    fun defaultExportFileName(prefix: String = "FileZManager_Log"): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        return "${prefix}_$stamp.txt"
    }

    fun formatActionLabel(actionType: String): String {
        return when (actionType) {
            PushHistoryEntity.ACTION_CREATE_FILE -> "CIPTA FAIL GITHUB"
            PushHistoryEntity.ACTION_CREATE_FOLDER -> "CIPTA FOLDER GITHUB"
            PushHistoryEntity.ACTION_EDIT_FILE -> "KEMAS KINI FAIL GITHUB"
            PushHistoryEntity.ACTION_DELETE_FILE -> "PADAM FAIL GITHUB"
            PushHistoryEntity.ACTION_DELETE_FOLDER -> "PADAM FOLDER GITHUB"
            PushHistoryEntity.ACTION_DELETE_REPO -> "PADAM REPO GITHUB"
            PushHistoryEntity.ACTION_DELETE_LOCAL -> "PADAM FAIL/FOLDER TEMPATAN"
            else -> "MUAT NAIK / PUSH"
        }
    }

    fun buildFullReport(
        history: List<PushHistoryEntity>,
        fileLogsByHistoryId: Map<Long, List<PushFileLogEntity>>
    ): String {
        val now = FormatUtils.formatTimestamp(System.currentTimeMillis())
        return buildString {
            appendLine("======================================================================")
            appendLine("FILE Z MANAGER - LAPORAN LOG AKTIVITI MUAT NAIK & PADAM FAIL")
            appendLine("Dijana pada : $now")
            appendLine("Jumlah Rekod: ${history.size}")
            appendLine("======================================================================")
            appendLine()

            if (history.isEmpty()) {
                appendLine("(Tiada rekod aktiviti buat masa ini)")
                return@buildString
            }

            history.forEachIndexed { index, entry ->
                appendEntrySection(this, index + 1, entry, fileLogsByHistoryId[entry.id].orEmpty())
                appendLine()
            }
        }
    }

    fun buildSingleEntryReport(
        entry: PushHistoryEntity,
        fileLogs: List<PushFileLogEntity>
    ): String {
        val now = FormatUtils.formatTimestamp(System.currentTimeMillis())
        return buildString {
            appendLine("======================================================================")
            appendLine("FILE Z MANAGER - BUTIRAN LOG AKTIVITI")
            appendLine("Dijana pada : $now")
            appendLine("======================================================================")
            appendLine()
            appendEntrySection(this, 1, entry, fileLogs)
        }
    }

    private fun appendEntrySection(
        sb: StringBuilder,
        index: Int,
        entry: PushHistoryEntity,
        fileLogs: List<PushFileLogEntity>
    ) {
        sb.appendLine("[$index] ${formatActionLabel(entry.actionType)} | Status: ${entry.status}")
        sb.appendLine("  Masa          : ${FormatUtils.formatTimestamp(entry.timestamp)}")
        sb.appendLine("  Sasaran       : ${entry.repoFullName}")
        if (entry.repoUrl.isNotBlank()) {
            sb.appendLine("  URL GitHub    : ${entry.repoUrl}")
        }
        if (entry.branch.isNotBlank()) {
            sb.appendLine("  Branch        : ${entry.branch}")
        }
        if (entry.commitSha.isNotBlank()) {
            sb.appendLine("  Commit SHA    : ${entry.commitSha}")
        }
        sb.appendLine("  Sumber/Lokasi : ${entry.sourceFolderName}")
        sb.appendLine("  Keterangan    : ${entry.commitMessage}")
        sb.appendLine("  Statistik     : ${entry.fileCount} item berjaya, ${entry.skippedCount} dilangkau, ${FormatUtils.formatBytes(entry.totalBytes)}")
        if (!entry.errorMessage.isNullOrBlank()) {
            sb.appendLine("  Ralat         : ${entry.errorMessage}")
        }
        if (fileLogs.isNotEmpty()) {
            sb.appendLine("  Senarai Fail (${fileLogs.size}):")
            fileLogs.forEach { fileLog ->
                val shaPart = if (fileLog.blobSha.isNotBlank()) " | sha:${fileLog.blobSha.take(7)}" else ""
                val msgPart = if (!fileLog.detailMessage.isNullOrBlank()) " | ${fileLog.detailMessage}" else ""
                sb.appendLine("    - [${fileLog.status}] ${fileLog.relativePath} (${FormatUtils.formatBytes(fileLog.sizeBytes)})$shaPart$msgPart")
            }
        }
        sb.appendLine("----------------------------------------------------------------------")
    }
}
