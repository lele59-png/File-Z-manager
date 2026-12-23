package com.example.data.termux

import android.content.Context
import com.example.data.ai.LlamaCppEngine
import com.example.data.ai.LlamaServerStatus
import com.example.data.files.StagedFile
import com.example.data.simulator.CodeSimulatorEngine
import com.example.data.simulator.SimLanguage
import com.example.data.simulator.SimRunResult
import com.example.utils.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TermuxLineStyle {
    BANNER,
    PROMPT,
    STDOUT,
    STDERR,
    SYSTEM,
    CYAN
}

data class TermuxOutputLine(
    val id: String,
    val text: String,
    val style: TermuxLineStyle = TermuxLineStyle.STDOUT
)

enum class TermuxWorkspaceMode(val label: String) {
    SPLIT("Terminal + Kod"),
    TERMINAL("Terminal Penuh"),
    CODE_OUTPUT("Editor & Hasil")
}

data class TermuxFileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

data class TermuxUiState(
    val sessionIndex: Int = 1,
    val currentDirPath: String = "",
    val promptPathLabel: String = "~",
    val commandInput: String = "",
    val commandHistory: List<String> = emptyList(),
    val ctrlActive: Boolean = false,
    val altActive: Boolean = false,
    val lines: List<TermuxOutputLine> = emptyList(),
    val installedPackages: Set<String> = setOf("bash", "coreutils", "git", "python", "nodejs"),
    val workspaceFiles: List<TermuxFileItem> = emptyList(),
    val activeFileName: String = "main.py",
    val activeFilePath: String = "",
    val activeLanguage: SimLanguage = SimLanguage.PYTHON,
    val editorCode: String = "",
    val liveRunResult: SimRunResult? = null,
    val liveWebConsoleLogs: List<String> = emptyList(),
    val mode: TermuxWorkspaceMode = TermuxWorkspaceMode.SPLIT,
    val isRunningCommand: Boolean = false
)

