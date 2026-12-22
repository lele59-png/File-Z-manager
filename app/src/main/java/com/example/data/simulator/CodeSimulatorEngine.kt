package com.example.data.simulator

import android.net.Uri
import com.example.utils.FormatUtils
import java.io.File
import java.util.Locale

enum class SimLanguage(
    val displayName: String,
    val shortBadge: String,
    val extensions: Set<String>,
    val colorHex: Long
) {
    CSHARP("C#", "C#", setOf("cs", "csx"), 0xFF9B4F96),
    PYTHON("Python", "PY", setOf("py", "pyw"), 0xFF3776AB),
    RUST("Rust", "RS", setOf("rs"), 0xFFDE5833),
    KOTLIN("Kotlin", "KT", setOf("kt", "kts"), 0xFF7F52FF),
    HTML("HTML", "HTML", setOf("html", "htm"), 0xFFE34F26),
    JAVASCRIPT("JavaScript", "JS", setOf("js", "mjs", "cjs", "jsx"), 0xFFF7DF1E),
    JAVA("Java", "JAVA", setOf("java"), 0xFFEA2D2E);

    companion object {
        fun fromFileName(fileName: String): SimLanguage? {
            val ext = FormatUtils.fileExtension(fileName)
            return entries.firstOrNull { ext in it.extensions }
        }
    }
}

enum class DiagnosticSeverity {
    INFO, WARN, ERROR
}

data class SimDiagnostic(
    val line: Int?,
    val severity: DiagnosticSeverity,
    val message: String,
    val fileName: String = ""
)

data class SimOutputLine(
    val text: String,
    val isError: Boolean = false,
    val isSystem: Boolean = false
)

enum class VisualStepKind {
    START,
    IMPORT,
    DECLARE_VAR,
    DECLARE_FUNC,
    LOOP_BRANCH,
    OUTPUT,
    END
}

data class VisualFlowStep(
    val index: Int,
    val kind: VisualStepKind,
    val title: String,
    val detail: String,
    val line: Int?,
    val varName: String? = null,
    val varValue: String? = null,
    val isMutable: Boolean = false,
    val outputText: String? = null
)

data class VisualMemorySlot(
    val name: String,
    val value: String,
    val typeLabel: String,
    val isMutable: Boolean
)

data class SimRunResult(
    val language: SimLanguage,
    val sourceName: String,
    val linesOfCode: Int,
    val stdout: List<SimOutputLine>,
    val diagnostics: List<SimDiagnostic>,
    val detectedEntryPoint: String?,
    val detectedSymbols: List<String>,
    val detectedImports: List<String>,
    val durationMs: Long,
    val bundledHtml: String? = null,
    val visualSteps: List<VisualFlowStep> = emptyList(),
    val memorySlots: List<VisualMemorySlot> = emptyList(),
    val domTags: List<String> = emptyList()
)

data class LanguageStat(
    val language: SimLanguage,
    val fileCount: Int,
    val totalLines: Int,
    val fraction: Float
)

data class SimulatedProjectFile(
    val name: String,
    val relativePath: String,
    val pathOrUri: String,
    val isLocalFile: Boolean,
    val language: SimLanguage,
    val lineCount: Int,
    val hasEntryPoint: Boolean,
    val errorCount: Int,
    val warnCount: Int,
    val content: String
)

data class FolderSimulationSummary(
    val folderName: String,
    val totalFilesScanned: Int,
    val supportedFiles: List<SimulatedProjectFile>,
    val languageStats: List<LanguageStat>,
    val totalLinesOfCode: Int,
    val totalErrors: Int,
    val totalWarnings: Int,
    val primaryEntryFile: SimulatedProjectFile?,
    val allDiagnostics: List<SimDiagnostic>
)

object CodeSimulatorEngine {

    private val MAX_SIM_FILE_BYTES = 256 * 1024

    fun isSupportedFile(fileName: String): Boolean = SimLanguage.fromFileName(fileName) != null

