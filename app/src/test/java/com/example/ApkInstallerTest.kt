package com.example

import android.content.Context
import android.content.pm.PackageInstaller
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.ui.screens.ApkInstallerDialog
import com.example.ui.theme.FileZManagerTheme
import com.example.utils.ApkInstallSession
import com.example.utils.ApkInstallSessionManager
import com.example.utils.ApkInstallStage
import com.example.utils.ApkInstallerHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class ApkInstallerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "apk_installer_test_${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `isApkFileName matches apk case insensitively and rejects other files`() {
        assertTrue(ApkInstallerHelper.isApkFileName("release.apk"))
        assertTrue(ApkInstallerHelper.isApkFileName("APP-DEBUG.APK"))
        assertTrue(ApkInstallerHelper.isApkFileName("  demo.Apk  "))
        assertFalse(ApkInstallerHelper.isApkFileName("archive.zip"))
        assertFalse(ApkInstallerHelper.isApkFileName("installer.exe"))
        assertFalse(ApkInstallerHelper.isApkFileName("notes.txt"))
    }

    @Test
    fun `deleteApkFileAndReferences deletes real apk file and reports freed bytes`() {
        val fakeApk = File(tempDir, "sample-release.apk")
        val payload = ByteArray(2048) { 0x5A }
        fakeApk.writeBytes(payload)
        assertTrue(fakeApk.exists())

        val session = ApkInstallSession(
            fileName = fakeApk.name,
            filePath = fakeApk.absolutePath,
            isTemporaryCopy = false,
            fileSizeBytes = fakeApk.length(),
            appLabel = "Sample App",
            packageName = "com.example.sample",
            stage = ApkInstallStage.INSTALLED_ASK_DELETE
        )

        val result = ApkInstallerHelper.deleteApkFileAndReferences(context, session)
        assertTrue(result.isSuccess)
        assertEquals(payload.size.toLong(), result.getOrThrow())
        assertFalse(fakeApk.exists())
    }

    @Test
    fun `installed ask delete prompt displays Ya and Tidak choices and fires callbacks`() {
        var deletedClicked = false
        var keptClicked = false

        val session = ApkInstallSession(
            fileName = "FileZ-update.apk",
            filePath = File(tempDir, "FileZ-update.apk").absolutePath,
            fileSizeBytes = 1024L * 1024L,
            appLabel = "File Z Update",
            packageName = "com.example.update",
            versionName = "2.1.0",
            versionCode = 21L,
            stage = ApkInstallStage.INSTALLED_ASK_DELETE
        )

        composeTestRule.setContent {
            FileZManagerTheme(darkTheme = true) {
                ApkInstallerDialog(
                    session = session,
                    canLaunchInstalledApp = true,
                    onInstallClick = {},
                    onGrantPermissionClick = {},
                    onCheckInstallStatus = {},
                    onMarkInstalledManually = {},
                    onDeleteApkYes = { deletedClicked = true },
                    onKeepApkNo = { keptClicked = true },
                    onLaunchInstalledApp = {},
                    onRetry = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText("APK Telah Dipasang!").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("apk_installer_delete_yes_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(deletedClicked)

        composeTestRule.onNodeWithTag("apk_installer_delete_no_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(keptClicked)
    }

    @Test
    fun `installing stage displays animated red black green phase indicators and status actions`() {
        var manualConfirmed = false

        val session = ApkInstallSession(
            fileName = "demo.apk",
            filePath = File(tempDir, "demo.apk").absolutePath,
            fileSizeBytes = 512_000L,
            appLabel = "Demo App",
            packageName = "com.example.demo",
            versionName = "1.0.0",
            versionCode = 1L,
            stage = ApkInstallStage.INSTALLING
        )

        composeTestRule.setContent {
            FileZManagerTheme(darkTheme = true) {
                ApkInstallerDialog(
                    session = session,
                    canLaunchInstalledApp = false,
                    onInstallClick = {},
                    onGrantPermissionClick = {},
                    onCheckInstallStatus = {},
                    onMarkInstalledManually = { manualConfirmed = true },
                    onDeleteApkYes = {},
                    onKeepApkNo = {},
                    onLaunchInstalledApp = {},
                    onRetry = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText("MERAH").assertIsDisplayed()
        composeTestRule.onNodeWithText("HITAM").assertIsDisplayed()
        composeTestRule.onNodeWithText("HIJAU").assertIsDisplayed()
        composeTestRule.onNodeWithTag("apk_installer_mark_installed_button").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(manualConfirmed)
    }

    @Test
    fun `inspectApkFile marks 0 byte apk as failed with clear error message`() {
        val emptyApk = File(tempDir, "broken.apk").apply { createNewFile() }
        val session = ApkInstallerHelper.inspectApkFile(context, emptyApk)
        assertEquals(ApkInstallStage.FAILED, session.stage)
        assertEquals(0L, session.fileSizeBytes)
        assertTrue(session.errorMessage.orEmpty().contains("0 B"))
    }

    @Test
    fun `isOwnFileProviderUri rejects our own fileprovider authority to prevent self looping`() {
        val ownUri = android.net.Uri.parse("content://${context.packageName}.fileprovider/cache_files/apk_installer/app.apk")
        val externalUri = android.net.Uri.parse("content://com.android.providers.downloads.documents/document/42")
        assertTrue(ApkInstallerHelper.isOwnFileProviderUri(context, ownUri))
        assertFalse(ApkInstallerHelper.isOwnFileProviderUri(context, externalUri))
    }

    @Test
    fun `copyApkUriToCache refuses own fileprovider uri without overwriting cache`() {
        val ownUri = android.net.Uri.parse("content://${context.packageName}.fileprovider/cache_files/apk_installer/test.apk")
        val result = ApkInstallerHelper.copyApkUriToCache(context, ownUri)
        assertEquals(null, result)
    }

    @Test
    fun `mapFailureMessage produces clear Malay diagnostics for PackageInstaller errors`() {
        assertTrue(
            ApkInstallSessionManager.mapFailureMessage(
                PackageInstaller.STATUS_FAILURE_CONFLICT,
                "INSTALL_FAILED_UPDATE_INCOMPATIBLE"
            ).contains("tandatangan", ignoreCase = true)
        )
        assertTrue(
            ApkInstallSessionManager.mapFailureMessage(
                PackageInstaller.STATUS_FAILURE_STORAGE,
                ""
            ).contains("storan", ignoreCase = true)
        )
        assertTrue(
            ApkInstallSessionManager.mapFailureMessage(
                PackageInstaller.STATUS_FAILURE_INCOMPATIBLE,
                ""
            ).contains("versi Android", ignoreCase = true)
        )
        assertTrue(
            ApkInstallSessionManager.mapFailureMessage(
                PackageInstaller.STATUS_FAILURE_INVALID,
                ""
            ).contains("rosak", ignoreCase = true)
        )
    }

    @Test
    fun `installer shows android version info live progress and system fallback on failure`() {
        var fallbackClicked = false
        val failedSession = ApkInstallSession(
            fileName = "SpiritFighter-debug.apk",
            filePath = File(tempDir, "SpiritFighter-debug.apk").absolutePath,
            fileSizeBytes = 10_000_000L,
            appLabel = "SpiritFighter",
            packageName = "com.example.spiritfighter",
            versionName = "1.2.0",
            versionCode = 12L,
            stage = ApkInstallStage.FAILED,
            errorMessage = "Konflik tandatangan dikesan.",
            androidVersionInfo = ApkInstallerHelper.getAndroidVersionLabel(),
            systemInstallerPackage = "com.miui.packageinstaller"
        )

        composeTestRule.setContent {
            FileZManagerTheme(darkTheme = true) {
                ApkInstallerDialog(
                    session = failedSession,
                    canLaunchInstalledApp = false,
                    onInstallClick = {},
                    onUseSystemInstaller = { fallbackClicked = true },
                    onGrantPermissionClick = {},
                    onCheckInstallStatus = {},
                    onMarkInstalledManually = {},
                    onDeleteApkYes = {},
                    onKeepApkNo = {},
                    onLaunchInstalledApp = {},
                    onRetry = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText(ApkInstallerHelper.getAndroidVersionLabel())
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("com.miui.packageinstaller")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("apk_installer_system_fallback_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(fallbackClicked)
    }

    @Test
    fun `ready stage exposes system package installer primary button and session option with compatibility badge`() {
        var systemClicked = false
        var sessionClicked = false
        val readySession = ApkInstallSession(
            fileName = "app-release.apk",
            filePath = File(tempDir, "app-release.apk").absolutePath,
            fileSizeBytes = 5_000_000L,
            appLabel = "My App",
            packageName = "com.example.myapp",
            versionName = "1.0.0",
            versionCode = 1L,
            stage = ApkInstallStage.READY,
            androidVersionInfo = ApkInstallerHelper.getAndroidVersionLabel(),
            systemInstallerPackage = "com.miui.packageinstaller",
            apkMinSdk = 24,
            isCompatibleWithDevice = true
        )

        composeTestRule.setContent {
            FileZManagerTheme(darkTheme = true) {
                ApkInstallerDialog(
                    session = readySession,
                    canLaunchInstalledApp = false,
                    onInstallClick = { systemClicked = true },
                    onUseSessionInstaller = { sessionClicked = true },
                    onGrantPermissionClick = {},
                    onCheckInstallStatus = {},
                    onMarkInstalledManually = {},
                    onDeleteApkYes = {},
                    onKeepApkNo = {},
                    onLaunchInstalledApp = {},
                    onRetry = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText("API 24+ · Serasi").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("apk_installer_install_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(systemClicked)

        composeTestRule.onNodeWithTag("apk_installer_session_install_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(sessionClicked)
    }
}
