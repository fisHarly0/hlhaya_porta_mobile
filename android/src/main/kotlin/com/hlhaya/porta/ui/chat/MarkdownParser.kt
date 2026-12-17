package com.hlhaya.porta.ui.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.theme.PortaColors
import com.hlhaya.porta.ui.theme.PortaType

sealed interface MsgBlock {
    data class Heading(val level: Int, val text: String) : MsgBlock
    data class Paragraph(val text: String) : MsgBlock
    data class Bullet(val prefix: String, val text: String) : MsgBlock
    data class Quote(val text: String) : MsgBlock
    data class Code(val lang: String, val code: String, val closed: Boolean) : MsgBlock
    data class Math(val raw: String, val pending: Boolean) : MsgBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MsgBlock
    data object Rule : MsgBlock
}

fun parseMarkdownBlocks(raw: String, streaming: Boolean): List<MsgBlock> {
    if (raw.isEmpty()) return emptyList()
    val lines = raw.replace("\r\n", "\n").split('\n')
    val out = ArrayList<MsgBlock>()
    val para = StringBuilder()
    fun flushPara() {
        if (para.isNotEmpty()) {
            out.add(MsgBlock.Paragraph(para.toString()))
            para.clear()
        }
    }
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            flushPara()
            val fence = trimmed.take(3)
            val lang = trimmed.drop(3).trim()
            val buf = StringBuilder()
            var closed = false
            i++
            while (i < lines.size) {
                if (lines[i].trim().startsWith(fence)) {
                    closed = true
                    i++
                    break
                }
                if (buf.isNotEmpty()) buf.append('\n')
                buf.append(lines[i])
                i++
            }
            out.add(MsgBlock.Code(lang, buf.toString(), closed))
            continue
        }
        if (trimmed.startsWith("$$")) {
            flushPara()
            val after = trimmed.drop(2)
            if (after.endsWith("$$") && after.length >= 2) {
                out.add(MsgBlock.Math(after.dropLast(2).trim(), false))
                i++
                continue
            }
            val buf = StringBuilder()
            if (after.isNotBlank()) buf.append(after)
            var closed = false
            i++
            while (i < lines.size) {
                val cur = lines[i].trim()
                if (cur.endsWith("$$")) {
                    val before = cur.dropLast(2)
                    if (before.isNotBlank()) {
                        if (buf.isNotEmpty()) buf.append('\n')
                        buf.append(before)
                    }
                    closed = true
                    i++
                    break
                }
                if (buf.isNotEmpty()) buf.append('\n')
                buf.append(lines[i])
                i++
            }
            out.add(MsgBlock.Math(buf.toString().trim(), !closed && streaming))
            continue
        }
        if (trimmed.isEmpty()) {
            flushPara()
            i++
            continue
        }
        if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
            flushPara()
            out.add(MsgBlock.Rule)
            i++
            continue
        }
        if (trimmed.startsWith("#")) {
            val hashes = trimmed.takeWhile { it == '#' }.length
            if (hashes in 1..4 && trimmed.length > hashes && trimmed[hashes] == ' ') {
                flushPara()
                out.add(MsgBlock.Heading(hashes, trimmed.drop(hashes + 1).trim()))
                i++
                continue
            }
        }
        if (trimmed.startsWith("> ")) {
            flushPara()
            val q = StringBuilder(trimmed.drop(2))
            i++
            while (i < lines.size && lines[i].trim().startsWith("> ")) {
                q.append('\n').append(lines[i].trim().drop(2))
                i++
            }
            out.add(MsgBlock.Quote(q.toString()))
            continue
        }
        if (trimmed.startsWith("|") && i + 1 < lines.size && lines[i + 1].trim().let { it.startsWith("|") && it.contains("---") }) {
            flushPara()
            val headers = splitTableRow(trimmed)
            val rows = mutableListOf<List<String>>()
            i += 2
            while (i < lines.size && lines[i].trim().startsWith("|")) {
                rows.add(splitTableRow(lines[i].trim()))
                i++
            }
            out.add(MsgBlock.Table(headers, rows))
            continue
        }
        val bulletMatch = Regex("^([-*•]|\\d+\\.)\\s+(.*)$").matchEntire(trimmed)
        if (bulletMatch != null) {
            flushPara()
            val marker = bulletMatch.groupValues[1]
            out.add(MsgBlock.Bullet(if (marker in listOf("-", "*")) "•" else marker, bulletMatch.groupValues[2]))
            i++
            continue
        }
        if (para.isNotEmpty()) para.append('\n')
        para.append(line)
        i++
    }
    flushPara()
    return out
}