    fun simulateSingleCode(
        language: SimLanguage,
        sourceName: String,
        code: String,
        siblingAssets: Map<String, String> = emptyMap()
    ): SimRunResult {
        val start = System.currentTimeMillis()
        val lines = code.lines()
        val nonBlankLines = lines.count { it.isNotBlank() }

        val stdout = mutableListOf<SimOutputLine>()
        val diagnostics = mutableListOf<SimDiagnostic>()
        val symbols = mutableListOf<String>()
        val imports = mutableListOf<String>()
        var entryPoint: String? = null
        var bundledHtml: String? = null

        stdout += SimOutputLine(
            text = "▶ [MOD SIMULASI] Menjalankan ${language.displayName}: $sourceName",
            isSystem = true
        )

        // General structural checks
        if (language != SimLanguage.HTML && language != SimLanguage.PYTHON) {
            diagnostics += checkBalancedDelimiters(code, sourceName)
        } else if (language == SimLanguage.PYTHON) {
            diagnostics += checkBalancedParensAndBrackets(code, sourceName)
        }

        val variables = mutableMapOf<String, String>()

        when (language) {
            SimLanguage.CSHARP -> {
                collectVariables(code, Regex("""\b(?:var|string|int|double|float|bool|long)\s+([A-Za-z_]\w*)\s*=\s*([^;]+);"""), variables)
                lines.forEachIndexed { idx, raw ->
                    val trimmed = raw.trim()
                    if (trimmed.startsWith("using ") && trimmed.endsWith(";")) {
                        imports += trimmed.removePrefix("using ").removeSuffix(";").trim()
                    }
                    Regex("""\b(?:class|struct|interface|record)\s+([A-Za-z_]\w*)""").find(trimmed)?.let {
                        symbols += it.groupValues[1]
                    }
                    if (trimmed.contains("static void Main") || trimmed.contains("static async Task Main")) {
                        entryPoint = "Main() (baris ${idx + 1})"
                    }
                    extractPrintOutput(trimmed, "Console.WriteLine", variables)?.let {
                        stdout += SimOutputLine(it)
                    }
                    extractPrintOutput(trimmed, "Console.Write", variables)?.let {
                        stdout += SimOutputLine(it)
                    }
                }
                if (entryPoint == null && code.contains("Console.Write")) {
                    entryPoint = "Top-level statements (C# 9+)"
                }
                diagnostics += checkMissingSemicolons(lines, sourceName, setOf("using ", "return ", "throw ", "Console.Write"))
            }

            SimLanguage.PYTHON -> {
                collectVariables(code, Regex("""^([A-Za-z_]\w*)\s*=\s*(.+)$""", RegexOption.MULTILINE), variables)
                var pendingLoopCount: Int? = null
                var pendingLoopVar: String? = null
                lines.forEachIndexed { idx, raw ->
                    val trimmed = raw.trim()
                    if (trimmed.startsWith("import ") || trimmed.startsWith("from ")) {
                        imports += trimmed
                    }
                    Regex("""^(?:def|class)\s+([A-Za-z_]\w*)""").find(trimmed)?.let {
                        symbols += it.groupValues[1]
                    }
                    if (trimmed.contains("__name__") && trimmed.contains("__main__")) {
                        entryPoint = "__main__ (baris ${idx + 1})"
                    }
                    Regex("""^for\s+([A-Za-z_]\w*)\s+in\s+range\((\d+)\)\s*:""").find(trimmed)?.let { m ->
                        pendingLoopVar = m.groupValues[1]
                        pendingLoopCount = m.groupValues[2].toIntOrNull()?.coerceIn(0, 10)
                    }
                    if (raw.startsWith("\t") && lines.any { it.startsWith("    ") }) {
                        diagnostics += SimDiagnostic(idx + 1, DiagnosticSeverity.WARN, "Campuran tab dan ruang (indentation) dikesan.", sourceName)
                    }
                    extractPrintOutput(trimmed, "print", variables)?.let { out ->
                        val isIndented = raw.startsWith(" ") || raw.startsWith("\t")
                        val count = pendingLoopCount
                        if (isIndented && count != null && pendingLoopVar != null) {
                            repeat(count) { i ->
                                stdout += SimOutputLine(out.replace("{${pendingLoopVar}}", i.toString()))
                            }
                            pendingLoopCount = null
                            pendingLoopVar = null
                        } else {
                            stdout += SimOutputLine(out)
                        }
                    }
                }
                if (entryPoint == null && lines.any { it.trim().startsWith("print(") }) {
                    entryPoint = "Skrip utama (baris 1)"
                }
            }

            SimLanguage.RUST -> {
                collectVariables(code, Regex("""\blet\s+(?:mut\s+)?([A-Za-z_]\w*)(?:\s*:[^=]+)?\s*=\s*([^;]+);"""), variables)
                lines.forEachIndexed { idx, raw ->
                    val trimmed = raw.trim()
                    if (trimmed.startsWith("use ") && trimmed.endsWith(";")) {
                        imports += trimmed.removePrefix("use ").removeSuffix(";").trim()
                    }
                    Regex("""\b(?:fn|struct|enum|trait|impl)\s+([A-Za-z_]\w*)""").find(trimmed)?.let {
                        symbols += it.groupValues[1]
                    }
                    if (Regex("""\bfn\s+main\s*\(""").containsMatchIn(trimmed)) {
                        entryPoint = "fn main() (baris ${idx + 1})"
                    }
                    extractRustMacroOutput(trimmed, "println!", variables)?.let {
                        stdout += SimOutputLine(it)
                    }
                    extractRustMacroOutput(trimmed, "print!", variables)?.let {
                        stdout += SimOutputLine(it)
                    }
                    extractRustMacroOutput(trimmed, "eprintln!", variables)?.let {
                        stdout += SimOutputLine(it, isError = true)
                    }
                }
                if (entryPoint == null) {
                    diagnostics += SimDiagnostic(null, DiagnosticSeverity.INFO, "Tiada 'fn main()' dikesan — mungkin fail modul/library Rust.", sourceName)
                }
                diagnostics += checkMissingSemicolons(lines, sourceName, setOf("let ", "use ", "println!", "eprintln!"))
            }

            SimLanguage.KOTLIN -> {
                collectVariables(code, Regex("""\b(?:val|var)\s+([A-Za-z_]\w*)(?:\s*:[^=]+)?\s*=\s*(.+)$""", RegexOption.MULTILINE), variables)
                lines.forEachIndexed { idx, raw ->
                    val trimmed = raw.trim()
                    if (trimmed.startsWith("import ")) {
                        imports += trimmed.removePrefix("import ").trim()
                    }
                    Regex("""\b(?:class|data class|object|interface|fun)\s+([A-Za-z_]\w*)""").find(trimmed)?.let {
                        symbols += it.groupValues[1]
                    }
                    if (Regex("""\bfun\s+main\s*\(""").containsMatchIn(trimmed)) {
                        entryPoint = "fun main() (baris ${idx + 1})"
                    }
                    extractPrintOutput(trimmed, "println", variables)?.let {
                        stdout += SimOutputLine(it)
                    }
                    extractPrintOutput(trimmed, "print", variables)?.let {
                        stdout += SimOutputLine(it)
                    }
                }
            }

            SimLanguage.HTML -> {
                val title = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(code)?.groupValues?.get(1)?.trim()
                val scriptCount = Regex("""<script\b""", RegexOption.IGNORE_CASE).findAll(code).count()
                val styleCount = Regex("""<style\b|<link[^>]+stylesheet""", RegexOption.IGNORE_CASE).findAll(code).count()
                val tagCount = Regex("""<[a-zA-Z][\w-]*\b""").findAll(code).count()
                entryPoint = title?.takeIf { it.isNotBlank() }?.let { "Dokumen: $it" } ?: "Dokumen HTML"
                symbols += "Tag HTML: $tagCount"
                if (styleCount > 0) symbols += "Gaya CSS: $styleCount"
                if (scriptCount > 0) symbols += "Skrip JS: $scriptCount"
                if (!code.contains("<!doctype", ignoreCase = true)) {
                    diagnostics += SimDiagnostic(1, DiagnosticSeverity.WARN, "Disyorkan tambah '<!DOCTYPE html>' di baris pertama.", sourceName)
                }
                if (!code.contains("<body", ignoreCase = true)) {
                    diagnostics += SimDiagnostic(null, DiagnosticSeverity.INFO, "Tiada tag <body> ditemui — pratonton mungkin ringkas.", sourceName)
                }
                stdout += SimOutputLine("Dokumen HTML dianalisis: $tagCount tag, $styleCount CSS, $scriptCount JS.")
                stdout += SimOutputLine("Pratonton langsung sedia dalam tab 'Web HTML/JS'!", isSystem = true)
                bundledHtml = bundleHtmlWithSiblings(code, siblingAssets)
            }

            SimLanguage.JAVASCRIPT -> {
                collectVariables(code, Regex("""\b(?:const|let|var)\s+([A-Za-z_$]\w*)\s*=\s*([^;\n]+)"""), variables)
                lines.forEachIndexed { idx, raw ->
                    val trimmed = raw.trim()
                    if (trimmed.startsWith("import ") || trimmed.contains("require(")) {
                        imports += trimmed.take(60)
                    }
                    Regex("""\b(?:function|class)\s+([A-Za-z_$]\w*)""").find(trimmed)?.let {
                        symbols += it.groupValues[1]
                    }
                    extractPrintOutput(trimmed, "console.log", variables)?.let {
                        stdout += SimOutputLine(it)
                    }
                    extractPrintOutput(trimmed, "console.warn", variables)?.let {
                        stdout += SimOutputLine("[WARN] $it")
                    }
                    extractPrintOutput(trimmed, "console.error", variables)?.let {
                        stdout += SimOutputLine("[ERR] $it", isError = true)
                    }
                }
                entryPoint = if (symbols.isNotEmpty()) "Skrip JS (${symbols.first()})" else "Skrip JS"
                val escapedScript = code.replace("</script", "<\\/script", ignoreCase = true)
                bundledHtml = buildJsRunnerHtml(sourceName, escapedScript)
            }

            SimLanguage.JAVA -> {
                collectVariables(code, Regex("""\b(?:String|int|double|float|boolean|long|var)\s+([A-Za-z_]\w*)\s*=\s*([^;]+);"""), variables)
                lines.forEachIndexed { idx, raw ->
                    val trimmed = raw.trim()
                    if (trimmed.startsWith("import ") && trimmed.endsWith(";")) {
                        imports += trimmed.removePrefix("import ").removeSuffix(";").trim()
                    }
                    Regex("""\b(?:class|interface|enum|record)\s+([A-Za-z_]\w*)""").find(trimmed)?.let {
                        symbols += it.groupValues[1]
                    }
                    if (trimmed.contains("public static void main")) {
                        entryPoint = "public static void main (baris ${idx + 1})"
                    }
                    extractPrintOutput(trimmed, "System.out.println", variables)?.let {
                        stdout += SimOutputLine(it)
                    }
                    extractPrintOutput(trimmed, "System.out.print", variables)?.let {
                        stdout += SimOutputLine(it)
                    }
                    extractPrintOutput(trimmed, "System.err.println", variables)?.let {
                        stdout += SimOutputLine(it, isError = true)
                    }
                }
                diagnostics += checkMissingSemicolons(lines, sourceName, setOf("import ", "package ", "return ", "System.out.", "System.err."))
            }
        }

        if (stdout.size == 1) {
            stdout += SimOutputLine(
                text = "Tiada output konsol langsung dikesan (tiada print/println/Console.WriteLine/console.log). Struktur & sintaks telah disemak.",
                isSystem = true
            )
        }

        val errCount = diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
        val warnCount = diagnostics.count { it.severity == DiagnosticSeverity.WARN }
        val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        stdout += SimOutputLine(
            text = "✓ Selesai simulasi dalam ${elapsed}ms · $errCount ralat · $warnCount amaran",
            isSystem = true
        )

        val visualSteps = buildVisualSteps(
            language = language,
            sourceName = sourceName,
            lines = lines,
            entryPoint = entryPoint,
            variables = variables,
            stdout = stdout,
            durationMs = elapsed
        )
        val memorySlots = buildMemorySlots(language, code)
        val domTags = if (language == SimLanguage.HTML) extractHtmlTagSummary(code) else emptyList()

        return SimRunResult(
            language = language,
            sourceName = sourceName,
            linesOfCode = nonBlankLines,
            stdout = stdout,
            diagnostics = diagnostics,
            detectedEntryPoint = entryPoint,
            detectedSymbols = symbols.distinct().take(12),
            detectedImports = imports.distinct().take(10),
            durationMs = elapsed,
            bundledHtml = bundledHtml,
            visualSteps = visualSteps,
            memorySlots = memorySlots,
            domTags = domTags
        )
    }

