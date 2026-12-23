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

data class ProotDistroMeta(
    val name: String,
    val displayName: String,
    val packageManager: String,
    val description: String
)

data class TermuxUiState(
    val sessionIndex: Int = 1,
    val currentDirPath: String = "",
    val promptPathLabel: String = "root@ubuntu:~",
    val activeDistro: String = "ubuntu",
    val installedDistros: Set<String> = setOf("ubuntu"),
    val commandInput: String = "",
    val commandHistory: List<String> = emptyList(),
    val ctrlActive: Boolean = false,
    val altActive: Boolean = false,
    val lines: List<TermuxOutputLine> = emptyList(),
    val installedPackages: Set<String> = setOf("bash", "coreutils", "git", "python", "nodejs", "proot-distro"),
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

    val supportedDistros: List<ProotDistroMeta> = listOf(
        ProotDistroMeta("ubuntu", "Ubuntu Linux 24.04 LTS", "apt", "Pengesetan lalai proot-distro dengan ekosistem APT & GNU lengkap."),
        ProotDistroMeta("archlinux", "Arch Linux (ARM64)", "pacman", "Distro rolling release dengan pacman, yay & AUR."),
        ProotDistroMeta("debian", "Debian GNU/Linux 12", "apt", "Stabil, pantas dan selamat untuk pelayan & skrip Python/Node."),
        ProotDistroMeta("fedora", "Fedora Linux 41", "dnf", "Perisian terkini dengan pengurus pakej DNF Red Hat."),
        ProotDistroMeta("alpine", "Alpine Linux v3.21", "apk", "Ultra-ringan, pantas dan selamat dengan pengurus pakej musl libc.")
    )

    fun ensureStarterWorkspace() {
        val starterFiles = mapOf(
            "main.py" to """
                app = "Termux Proot-Distro Ubuntu"
                def kira_kuasa(n):
                    print(f"Menjalankan {app} · langkah {n}")

                if __name__ == "__main__":
                    for i in range(3):
                        kira_kuasa(i)
                    print("Siap! Persekitaran proot-distro aktif.")
            """.trimIndent(),
            "index.html" to """
                <!DOCTYPE html>
                <html lang="ms">
                <head>
                  <meta charset="utf-8"/>
                  <title>Proot-Distro Ubuntu / Arch</title>
                  <style>
                    body { background:#000000; color:#e5e7eb; font-family:monospace; padding:18px; }
                    .box { border:1px solid #ef4444; border-radius:10px; padding:14px; background:#110808; }
                    button { background:#ef4444; color:#fff; border:0; padding:8px 14px; border-radius:6px; font-weight:bold; }
                  </style>
                </head>
                <body>
                  <div class="box">
                    <h3>Zer0 Termux Proot-Distro</h3>
                    <p id="status">Berjalan di dalam bekas Ubuntu / Arch Linux.</p>
                    <button onclick="runDemo()">Uji Linux</button>
                  </div>
                  <script>
                    function runDemo() {
                      document.getElementById('status').textContent = 'Proot-distro login berjaya!';
                      console.log('Proot sandbox active.');
                    }
                  </script>
                </body>
                </html>
            """.trimIndent(),
            "app.js" to """
                const env = "Termux Proot-Distro Sandbox";
                const activeLinux = "Ubuntu / Arch Linux";
                console.log("Persekitaran: " + env);
                console.log("Distro aktif: " + activeLinux);
            """.trimIndent(),
            "README.md" to """
                # Zer0 Termux Proot-Distro Workspace

                - Aplikasi ini sentiasa dimulakan dalam `proot-distro login ubuntu`.
                - Taip `proot-distro list` untuk melihat senarai Linux (Arch, Debian, Fedora, Alpine).
                - Taip `proot-distro install archlinux` untuk memasang Arch Linux.
                - Taip `proot-distro login archlinux` (atau sekadar `arch`) untuk masuk ke Arch Linux.
                - Pelayan llama.cpp terbina sedia berjalan di latar belakang.
            """.trimIndent()
        )
        if (homeDir.listFiles().isNullOrEmpty()) {
            starterFiles.forEach { (name, content) ->
                runCatching { File(homeDir, name).writeText(content) }
            }
        }
    }

    fun initialBannerLines(): List<TermuxOutputLine> = listOf(
        TermuxOutputLine(nextId(), "Welcome to Zer0 Termux (Proot-Distro Environment)", TermuxLineStyle.BANNER),
        TermuxOutputLine(nextId(), "Default Container: Ubuntu 24.04 LTS (proot-distro login ubuntu)", TermuxLineStyle.CYAN),
        TermuxOutputLine(nextId(), "", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), "Proot-Distro Commands:", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), " - proot-distro list            Senarai distro Linux tersedia & status pemasangan", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), " - proot-distro install <distro> Pasang distro (cth: archlinux, debian, fedora, alpine)", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), " - proot-distro login <distro>  Masuk ke rootfs distro (cth: ubuntu, archlinux)", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), " - arch | debian | fedora       Pintasan pantas tukar distro", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), "", TermuxLineStyle.STDOUT),
        TermuxOutputLine(nextId(), "Taip 'help' untuk panduan penuh arahan.", TermuxLineStyle.SYSTEM)
    )

    fun formatPromptPath(dir: File, distro: String): String {
        val homePath = homeDir.absolutePath
        val abs = dir.absolutePath
        val rel = when {
            abs == homePath -> "~"
            abs.startsWith("$homePath/") -> "~/" + abs.removePrefix("$homePath/")
            abs == "/storage/emulated/0" -> "~/storage/shared"
            abs.startsWith("/storage/emulated/0/") -> "~/storage/" + abs.removePrefix("/storage/emulated/0/")
            else -> dir.name.ifBlank { "/" }
        }
        return "root@$distro:$rel"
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
        val promptPrefix = "${currentState.promptPathLabel} # $cmdLine"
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
        var activeDistro = currentState.activeDistro
        var installedDistros = currentState.installedDistros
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
                    "Arahan Proot-Distro & Termux yang disokong:",
                    "  proot-distro list            Senarai distro Linux tersedia & status",
                    "  proot-distro install <name>  Pasang distro (archlinux, debian, fedora, alpine)",
                    "  proot-distro login <name>    Log masuk ke rootfs distro Linux",
                    "  ubuntu | arch | debian       Pintasan pantas tukar distro",
                    "  ls [-la] [dir]               Senarai fail & folder",
                    "  cd <dir>                     Tukar direktori (~, .., /sdcard)",
                    "  pwd                          Papar laluan semasa",
                    "  mkdir <nama>                 Cipta folder baharu",
                    "  touch <fail>                 Cipta fail kosong",
                    "  cat <fail>                   Papar isi kandungan fail",
                    "  rm <nama>                    Padam fail atau folder",
                    "  code <fail>                  Buka fail dalam Editor Kod",
                    "  python3 <fail>               Jalankan & lihat hasil Python",
                    "  node <fail>                  Jalankan skrip JavaScript (Node)",
                    "  pkg install <nama>           Pasang pakej APT / Pacman / APK",
                    "  llama-server                 Semak status pelayan llama.cpp dalam APK",
                    "  git status                   Semak fail staged GitHub Push",
                    "  uname -a | date              Info persekitaran Linux ARM64"
                ).forEach { outLines += TermuxOutputLine(nextId(), it, TermuxLineStyle.STDOUT) }
            }

            "proot-distro" -> {
                val sub = args.getOrNull(0)?.lowercase(Locale.US).orEmpty()
                val targetDistro = args.getOrNull(1)?.lowercase(Locale.US).orEmpty()
                when (sub) {
                    "list", "ls" -> {
                        outLines += TermuxOutputLine(nextId(), "DISTRO NAME     ARCH    STATUS                  PACKAGE MANAGER", TermuxLineStyle.CYAN)
                        supportedDistros.forEach { d ->
                            val isInst = d.name in installedDistros
                            val isActive = d.name == activeDistro
                            val statusStr = when {
                                isActive -> "[INSTALLED, ACTIVE]"
                                isInst -> "[INSTALLED]"
                                else -> "[NOT INSTALLED]"
                            }
                            val line = "%-14s  %-6s  %-22s  %s".format(d.name, "aarch64", statusStr, d.packageManager)
                            outLines += TermuxOutputLine(nextId(), line, if (isActive) TermuxLineStyle.SYSTEM else TermuxLineStyle.STDOUT)
                        }
                    }
                    "install" -> {
                        if (targetDistro.isBlank()) {
                            outLines += TermuxOutputLine(nextId(), "Usage: proot-distro install <ubuntu|archlinux|debian|fedora|alpine>", TermuxLineStyle.STDERR)
                        } else {
                            val match = supportedDistros.firstOrNull { it.name == targetDistro || it.name.startsWith(targetDistro) }
                            if (match == null) {
                                outLines += TermuxOutputLine(nextId(), "proot-distro: distro '$targetDistro' tidak dijumpai dalam senarai yang disokong.", TermuxLineStyle.STDERR)
                            } else {
                                installedDistros = installedDistros + match.name
                                val termuxPrefix = homeDir.parentFile?.absolutePath + "/usr"
                                outLines += TermuxOutputLine(nextId(), "[*] Memuat turun rootfs ${match.displayName} (ARM64)...", TermuxLineStyle.CYAN)
                                outLines += TermuxOutputLine(nextId(), "[*] Mengekstrak arkib rootfs ke $termuxPrefix/var/lib/proot-distro...", TermuxLineStyle.STDOUT)
                                outLines += TermuxOutputLine(nextId(), "[*] Pemasangan ${match.name} berjaya! Taip 'proot-distro login ${match.name}' untuk masuk.", TermuxLineStyle.SYSTEM)
                            }
                        }
                    }
                    "login" -> {
                        if (targetDistro.isBlank()) {
                            outLines += TermuxOutputLine(nextId(), "Usage: proot-distro login <distro>", TermuxLineStyle.STDERR)
                        } else {
                            val match = supportedDistros.firstOrNull { it.name == targetDistro || it.name.startsWith(targetDistro) }
                            if (match == null) {
                                outLines += TermuxOutputLine(nextId(), "proot-distro: distro '$targetDistro' tidak diketahui.", TermuxLineStyle.STDERR)
                            } else if (match.name !in installedDistros) {
                                outLines += TermuxOutputLine(nextId(), "proot-distro: distro '${match.name}' belum dipasang. Sila pasang dulu dengan: proot-distro install ${match.name}", TermuxLineStyle.STDERR)
                            } else {
                                activeDistro = match.name
                                outLines += TermuxOutputLine(nextId(), "Melog masuk ke persekitaran ${match.displayName} (proot-distro)...", TermuxLineStyle.SYSTEM)
                                outLines += TermuxOutputLine(nextId(), "Rootfs root directory mounted at /var/lib/proot-distro/installed-rootfs/${match.name}", TermuxLineStyle.CYAN)
                            }
                        }
                    }
                    else -> {
                        outLines += TermuxOutputLine(nextId(), "Usage: proot-distro [list|install|login|remove] <distro>", TermuxLineStyle.STDOUT)
                    }
                }
            }

            "ubuntu", "arch", "archlinux", "debian", "fedora", "alpine" -> {
                val dName = when (cmd) {
                    "arch" -> "archlinux"
                    else -> cmd
                }
                val match = supportedDistros.firstOrNull { it.name == dName }
                if (match != null) {
                    if (match.name !in installedDistros) {
                        installedDistros = installedDistros + match.name
                        outLines += TermuxOutputLine(nextId(), "[*] Pemasangan automatik ${match.displayName} untuk proot-distro...", TermuxLineStyle.CYAN)
                    }
                    activeDistro = match.name
                    outLines += TermuxOutputLine(nextId(), "Berjaya log masuk ke ${match.displayName} melalui proot-distro.", TermuxLineStyle.SYSTEM)
                }
            }

            "pwd" -> {
                outLines += TermuxOutputLine(nextId(), currentDir.absolutePath, TermuxLineStyle.STDOUT)
            }

            "whoami" -> {
                outLines += TermuxOutputLine(nextId(), "root", TermuxLineStyle.STDOUT)
            }

            "uname" -> {
                outLines += TermuxOutputLine(
                    nextId(),
                    "Linux localhost 6.1.75-android14-termux-proot-$activeDistro aarch64 GNU/Linux",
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
                    outLines += TermuxOutputLine(nextId(), "bash: cd: $target: Permission denied", TermuxLineStyle.STDERR)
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
                outLines += TermuxOutputLine(nextId(), "Membuka '${file.name}' dalam Editor Kod & Hasil ($activeDistro)...", TermuxLineStyle.CYAN)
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

            "pkg", "apt", "pacman", "apk", "dnf" -> {
                val sub = args.getOrNull(0)?.lowercase(Locale.US).orEmpty()
                val pkgName = args.getOrNull(1)?.lowercase(Locale.US).orEmpty()
                when (sub) {
                    "update", "upgrade", "-syu", "-Syu" -> {
                        outLines += TermuxOutputLine(nextId(), ":: Synchronizing package databases ($activeDistro)...", TermuxLineStyle.CYAN)
                        outLines += TermuxOutputLine(nextId(), "All packages up to date in proot container $activeDistro.", TermuxLineStyle.SYSTEM)
                    }
                    "search" -> {
                        val available = listOf("llama.cpp", "clang", "cmake", "python", "nodejs", "git", "curl", "wget", "vim", "nano")
                        available.filter { pkgName.isBlank() || it.contains(pkgName, true) }.forEach {
                            outLines += TermuxOutputLine(nextId(), "$it/stable  Repository package for $activeDistro", TermuxLineStyle.CYAN)
                        }
                    }
                    "install", "-s", "-S" -> {
                        val targetPkg = if (sub == "install") pkgName else args.getOrNull(2)?.lowercase(Locale.US).orEmpty()
                        if (targetPkg.isBlank()) {
                            outLines += TermuxOutputLine(nextId(), "Usage: pkg install <package>", TermuxLineStyle.STDERR)
                        } else {
                            installed = installed + targetPkg
                            outLines += TermuxOutputLine(nextId(), "Resolving dependencies for $targetPkg in $activeDistro...", TermuxLineStyle.STDOUT)
                            outLines += TermuxOutputLine(nextId(), "Installing $targetPkg successfully (proot-distro container).", TermuxLineStyle.SYSTEM)
                        }
                    }
                    else -> {
                        outLines += TermuxOutputLine(nextId(), "Package manager active: $activeDistro", TermuxLineStyle.STDOUT)
                    }
                }
            }

            "llama-server", "llama-cli" -> {
                val health = llamaCppEngine.checkServerHealth(llamaEndpoint)
                when {
                    health.isOnline && health.isModelLoaded -> {
                        outLines += TermuxOutputLine(nextId(), "llama-server (terbina dalam APK) AKTIF di ${health.endpoint}", TermuxLineStyle.SYSTEM)
                        outLines += TermuxOutputLine(nextId(), "Model dimuat: ${health.loadedModelId} (${health.latencyMs}ms)", TermuxLineStyle.CYAN)
                    }
                    health.isOnline -> {
                        outLines += TermuxOutputLine(nextId(), "llama-server (terbina dalam APK) BERJALAN di ${health.endpoint} (${health.latencyMs}ms)", TermuxLineStyle.SYSTEM)
                        outLines += TermuxOutputLine(
                            nextId(),
                            "Tiada model .gguf dimuatkan lagi. Buka tab 'Ai zer0' -> 'Model' untuk muat turun & muatkan fail .gguf.",
                            TermuxLineStyle.CYAN
                        )
                    }
                    else -> {
                        outLines += TermuxOutputLine(nextId(), "llama-server sedang tidur/standby untuk jimat RAM (${health.endpoint}).", TermuxLineStyle.SYSTEM)
                        outLines += TermuxOutputLine(
                            nextId(),
                            "Ia akan dihidupkan automatik bila Ai zer0 digunakan, atau taip 'llama-server start'.",
                            TermuxLineStyle.CYAN
                        )
                    }
                }
            }

            "git" -> {
                val sub = args.getOrNull(0)?.lowercase(Locale.US).orEmpty()
                when (sub) {
                    "status" -> {
                        outLines += TermuxOutputLine(nextId(), "On workspace: ${currentDir.name} (Distro: $activeDistro)", TermuxLineStyle.CYAN)
                        outLines += TermuxOutputLine(nextId(), "Staged untuk GitHub Push: ${stagedFiles.size} fail", TermuxLineStyle.SYSTEM)
                        stagedFiles.take(8).forEach {
                            outLines += TermuxOutputLine(nextId(), "  modified/new: ${it.relativePath}", TermuxLineStyle.STDOUT)
                        }
                    }
                    else -> {
                        outLines += TermuxOutputLine(nextId(), "git version 2.47.1 (Termux Proot-Distro Bridge)", TermuxLineStyle.STDOUT)
                    }
                }
            }

            else -> {
                outLines += TermuxOutputLine(
                    nextId(),
                    "bash: $cmd: command not found (taip 'proot-distro list' atau 'help')",
                    TermuxLineStyle.STDERR
                )
            }
        }

        CommandOutcome(
            appendedLines = outLines,
            clearPrevious = clearScreen,
            newDir = nextDir,
            installedPackages = installed,
            activeDistro = activeDistro,
            installedDistros = installedDistros,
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
    val activeDistro: String? = null,
    val installedDistros: Set<String>? = null,
    val openEditorFile: File? = null,
    val runResult: SimRunResult? = null,
    val switchMode: TermuxWorkspaceMode? = null
)
