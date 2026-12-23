package com.example.data.share

import android.content.Context
import android.net.Uri
import com.example.utils.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

class LocalWebShareServer(
    private val context: Context,
    private val packageHelper: SharePackageHelper,
    private val itemsProvider: () -> List<ShareQueueItem>,
    private val onTransferLogged: (WebShareTransferLog) -> Unit
) {
    private var serverSocket: ServerSocket? = null
    private var serverScope: CoroutineScope? = null
    private var acceptJob: Job? = null

    val isRunning: Boolean
        get() = serverSocket != null && serverSocket?.isClosed == false

    fun start(): Result<Pair<Int, List<String>>> = runCatching {
        stop()
        val socket = openBoundSocket()
        serverSocket = socket
        val port = socket.localPort
        val ips = discoverLocalIpv4Addresses()
        val urls = if (ips.isEmpty()) {
            listOf("http://127.0.0.1:$port")
        } else {
            ips.map { "http://$it:$port" }
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        serverScope = scope
        acceptJob = scope.launch {
            while (isActive && !socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                launch { handleClient(client) }
            }
        }
        port to urls
    }

    fun stop() {
        runCatching { acceptJob?.cancel() }
        runCatching { serverSocket?.close() }
        runCatching { serverScope?.cancel() }
        acceptJob = null
        serverSocket = null
        serverScope = null
    }

    private fun openBoundSocket(): ServerSocket {
        for (port in 8080..8099) {
            val attempt = runCatching {
                ServerSocket(port).apply { reuseAddress = true }
            }.getOrNull()
            if (attempt != null) return attempt
        }
        return ServerSocket(0).apply { reuseAddress = true }
    }

    private suspend fun handleClient(client: Socket) {
        client.use { sock ->
            sock.soTimeout = 30_000
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val requestLine = runCatching { reader.readLine() }.getOrNull() ?: return
            // Drain remaining request headers
            while (true) {
                val line = runCatching { reader.readLine() }.getOrNull() ?: break
                if (line.isEmpty()) break
            }

            val parts = requestLine.split(' ')
            if (parts.size < 2 || parts[0].uppercase() != "GET") {
                sendSimpleResponse(sock.getOutputStream(), "405 Method Not Allowed", "text/plain", "Method Not Allowed")
                return
            }

            val rawTarget = parts[1]
            val path = rawTarget.substringBefore('?')
            val query = rawTarget.substringAfter('?', "")
            val clientIp = sock.inetAddress?.hostAddress ?: "peranti"
            val currentItems = itemsProvider()

            when {
                path == "/" || path == "/index.html" -> {
                    val html = buildPortalHtml(currentItems)
                    sendSimpleResponse(sock.getOutputStream(), "200 OK", "text/html; charset=utf-8", html)
                }
                path == "/download-all.zip" -> {
                    if (currentItems.isEmpty()) {
                        sendSimpleResponse(sock.getOutputStream(), "404 Not Found", "text/plain", "Tiada fail.")
                        return
                    }
                    val zip = runCatching {
                        packageHelper.createZipForItems(
                            items = currentItems,
                            zipFileName = "FileZ_ShareMe_Bundle.zip",
                            onProgress = {}
                        )
                    }.getOrNull()
                    if (zip == null || !zip.exists()) {
                        sendSimpleResponse(sock.getOutputStream(), "500 Internal Server Error", "text/plain", "Gagal menjana ZIP.")
                        return
                    }
                    streamLocalFile(sock.getOutputStream(), zip, zip.name, "application/zip")
                    onTransferLogged(WebShareTransferLog(clientIp = clientIp, itemName = zip.name, bytesSent = zip.length()))
                }
                path == "/download" -> {
                    val idx = query.split('&')
                        .firstOrNull { it.startsWith("idx=") }
                        ?.removePrefix("idx=")
                        ?.toIntOrNull()
                    val item = if (idx != null && idx in currentItems.indices) currentItems[idx] else null
                    if (item == null) {
                        sendSimpleResponse(sock.getOutputStream(), "404 Not Found", "text/plain", "Fail tidak ditemui.")
                        return
                    }
                    serveQueueItem(sock.getOutputStream(), item, clientIp)
                }
                else -> {
                    sendSimpleResponse(sock.getOutputStream(), "404 Not Found", "text/plain", "Halaman tidak ditemui.")
                }
            }
        }
    }

    private suspend fun serveQueueItem(out: OutputStream, item: ShareQueueItem, clientIp: String) {
        if (item.isDirectory) {
            val zip = runCatching {
                packageHelper.createZipForItems(
                    items = listOf(item),
                    zipFileName = "${item.name}.zip",
                    onProgress = {}
                )
            }.getOrNull()
            if (zip == null || !zip.exists()) {
                sendSimpleResponse(out, "500 Internal Server Error", "text/plain", "Gagal memampatkan folder.")
                return
            }
            streamLocalFile(out, zip, "${item.name}.zip", "application/zip")
            onTransferLogged(WebShareTransferLog(clientIp = clientIp, itemName = "${item.name}.zip", bytesSent = zip.length()))
        } else if (!item.isSaf) {
            val file = File(item.pathOrUri)
            if (!file.exists() || !file.isFile) {
                sendSimpleResponse(out, "404 Not Found", "text/plain", "Fail tidak wujud.")
                return
            }
            streamLocalFile(out, file, item.name, item.mimeType.ifBlank { "application/octet-stream" })
            onTransferLogged(WebShareTransferLog(clientIp = clientIp, itemName = item.name, bytesSent = file.length()))
        } else {
            val uri = Uri.parse(item.pathOrUri)
            val input = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
            if (input == null) {
                sendSimpleResponse(out, "404 Not Found", "text/plain", "Gagal membuka fail SAF.")
                return
            }
            input.use { stream ->
                val bytesSent = streamInput(out, stream, item.name, item.mimeType.ifBlank { "application/octet-stream" }, item.sizeBytes)
                onTransferLogged(WebShareTransferLog(clientIp = clientIp, itemName = item.name, bytesSent = bytesSent))
            }
        }
    }

    private fun streamLocalFile(out: OutputStream, file: File, downloadName: String, mime: String) {
        file.inputStream().use { input ->
            streamInput(out, input, downloadName, mime, file.length())
        }
    }

    private fun streamInput(
        out: OutputStream,
        input: InputStream,
        downloadName: String,
        mime: String,
        knownLength: Long
    ): Long {
        val safeName = downloadName.replace("\"", "_")
        val headers = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: $mime\r\n")
            if (knownLength > 0L) {
                append("Content-Length: $knownLength\r\n")
            }
            append("Content-Disposition: attachment; filename=\"$safeName\"\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(Charsets.UTF_8))
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        var read: Int
        while (input.read(buffer).also { read = it } != -1) {
            out.write(buffer, 0, read)
            total += read
        }
        out.flush()
        return total
    }

    private fun sendSimpleResponse(out: OutputStream, status: String, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 $status\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun buildPortalHtml(items: List<ShareQueueItem>): String {
        val totalBytes = items.sumOf { it.sizeBytes }
        val rows = items.mapIndexed { index, item ->
            val badge = if (item.isDirectory) "FOLDER (.zip)" else item.category.label.uppercase()
            val sizeText = if (item.isDirectory) "${item.itemCount} item" else FormatUtils.formatBytes(item.sizeBytes)
            """
            <div class="card">
              <div class="meta">
                <div class="title">${escapeHtml(item.name)}</div>
                <div class="sub"><span class="badge">$badge</span> · $sizeText</div>
              </div>
              <a class="btn" href="/download?idx=$index">Muat Turun</a>
            </div>
            """.trimIndent()
        }.joinToString("\n")

        return """
        <!DOCTYPE html>
        <html lang="ms">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1" />
          <title>File Z Manager · WebShare</title>
          <style>
            body { margin:0; font-family: system-ui, -apple-system, sans-serif; background:#0c0f0e; color:#f1f5f4; padding:20px; }
            .wrap { max-width:680px; margin:0 auto; }
            .hero { background:#151b18; border:1px solid #22543d; border-radius:16px; padding:18px; margin-bottom:16px; }
            h1 { margin:0 0 6px; font-size:20px; color:#34d399; }
            p { margin:0; color:#9ca3af; font-size:13px; }
            .all-btn { display:inline-block; margin-top:14px; background:#dc2626; color:#fff; text-decoration:none; padding:10px 16px; border-radius:10px; font-weight:600; font-size:14px; }
            .card { display:flex; align-items:center; justify-content:space-between; gap:12px; background:#141816; border:1px solid #262e2a; border-radius:14px; padding:14px; margin-bottom:10px; }
            .meta { min-width:0; flex:1; }
            .title { font-weight:600; font-size:14px; word-break:break-word; }
            .sub { margin-top:4px; font-size:12px; color:#9ca3af; }
            .badge { background:#1b4332; color:#6ee7b7; padding:2px 6px; border-radius:6px; font-size:11px; font-family:monospace; }
            .btn { background:#1b4332; color:#fff; text-decoration:none; padding:9px 14px; border-radius:10px; font-weight:600; font-size:13px; white-space:nowrap; }
          </style>
        </head>
        <body>
          <div class="wrap">
            <div class="hero">
              <h1>File Z Manager · WebShare</h1>
              <p>${items.size} item dikongsi (${FormatUtils.formatBytes(totalBytes)}) melalui rangkaian Wi-Fi / Hotspot tempatan.</p>
              ${if (items.isNotEmpty()) """<a class="all-btn" href="/download-all.zip">Muat Turun Semua (.zip)</a>""" else ""}
            </div>
            ${if (items.isEmpty()) "<p>Tiada fail dipilih pada peranti penghantar buat masa ini.</p>" else rows}
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    private fun discoverLocalIpv4Addresses(): List<String> {
        val candidates = mutableListOf<Pair<Int, String>>()
        val ifaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull() ?: return emptyList()
        while (ifaces.hasMoreElements()) {
            val iface = ifaces.nextElement()
            if (!iface.isUp || iface.isLoopback) continue
            val name = iface.name.lowercase()
            val priority = when {
                name.startsWith("wlan") -> 0
                name.startsWith("ap") || name.startsWith("swlan") -> 1
                name.startsWith("eth") -> 2
                else -> 3
            }
            val addrs = iface.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val host = addr.hostAddress ?: continue
                    candidates.add(priority to host)
                }
            }
        }
        return candidates.sortedBy { it.first }.map { it.second }.distinct()
    }
}