    private fun buildVisualSteps(
        language: SimLanguage,
        sourceName: String,
        lines: List<String>,
        entryPoint: String?,
        variables: Map<String, String>,
        stdout: List<SimOutputLine>,
        durationMs: Long
    ): List<VisualFlowStep> {
        val steps = mutableListOf<VisualFlowStep>()
        steps += VisualFlowStep(
            index = 0,
            kind = VisualStepKind.START,
            title = "Mula · ${language.displayName}",
            detail = entryPoint ?: sourceName,
            line = 1
        )

        lines.forEachIndexed { idx, raw ->
            if (steps.size >= 18) return@forEachIndexed
            val t = raw.trim()
            if (t.isEmpty() || t.startsWith("//") || t.startsWith("#")) return@forEachIndexed
            val lineNum = idx + 1

            when {
                // Imports
                (language == SimLanguage.CSHARP && t.startsWith("using ")) ||
                    (language == SimLanguage.RUST && t.startsWith("use ")) ||
                    (language in setOf(SimLanguage.PYTHON, SimLanguage.KOTLIN, SimLanguage.JAVA, SimLanguage.JAVASCRIPT) &&
                        (t.startsWith("import ") || t.startsWith("from "))) -> {
                    steps += VisualFlowStep(
                        index = steps.size,
                        kind = VisualStepKind.IMPORT,
                        title = "Import Modul",
                        detail = t.removeSuffix(";"),
                        line = lineNum
                    )
                }

                // HTML structural blocks
                language == SimLanguage.HTML &&
                    (t.startsWith("<head", true) || t.startsWith("<body", true) ||
                        t.startsWith("<style", true) || t.startsWith("<script", true) ||
                        t.startsWith("<button", true) || t.startsWith("<div", true) ||
                        t.startsWith("<h1", true) || t.startsWith("<h2", true)) -> {
                    val tagName = Regex("""^<([a-zA-Z0-9]+)""").find(t)?.groupValues?.get(1)?.lowercase(Locale.US) ?: "tag"
                    val kind = if (tagName == "script") VisualStepKind.OUTPUT else VisualStepKind.DECLARE_FUNC
                    steps += VisualFlowStep(
                        index = steps.size,
                        kind = kind,
                        title = "DOM <$tagName>",
                        detail = t.take(48),
                        line = lineNum,
                        outputText = if (tagName == "script") "Skrip JavaScript disambung ke DOM" else null
                    )
                }

                // Functions / Classes / Structs
                Regex("""^(?:public\s+|private\s+|internal\s+)?(?:class|struct|interface|enum|record|data class|object|def|fn|fun|function)\s+([A-Za-z_$]\w*)""").find(t) != null -> {
                    val match = Regex("""^(?:public\s+|private\s+|internal\s+)?(?:class|struct|interface|enum|record|data class|object|def|fn|fun|function)\s+([A-Za-z_$]\w*)""").find(t)!!
                    steps += VisualFlowStep(
                        index = steps.size,
                        kind = VisualStepKind.DECLARE_FUNC,
                        title = "Takrif ${match.groupValues[1]}",
                        detail = t.take(48),
                        line = lineNum
                    )
                }

                // Loops & Conditions
                Regex("""^(?:for|foreach|while|if|else if|elif|match|when|switch)\b""").containsMatchIn(t) -> {
                    steps += VisualFlowStep(
                        index = steps.size,
                        kind = VisualStepKind.LOOP_BRANCH,
                        title = "Kawalan Aliran",
                        detail = t.take(48),
                        line = lineNum
                    )
                }

                // Output calls
                t.contains("Console.Write") || t.startsWith("print(") ||
                    t.contains("println!") || t.contains("print!") ||
                    t.contains("println(") || t.contains("print(") ||
                    t.contains("console.log(") || t.contains("console.warn(") ||
                    t.contains("console.error(") || t.contains("System.out.") ||
                    t.contains("System.err.") -> {
                    val resolved = extractAnyOutputLine(language, t, variables)
                    steps += VisualFlowStep(
                        index = steps.size,
                        kind = VisualStepKind.OUTPUT,
                        title = "Output Konsol",
                        detail = resolved ?: t.take(44),
                        line = lineNum,
                        outputText = resolved
                    )
                }

                // Variable assignments
                Regex("""^(?:val|var|let mut|let|const|string|String|int|double|float|bool|boolean|long)\s+([A-Za-z_$]\w*).*=""")
                    .find(t) != null -> {
                    val m = Regex("""^(val|var|let mut|let|const|string|String|int|double|float|bool|boolean|long)\s+([A-Za-z_$]\w*)(?:\s*:[^=]+)?\s*=\s*([^;\n]+)""").find(t)
                    if (m != null) {
                        val kw = m.groupValues[1]
                        val vName = m.groupValues[2]
                        val vVal = m.groupValues[3].trim().trim('"', '\'')
                        val mutable = kw in setOf("var", "let mut") || (language == SimLanguage.JAVASCRIPT && kw == "let")
                        steps += VisualFlowStep(
                            index = steps.size,
                            kind = VisualStepKind.DECLARE_VAR,
                            title = "Simpan $vName",
                            detail = "$kw $vName = $vVal",
                            line = lineNum,
                            varName = vName,
                            varValue = vVal,
                            isMutable = mutable
                        )
                    }
                }

                language == SimLanguage.PYTHON && Regex("""^([A-Za-z_]\w*)\s*=\s*(.+)$""").find(t) != null -> {
                    val m = Regex("""^([A-Za-z_]\w*)\s*=\s*(.+)$""").find(t)!!
                    val vName = m.groupValues[1]
                    val vVal = m.groupValues[2].trim().trim('"', '\'')
                    steps += VisualFlowStep(
                        index = steps.size,
                        kind = VisualStepKind.DECLARE_VAR,
                        title = "Simpan $vName",
                        detail = "$vName = $vVal",
                        line = lineNum,
                        varName = vName,
                        varValue = vVal,
                        isMutable = true
                    )
                }
            }
        }

        val realOutCount = stdout.count { !it.isSystem }
        steps += VisualFlowStep(
            index = steps.size,
            kind = VisualStepKind.END,
            title = "Selesai",
            detail = "$realOutCount baris output · ${durationMs}ms",
            line = lines.size
        )
        return steps
    }

