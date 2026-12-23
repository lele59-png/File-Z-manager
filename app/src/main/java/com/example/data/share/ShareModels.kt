package com.example.data.share

import android.webkit.MimeTypeMap
import com.example.utils.FormatUtils

enum class ShareCategory(val label: String) {
    ALL("Semua"),
    FOLDER("Folder"),
    MEDIA("Media"),
    DOCUMENT("Dokumen"),
    CODE("Kod"),
    ARCHIVE_APK("Arkib/APK"),
    OTHER("Lain-lain")
}

data class ShareQueueItem(
    val id: String,
    val name: String,
    val pathOrUri: String,
    val isDirectory: Boolean,
    val isSaf: Boolean,
    val safTreeUri: String? = null,
    val sizeBytes: Long,
    val itemCount: Int = 1,
    val mimeType: String
) {
    val category: ShareCategory
        get() = classify(name, isDirectory, mimeType)

    companion object {
        fun classify(name: String, isDirectory: Boolean, mimeType: String): ShareCategory {
            if (isDirectory) return ShareCategory.FOLDER
            val ext = FormatUtils.fileExtension(name)
            return when {
                ext in setOf("apk", "apks", "xapk", "zip", "rar", "7z", "tar", "gz", "obb") ->
                    ShareCategory.ARCHIVE_APK
                mimeType.startsWith("image/") || mimeType.startsWith("video/") || mimeType.startsWith("audio/") ||
                    ext in setOf("jpg", "jpeg", "png", "webp", "gif", "mp4", "mkv", "mov", "mp3", "wav", "m4a", "flac") ->
                    ShareCategory.MEDIA
                ext in setOf(
                    "kt", "kts", "java", "py", "cs", "rs", "html", "htm", "css", "js", "ts",
                    "json", "xml", "yaml", "yml", "sh", "cpp", "c", "h", "sql", "gradle"
                ) -> ShareCategory.CODE
                mimeType.startsWith("text/") || mimeType == "application/pdf" ||
                    ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf") ->
                    ShareCategory.DOCUMENT
                else -> ShareCategory.OTHER
            }
        }

        fun guessMimeType(name: String, isDirectory: Boolean): String {
            if (isDirectory) return "inode/directory"
            val ext = FormatUtils.fileExtension(name)
            if (ext == "apk") return "application/vnd.android.package-archive"
            val fromMap = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            if (!fromMap.isNullOrBlank()) return fromMap
            return "*/*"
        }
    }
}

data class WebShareTransferLog(
    val id: Long = System.nanoTime(),
    val clientIp: String,
    val itemName: String,
    val bytesSent: Long,
    val timestamp: Long = System.currentTimeMillis()
)

data class WebShareServerState(
    val isRunning: Boolean = false,
    val url: String = "",
    val allUrls: List<String> = emptyList(),
    val port: Int = 0,
    val error: String? = null,
    val transferLogs: List<WebShareTransferLog> = emptyList()
)

enum class WifiDirectBand(
    val label: String,
    val minMBps: Int,
    val maxMBps: Int,
    val channelDesc: String
) {
    BAND_5GHZ("5 GHz · Wi-Fi Direct Turbo", 78, 128, "Ch 149 · 80 MHz"),
    BAND_24GHZ("2.4 GHz · Standard P2P", 26, 48, "Ch 6 · 20 MHz")
}

enum class WifiDirectTransferPhase {
    IDLE,
    SCANNING,
    CONNECTING,
    TRANSFERRING,
    PAUSED,
    COMPLETED
}

data class WifiDirectPeer(
    val id: String,
    val deviceName: String,
    val modelTag: String,
    val distanceMeters: Float,
    val signalDbm: Int,
    val supports5Ghz: Boolean
)

data class WifiDirectItemProgress(
    val itemId: String,
    val name: String,
    val isDirectory: Boolean,
    val totalBytes: Long,
    val transferredBytes: Long,
    val status: String // "MENUNGGU", "MENGHANTAR", "SELESAI"
) {
    val fraction: Float
        get() = if (totalBytes <= 0L) {
            if (status == "SELESAI") 1f else 0f
        } else {
            (transferredBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        }
}

data class WifiDirectSimState(
    val phase: WifiDirectTransferPhase = WifiDirectTransferPhase.IDLE,
    val band: WifiDirectBand = WifiDirectBand.BAND_5GHZ,
    val closeRangeMode: Boolean = true,
    val peers: List<WifiDirectPeer> = emptyList(),
    val selectedPeer: WifiDirectPeer? = null,
    val currentSpeedMBps: Float = 0f,
    val peakSpeedMBps: Float = 0f,
    val speedHistory: List<Float> = emptyList(),
    val totalBytes: Long = 0L,
    val transferredBytes: Long = 0L,
    val etaSeconds: Int = 0,
    val elapsedMillis: Long = 0L,
    val itemProgress: List<WifiDirectItemProgress> = emptyList(),
    val sessionSsid: String = "DIRECT-FZ-TURBO",
    val sessionPin: String = "842910"
) {
    val overallFraction: Float
        get() = if (totalBytes <= 0L) {
            if (phase == WifiDirectTransferPhase.COMPLETED) 1f else 0f
        } else {
            (transferredBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        }
}
