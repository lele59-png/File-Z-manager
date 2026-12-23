package com.example.data.ai

import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import dev.ffmpegkit.llama.LlamaModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Locale

data class InApkLlamaState(
    val isServerRunning: Boolean = false,
    val boundPort: Int = 8080,
    val endpointUrl: String = "http://127.0.0.1:8080",
    val isNativeAvailable: Boolean = true,
    val nativeSystemInfo: String = "",
    val isLoadingModel: Boolean = false,
    val loadedModelName: String = "",
    val loadedModelPath: String = "",
    val preferredModelPath: String = "",
    val contextSize: Int = 2048,
    val threads: Int = 4,
    val lastTokensPerSec: Float = 0f,
    val isIdleAutoSleepEnabled: Boolean = true,
    val idleTimeoutSeconds: Int = 90,
    val autoSleepCount: Int = 0,
    val lastAutoSleepMessage: String? = null,
    val lastError: String? = null
)

class LocalLlamaServer(
    private val onStateChanged: ((InApkLlamaState) -> Unit)? = null
) {

    private val inferenceMutex = Mutex()
    private val idleScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var idleSleepJob: Job? = null

    private var serverSocket: ServerSocket? = null
    private var serverScope: CoroutineScope? = null
    private var acceptJob: Job? = null
    private var activeModel: LlamaModel? = null

    @Volatile
    var currentState: InApkLlamaState = InApkLlamaState()
        private set

    private fun updateState(transform: (InApkLlamaState) -> InApkLlamaState): InApkLlamaState {
        val next = transform(currentState)
        currentState = next
        onStateChanged?.invoke(next)
        return next
    }

    fun initializeCapabilityInfo() {
        val (nativeOk, sysInfo) = queryNativeSystemInfo()
        updateState {
            it.copy(
                isNativeAvailable = nativeOk,
                nativeSystemInfo = sysInfo
            )
        }
    }

    fun setPreferredModelPath(path: String) {
        updateState { it.copy(preferredModelPath = path) }
    }

    fun configureIdleAutoSleep(enabled: Boolean, timeoutSeconds: Int) {
        val cleanSec = timeoutSeconds.coerceIn(1, 3600)
        updateState {
            it.copy(
                isIdleAutoSleepEnabled = enabled,
                idleTimeoutSeconds = cleanSec
            )
        }
        if (enabled && currentState.isServerRunning) {
            scheduleIdleSleep(cleanSec * 1000L)
        } else if (!enabled) {
            idleSleepJob?.cancel()
            idleSleepJob = null
        }
    }

    fun scheduleIdleSleep(customDelayMs: Long? = null) {
        idleSleepJob?.cancel()
        val state = currentState
        if (!state.isIdleAutoSleepEnabled || !state.isServerRunning) return
        val delayMs = customDelayMs ?: (state.idleTimeoutSeconds * 1000L)
        idleSleepJob = idleScope.launch {
            delay(delayMs.coerceAtLeast(50L))
            if (!currentState.isIdleAutoSleepEnabled || !currentState.isServerRunning) return@launch
            if (inferenceMutex.isLocked) {
                scheduleIdleSleep(delayMs)
                return@launch
            }
            idleSleepJob = null
            performSleep("Pelayan tempatan dimatikan automatik selepas terbiar untuk menjimatkan RAM.")
        }
    }

    suspend fun sleepForRamSavings(reason: String) {
        idleSleepJob?.cancel()
        idleSleepJob = null
        performSleep(reason)
    }

    private suspend fun performSleep(reason: String) {
        unloadModelInternal(clearSleepMessage = false)
        stopHttpServerInternal()
        updateState {
            it.copy(
                isServerRunning = false,
                isLoadingModel = false,
                loadedModelName = "",
                loadedModelPath = "",
                lastTokensPerSec = 0f,
                autoSleepCount = it.autoSleepCount + 1,
                lastAutoSleepMessage = reason
            )
        }
    }

    fun queryNativeSystemInfo(): Pair<Boolean, String> {
        return try {
            val info = Llama.getSystemInfo()
            true to info
        } catch (err: UnsatisfiedLinkError) {
            false to "Perpustakaan natif arm64-v8a tidak tersedia pada seni bina CPU ini (${err.message ?: "UnsatisfiedLinkError"})."
        } catch (err: Throwable) {
            false to (err.localizedMessage ?: "Ralat memeriksa natif llama.cpp")
        }
    }

    fun startHttpServer(preferredPort: Int = 8080): Result<InApkLlamaState> = runCatching {
        if (serverSocket != null && serverSocket?.isClosed == false) {
            scheduleIdleSleep()
            return@runCatching currentState
        }
        val socket = openLoopbackSocket(preferredPort)
        serverSocket = socket
        val port = socket.localPort
        val endpoint = "http://127.0.0.1:$port"
        val (nativeOk, sysInfo) = queryNativeSystemInfo()

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        serverScope = scope
        acceptJob = scope.launch {
            while (isActive && !socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                launch { handleClient(client) }
            }
        }

        val st = updateState {
            it.copy(
                isServerRunning = true,
                boundPort = port,
                endpointUrl = endpoint,
                isNativeAvailable = nativeOk,
                nativeSystemInfo = sysInfo,
                lastAutoSleepMessage = null,
                lastError = null
            )
        }
        scheduleIdleSleep()
        st
    }

    fun stopHttpServer() {
        idleSleepJob?.cancel()
        idleSleepJob = null
        stopHttpServerInternal()
        updateState { it.copy(isServerRunning = false) }
    }

    private fun stopHttpServerInternal() {
        runCatching { acceptJob?.cancel() }
        runCatching { serverSocket?.close() }
        runCatching { serverScope?.cancel() }
        acceptJob = null
        serverSocket = null
        serverScope = null
    }

    suspend fun loadModelFile(
        ggufFile: File,
        contextSize: Int = currentState.contextSize,
        threads: Int = currentState.threads,
        temperature: Float = 0.25f
    ): Result<InApkLlamaState> = withContext(Dispatchers.IO) {
        if (!ggufFile.exists() || !ggufFile.isFile) {
            val msg = "Fail model GGUF tidak ditemui: ${ggufFile.absolutePath}"
            updateState { it.copy(isLoadingModel = false, lastError = msg) }
            return@withContext Result.failure(IllegalStateException(msg))
        }

        idleSleepJob?.cancel()
        updateState {
            it.copy(
                isLoadingModel = true,
                preferredModelPath = ggufFile.absolutePath,
                lastAutoSleepMessage = null,
                lastError = null
            )
        }

        runCatching {
            inferenceMutex.withLock {
                activeModel?.let { prev ->
                    runCatching { Llama.releaseModel(prev) }
                    activeModel = null
                }
                val config = LlamaConfig(
                    contextSize = contextSize.coerceIn(512, 8192),
                    threads = threads.coerceIn(1, 8),
                    gpuLayers = 0,
                    temperature = temperature
                )
                val loaded = Llama.loadModel(ggufFile.absolutePath, config)
                activeModel = loaded
            }
            val (nativeOk, sysInfo) = queryNativeSystemInfo()
            val st = updateState {
                it.copy(
                    isNativeAvailable = nativeOk,
                    nativeSystemInfo = sysInfo,
                    isLoadingModel = false,
                    loadedModelName = ggufFile.name,
                    loadedModelPath = ggufFile.absolutePath,
                    preferredModelPath = ggufFile.absolutePath,
                    contextSize = contextSize,
                    threads = threads,
                    lastAutoSleepMessage = null,
                    lastError = null
                )
            }
            scheduleIdleSleep()
            st
        }.onFailure { err ->
            val msg = when (err) {
                is UnsatisfiedLinkError -> "Peranti/persekitaran ini bukan ARM64 atau gagal memuat libllama.so."
                else -> err.localizedMessage ?: "Gagal memuat model ${ggufFile.name}"
            }
            updateState {
                it.copy(
                    isLoadingModel = false,
                    loadedModelName = "",
                    loadedModelPath = "",
                    lastError = msg
                )
            }
            scheduleIdleSleep()
        }
    }

    suspend fun ensureRunningAndLoaded(
        preferredGgufPath: String? = null,
        preferredPort: Int = 8080
    ): Result<InApkLlamaState> = withContext(Dispatchers.IO) {
        if (!currentState.isServerRunning) {
            val started = startHttpServer(preferredPort)
            if (started.isFailure) return@withContext started
        } else {
            scheduleIdleSleep()
        }

        val targetPath = preferredGgufPath?.takeIf { it.isNotBlank() }
            ?: currentState.preferredModelPath.takeIf { it.isNotBlank() }

        if (activeModel == null && !targetPath.isNullOrBlank()) {
            val file = File(targetPath)
            if (file.exists() && file.isFile && currentState.isNativeAvailable) {
                return@withContext loadModelFile(
                    ggufFile = file,
                    contextSize = currentState.contextSize,
                    threads = currentState.threads
                )
            }
        }
        Result.success(currentState)
    }

    suspend fun unloadModel() {
        unloadModelInternal(clearSleepMessage = true)
    }

    private suspend fun unloadModelInternal(clearSleepMessage: Boolean) = withContext(Dispatchers.IO) {
        inferenceMutex.withLock {
            activeModel?.let { model ->
                runCatching { Llama.releaseModel(model) }
                activeModel = null
            }
        }
        updateState {
            it.copy(
                loadedModelName = "",
                loadedModelPath = "",
                lastTokensPerSec = 0f,
                lastAutoSleepMessage = if (clearSleepMessage) null else it.lastAutoSleepMessage
            )
        }
    }

    suspend fun shutdown() {
        idleSleepJob?.cancel()
        idleSleepJob = null
        unloadModelInternal(clearSleepMessage = true)
        stopHttpServerInternal()
        updateState { it.copy(isServerRunning = false) }
    }

    fun destroy() {
        idleSleepJob?.cancel()
        stopHttpServerInternal()
        idleScope.launch {
            unloadModelInternal(clearSleepMessage = true)
            idleScope.cancel()
        }
    }

    private fun openLoopbackSocket(preferredPort: Int): ServerSocket {
        val loopback = InetAddress.getByName("127.0.0.1")
        for (port in preferredPort..(preferredPort + 15)) {
            val attempt = runCatching {
                ServerSocket(port, 50, loopback).apply { reuseAddress = true }
            }.getOrNull()
            if (attempt != null) return attempt
        }
        return ServerSocket(0, 50, loopback).apply { reuseAddress = true }
    }

    private suspend fun handleClient(socket: Socket) {
        socket.use { sock ->
            sock.soTimeout = 120_000
            val input = sock.getInputStream()
            val output = sock.getOutputStream()
            val headerBytes = readHttpHeader(input) ?: return
            val headerText = headerBytes.toString(Charsets.ISO_8859_1)
            val lines = headerText.split("\r\n")
            val requestLine = lines.firstOrNull().orEmpty()
            val parts = requestLine.split(' ')
            if (parts.size < 2) {
                writeJsonResponse(output, "400 Bad Request", """{"error":"Permintaan HTTP tidak sah"}""")
                return
            }
            val method = parts[0].uppercase(Locale.US)
            val path = parts[1].substringBefore('?')

            val contentLength = lines.drop(1)
                .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                ?.substringAfter(':')
                ?.trim()
                ?.toIntOrNull()
                ?.coerceIn(0, 4 * 1024 * 1024) ?: 0

            val bodyText = if (contentLength > 0) {
                val buf = ByteArray(contentLength)
                var readTotal = 0
                while (readTotal < contentLength) {
                    val r = input.read(buf, readTotal, contentLength - readTotal)
                    if (r <= 0) break
                    readTotal += r
                }
                String(buf, 0, readTotal, Charsets.UTF_8)
            } else ""

            when {
                method == "GET" && path == "/health" -> {
                    val st = currentState
                    val payload = JSONObject().apply {
                        put("status", if (activeModel != null) "ok" else "no_model_loaded")
                        put("in_apk", true)
                        put("native_available", st.isNativeAvailable)
                        put("model_loaded", activeModel != null)
                        put("model_name", st.loadedModelName)
                        put("auto_sleep", st.isIdleAutoSleepEnabled)
                        put("endpoint", st.endpointUrl)
                    }
                    writeJsonResponse(output, "200 OK", payload.toString())
                }

                method == "GET" && path == "/v1/models" -> {
                    scheduleIdleSleep()
                    val st = currentState
                    val data = JSONArray()
                    if (activeModel != null && st.loadedModelName.isNotBlank()) {
                        data.put(JSONObject().apply {
                            put("id", st.loadedModelName)
                            put("object", "model")
                            put("owned_by", "llama.cpp-in-apk")
                        })
                    }
                    val payload = JSONObject().apply {
                        put("object", "list")
                        put("data", data)
                    }
                    writeJsonResponse(output, "200 OK", payload.toString())
                }

                method == "POST" && path == "/v1/chat/completions" -> {
                    handleChatCompletionRequest(output, bodyText)
                }

                else -> {
                    writeJsonResponse(output, "404 Not Found", """{"error":"Laluan tidak ditemui: $path"}""")
                }
            }
        }
    }

    private suspend fun handleChatCompletionRequest(output: OutputStream, bodyText: String) {
        idleSleepJob?.cancel()
        val model = activeModel
        if (model == null) {
            scheduleIdleSleep()
            val errJson = JSONObject().put(
                "error",
                JSONObject().put("message", "Tiada fail model .gguf dimuatkan dalam pelayan APK. Pilih atau muat turun fail .gguf di tab Model.")
            )
            writeJsonResponse(output, "503 Service Unavailable", errJson.toString())
            return
        }

        val reqJson = runCatching { JSONObject(bodyText) }.getOrNull()
        if (reqJson == null) {
            scheduleIdleSleep()
            writeJsonResponse(output, "400 Bad Request", """{"error":{"message":"JSON tidak sah"}}""")
            return
        }

        val maxTokens = reqJson.optInt("max_tokens", 320).coerceIn(16, 2048)
        val msgArray = reqJson.optJSONArray("messages") ?: JSONArray()

        var systemPrompt = "Anda ialah pembantu pengekodan Ai zer0 berasaskan llama.cpp tempatan."
        val conversation = StringBuilder()
        for (i in 0 until msgArray.length()) {
            val item = msgArray.optJSONObject(i) ?: continue
            val role = item.optString("role", "user")
            val content = item.optString("content", "")
            when (role) {
                "system" -> systemPrompt = content
                "assistant" -> conversation.append("Assistant: ").append(content).append("\n")
                else -> conversation.append("User: ").append(content).append("\n")
            }
        }
        val prompt = conversation.toString().trim().ifBlank { "Hello" }

        val result = runCatching {
            inferenceMutex.withLock {
                Llama.complete(
                    model = model,
                    prompt = prompt,
                    systemPrompt = systemPrompt,
                    maxTokens = maxTokens
                )
            }
        }

        scheduleIdleSleep()

        result.onSuccess { llamaRes ->
            updateState {
                it.copy(
                    lastTokensPerSec = llamaRes.tokensPerSecond,
                    lastError = null
                )
            }
            val responseJson = JSONObject().apply {
                put("id", "chatcmpl-inapk-${System.currentTimeMillis()}")
                put("object", "chat.completion")
                put("created", System.currentTimeMillis() / 1000L)
                put("model", currentState.loadedModelName.ifBlank { "llama.cpp-in-apk" })
                put("choices", JSONArray().apply {
                    put(JSONObject().apply {
                        put("index", 0)
                        put("message", JSONObject().apply {
                            put("role", "assistant")
                            put("content", llamaRes.text.trim())
                        })
                        put("finish_reason", "stop")
                    })
                })
                put("usage", JSONObject().apply {
                    put("completion_tokens", llamaRes.tokensGenerated)
                    put("tokens_per_second", llamaRes.tokensPerSecond.toDouble())
                    put("generate_time_ms", llamaRes.generateTimeMs)
                })
            }
            writeJsonResponse(output, "200 OK", responseJson.toString())
        }.onFailure { err ->
            val errJson = JSONObject().put(
                "error",
                JSONObject().put("message", err.localizedMessage ?: "Ralat inferens llama.cpp dalam APK")
            )
            writeJsonResponse(output, "500 Internal Server Error", errJson.toString())
        }
    }

    private fun readHttpHeader(input: InputStream): ByteArray? {
        val baos = ByteArrayOutputStream()
        var matched = 0
        while (baos.size() < 32 * 1024) {
            val b = input.read()
            if (b == -1) break
            baos.write(b)
            matched = when {
                (matched == 0 || matched == 2) && b == '\r'.code -> matched + 1
                (matched == 1 || matched == 3) && b == '\n'.code -> matched + 1
                b == '\r'.code -> 1
                else -> 0
            }
            if (matched == 4) return baos.toByteArray()
        }
        return if (baos.size() > 0) baos.toByteArray() else null
    }

    private fun writeJsonResponse(output: OutputStream, status: String, jsonBody: String) {
        val bodyBytes = jsonBody.toByteArray(Charsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 ").append(status).append("\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ").append(bodyBytes.size).append("\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }
        output.write(headers.toByteArray(Charsets.ISO_8859_1))
        output.write(bodyBytes)
        output.flush()
    }
}