    private fun extractAnyOutputLine(
        language: SimLanguage,
        trimmed: String,
        variables: Map<String, String>
    ): String? {
        return when (language) {
            SimLanguage.CSHARP -> extractPrintOutput(trimmed, "Console.WriteLine", variables)
                ?: extractPrintOutput(trimmed, "Console.Write", variables)
            SimLanguage.PYTHON -> extractPrintOutput(trimmed, "print", variables)
            SimLanguage.RUST -> extractRustMacroOutput(trimmed, "println!", variables)
                ?: extractRustMacroOutput(trimmed, "print!", variables)
                ?: extractRustMacroOutput(trimmed, "eprintln!", variables)
            SimLanguage.KOTLIN -> extractPrintOutput(trimmed, "println", variables)
                ?: extractPrintOutput(trimmed, "print", variables)
            SimLanguage.JAVASCRIPT -> extractPrintOutput(trimmed, "console.log", variables)
                ?: extractPrintOutput(trimmed, "console.warn", variables)
                ?: extractPrintOutput(trimmed, "console.error", variables)
            SimLanguage.JAVA -> extractPrintOutput(trimmed, "System.out.println", variables)
                ?: extractPrintOutput(trimmed, "System.out.print", variables)
                ?: extractPrintOutput(trimmed, "System.err.println", variables)
            SimLanguage.HTML -> null
        }
    }