private fun splitTableRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }

fun buildInlineStyled(text: String, colors: PortaColors): AnnotatedString = buildAnnotatedString {
    appendInlineStyled(text, colors, depth = 0)
}

private fun AnnotatedString.Builder.appendInlineStyled(text: String, colors: PortaColors, depth: Int) {
    if (depth > 4) {
        append(text)
        return
    }
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = colors.text)) {
                        appendInlineStyled(text.substring(i + 2, end), colors, depth + 1)
                    }
                    i = end + 2
                } else {
                    append(text[i++])
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = PortaType.mono.fontSize,
                            color = colors.textMono,
                            background = colors.surfaceSunken,
                        )
                    ) {
                        append(" ${text.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    append(text[i++])
                }
            }
            text[i] == '$' && (i == 0 || text[i - 1] != '\\') -> {
                val end = text.indexOf('$', i + 1)
                if (end > i + 1 && !text.substring(i + 1, end).contains('\n')) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Serif, color = colors.text)) {
                        append(formatLatexReadable(text.substring(i + 1, end)))
                    }
                    i = end + 1
                } else {
                    append(text[i++])
                }
            }
            text[i] == '*' && !text.startsWith("**", i) -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1 && !text.substring(i + 1, end).contains('\n')) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        appendInlineStyled(text.substring(i + 1, end), colors, depth + 1)
                    }
                    i = end + 1
                } else {
                    append(text[i++])
                }
            }
            else -> append(text[i++])
        }
    }
}

private val CODE_KEYWORDS = setOf(
    "fun", "val", "var", "class", "object", "interface", "return", "if", "else", "when", "for", "while",
    "import", "package", "private", "public", "internal", "override", "suspend", "data", "sealed",
    "const", "let", "function", "async", "await", "export", "default", "from", "try", "catch",
    "def", "lambda", "with", "as", "in", "not", "and", "or", "true", "false", "null", "None",
    "True", "False", "select", "where", "join", "group", "order", "insert", "update", "delete",
    "fn", "pub", "mut", "struct", "enum", "impl", "match", "func", "go", "defer", "void", "static", "final",
)

fun highlightCode(lang: String, src: String, colors: PortaColors): AnnotatedString {
    if (src.isEmpty() || src.length > 24000) return AnnotatedString(src)
    val kwColor = if (colors.isDark) Color(0xFFEDAAEC) else Color(0xFF893E87)
    val strColor = if (colors.isDark) Color(0xFF97DEC1) else Color(0xFF11664B)
    val cmtColor = if (colors.isDark) Color(0xFF8C9B94) else Color(0xFF6B7370)
    val numColor = if (colors.isDark) Color(0xFFFFBB89) else Color(0xFF9A4B12)
    val callColor = if (colors.isDark) Color(0xFF9ECAFF) else Color(0xFF245D9A)
    val hashLang = lang.lowercase() in setOf("py", "python", "sh", "bash", "zsh", "yaml", "yml", "rb", "ruby")
    return buildAnnotatedString {
        append(src)
        var i = 0
        var spans = 0
        while (i < src.length && spans < 900) {
            val start = i
            val c = src[i++]
            val style: Color? = when {
                (hashLang && c == '#') || src.startsWith("//", start) || src.startsWith("--", start) -> {
                    i = src.indexOf('\n', i).let { if (it < 0) src.length else it }
                    cmtColor
                }
                src.startsWith("/*", start) -> {
                    i = src.indexOf("*/", i + 1).let { if (it < 0) src.length else it + 2 }
                    cmtColor
                }
                c == '"' || c == '\'' || c == '`' -> {
                    while (i < src.length) {
                        val ch = src[i++]
                        if (ch == c || (ch == '\n' && c != '`')) break
                        if (ch == '\\' && i < src.length) i++
                    }
                    strColor
                }
                c.isDigit() -> {
                    while (i < src.length && (src[i].isLetterOrDigit() || src[i] == '.')) i++
                    numColor
                }
                c.isLetter() || c == '_' -> {
                    while (i < src.length && (src[i].isLetterOrDigit() || src[i] == '_')) i++
                    val word = src.substring(start, i)
                    when {
                        word in CODE_KEYWORDS || word.lowercase() in CODE_KEYWORDS -> kwColor
                        i < src.length && src[i] == '(' -> callColor
                        else -> null
                    }
                }
                else -> null
            }
            if (style != null) {
                addStyle(SpanStyle(color = style), start, i)
                spans++
            }
        }
    }
}

