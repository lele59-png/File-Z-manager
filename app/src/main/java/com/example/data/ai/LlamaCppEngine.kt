package com.example.data.ai

import android.content.Context
import com.example.data.files.StagedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class LlamaModelCategory(val label: String) {
    CODING("Kod & Commit"),
    LIGHTWEIGHT("Ringan Mobile"),
    REASONING("Penalaran"),
    GENERAL("Umum Copilot")
}

data class LlamaCppModel(
    val id: String,
    val displayName: String,
    val parameterSize: String,
    val quantization: String,
    val ggufFileName: String,
    val hfRepo: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val minRamGb: Int,
    val contextWindow: Int,
    val category: LlamaModelCategory,
    val description: String,
    val isRecommendedForCommit: Boolean = false
)

data class LocalGgufFile(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val matchedModelId: String?
)

data class LlamaServerStatus(
    val endpoint: String = DEFAULT_LLAMA_ENDPOINT,
    val isOnline: Boolean = false,
    val isInApkServer: Boolean = false,
    val isModelLoaded: Boolean = false,
    val loadedModelId: String = "",
    val latencyMs: Long = 0L,
    val statusDetail: String = "Mod standby jimat RAM (berjalan automatik bila diperlukan)"
) {
    companion object {
        const val DEFAULT_LLAMA_ENDPOINT = "http://127.0.0.1:8080"
    }
}

enum class AiMessageRole {
    USER,
    ASSISTANT,
    SYSTEM
}

enum class CommitStyle(val label: String, val hint: String) {
    CONVENTIONAL("Konvensional", "feat/fix/chore: ringkas"),
    SHORT_MS("Melayu Ringkas", "Bahasa Melayu padat <=55 aksara"),
    SHORT_EN("English Ultra", "Max 48 chars imperative")
}

data class AiZeroMessage(
    val id: String,
    val role: AiMessageRole,
    val content: String,
    val modelTag: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val suggestedCommit: String? = null,
    val latencyMs: Long? = null
)

data class CommitGenerationResult(
    val message: String,
    val fromLiveServer: Boolean,
    val modelLabel: String,
    val latencyMs: Long
)