    private fun buildMemorySlots(language: SimLanguage, code: String): List<VisualMemorySlot> {
        val slots = mutableListOf<VisualMemorySlot>()
        val pattern = when (language) {
            SimLanguage.PYTHON -> Regex("""^([A-Za-z_]\w*)\s*=\s*([^\n]+)""", RegexOption.MULTILINE)
            SimLanguage.RUST -> Regex("""\b(let mut|let)\s+([A-Za-z_]\w*)(?:\s*:[^=]+)?\s*=\s*([^;]+);""")
            SimLanguage.KOTLIN -> Regex("""\b(val|var)\s+([A-Za-z_]\w*)(?:\s*:[^=]+)?\s*=\s*([^\n]+)""")
            SimLanguage.JAVASCRIPT -> Regex("""\b(const|let|var)\s+([A-Za-z_$]\w*)\s*=\s*([^;\n]+)""")
            SimLanguage.CSHARP -> Regex("""\b(var|string|int|double|float|bool|long)\s+([A-Za-z_]\w*)\s*=\s*([^;]+);""")
            SimLanguage.JAVA -> Regex("""\b(String|int|double|float|boolean|long|var)\s+([A-Za-z_]\w*)\s*=\s*([^;]+);""")
            SimLanguage.HTML -> return emptyList()
        }

        pattern.findAll(code).take(8).forEach { m ->
            if (language == SimLanguage.PYTHON) {
                val name = m.groupValues[1]
                val value = m.groupValues[2].trim().trim('"', '\'')
                slots += VisualMemorySlot(name, value.take(28), "obj", isMutable = true)
            } else {
                val kw = m.groupValues[1]
                val name = m.groupValues[2]
                val value = m.groupValues[3].trim().trim('"', '\'')
                val mutable = kw in setOf("var", "let mut") || (language == SimLanguage.JAVASCRIPT && kw == "let")
                slots += VisualMemorySlot(name, value.take(28), kw, isMutable = mutable)
            }
        }
        return slots.distinctBy { it.name }
    }

    private fun extractHtmlTagSummary(code: String): List<String> {
        val counts = linkedMapOf<String, Int>()
        Regex("""<([a-zA-Z][\w-]*)\b""").findAll(code).forEach { m ->
            val tag = m.groupValues[1].lowercase(Locale.US)
            counts[tag] = (counts[tag] ?: 0) + 1
        }
        return counts.entries
            .take(10)
            .map { (tag, count) -> if (count > 1) "<$tag> ×$count" else "<$tag>" }
    }

