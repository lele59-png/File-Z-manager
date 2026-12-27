package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts user-provided GitHub PAT tokens (ghp_... / github_pat_...) with
 * Android Keystore AES-256-GCM before storing in private SharedPreferences.
 */
class SecureTokenStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveToken(token: String) {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) {
            clearToken()
            return
        }
        val secretKey = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(KEY_TOKEN_CIPHER, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .putString(KEY_TOKEN_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
            .apply()
    }

    fun getToken(): String? {
        val cipherB64 = prefs.getString(KEY_TOKEN_CIPHER, null) ?: return null
        val ivB64 = prefs.getString(KEY_TOKEN_IV, null) ?: return null
        return runCatching {
            val secretKey = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH, iv))
            val plaintext = cipher.doFinal(Base64.decode(cipherB64, Base64.NO_WRAP))
            String(plaintext, Charsets.UTF_8)
        }.getOrNull()
    }

    fun clearToken() {
        prefs.edit()
            .remove(KEY_TOKEN_CIPHER)
            .remove(KEY_TOKEN_IV)
            .apply()
    }

    fun saveDarkModePreference(isDark: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, isDark).apply()
    }

    fun isDarkMode(defaultValue: Boolean = true): Boolean =
        prefs.getBoolean(KEY_DARK_MODE, defaultValue)

    fun saveExcludeGit(exclude: Boolean) {
        prefs.edit().putBoolean(KEY_EXCLUDE_GIT, exclude).apply()
    }

    fun shouldExcludeGit(): Boolean = prefs.getBoolean(KEY_EXCLUDE_GIT, true)

    fun saveExcludeBuild(exclude: Boolean) {
        prefs.edit().putBoolean(KEY_EXCLUDE_BUILD, exclude).apply()
    }

    fun shouldExcludeBuild(): Boolean = prefs.getBoolean(KEY_EXCLUDE_BUILD, false)

    fun saveExcludeNodeModules(exclude: Boolean) {
        prefs.edit().putBoolean(KEY_EXCLUDE_NODE_MODULES, exclude).apply()
    }

    fun shouldExcludeNodeModules(): Boolean = prefs.getBoolean(KEY_EXCLUDE_NODE_MODULES, false)

    fun saveIncludeHiddenFiles(include: Boolean) {
        prefs.edit().putBoolean(KEY_INCLUDE_HIDDEN, include).apply()
    }

    fun shouldIncludeHiddenFiles(): Boolean = prefs.getBoolean(KEY_INCLUDE_HIDDEN, true)

    fun saveDefaultBranch(branch: String) {
        val cleaned = branch.trim().ifEmpty { "main" }
        prefs.edit().putString(KEY_DEFAULT_BRANCH, cleaned).apply()
    }

    fun getDefaultBranch(): String =
        prefs.getString(KEY_DEFAULT_BRANCH, "main")?.trim()?.ifEmpty { "main" } ?: "main"

    fun saveActionsNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ACTIONS_NOTIF_ENABLED, enabled).apply()
    }

    fun isActionsNotificationsEnabled(): Boolean =
        prefs.getBoolean(KEY_ACTIONS_NOTIF_ENABLED, true)

    fun getNotifiedWorkflowRunIds(): Set<Long> {
        val raw = prefs.getString(KEY_NOTIFIED_RUN_IDS, "").orEmpty()
        if (raw.isBlank()) return emptySet()
        return raw.split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()
    }

    fun markWorkflowRunIdsNotified(newIds: Collection<Long>) {
        if (newIds.isEmpty()) return
        val merged = (getNotifiedWorkflowRunIds() + newIds)
            .toList()
            .sortedDescending()
            .take(200)
        prefs.edit()
            .putString(KEY_NOTIFIED_RUN_IDS, merged.joinToString(","))
            .apply()
    }

    fun isActionsBaselineInitialized(): Boolean =
        prefs.getBoolean(KEY_ACTIONS_BASELINE_INIT, false)

    fun setActionsBaselineInitialized(initialized: Boolean) {
        prefs.edit().putBoolean(KEY_ACTIONS_BASELINE_INIT, initialized).apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "file_z_manager_ghp_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH = 128

        private const val PREFS_NAME = "file_z_secure_prefs"
        private const val KEY_TOKEN_CIPHER = "ghp_cipher"
        private const val KEY_TOKEN_IV = "ghp_iv"
        private const val KEY_DARK_MODE = "ui_dark_mode"
        private const val KEY_EXCLUDE_GIT = "exclude_git"
        private const val KEY_EXCLUDE_BUILD = "exclude_build"
        private const val KEY_EXCLUDE_NODE_MODULES = "exclude_node_modules"
        private const val KEY_INCLUDE_HIDDEN = "include_hidden_files"
        private const val KEY_DEFAULT_BRANCH = "default_github_branch"
        private const val KEY_ACTIONS_NOTIF_ENABLED = "actions_notif_enabled"
        private const val KEY_NOTIFIED_RUN_IDS = "actions_notified_run_ids"
        private const val KEY_ACTIONS_BASELINE_INIT = "actions_baseline_init"
    }
}
