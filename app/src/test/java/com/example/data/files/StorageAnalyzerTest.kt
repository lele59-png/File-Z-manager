package com.example.data.files

import org.junit.Assert.assertEquals
import org.junit.Test

class StorageAnalyzerTest {

    @Test
    fun `classifyCategory categorizes common Android file types accurately`() {
        assertEquals(StorageCategoryType.MEDIA, LocalStorageManager.classifyCategory("vacation.jpg"))
        assertEquals(StorageCategoryType.MEDIA, LocalStorageManager.classifyCategory("clip.mp4"))
        assertEquals(StorageCategoryType.CODE, LocalStorageManager.classifyCategory("MainActivity.kt"))
        assertEquals(StorageCategoryType.CODE, LocalStorageManager.classifyCategory("script.py"))
        assertEquals(StorageCategoryType.DOCUMENTS, LocalStorageManager.classifyCategory("notes.pdf"))
        assertEquals(StorageCategoryType.ARCHIVES_APK, LocalStorageManager.classifyCategory("app-release.apk"))
        assertEquals(StorageCategoryType.ARCHIVES_APK, LocalStorageManager.classifyCategory("backup.zip"))
        assertEquals(StorageCategoryType.OTHER, LocalStorageManager.classifyCategory("firmware.dat"))
    }

    @Test
    fun `buildAnalysisFromItems computes breakdown and device system bytes`() {
        val items = listOf(
            Triple("photo.png", 400_000L, "image/png"),
            Triple("Main.kt", 100_000L, "text/plain"),
            Triple("release.apk", 500_000L, "application/vnd.android.package-archive")
        )
        val analysis = LocalStorageManager.buildAnalysisFromItems(
            scope = StorageAnalysisScope.DEVICE,
            scopeLabel = "Storan Peranti",
            totalCapacityBytes = 10_000_000L,
            freeBytes = 6_000_000L,
            items = items,
            folderCount = 4
        )
        assertEquals(3, analysis.totalScannedFiles)
        assertEquals(4, analysis.totalScannedFolders)
        assertEquals(1_000_000L, analysis.scannedFilesBytes)
        assertEquals(4_000_000L, analysis.usedBytes)
        assertEquals(3_000_000L, analysis.systemAndOtherBytes)
        assertEquals(StorageCategoryType.ARCHIVES_APK, analysis.categories.first().category)
    }
}