    fun analyzeLocalFolder(rootDir: File, excludeGit: Boolean = true): FolderSimulationSummary {
        val supported = mutableListOf<SimulatedProjectFile>()
        val allDiagnostics = mutableListOf<SimDiagnostic>()
        var totalScanned = 0

        fun walk(dir: File, depth: Int) {
            if (depth > 8 || supported.size >= 150) return
            val children = runCatching { dir.listFiles() }.getOrNull().orEmpty()
                .sortedBy { it.name.lowercase(Locale.US) }
            for (child in children) {
                if (child.isDirectory) {
                    if (excludeGit && child.name == ".git") continue
                    if (child.name == "node_modules" || child.name == "build" || child.name == "target" || child.name == "bin" || child.name == "obj") continue
                    walk(child, depth + 1)
                } else if (child.isFile && child.canRead()) {
                    totalScanned++
                    val lang = SimLanguage.fromFileName(child.name) ?: continue
                    if (child.length() > MAX_SIM_FILE_BYTES) continue
                    val content = runCatching { child.readText(Charsets.UTF_8) }.getOrNull() ?: continue
                    val rel = child.absolutePath.removePrefix(rootDir.absolutePath).trimStart('/')
                    val sim = simulateSingleCode(lang, child.name, content)
                    val errors = sim.diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
                    val warns = sim.diagnostics.count { it.severity == DiagnosticSeverity.WARN }
                    allDiagnostics += sim.diagnostics
                    supported += SimulatedProjectFile(
                        name = child.name,
                        relativePath = rel.ifBlank { child.name },
                        pathOrUri = child.absolutePath,
                        isLocalFile = true,
                        language = lang,
                        lineCount = sim.linesOfCode,
                        hasEntryPoint = sim.detectedEntryPoint != null,
                        errorCount = errors,
                        warnCount = warns,
                        content = content
                    )
                }
            }
        }

        walk(rootDir, 0)
        return buildSummary(rootDir.name.ifBlank { "Storan" }, totalScanned, supported, allDiagnostics)
    }

    fun buildSummaryFromFiles(
        folderName: String,
        totalScanned: Int,
        rawFiles: List<Triple<String, Uri, String>> // (relativePath, uri, content)
    ): FolderSimulationSummary {
        val supported = mutableListOf<SimulatedProjectFile>()
        val allDiagnostics = mutableListOf<SimDiagnostic>()
        rawFiles.forEach { (relPath, uri, content) ->
            val fileName = relPath.substringAfterLast('/')
            val lang = SimLanguage.fromFileName(fileName) ?: return@forEach
            val sim = simulateSingleCode(lang, fileName, content)
            allDiagnostics += sim.diagnostics
            supported += SimulatedProjectFile(
                name = fileName,
                relativePath = relPath,
                pathOrUri = uri.toString(),
                isLocalFile = false,
                language = lang,
                lineCount = sim.linesOfCode,
                hasEntryPoint = sim.detectedEntryPoint != null,
                errorCount = sim.diagnostics.count { it.severity == DiagnosticSeverity.ERROR },
                warnCount = sim.diagnostics.count { it.severity == DiagnosticSeverity.WARN },
                content = content
            )
        }
        return buildSummary(folderName, totalScanned, supported, allDiagnostics)
    }

    private fun buildSummary(
        folderName: String,
        totalScanned: Int,
        supported: List<SimulatedProjectFile>,
        allDiagnostics: List<SimDiagnostic>
    ): FolderSimulationSummary {
        val totalLines = supported.sumOf { it.lineCount }.coerceAtLeast(0)
        val grouped = supported.groupBy { it.language }
        val stats = grouped.entries
            .map { (lang, list) ->
                val lines = list.sumOf { it.lineCount }
                LanguageStat(
                    language = lang,
                    fileCount = list.size,
                    totalLines = lines,
                    fraction = if (totalLines > 0) lines.toFloat() / totalLines.toFloat() else 0f
                )
            }
            .sortedByDescending { it.totalLines }

        val entryFile = supported.firstOrNull {
            it.name.equals("index.html", ignoreCase = true) ||
                it.name.equals("Main.kt", ignoreCase = true) ||
                it.name.equals("main.py", ignoreCase = true) ||
                it.name.equals("main.rs", ignoreCase = true) ||
                it.name.equals("Program.cs", ignoreCase = true) ||
                it.name.equals("Main.java", ignoreCase = true) ||
                it.name.equals("index.js", ignoreCase = true)
        } ?: supported.firstOrNull { it.hasEntryPoint } ?: supported.firstOrNull()

        return FolderSimulationSummary(
            folderName = folderName,
            totalFilesScanned = totalScanned,
            supportedFiles = supported.sortedWith(compareByDescending<SimulatedProjectFile> { it.hasEntryPoint }.thenBy { it.relativePath.lowercase(Locale.US) }),
            languageStats = stats,
            totalLinesOfCode = totalLines,
            totalErrors = allDiagnostics.count { it.severity == DiagnosticSeverity.ERROR },
            totalWarnings = allDiagnostics.count { it.severity == DiagnosticSeverity.WARN },
            primaryEntryFile = entryFile,
            allDiagnostics = allDiagnostics.take(100)
        )
    }

    private fun bundleHtmlWithSiblings(html: String, siblings: Map<String, String>): String {
        if (siblings.isEmpty()) return html
        var out = html
        // Inline local <link rel="stylesheet" href="...">
        out = Regex("""<link[^>]*href=["']([^"']+\.css)["'][^>]*>""", RegexOption.IGNORE_CASE)
            .replace(out) { match ->
                val href = match.groupValues[1].substringAfterLast('/')
                val css = siblings.entries.firstOrNull { it.key.endsWith(href, ignoreCase = true) }?.value
                if (css != null) "<style>\n$css\n</style>" else match.value
            }
        // Inline local <script src="..."></script>
        out = Regex("""<script[^>]*src=["']([^"']+\.js)["'][^>]*>\s*</script>""", RegexOption.IGNORE_CASE)
            .replace(out) { match ->
                val src = match.groupValues[1].substringAfterLast('/')
                val js = siblings.entries.firstOrNull { it.key.endsWith(src, ignoreCase = true) }?.value
                if (js != null) "<script>\n$js\n</script>" else match.value
            }
        return out
    }