class TermuxEngine(
    private val context: Context,
    private val llamaCppEngine: LlamaCppEngine
) {
    private val homeDir: File = File(context.filesDir, "termux_home").apply {
        if (!exists()) mkdirs()
    }

    private var lineCounter = 0L

    private fun nextId(): String = "tx_${++lineCounter}"

    fun getHomeDir(): File = homeDir

    fun ensureStarterWorkspace() {
        val starterFiles = mapOf(
            "main.py" to """
                app = "Termux x File Z"
                def kira_kuasa(n):
                    print(f"Menjalankan {app} · langkah {n}")

                if __name__ == "__main__":
                    for i in range(3):
                        kira_kuasa(i)
                    print("Siap! Edit kod ini dan tekan Run.")
            """.trimIndent(),
            "index.html" to """
                <!DOCTYPE html>
                <html lang="ms">
                <head>
                  <meta charset="utf-8"/>
                  <title>Termux Live HTML</title>
                  <style>
                    body { background:#000000; color:#e5e7eb; font-family:monospace; padding:18px; }
                    .box { border:1px solid #22c55e; border-radius:10px; padding:14px; background:#090d0a; }
                    button { background:#22c55e; color:#000; border:0; padding:8px 14px; border-radius:6px; font-weight:bold; }
                  </style>
                </head>
                <body>
                  <div class="box">
                    <h3>Termux Live Preview</h3>
                    <p id="status">Sedia di persekitaran Termux.</p>
                    <button onclick="runDemo()">Uji JS</button>
                  </div>
                  <script>
                    function runDemo() {
                      document.getElementById('status').textContent = 'Output langsung HTML/JS berfungsi!';
                      console.log('Butang Termux HTML diklik.');
                    }
                  </script>
                </body>
                </html>
            """.trimIndent(),
            "app.js" to """
                const env = "Termux Node.js Sandbox";
                const tools = ["bash", "git", "llama.cpp", "node"];
                console.log("Aktif: " + env);
                console.log("Alat: " + tools.join(", "));
            """.trimIndent(),
            "Main.kt" to """
                fun main() {
                    val nama = "Termux Kotlin"
                    println("Hello daripada " + nama)
                    println("Kod sedia untuk GitHub Push!")
                }
            """.trimIndent(),
            "README.md" to """
                # Ruang Kerja Termux (File Z Manager)

                Gunakan arahan seperti `ls`, `cat main.py`, `python3 main.py`, `node app.js`, `code index.html`.
                Untuk llama.cpp: lihat tab Ai zer0 atau taip `llama-server --status`.
            """.trimIndent()
        )
        if (homeDir.listFiles().isNullOrEmpty()) {
            starterFiles.forEach { (name, content) ->
                runCatching { File(homeDir, name).writeText(content) }
            }
        }
    }

    fun initialBannerLines(): List<TermuxOutputLine> = listOf(
        TermuxOutputLine(nextId(), "Welcome to Termux!", TermuxLineStyle.BANNER),
        TermuxOutputLine(nextId(), "", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), "Docs:       https://termux.dev/docs", TermuxLineStyle.CYAN),
        TermuxOutputLine(nextId(), "Community:  https://termux.dev/community", TermuxLineStyle.CYAN),
        TermuxOutputLine(nextId(), "", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), "Working with packages:", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), " - Search:  pkg search <query>", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), " - Install: pkg install <package>", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), " - Coding:  code <fail> | python3 <fail> | node <fail>", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), "", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), "Taip 'help' untuk semua arahan atau edit kod di panel sebelah.", TermuxLineStyle.SYSTEM)
    )

    fun formatPromptPath(dir: File): String {
        val homePath = homeDir.absolutePath
        val abs = dir.absolutePath
        return when {
            abs == homePath -> "~"
            abs.startsWith("$homePath/") -> "~/" + abs.removePrefix("$homePath/")
            abs == "/storage/emulated/0" -> "~/storage/shared"
            abs.startsWith("/storage/emulated/0/") -> "~/storage/" + abs.removePrefix("/storage/emulated/0/")
            else -> dir.name.ifBlank { "/" }
        }
    }

    suspend fun listWorkspaceFiles(dir: File): List<TermuxFileItem> = withContext(Dispatchers.IO) {
        val children = runCatching { dir.listFiles() }.getOrNull().orEmpty()
        children.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase(Locale.US) })
            .map {
                TermuxFileItem(
                    name = it.name,
                    path = it.absolutePath,
                    isDirectory = it.isDirectory,
                    sizeBytes = if (it.isDirectory) 0L else it.length()
                )
            }
    }

    suspend fun readFileForEditor(file: File): Pair<SimLanguage, String> = withContext(Dispatchers.IO) {
        val lang = SimLanguage.fromFileName(file.name) ?: SimLanguage.PYTHON
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
        lang to text
    }

    suspend fun saveEditorCode(filePath: String, content: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val target = File(filePath)
            target.parentFile?.mkdirs()
            target.writeText(content, Charsets.UTF_8)
            target
        }
    }

    suspend fun executeCommand(
        rawCommand: String,
        currentState: TermuxUiState,
        llamaEndpoint: String,
        stagedFiles: List<StagedFile>
    ): CommandOutcome = withContext(Dispatchers.IO) {
        val cmdLine = rawCommand.trim()
        val currentDir = File(currentState.currentDirPath.ifBlank { homeDir.absolutePath })
        val promptPrefix = "${currentState.promptPathLabel} \$ $cmdLine"
        val outLines = mutableListOf(
            TermuxOutputLine(nextId(), promptPrefix, TermuxLineStyle.PROMPT)
        )

        if (cmdLine.isEmpty()) {
            return@withContext CommandOutcome(appendedLines = outLines)
        }

        val tokens = tokenizeArgs(cmdLine)
        val cmd = tokens.firstOrNull()?.lowercase(Locale.US).orEmpty()
        val args = tokens.drop(1)

        var nextDir = currentDir
        var clearScreen = false
        var installed = currentState.installedPackages
        var openEditorFile: File? = null
        var runResult: SimRunResult? = null
        var switchMode: TermuxWorkspaceMode? = null

        when (cmd) {
            "clear", "cls" -> {
                clearScreen = true
                outLines.clear()
            }

            "help", "?" -> {
                listOf(
                    "Arahan Termux yang disokong:",
                    "  ls [-la] [dir]       Senarai fail & folder",
                    "  cd <dir>             Tukar direktori (~, .., /sdcard)",
                    "  pwd                  Papar laluan semasa",
                    "  mkdir <nama>         Cipta folder baharu",
                    "  touch <fail>         Cipta fail kosong",
                    "  cat <fail>           Papar isi kandungan fail",
                    "  rm <nama>            Padam fail atau folder",
                    "  code <fail>          Buka fail dalam Editor Kod & Hasil",
                    "  python3 <fail>       Jalankan & lihat hasil Python",
                    "  node <fail>          Jalankan skrip JavaScript (Node)",
                    "  kotlinc <fail>       Jalankan / semak kod Kotlin",
                    "  javac <fail>         Jalankan / semak kod Java",
                    "  rustc <fail>         Jalankan / semak kod Rust",
                    "  pkg install <nama>   Pasang pakej (cth: llama.cpp, clang)",
                    "  llama-server         Semak status pelayan 127.0.0.1:8080",
                    "  git status           Semak fail staged GitHub Push",
                    "  uname -a | date      Info persekitaran Linux/ARM64"
                ).forEach { outLines += TermuxOutputLine(nextId(), it, TermuxLineStyle.STDOUT) }
            }

            "pwd" -> {
                outLines += TermuxOutputLine(nextId(), currentDir.absolutePath, TermuxLineStyle.STDOUT)
            }

            "whoami" -> {
                outLines += TermuxOutputLine(nextId(), "u0_a241", TermuxLineStyle.STDOUT)
            }

            "uname" -> {
                outLines += TermuxOutputLine(
                    nextId(),
                    "Linux localhost 6.1.75-android14-termux aarch64 Android",
                    TermuxLineStyle.STDOUT
                )
            }

            "date" -> {
                val now = SimpleDateFormat("EEE MMM dd HH:mm:ss zzz yyyy", Locale.US).format(Date())
                outLines += TermuxOutputLine(nextId(), now, TermuxLineStyle.STDOUT)
            }

            "echo" -> {
                outLines += TermuxOutputLine(nextId(), args.joinToString(" "), TermuxLineStyle.STDOUT)
            }

            "ls", "ll" -> {
                val showDetails = cmd == "ll" || args.any { it.contains("l") }
                val targetArg = args.firstOrNull { !it.startsWith("-") }
                val dir = if (targetArg != null) resolvePath(currentDir, targetArg) else currentDir
                if (!dir.exists()) {
                    outLines += TermuxOutputLine(nextId(), "ls: cannot access '$targetArg': No such file or directory", TermuxLineStyle.STDERR)
                } else if (dir.isFile) {
                    outLines += TermuxOutputLine(nextId(), dir.name, TermuxLineStyle.STDOUT)
                } else {
                    val items = dir.listFiles().orEmpty().sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name })
                    if (items.isEmpty()) {
                        outLines += TermuxOutputLine(nextId(), "(direktori kosong)", TermuxLineStyle.SYSTEM)
                    } else if (showDetails) {
                        items.forEach { f ->
                            val perm = if (f.isDirectory) "drwxr-xr-x" else "-rw-r--r--"
                            val size = FormatUtils.formatBytes(f.length()).padStart(8)
                            val label = if (f.isDirectory) "${f.name}/" else f.name
                            val style = if (f.isDirectory) TermuxLineStyle.CYAN else TermuxLineStyle.STDOUT
                            outLines += TermuxOutputLine(nextId(), "$perm  $size  $label", style)
                        }
                    } else {
                        val row = items.joinToString("   ") { if (it.isDirectory) "${it.name}/" else it.name }
                        outLines += TermuxOutputLine(nextId(), row, TermuxLineStyle.CYAN)
                    }
                }
            }

            "cd" -> {
                val target = args.firstOrNull() ?: "~"
                val dest = resolvePath(currentDir, target)
                if (!dest.exists() || !dest.isDirectory) {
                    outLines += TermuxOutputLine(nextId(), "bash: cd: $target: No such file or directory", TermuxLineStyle.STDERR)
                } else if (!dest.canRead()) {
                    outLines += TermuxOutputLine(nextId(), "bash: cd: $target: Permission denied (berikan akses storan di tab Fail)", TermuxLineStyle.STDERR)
                } else {
                    nextDir = dest
                }
            }

            "mkdir" -> {
                val name = args.firstOrNull()
                if (name.isNullOrBlank()) {
                    outLines += TermuxOutputLine(nextId(), "mkdir: missing operand", TermuxLineStyle.STDERR)
                } else {
                    val dir = resolvePath(currentDir, name)
                    if (dir.mkdirs() || dir.exists()) {
                        outLines += TermuxOutputLine(nextId(), "Direktori dicipta: ${dir.name}/", TermuxLineStyle.SYSTEM)
                    } else {
                        outLines += TermuxOutputLine(nextId(), "mkdir: gagal mencipta '$name'", TermuxLineStyle.STDERR)
                    }
                }
            }

            "touch" -> {
                val name = args.firstOrNull()
                if (name.isNullOrBlank()) {
                    outLines += TermuxOutputLine(nextId(), "touch: missing file operand", TermuxLineStyle.STDERR)
                } else {
                    val file = resolvePath(currentDir, name)
                    runCatching {
                        file.parentFile?.mkdirs()
                        if (!file.exists()) file.createNewFile()
                        outLines += TermuxOutputLine(nextId(), "Fail sedia: ${file.name}", TermuxLineStyle.SYSTEM)
                    }.onFailure {
                        outLines += TermuxOutputLine(nextId(), "touch: ${it.localizedMessage}", TermuxLineStyle.STDERR)
                    }
                }
            }

            "cat" -> {
                val name = args.firstOrNull()
                if (name.isNullOrBlank()) {
                    outLines += TermuxOutputLine(nextId(), "cat: missing file operand", TermuxLineStyle.STDERR)
                } else {
                    val file = resolvePath(currentDir, name)
                    if (!file.exists() || !file.isFile) {
                        outLines += TermuxOutputLine(nextId(), "cat: $name: No such file", TermuxLineStyle.STDERR)
                    } else {
                        val content = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
                        content.lines().take(120).forEach { line ->
                            outLines += TermuxOutputLine(nextId(), line, TermuxLineStyle.STDOUT)
                        }
                    }
                }
            }

            "rm" -> {
                val targetArg = args.lastOrNull { !it.startsWith("-") }
                if (targetArg.isNullOrBlank()) {
                    outLines += TermuxOutputLine(nextId(), "rm: missing operand", TermuxLineStyle.STDERR)
                } else {
                    val target = resolvePath(currentDir, targetArg)
                    if (!target.exists()) {
                        outLines += TermuxOutputLine(nextId(), "rm: cannot remove '$targetArg': No such file or directory", TermuxLineStyle.STDERR)
                    } else {
                        val deleted = if (target.isDirectory) target.deleteRecursively() else target.delete()
                        if (deleted) {
                            outLines += TermuxOutputLine(nextId(), "Dipadam: ${target.name}", TermuxLineStyle.SYSTEM)
                        } else {
                            outLines += TermuxOutputLine(nextId(), "rm: gagal memadam '${target.name}'", TermuxLineStyle.STDERR)
                        }
                    }
                }
            }

            "code", "nano", "vim", "edit" -> {
                val name = args.firstOrNull() ?: currentState.activeFileName
                val file = resolvePath(currentDir, name)
                if (!file.exists()) {
                    runCatching {
                        file.parentFile?.mkdirs()
                        val lang = SimLanguage.fromFileName(file.name) ?: SimLanguage.PYTHON
                        file.writeText(CodeSimulatorEngine.sampleCode(lang))
                    }
                }
                openEditorFile = file
                switchMode = TermuxWorkspaceMode.SPLIT
                outLines += TermuxOutputLine(nextId(), "Membuka '${file.name}' dalam Editor Kod & Hasil...", TermuxLineStyle.CYAN)
            }

            "python", "python3", "node", "kotlinc", "kotlin", "javac", "java", "rustc", "run" -> {
                val fileArg = args.firstOrNull { !it.startsWith("-") }
                val targetFile = if (fileArg != null) resolvePath(currentDir, fileArg) else File(currentState.activeFilePath)
                if (!targetFile.exists() || !targetFile.isFile) {
                    outLines += TermuxOutputLine(nextId(), "$cmd: fail '${fileArg ?: currentState.activeFileName}' tidak ditemui", TermuxLineStyle.STDERR)
                } else {
                    val codeText = runCatching { targetFile.readText(Charsets.UTF_8) }.getOrDefault("")
                    val lang = SimLanguage.fromFileName(targetFile.name) ?: when (cmd) {
                        "python", "python3" -> SimLanguage.PYTHON
                        "node" -> SimLanguage.JAVASCRIPT
                        "kotlinc", "kotlin" -> SimLanguage.KOTLIN
                        "javac", "java" -> SimLanguage.JAVA
                        "rustc" -> SimLanguage.RUST
                        else -> currentState.activeLanguage
                    }
                    val result = CodeSimulatorEngine.simulateSingleCode(lang, targetFile.name, codeText)
                    runResult = result
                    openEditorFile = targetFile
                    result.stdout.forEach { line ->
                        val st = when {
                            line.isError -> TermuxLineStyle.STDERR
                            line.isSystem -> TermuxLineStyle.SYSTEM
                            else -> TermuxLineStyle.STDOUT
                        }
                        outLines += TermuxOutputLine(nextId(), line.text, st)
                    }
                    result.diagnostics.forEach { d ->
                        val prefix = if (d.line != null) "[baris ${d.line}] " else ""
                        outLines += TermuxOutputLine(
                            nextId(),
                            "$prefix${d.severity.name}: ${d.message}",
                            if (d.severity.name == "ERROR") TermuxLineStyle.STDERR else TermuxLineStyle.CYAN
                        )
                    }
                }
            }

            "pkg", "apt" -> {
                val sub = args.getOrNull(0)?.lowercase(Locale.US).orEmpty()
                val pkgName = args.getOrNull(1)?.lowercase(Locale.US).orEmpty()
                when (sub) {
                    "update", "upgrade" -> {
                        outLines += TermuxOutputLine(nextId(), "Hit:1 https://packages-cf.termux.dev/apt/termux-main stable InRelease", TermuxLineStyle.CYAN)
                        outLines += TermuxOutputLine(nextId(), "All packages are up to date.", TermuxLineStyle.SYSTEM)
                    }
                    "list-installed" -> {
                        installed.sorted().forEach {
                            outLines += TermuxOutputLine(nextId(), "$it/stable,now [installed]", TermuxLineStyle.STDOUT)
                        }
                    }
                    "search" -> {
                        val available = listOf("llama.cpp", "clang", "cmake", "python", "nodejs", "openjdk-17", "rust", "kotlin", "git", "curl", "wget")
                        available.filter { pkgName.isBlank() || it.contains(pkgName, true) }.forEach {
                            outLines += TermuxOutputLine(nextId(), "$it/stable  Terminal package for Termux", TermuxLineStyle.CYAN)
                        }
                    }
                    "install" -> {
                        if (pkgName.isBlank()) {
                            outLines += TermuxOutputLine(nextId(), "Usage: pkg install <package>", TermuxLineStyle.STDERR)
                        } else {
                            installed = installed + pkgName
                            outLines += TermuxOutputLine(nextId(), "Selecting previously unselected package $pkgName.", TermuxLineStyle.STDOUT)
                            outLines += TermuxOutputLine(nextId(), "Unpacking $pkgName ... Setting up $pkgName (100%)", TermuxLineStyle.SYSTEM)
                        }
                    }
                    else -> {
                        outLines += TermuxOutputLine(nextId(), "Usage: pkg [update|upgrade|search|install|list-installed]", TermuxLineStyle.STDOUT)
                    }
                }
            }

            "llama-server", "llama-cli" -> {
                val health = llamaCppEngine.checkServerHealth(llamaEndpoint)
                if (health.isOnline) {
                    outLines += TermuxOutputLine(nextId(), "llama-server AKTIF di ${health.endpoint}", TermuxLineStyle.SYSTEM)
                    outLines += TermuxOutputLine(nextId(), "Model dimuat: ${health.loadedModelId} (${health.latencyMs}ms)", TermuxLineStyle.CYAN)
                } else {
                    outLines += TermuxOutputLine(nextId(), health.statusDetail, TermuxLineStyle.STDERR)
                    outLines += TermuxOutputLine(
                        nextId(),
                        "Salin arahan ini dalam Termux sebenar anda untuk memulakan pelayan HTTP:",
                        TermuxLineStyle.STDOUT
                    )
                    outLines += TermuxOutputLine(
                        nextId(),
                        llamaCppEngine.buildTermuxServerCommand(llamaCppEngine.catalogModels.first()),
                        TermuxLineStyle.CYAN
                    )
                }
            }

            "git" -> {
                val sub = args.getOrNull(0)?.lowercase(Locale.US).orEmpty()
                when (sub) {
                    "status" -> {
                        outLines += TermuxOutputLine(nextId(), "On workspace: ${currentDir.name}", TermuxLineStyle.CYAN)
                        outLines += TermuxOutputLine(nextId(), "Staged untuk GitHub Push: ${stagedFiles.size} fail", TermuxLineStyle.SYSTEM)
                        stagedFiles.take(8).forEach {
                            outLines += TermuxOutputLine(nextId(), "  modified/new: ${it.relativePath}", TermuxLineStyle.STDOUT)
                        }
                    }
                    else -> {
                        outLines += TermuxOutputLine(nextId(), "git version 2.47.1 (Termux File Z Bridge)", TermuxLineStyle.STDOUT)
                    }
                }
            }

            else -> {
                outLines += TermuxOutputLine(
                    nextId(),
                    "bash: $cmd: command not found (taip 'help' untuk senarai arahan)",
                    TermuxLineStyle.STDERR
                )
            }
        }

        CommandOutcome(
            appendedLines = outLines,
            clearPrevious = clearScreen,
            newDir = nextDir,
            installedPackages = installed,
            openEditorFile = openEditorFile,
            runResult = runResult,
            switchMode = switchMode
        )
    }

    private fun resolvePath(currentDir: File, rawPath: String): File {
        val cleaned = rawPath.trim().trim('"', '\'')
        return when {
            cleaned == "~" -> homeDir
            cleaned.startsWith("~/storage/shared") -> {
                val rest = cleaned.removePrefix("~/storage/shared").trimStart('/')
                if (rest.isEmpty()) File("/storage/emulated/0") else File("/storage/emulated/0", rest)
            }
            cleaned == "~/storage" -> File("/storage/emulated/0")
            cleaned.startsWith("~/") -> File(homeDir, cleaned.removePrefix("~/"))
            cleaned.startsWith("/") -> File(cleaned)
            else -> File(currentDir, cleaned).canonicalFile
        }
    }

    private fun tokenizeArgs(input: String): List<String> {
        val result = mutableListOf<String>()
        val regex = Regex("""[^\s"']+|"([^"]*)"|'([^']*)'""")
        regex.findAll(input).forEach { m ->
            val token = m.groupValues[1].takeIf { it.isNotEmpty() }
                ?: m.groupValues[2].takeIf { it.isNotEmpty() }
                ?: m.value
            result += token
        }
        return result
    }
}

data class CommandOutcome(
    val appendedLines: List<TermuxOutputLine>,
    val clearPrevious: Boolean = false,
    val newDir: File? = null,
    val installedPackages: Set<String>? = null,
    val openEditorFile: File? = null,
    val runResult: SimRunResult? = null,
    val switchMode: TermuxWorkspaceMode? = null
)
