package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.example.utils.FormatUtils

object SyntaxHighlighter {

    private val ColorKeyword = Color(0xFFFF7B72)
    private val ColorType = Color(0xFFFFA657)
    private val ColorString = Color(0xFFA5D6FF)
    private val ColorComment = Color(0xFF8B949E)
    private val ColorNumber = Color(0xFF79C0FF)
    private val ColorFunction = Color(0xFFD2A8FF)
    private val ColorAnnotation = Color(0xFF7EE787)
    private val ColorTag = Color(0xFF7EE787)
    private val ColorAttr = Color(0xFF79C0FF)
    private val ColorDefault = Color(0xFFF3F4F6)

    private val cStyleKeywords = setOf(
        "fun", "val", "var", "class", "interface", "object", "enum", "sealed", "data",
        "override", "open", "abstract", "private", "public", "protected", "internal",
        "return", "if", "else", "when", "for", "while", "do", "break", "continue",
        "in", "is", "as", "try", "catch", "finally", "throw", "import", "package",
        "suspend", "companion", "lateinit", "by", "true", "false", "null", "this", "super",
        "void", "static", "final", "extends", "implements", "new", "switch", "case", "default",
        "using", "namespace", "async", "await", "struct", "readonly", "get", "set",
        "fn", "let", "mut", "pub", "impl", "trait", "match", "use", "mod", "crate", "self",
        "const", "export", "function", "typeof", "undefined", "extends", "yield", "from",
        "int", "long", "double", "float", "boolean", "bool", "char", "string", "byte"
    )

    private val pythonKeywords = setOf(
        "def", "class", "return", "if", "elif", "else", "for", "while", "break", "continue",
        "pass", "import", "from", "as", "try", "except", "finally", "raise", "with",
        "lambda", "yield", "async", "await", "in", "is", "not", "and", "or",
        "True", "False", "None", "self", "global", "nonlocal", "assert", "del"
    )

    private val sqlKeywords = setOf(
        "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE",
        "CREATE", "TABLE", "DROP", "ALTER", "JOIN", "INNER", "LEFT", "RIGHT", "ON",
        "GROUP", "BY", "ORDER", "ASC", "DESC", "LIMIT", "AND", "OR", "NOT", "NULL", "AS",
        "select", "from", "where", "insert", "into", "values", "update", "set", "delete",
        "create", "table", "drop", "alter", "join", "inner", "left", "right", "on",
        "group", "by", "order", "asc", "desc", "limit", "and", "or", "not", "null", "as"
    )

    fun detectLanguageLabel(fileName: String): String {
        return when (FormatUtils.fileExtension(fileName)) {
            "kt", "kts" -> "KOTLIN"
            "java" -> "JAVA"
            "cs" -> "C#"
            "py" -> "PYTHON"
            "rs" -> "RUST"
            "js", "mjs", "cjs" -> "JAVASCRIPT"
            "jsx" -> "JSX"
            "ts" -> "TYPESCRIPT"
            "tsx" -> "TSX"
            "html", "htm" -> "HTML"
            "xml", "svg" -> "XML"
            "css", "scss" -> "CSS"
            "json" -> "JSON"
            "yaml", "yml" -> "YAML"
            "toml" -> "TOML"
            "md", "markdown" -> "MARKDOWN"
            "sh", "bash", "zsh" -> "SHELL"
            "sql" -> "SQL"
            "c", "h" -> "C"
            "cpp", "hpp", "cc" -> "C++"
            "gradle" -> "GRADLE"
            "properties", "ini", "env" -> "CONFIG"
            else -> "TEKS"
        }
    }

    fun highlight(code: String, fileName: String): AnnotatedString {
        val ext = FormatUtils.fileExtension(fileName)
        val maxLen = 60_000
        val head = if (code.length > maxLen) code.substring(0, maxLen) else code
        val tail = if (code.length > maxLen) code.substring(maxLen) else ""

        return buildAnnotatedString {
            append(head)
            addStyle(SpanStyle(color = ColorDefault), 0, head.length)

            when (ext) {
                "html", "htm", "xml", "svg" -> highlightMarkup(this, head)
                "json" -> highlightJson(this, head)
                "py", "sh", "bash", "zsh", "yaml", "yml", "toml", "properties", "ini", "env" ->
                    highlightHashLanguage(this, head, ext)
                "md", "markdown" -> highlightMarkdown(this, head)
                else -> highlightCStyle(this, head, ext)
            }

            if (tail.isNotEmpty()) {
                val start = length
                append(tail)
                addStyle(SpanStyle(color = ColorDefault), start, length)
            }
        }
    }