    private fun buildJsRunnerHtml(fileName: String, escapedScript: String): String {
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <meta name="viewport" content="width=device-width,initial-scale=1"/>
              <style>
                body{background:#09090b;color:#f3f4f6;font-family:monospace;padding:14px;font-size:13px;line-height:1.5;}
                .hdr{color:#4ade80;font-weight:bold;margin-bottom:8px;border-bottom:1px solid #2e1e20;padding-bottom:6px;}
                .log{margin:4px 0;white-space:pre-wrap;word-break:break-word;}
                .err{color:#ff5252;}
                .warn{color:#ffb547;}
              </style>
            </head>
            <body>
              <div class="hdr">▶ Sandbox JavaScript: ${fileName.replace("<", "&lt;")}</div>
              <div id="out"></div>
              <script>
                (function(){
                  var out=document.getElementById('out');
                  function add(cls,args){
                    var d=document.createElement('div');
                    d.className='log '+cls;
                    d.textContent=Array.prototype.slice.call(args).map(function(x){
                      try{return typeof x==='object'?JSON.stringify(x):String(x);}catch(e){return String(x);}
                    }).join(' ');
                    out.appendChild(d);
                  }
                  var _log=console.log,_warn=console.warn,_err=console.error;
                  console.log=function(){add('',arguments);_log.apply(console,arguments);};
                  console.warn=function(){add('warn',arguments);_warn.apply(console,arguments);};
                  console.error=function(){add('err',arguments);_err.apply(console,arguments);};
                  try {
                    $escapedScript
                  } catch(e) {
                    add('err',['[RALAT] '+e.message]);
                  }
                  if(!out.children.length){
                    add('warn',['(Tiada output console.log dikesan)']);
                  }
                })();
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun collectVariables(code: String, pattern: Regex, out: MutableMap<String, String>) {
        pattern.findAll(code).forEach { match ->
            val key = match.groupValues[1]
            val rawVal = match.groupValues[2].trim().trim('"', '\'')
            if (rawVal.length <= 40) {
                out[key] = rawVal
            }
        }
    }

    private fun extractPrintOutput(
        trimmedLine: String,
        callName: String,
        variables: Map<String, String>
    ): String? {
        val pattern = Regex("""${Regex.escape(callName)}\s*\((.*)\)\s*;?$""")
        val match = pattern.find(trimmedLine) ?: return null
        val inside = match.groupValues[1].trim()
        if (inside.isEmpty()) return ""
        return evaluateExpression(inside, variables)
    }

    private fun extractRustMacroOutput(
        trimmedLine: String,
        macroName: String,
        variables: Map<String, String>
    ): String? {
        val pattern = Regex("""${Regex.escape(macroName)}\s*\((.*)\)\s*;?$""")
        val match = pattern.find(trimmedLine) ?: return null
        val inside = match.groupValues[1].trim()
        if (inside.isEmpty()) return ""
        val firstArg = Regex("""^"((?:[^"\\]|\\.)*)"""").find(inside)?.groupValues?.get(1)
        if (firstArg != null) {
            val rest = inside.substringAfter("\"$firstArg\"").trim().removePrefix(",").trim()
            if (rest.isEmpty()) return resolveInterpolation(firstArg, variables)
            val args = rest.split(',').map { evaluateExpression(it.trim(), variables) }
            var formatted: String = firstArg
            for (arg in args) {
                formatted = formatted.replaceFirst("{}", arg)
            }
            return resolveInterpolation(formatted, variables)
        }
        return evaluateExpression(inside, variables)
    }

    private fun evaluateExpression(expr: String, variables: Map<String, String>): String {
        val trimmed = expr.trim()
        if ((trimmed.startsWith("$\"") || trimmed.startsWith("f\"") || trimmed.startsWith("f'")) && trimmed.length >= 3) {
            val inner = trimmed.substring(2, trimmed.length - 1)
            return resolveInterpolation(inner, variables)
        }
        if (trimmed.startsWith("`") && trimmed.endsWith("`") && trimmed.length >= 2) {
            return resolveInterpolation(trimmed.substring(1, trimmed.length - 1), variables)
        }
        if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2 && !trimmed.substring(1, trimmed.length - 1).contains("\"")) {
            return resolveInterpolation(trimmed.substring(1, trimmed.length - 1), variables)
        }
        if (trimmed.startsWith("'") && trimmed.endsWith("'") && trimmed.length >= 2) {
            return resolveInterpolation(trimmed.substring(1, trimmed.length - 1), variables)
        }
        if (trimmed.contains("+") && !trimmed.contains("(")) {
            return trimmed.split("+").joinToString("") { part -> evaluateExpression(part.trim(), variables) }
        }
        return variables[trimmed] ?: trimmed
    }

    private fun resolveInterpolation(template: String, variables: Map<String, String>): String {
        var result = template
        variables.forEach { (k, v) ->
            result = result
                .replace("\${$k}", v)
                .replace("{$k}", v)
                .replace("\$$k", v)
        }
        return result.replace("\\n", "\n").replace("\\t", "    ")
    }

    private fun checkBalancedDelimiters(code: String, fileName: String): List<SimDiagnostic> {
        val diagnostics = mutableListOf<SimDiagnostic>()
        val braces = code.count { it == '{' } - code.count { it == '}' }
        val parens = code.count { it == '(' } - code.count { it == ')' }
        val brackets = code.count { it == '[' } - code.count { it == ']' }
        if (braces != 0) {
            diagnostics += SimDiagnostic(null, DiagnosticSeverity.ERROR, "Kurungan dakap '{ }' tidak seimbang (beza: $braces).", fileName)
        }
        if (parens != 0) {
            diagnostics += SimDiagnostic(null, DiagnosticSeverity.ERROR, "Kurungan '( )' tidak seimbang (beza: $parens).", fileName)
        }
        if (brackets != 0) {
            diagnostics += SimDiagnostic(null, DiagnosticSeverity.WARN, "Kurungan siku '[ ]' tidak seimbang (beza: $brackets).", fileName)
        }
        return diagnostics
    }

    private fun checkBalancedParensAndBrackets(code: String, fileName: String): List<SimDiagnostic> {
        val diagnostics = mutableListOf<SimDiagnostic>()
        val parens = code.count { it == '(' } - code.count { it == ')' }
        val brackets = code.count { it == '[' } - code.count { it == ']' }
        if (parens != 0) {
            diagnostics += SimDiagnostic(null, DiagnosticSeverity.ERROR, "Kurungan '( )' tidak seimbang (beza: $parens).", fileName)
        }
        if (brackets != 0) {
            diagnostics += SimDiagnostic(null, DiagnosticSeverity.WARN, "Kurungan siku '[ ]' tidak seimbang (beza: $brackets).", fileName)
        }
        return diagnostics
    }

    private fun checkMissingSemicolons(
        lines: List<String>,
        fileName: String,
        prefixes: Set<String>
    ): List<SimDiagnostic> {
        val out = mutableListOf<SimDiagnostic>()
        lines.forEachIndexed { idx, raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("//") || trimmed.startsWith("/*") || trimmed.startsWith("*")) return@forEachIndexed
            if (prefixes.any { trimmed.startsWith(it) } &&
                !trimmed.endsWith(";") &&
                !trimmed.endsWith("{") &&
                !trimmed.endsWith("}") &&
                !trimmed.endsWith(",") &&
                !trimmed.endsWith("(")
            ) {
                out += SimDiagnostic(idx + 1, DiagnosticSeverity.WARN, "Kemungkinan koma bertitik ';' tertinggal.", fileName)
            }
        }
        return out
    }

    fun sampleFileName(language: SimLanguage): String = when (language) {
        SimLanguage.CSHARP -> "Program.cs"
        SimLanguage.PYTHON -> "main.py"
        SimLanguage.RUST -> "main.rs"
        SimLanguage.KOTLIN -> "Main.kt"
        SimLanguage.HTML -> "index.html"
        SimLanguage.JAVASCRIPT -> "app.js"
        SimLanguage.JAVA -> "Main.java"
    }

    fun sampleCode(language: SimLanguage): String = when (language) {
        SimLanguage.CSHARP -> """
            using System;

            class Program
            {
                static void Main(string[] args)
                {
                    string app = "File Z Manager";
                    Console.WriteLine($"Selamat datang ke {app}!");
                    Console.WriteLine("Simulasi C# berjaya dijalankan.");
                }
            }
        """.trimIndent()

        SimLanguage.PYTHON -> """
            app = "File Z Manager"

            def greet():
                print(f"Hai dari Python dalam {app}!")

            if __name__ == "__main__":
                greet()
                for i in range(3):
                    print(f"Langkah simulasi #{i}")
        """.trimIndent()

        SimLanguage.RUST -> """
            fn main() {
                let app = "File Z Manager";
                let status = "OK";
                println!("Hello Rust dari {}!", app);
                println!("Status semakan sintaks: {}", status);
            }
        """.trimIndent()

        SimLanguage.KOTLIN -> """
            fun main() {
                val app = "File Z Manager"
                val versi = "1.0"
                println("Selamat datang ke ${'$'}app v${'$'}versi!")
                println("Simulasi Kotlin sedia untuk GitHub Push.")
            }
        """.trimIndent()

        SimLanguage.HTML -> """
            <!DOCTYPE html>
            <html lang="ms">
            <head>
              <meta charset="utf-8" />
              <title>File Z Preview</title>
              <style>
                body { font-family: sans-serif; background: #070708; color: #f7f7f8; padding: 24px; }
                .card { background: #141417; border: 1px solid #e53935; border-radius: 14px; padding: 18px; }
                button { background: #0b5d3b; color: #fff; border: 0; padding: 10px 16px; border-radius: 8px; font-weight: bold; }
              </style>
            </head>
            <body>
              <div class="card">
                <h2>File Z Manager</h2>
                <p id="msg">Pratonton langsung HTML + JS!</p>
                <button onclick="demo()">Uji JavaScript</button>
              </div>
              <script>
                function demo() {
                  document.getElementById('msg').textContent = 'JavaScript berjaya dijalankan!';
                  console.log('Butang ditekan dalam WebView sandbox.');
                }
              </script>
            </body>
            </html>
        """.trimIndent()

        SimLanguage.JAVASCRIPT -> """
            const app = "File Z Manager";
            const languages = ["C#", "Python", "Rust", "Kotlin", "HTML", "JS", "Java"];

            function info() {
              console.log(`Hai dari ${'$'}{app}!`);
              console.log("Bahasa disokong:", languages.join(", "));
              console.log("Jumlah:", languages.length, "bahasa");
            }

            info();
        """.trimIndent()

        SimLanguage.JAVA -> """
            public class Main {
                public static void main(String[] args) {
                    String app = "File Z Manager";
                    System.out.println("Hello Java dari " + app + "!");
                    System.out.println("Struktur kelas & titik masuk disahkan.");
                }
            }
        """.trimIndent()
    }
}