private val LATEX_MAP = listOf(
    "\\varepsilon" to "ε", "\\varphi" to "φ", "\\Rightarrow" to "⇒", "\\rightarrow" to "→",
    "\\leftarrow" to "←", "\\alpha" to "α", "\\beta" to "β", "\\gamma" to "γ", "\\delta" to "δ",
    "\\epsilon" to "ε", "\\zeta" to "ζ", "\\eta" to "η", "\\theta" to "θ", "\\kappa" to "κ",
    "\\lambda" to "λ", "\\mu" to "μ", "\\nu" to "ν", "\\xi" to "ξ", "\\pi" to "π", "\\rho" to "ρ",
    "\\sigma" to "σ", "\\tau" to "τ", "\\phi" to "φ", "\\chi" to "χ", "\\psi" to "ψ", "\\omega" to "ω",
    "\\Gamma" to "Γ", "\\Delta" to "Δ", "\\Theta" to "Θ", "\\Lambda" to "Λ", "\\Pi" to "Π",
    "\\Sigma" to "Σ", "\\Phi" to "Φ", "\\Psi" to "Ψ", "\\Omega" to "Ω",
    "\\times" to "×", "\\cdot" to "·", "\\div" to "÷", "\\pm" to "±", "\\mp" to "∓",
    "\\leq" to "≤", "\\le" to "≤", "\\geq" to "≥", "\\ge" to "≥", "\\neq" to "≠", "\\approx" to "≈",
    "\\equiv" to "≡", "\\propto" to "∝", "\\infty" to "∞", "\\sum" to "∑", "\\prod" to "∏",
    "\\int" to "∫", "\\partial" to "∂", "\\nabla" to "∇", "\\to" to "→", "\\in" to "∈", "\\subset" to "⊂",
)

private fun readBraceGroup(s: String, openIdx: Int): Pair<String, Int>? {
    if (openIdx >= s.length || s[openIdx] != '{') return null
    var depth = 0
    for (i in openIdx until s.length) {
        if (s[i] == '{') depth++
        else if (s[i] == '}') {
            depth--
            if (depth == 0) return s.substring(openIdx + 1, i) to (i + 1)
        }
    }
    return null
}

private fun wrapMathTerm(expr: String): String {
    val t = expr.trim()
    return if (t.length <= 2 || (t.startsWith("(") && t.endsWith(")"))) t else "($t)"
}

fun formatLatexReadable(raw: String, depth: Int = 0): String {
    if (depth > 8) return raw
    val sb = StringBuilder(raw.length)
    var i = 0
    while (i < raw.length) {
        when {
            raw.startsWith("\\frac", i) -> {
                var pos = i + 5
                while (pos < raw.length && raw[pos] == ' ') pos++
                val g1 = readBraceGroup(raw, pos)
                val g2 = g1?.let {
                    var p2 = it.second
                    while (p2 < raw.length && raw[p2] == ' ') p2++
                    readBraceGroup(raw, p2)
                }
                if (g1 != null && g2 != null) {
                    val num = formatLatexReadable(g1.first, depth + 1).trim()
                    val den = formatLatexReadable(g2.first, depth + 1).trim()
                    sb.append(wrapMathTerm(num)).append(" / ").append(wrapMathTerm(den))
                    i = g2.second
                } else {
                    sb.append(raw[i++])
                }
            }
            raw.startsWith("\\sqrt", i) -> {
                var pos = i + 5
                while (pos < raw.length && raw[pos] == ' ') pos++
                val g = readBraceGroup(raw, pos)
                if (g != null) {
                    val inner = formatLatexReadable(g.first, depth + 1).trim()
                    sb.append("√").append(if (inner.length <= 1) inner else "($inner)")
                    i = g.second
                } else {
                    sb.append('√')
                    i += 5
                }
            }
            raw.startsWith("\\left", i) -> i += 5
            raw.startsWith("\\right", i) -> i += 6
            else -> sb.append(raw[i++])
        }
    }
    var out = sb.toString()
    LATEX_MAP.forEach { (k, v) -> out = out.replace(k, v) }
    return out.replace("{", "").replace("}", "").replace(Regex("\\s+"), " ").trim()
}
