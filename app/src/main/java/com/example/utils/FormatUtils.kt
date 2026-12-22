package com.example.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object FormatUtils {

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0))
            .toInt()
            .coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "$bytes B"
        } else {
            String.format(Locale.US, "%.1f %s", value, units[digitGroups])
        }
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return "—"
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    fun formatLogTime(millis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.US)
        return sdf.format(Date(millis))
    }

    fun sanitizeRepoName(raw: String): String {
        return raw.trim()
            .replace(Regex("\\s+"), "-")
            .replace(Regex("[^A-Za-z0-9._-]"), "")
            .trim('.', '-', '_')
    }

    fun isValidRepoName(name: String): Boolean {
        if (name.isBlank() || name.length > 100) return false
        return name.matches(Regex("^[A-Za-z0-9._-]+$")) && name != "." && name != ".."
    }

    fun sanitizeRemotePrefix(raw: String): String {
        val cleaned = raw.trim()
            .replace('\\', '/')
            .trim('/')
        if (cleaned.isEmpty()) return ""
        return cleaned.split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .joinToString("/")
    }

    fun fileExtension(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0 && dot < name.lastIndex) {
            name.substring(dot + 1).lowercase(Locale.US)
        } else {
            ""
        }
    }
}