    private fun highlightCStyle(builder: AnnotatedString.Builder, text: String, ext: String) {
        val keywords = if (ext == "sql") sqlKeywords else cStyleKeywords
        val len = text.length
        var i = 0
        while (i < len) {
            val ch = text[i]
            // Line comment //
            if (ch == '/' && i + 1 < len && text[i + 1] == '/') {
                val end = text.indexOf('\n', i).let { if (it < 0) len else it }
                builder.addStyle(SpanStyle(color = ColorComment, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }
            // SQL -- comment
            if (ext == "sql" && ch == '-' && i + 1 < len && text[i + 1] == '-') {
                val end = text.indexOf('\n', i).let { if (it < 0) len else it }
                builder.addStyle(SpanStyle(color = ColorComment, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }
            // Block comment /* ... */
            if (ch == '/' && i + 1 < len && text[i + 1] == '*') {
                val end = text.indexOf("*/", i + 2).let { if (it < 0) len else it + 2 }
                builder.addStyle(SpanStyle(color = ColorComment, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }
            // Strings ", ', `
            if (ch == '"' || ch == '\'' || ch == '`') {
                val quote = ch
                var j = i + 1
                while (j < len) {
                    if (text[j] == '\\') {
                        j += 2
                        continue
                    }
                    if (text[j] == quote) {
                        j++
                        break
                    }
                    if (quote != '`' && text[j] == '\n') break
                    j++
                }
                builder.addStyle(SpanStyle(color = ColorString), i, j.coerceAtMost(len))
                i = j
                continue
            }
            // Annotations @Foo
            if (ch == '@' && i + 1 < len && (text[i + 1].isLetter() || text[i + 1] == '_')) {
                var j = i + 1
                while (j < len && (text[j].isLetterOrDigit() || text[j] == '_')) j++
                builder.addStyle(SpanStyle(color = ColorAnnotation), i, j)
                i = j
                continue
            }
            // Numbers
            if (ch.isDigit() && (i == 0 || !text[i - 1].isLetterOrDigit())) {
                var j = i
                while (j < len && (text[j].isLetterOrDigit() || text[j] == '.' || text[j] == '_')) j++
                builder.addStyle(SpanStyle(color = ColorNumber), i, j)
                i = j
                continue
            }
            // Identifiers / Keywords / Types / Functions
            if (ch.isLetter() || ch == '_') {
                var j = i
                while (j < len && (text[j].isLetterOrDigit() || text[j] == '_')) j++
                val word = text.substring(i, j)
                when {
                    word in keywords -> {
                        builder.addStyle(SpanStyle(color = ColorKeyword, fontWeight = FontWeight.SemiBold), i, j)
                    }
                    j < len && text[j] == '(' -> {
                        builder.addStyle(SpanStyle(color = ColorFunction), i, j)
                    }
                    word.first().isUpperCase() -> {
                        builder.addStyle(SpanStyle(color = ColorType), i, j)
                    }
                }
                i = j
                continue
            }
            i++
        }
    }

    private fun highlightHashLanguage(builder: AnnotatedString.Builder, text: String, ext: String) {
        val len = text.length
        var i = 0
        while (i < len) {
            val ch = text[i]
            // # comment
            if (ch == '#') {
                val end = text.indexOf('\n', i).let { if (it < 0) len else it }
                builder.addStyle(SpanStyle(color = ColorComment, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }
            // Strings
            if (ch == '"' || ch == '\'') {
                val quote = ch
                var j = i + 1
                while (j < len) {
                    if (text[j] == '\\') {
                        j += 2
                        continue
                    }
                    if (text[j] == quote) {
                        j++
                        break
                    }
                    if (text[j] == '\n') break
                    j++
                }
                builder.addStyle(SpanStyle(color = ColorString), i, j.coerceAtMost(len))
                i = j
                continue
            }
            // Python decorators @...
            if (ext == "py" && ch == '@' && i + 1 < len && text[i + 1].isLetter()) {
                var j = i + 1
                while (j < len && (text[j].isLetterOrDigit() || text[j] == '_')) j++
                builder.addStyle(SpanStyle(color = ColorAnnotation), i, j)
                i = j
                continue
            }
            // Numbers
            if (ch.isDigit() && (i == 0 || !text[i - 1].isLetterOrDigit())) {
                var j = i
                while (j < len && (text[j].isLetterOrDigit() || text[j] == '.' || text[j] == '_')) j++
                builder.addStyle(SpanStyle(color = ColorNumber), i, j)
                i = j
                continue
            }
            // Words
            if (ch.isLetter() || ch == '_') {
                var j = i
                while (j < len && (text[j].isLetterOrDigit() || text[j] == '_' || text[j] == '-')) j++
                val word = text.substring(i, j)
                if (ext == "py") {
                    when {
                        word in pythonKeywords -> builder.addStyle(SpanStyle(color = ColorKeyword, fontWeight = FontWeight.SemiBold), i, j)
                        j < len && text[j] == '(' -> builder.addStyle(SpanStyle(color = ColorFunction), i, j)
                        word.first().isUpperCase() -> builder.addStyle(SpanStyle(color = ColorType), i, j)
                    }
                } else if (j < len && (text[j] == ':' || text[j] == '=')) {
                    builder.addStyle(SpanStyle(color = ColorAttr), i, j)
                }
                i = j
                continue
            }
            i++
        }
    }

    private fun highlightJson(builder: AnnotatedString.Builder, text: String) {
        val len = text.length
        var i = 0
        while (i < len) {
            val ch = text[i]
            if (ch == '"') {
                var j = i + 1
                while (j < len) {
                    if (text[j] == '\\') {
                        j += 2
                        continue
                    }
                    if (text[j] == '"') {
                        j++
                        break
                    }
                    if (text[j] == '\n') break
                    j++
                }
                val end = j.coerceAtMost(len)
                var k = end
                while (k < len && text[k] == ' ') k++
                val isKey = k < len && text[k] == ':'
                builder.addStyle(SpanStyle(color = if (isKey) ColorAttr else ColorString), i, end)
                i = end
                continue
            }
            if (ch.isDigit() || (ch == '-' && i + 1 < len && text[i + 1].isDigit())) {
                var j = i + 1
                while (j < len && (text[j].isDigit() || text[j] in setOf('.', 'e', 'E', '+', '-'))) j++
                builder.addStyle(SpanStyle(color = ColorNumber), i, j)
                i = j
                continue
            }
            if (ch.isLetter()) {
                var j = i
                while (j < len && text[j].isLetter()) j++
                val word = text.substring(i, j)
                if (word == "true" || word == "false" || word == "null") {
                    builder.addStyle(SpanStyle(color = ColorKeyword, fontWeight = FontWeight.SemiBold), i, j)
                }
                i = j
                continue
            }
            i++
        }
    }

    private fun highlightMarkup(builder: AnnotatedString.Builder, text: String) {
        val len = text.length
        var i = 0
        while (i < len) {
            if (text.startsWith("<!--", i)) {
                val end = text.indexOf("-->", i + 4).let { if (it < 0) len else it + 3 }
                builder.addStyle(SpanStyle(color = ColorComment, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }
            if (text[i] == '<') {
                var j = i + 1
                if (j < len && (text[j] == '/' || text[j] == '!')) j++
                val tagStart = j
                while (j < len && !text[j].isWhitespace() && text[j] != '>' && text[j] != '/') j++
                if (j > tagStart) {
                    builder.addStyle(SpanStyle(color = ColorTag, fontWeight = FontWeight.SemiBold), tagStart, j)
                }
                while (j < len && text[j] != '>') {
                    if (text[j] == '"' || text[j] == '\'') {
                        val q = text[j]
                        var s = j + 1
                        while (s < len && text[s] != q && text[s] != '\n') s++
                        if (s < len && text[s] == q) s++
                        builder.addStyle(SpanStyle(color = ColorString), j, s.coerceAtMost(len))
                        j = s
                    } else if (text[j].isLetter() || text[j] == ':' || text[j] == '-') {
                        val aStart = j
                        while (j < len && (text[j].isLetterOrDigit() || text[j] in setOf(':', '-', '_', '.'))) j++
                        if (j < len && text[j] == '=') {
                            builder.addStyle(SpanStyle(color = ColorAttr), aStart, j)
                        }
                    } else {
                        j++
                    }
                }
                i = (j + 1).coerceAtMost(len)
                continue
            }
            i++
        }
    }

    private fun highlightMarkdown(builder: AnnotatedString.Builder, text: String) {
        var idx = 0
        val lines = text.split('\n')
        for (line in lines) {
            val lineEnd = idx + line.length
            when {
                line.startsWith("#") -> builder.addStyle(SpanStyle(color = ColorKeyword, fontWeight = FontWeight.Bold), idx, lineEnd)
                line.startsWith("```") -> builder.addStyle(SpanStyle(color = ColorAnnotation), idx, lineEnd)
                line.trimStart().startsWith("-") || line.trimStart().startsWith("*") ->
                    builder.addStyle(SpanStyle(color = ColorType), idx, (idx + 2).coerceAtMost(lineEnd))
            }
            idx = lineEnd + 1
        }
    }
}