class LlamaCppEngine(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val catalogModels: List<LlamaCppModel> = listOf(
        LlamaCppModel(
            id = "qwen25-coder-0.5b",
            displayName = "Qwen2.5-Coder-0.5B-Instruct",
            parameterSize = "0.5B",
            quantization = "Q4_K_M",
            ggufFileName = "qwen2.5-coder-0.5b-instruct-q4_k_m.gguf",
            hfRepo = "Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-0.5b-instruct-q4_k_m.gguf",
            sizeBytes = 398_000_000L,
            minRamGb = 2,
            contextWindow = 8192,
            category = LlamaModelCategory.CODING,
            description = "Paling ringan untuk terus berjalan dalam APK: autolengkap kod & jana mesej commit pantas.",
            isRecommendedForCommit = true
        ),
        LlamaCppModel(
            id = "smollm2-360m",
            displayName = "SmolLM2-360M-Instruct",
            parameterSize = "360M",
            quantization = "Q4_K_M",
            ggufFileName = "SmolLM2-360M-Instruct-Q4_K_M.gguf",
            hfRepo = "bartowski/SmolLM2-360M-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/bartowski/SmolLM2-360M-Instruct-GGUF/resolve/main/SmolLM2-360M-Instruct-Q4_K_M.gguf",
            sizeBytes = 271_000_000L,
            minRamGb = 1,
            contextWindow = 8192,
            category = LlamaModelCategory.LIGHTWEIGHT,
            description = "Saiz ultra-kecil (~271 MB) untuk ujian segera & peranti RAM terhad terus di dalam APK.",
            isRecommendedForCommit = true
        ),
        LlamaCppModel(
            id = "qwen25-coder-1.5b",
            displayName = "Qwen2.5-Coder-1.5B-Instruct",
            parameterSize = "1.5B",
            quantization = "Q4_K_M",
            ggufFileName = "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            hfRepo = "Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            sizeBytes = 986_000_000L,
            minRamGb = 3,
            contextWindow = 8192,
            category = LlamaModelCategory.CODING,
            description = "Paling seimbang di telefon untuk autolengkap kod, semakan ralat & jana mesej commit ringkas.",
            isRecommendedForCommit = true
        ),
        LlamaCppModel(
            id = "qwen25-coder-3b",
            displayName = "Qwen2.5-Coder-3B-Instruct",
            parameterSize = "3B",
            quantization = "Q4_K_M",
            ggufFileName = "qwen2.5-coder-3b-instruct-q4_k_m.gguf",
            hfRepo = "Qwen/Qwen2.5-Coder-3B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct-GGUF/resolve/main/qwen2.5-coder-3b-instruct-q4_k_m.gguf",
            sizeBytes = 1_930_000_000L,
            minRamGb = 4,
            contextWindow = 8192,
            category = LlamaModelCategory.CODING,
            description = "Seimbang untuk penganti Copilot: tulis fungsi Kotlin/Python/JS & ringkasan diff Git.",
            isRecommendedForCommit = true
        ),
        LlamaCppModel(
            id = "qwen25-coder-7b",
            displayName = "Qwen2.5-Coder-7B-Instruct",
            parameterSize = "7B",
            quantization = "Q4_K_M",
            ggufFileName = "qwen2.5-coder-7b-instruct-q4_k_m.gguf",
            hfRepo = "Qwen/Qwen2.5-Coder-7B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-7B-Instruct-GGUF/resolve/main/qwen2.5-coder-7b-instruct-q4_k_m.gguf",
            sizeBytes = 4_680_000_000L,
            minRamGb = 8,
            contextWindow = 16384,
            category = LlamaModelCategory.CODING,
            description = "Ketepatan tinggi setanding pembantu kod desktop untuk peranti Android 8GB+ RAM."
        ),
        LlamaCppModel(
            id = "llama-3.2-1b",
            displayName = "Llama-3.2-1B-Instruct",
            parameterSize = "1B",
            quantization = "Q4_K_M",
            ggufFileName = "Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            hfRepo = "bartowski/Llama-3.2-1B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            sizeBytes = 808_000_000L,
            minRamGb = 2,
            contextWindow = 8192,
            category = LlamaModelCategory.LIGHTWEIGHT,
            description = "Model Meta ultra-ringan dengan kelajuan token tinggi untuk mesej commit pantas.",
            isRecommendedForCommit = true
        ),
        LlamaCppModel(
            id = "llama-3.2-3b",
            displayName = "Llama-3.2-3B-Instruct",
            parameterSize = "3B",
            quantization = "Q4_K_M",
            ggufFileName = "Llama-3.2-3B-Instruct-Q4_K_M.gguf",
            hfRepo = "bartowski/Llama-3.2-3B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/bartowski/Llama-3.2-3B-Instruct-GGUF/resolve/main/Llama-3.2-3B-Instruct-Q4_K_M.gguf",
            sizeBytes = 2_020_000_000L,
            minRamGb = 4,
            contextWindow = 8192,
            category = LlamaModelCategory.GENERAL,
            description = "Arahan umum & penerangan kod berstruktur dengan penggunaan memori sederhana."
        ),
        LlamaCppModel(
            id = "deepseek-r1-1.5b",
            displayName = "DeepSeek-R1-Distill-Qwen-1.5B",
            parameterSize = "1.5B",
            quantization = "Q4_K_M",
            ggufFileName = "DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            hfRepo = "bartowski/DeepSeek-R1-Distill-Qwen-1.5B-GGUF",
            downloadUrl = "https://huggingface.co/bartowski/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            sizeBytes = 1_120_000_000L,
            minRamGb = 3,
            contextWindow = 8192,
            category = LlamaModelCategory.REASONING,
            description = "Penalaran langkah demi langkah untuk menyahpepijat ralat logik & seni bina."
        ),
        LlamaCppModel(
            id = "smollm2-1.7b",
            displayName = "SmolLM2-1.7B-Instruct",
            parameterSize = "1.7B",
            quantization = "Q4_K_M",
            ggufFileName = "SmolLM2-1.7B-Instruct-Q4_K_M.gguf",
            hfRepo = "bartowski/SmolLM2-1.7B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/bartowski/SmolLM2-1.7B-Instruct-GGUF/resolve/main/SmolLM2-1.7B-Instruct-Q4_K_M.gguf",
            sizeBytes = 1_060_000_000L,
            minRamGb = 3,
            contextWindow = 8192,
            category = LlamaModelCategory.LIGHTWEIGHT,
            description = "Cekap pada CPU ARM64 untuk skrip bash, Termux & ringkasan fail tempatan."
        ),
        LlamaCppModel(
            id = "phi-3.5-mini",
            displayName = "Phi-3.5-mini-instruct",
            parameterSize = "3.8B",
            quantization = "Q4_K_M",
            ggufFileName = "Phi-3.5-mini-instruct-Q4_K_M.gguf",
            hfRepo = "bartowski/Phi-3.5-mini-instruct-GGUF",
            downloadUrl = "https://huggingface.co/bartowski/Phi-3.5-mini-instruct-Q4_K_M.gguf/resolve/main/Phi-3.5-mini-instruct-Q4_K_M.gguf",
            sizeBytes = 2_390_000_000L,
            minRamGb = 6,
            contextWindow = 16384,
            category = LlamaModelCategory.REASONING,
            description = "Model Microsoft dengan tetingkap konteks luas untuk membaca beberapa fail serentak."
        ),
        LlamaCppModel(
            id = "gemma-2-2b",
            displayName = "Gemma-2-2B-it",
            parameterSize = "2B",
            quantization = "Q4_K_M",
            ggufFileName = "gemma-2-2b-it-Q4_K_M.gguf",
            hfRepo = "bartowski/gemma-2-2b-it-GGUF",
            downloadUrl = "https://huggingface.co/bartowski/gemma-2-2b-it-GGUF/resolve/main/gemma-2-2b-it-Q4_K_M.gguf",
            sizeBytes = 1_630_000_000L,
            minRamGb = 4,
            contextWindow = 8192,
            category = LlamaModelCategory.GENERAL,
            description = "Respons ringkas dan jelas untuk dokumentasi kod, README & mesej commit."
        )
    )

    fun modelsDir(): File = File(context.filesDir, "models").apply {
        if (!exists()) mkdirs()
    }

    suspend fun scanLocalGgufFiles(): List<LocalGgufFile> = withContext(Dispatchers.IO) {
        val searchDirs = listOf(
            modelsDir(),
            File("/storage/emulated/0/Download"),
            File("/storage/emulated/0/Models"),
            File("/storage/emulated/0/llama"),
            File(context.filesDir, "termux_home/models")
        )
        val found = mutableListOf<LocalGgufFile>()
        val seenPaths = mutableSetOf<String>()

        searchDirs.forEach { dir ->
            if (dir.exists() && dir.isDirectory) {
                runCatching {
                    dir.listFiles()?.forEach { file ->
                        if (file.isFile && file.name.endsWith(".gguf", ignoreCase = true)) {
                            if (seenPaths.add(file.absolutePath)) {
                                val matched = catalogModels.firstOrNull {
                                    it.ggufFileName.equals(file.name, ignoreCase = true)
                                }?.id
                                found += LocalGgufFile(
                                    name = file.name,
                                    path = file.absolutePath,
                                    sizeBytes = file.length(),
                                    matchedModelId = matched
                                )
                            }
                        }
                    }
                }
            }
        }
        found.sortedBy { it.name.lowercase(Locale.US) }
    }

    suspend fun deleteLocalGguf(path: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            file.exists() && file.delete()
        }.getOrDefault(false)
    }

    suspend fun downloadModel(
        model: LlamaCppModel,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = modelsDir()
            val finalFile = File(outDir, model.ggufFileName)
            val tempFile = File(outDir, "${model.ggufFileName}.part")
            val request = Request.Builder()
                .url(model.downloadUrl)
                .header("User-Agent", "FileZManager-LlamaCpp/1.0")
                .build()

            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}: Gagal memuat turun ${model.ggufFileName}")
                }
                val body = response.body ?: error("Respons muat turun kosong.")
                val total = body.contentLength().takeIf { it > 0L } ?: model.sizeBytes
                var downloaded = 0L
                val buffer = ByteArray(64 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                    }
                }
            }
            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            finalFile
        }
    }

    suspend fun checkServerHealth(baseUrl: String): LlamaServerStatus = withContext(Dispatchers.IO) {
        val normalized = normalizeEndpoint(baseUrl)
        val start = System.currentTimeMillis()
        runCatching {
            val healthReq = Request.Builder().url("$normalized/health").get().build()
            var isInApk = false
            var modelLoaded = true
            var loadedModel = "llama.cpp-model"

            client.newCall(healthReq).execute().use { resp ->
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                val healthBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext LlamaServerStatus(
                        endpoint = normalized,
                        isOnline = false,
                        latencyMs = elapsed,
                        statusDetail = "HTTP ${resp.code} dari $normalized/health"
                    )
                }
                val hJson = runCatching { JSONObject(healthBody) }.getOrNull()
                if (hJson != null) {
                    isInApk = hJson.optBoolean("in_apk", false)
                    if (hJson.has("model_loaded")) {
                        modelLoaded = hJson.optBoolean("model_loaded", false)
                    }
                    val mName = hJson.optString("model_name", "").trim()
                    if (mName.isNotBlank()) {
                        loadedModel = mName
                    }
                }
            }

            if (!isInApk || modelLoaded) {
                runCatching {
                    val modelsReq = Request.Builder().url("$normalized/v1/models").get().build()
                    client.newCall(modelsReq).execute().use { mResp ->
                        val raw = mResp.body?.string().orEmpty()
                        if (mResp.isSuccessful && raw.isNotBlank()) {
                            val json = JSONObject(raw)
                            val data = json.optJSONArray("data")
                            if (data != null && data.length() > 0) {
                                loadedModel = data.getJSONObject(0).optString("id", loadedModel)
                            }
                        }
                    }
                }
            }

            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val detail = when {
                isInApk && modelLoaded -> "Pelayan APK aktif · $loadedModel (${elapsed}ms)"
                isInApk -> "Pelayan APK berjalan di $normalized (${elapsed}ms) · Sedia memuatkan fail .gguf"
                else -> "Aktif · $loadedModel (${elapsed}ms)"
            }
            LlamaServerStatus(
                endpoint = normalized,
                isOnline = true,
                isInApkServer = isInApk,
                isModelLoaded = modelLoaded,
                loadedModelId = if (modelLoaded) loadedModel else "",
                latencyMs = elapsed,
                statusDetail = detail
            )
        }.getOrElse { err ->
            LlamaServerStatus(
                endpoint = normalized,
                isOnline = false,
                isInApkServer = false,
                isModelLoaded = false,
                statusDetail = "Pelayan belum berjalan pada $normalized (${err.javaClass.simpleName})"
            )
        }
    }

    suspend fun chatWithCopilot(
        baseUrl: String,
        model: LlamaCppModel,
        history: List<AiZeroMessage>,
        userPrompt: String,
        stagedFiles: List<StagedFile>,
        activeCodeContext: String? = null
    ): Result<Pair<String, Long>> = withContext(Dispatchers.IO) {
        runCatching {
            val normalized = normalizeEndpoint(baseUrl)
            val start = System.currentTimeMillis()
            val contextSummary = buildString {
                append("Anda ialah Ai zer0 (pengganti GitHub Copilot berasaskan llama.cpp tempatan) dalam File Z Manager. ")
                append("Jawab dengan padat, praktikal, berfokuskan kod, Git commit ringkas, dan penyelesaian masalah. ")
                if (stagedFiles.isNotEmpty()) {
                    append("Fail sedia dipush (${stagedFiles.size}): ")
                    append(stagedFiles.take(15).joinToString(", ") { it.relativePath })
                    append(". ")
                }
                if (!activeCodeContext.isNullOrBlank()) {
                    append("Kod semasa di editor Termux:\n")
                    append(activeCodeContext.take(1400))
                }
            }

            val messagesArray = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", contextSummary)
                })
                history.takeLast(8).filter { it.role != AiMessageRole.SYSTEM }.forEach { msg ->
                    put(JSONObject().apply {
                        put("role", if (msg.role == AiMessageRole.USER) "user" else "assistant")
                        put("content", msg.content)
                    })
                }
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userPrompt)
                })
            }

            val payload = JSONObject().apply {
                put("model", model.ggufFileName)
                put("messages", messagesArray)
                put("temperature", 0.25)
                put("max_tokens", 512)
                put("stream", false)
            }

            val request = Request.Builder()
                .url("$normalized/v1/chat/completions")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("llama-server HTTP ${response.code}: ${raw.take(180)}")
                }
                val json = JSONObject(raw)
                val choices = json.optJSONArray("choices")
                val text = choices?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    .orEmpty()
                if (text.isBlank()) error("Respons kosong daripada llama-server.")
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                text to elapsed
            }
        }
    }

    suspend fun generateConciseCommit(
        baseUrl: String,
        model: LlamaCppModel,
        stagedFiles: List<StagedFile>,
        repoName: String,
        userNote: String,
        style: CommitStyle
    ): CommitGenerationResult = withContext(Dispatchers.IO) {
        val normalized = normalizeEndpoint(baseUrl)
        val start = System.currentTimeMillis()

        val liveAttempt = runCatching {
            val fileList = if (stagedFiles.isEmpty()) {
                "(tiada fail staged; gunakan konteks pengguna)"
            } else {
                stagedFiles.take(30).joinToString("\n") { "- ${it.relativePath} (${it.sizeBytes} bytes)" }
            }
            val styleInstruction = when (style) {
                CommitStyle.CONVENTIONAL -> "Format Conventional Commits satu baris sahaja (contoh: feat(ui): add termux shell). Maksimum 64 aksara."
                CommitStyle.SHORT_MS -> "Satu baris Bahasa Melayu sangat ringkas & jelas (maksimum 55 aksara, tiada noktah di hujung)."
                CommitStyle.SHORT_EN -> "Ultra concise English imperative git commit subject only (max 48 chars)."
            }
            val prompt = """
                Jana SATU mesej git commit ringkas tanpa tanda petik, tanpa markdown, tanpa penerangan tambahan.
                $styleInstruction
                Repositori: ${repoName.ifBlank { "projek" }}
                Nota pengguna: ${userNote.ifBlank { "tiada" }}
                Fail berubah (${stagedFiles.size}):
                $fileList
            """.trimIndent()

            val payload = JSONObject().apply {
                put("model", model.ggufFileName)
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", "You output ONLY one single-line git commit subject."))
                    put(JSONObject().put("role", "user").put("content", prompt))
                })
                put("temperature", 0.15)
                put("max_tokens", 48)
                put("stream", false)
            }
            val req = Request.Builder()
                .url("$normalized/v1/chat/completions")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val raw = resp.body?.string().orEmpty()
                val msg = JSONObject(raw)
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                    .lineSequence()
                    .firstOrNull { it.isNotBlank() }
                    .orEmpty()
                    .trim()
                    .trim('"', '\'', '`')
                    .take(72)
                if (msg.isBlank()) error("Empty commit output")
                msg
            }
        }

        val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        if (liveAttempt.isSuccess) {
            CommitGenerationResult(
                message = liveAttempt.getOrThrow(),
                fromLiveServer = true,
                modelLabel = "${model.displayName} (llama-server)",
                latencyMs = elapsed
            )
        } else {
            val localMsg = buildLocalCommitSuggestion(stagedFiles, repoName, userNote, style)
            CommitGenerationResult(
                message = localMsg,
                fromLiveServer = false,
                modelLabel = "Templat Diff Tempatan (llama-server offline)",
                latencyMs = elapsed
            )
        }
    }

    fun buildLocalCommitSuggestion(
        stagedFiles: List<StagedFile>,
        repoName: String,
        userNote: String,
        style: CommitStyle
    ): String {
        val cleanNote = userNote.trim().replace(Regex("\\s+"), " ")
        if (cleanNote.isNotBlank() && stagedFiles.isEmpty()) {
            return when (style) {
                CommitStyle.CONVENTIONAL -> "chore: ${cleanNote.lowercase(Locale.US).take(54)}"
                CommitStyle.SHORT_MS -> cleanNote.take(55)
                CommitStyle.SHORT_EN -> cleanNote.take(48)
            }
        }
        val names = stagedFiles.map { it.name.lowercase(Locale.US) }
        val paths = stagedFiles.map { it.relativePath.lowercase(Locale.US) }
        val exts = names.map { it.substringAfterLast('.', "") }.filter { it.isNotBlank() }.groupingBy { it }.eachCount()
        val topExt = exts.maxByOrNull { it.value }?.key.orEmpty()

        val hasTests = paths.any { it.contains("test") }
        val hasDocs = names.all { it.endsWith(".md") || it.endsWith(".txt") }
        val hasBuild = names.any { it.contains("gradle") || it.contains("package.json") || it.contains("cargo.toml") || it.contains("requirements.txt") }
        val hasWorkflow = paths.any { it.contains(".github/workflows") }

        val prefix = when {
            hasWorkflow -> "ci"
            hasDocs -> "docs"
            hasTests && stagedFiles.size <= 3 -> "test"
            hasBuild -> "build"
            cleanNote.contains("fix", true) || cleanNote.contains("baiki", true) || cleanNote.contains("bug", true) -> "fix"
            stagedFiles.size == 1 -> "chore"
            else -> "feat"
        }

        val targetDesc = when {
            cleanNote.isNotBlank() -> cleanNote.take(42)
            stagedFiles.size == 1 -> "update ${stagedFiles.first().name}".take(42)
            stagedFiles.isEmpty() -> "update ${repoName.ifBlank { "workspace" }}"
            topExt.isNotBlank() -> "${stagedFiles.size} $topExt files in ${repoName.ifBlank { "repo" }}"
            else -> "${stagedFiles.size} files"
        }

        return when (style) {
            CommitStyle.CONVENTIONAL -> "$prefix: $targetDesc".take(64)
            CommitStyle.SHORT_MS -> when {
                cleanNote.isNotBlank() -> "Kemas kini: ${cleanNote.take(42)}"
                stagedFiles.size == 1 -> "Kemas kini ${stagedFiles.first().name}"
                stagedFiles.isNotEmpty() -> "Muat naik ${stagedFiles.size} fail ($topExt)"
                else -> "Kemas kini ${repoName.ifBlank { "projek" }}"
            }.take(55)
            CommitStyle.SHORT_EN -> when {
                cleanNote.isNotBlank() -> cleanNote.take(48)
                stagedFiles.size == 1 -> "Update ${stagedFiles.first().name}"
                stagedFiles.isNotEmpty() -> "Update ${stagedFiles.size} ${topExt.ifBlank { "project" }} files"
                else -> "Update ${repoName.ifBlank { "repository" }}"
            }.take(48)
        }
    }

    fun buildInApkServerSummary(
        model: LlamaCppModel,
        endpoint: String,
        localPath: String? = null
    ): String {
        val modelLabel = localPath ?: model.ggufFileName
        return "Pelayan terbina dalam APK: $endpoint · Model: $modelLabel (-c ${model.contextWindow})"
    }

    private fun normalizeEndpoint(raw: String): String {
        val trimmed = raw.trim().ifBlank { LlamaServerStatus.DEFAULT_LLAMA_ENDPOINT }
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return withScheme.trimEnd('/')
    }
}
