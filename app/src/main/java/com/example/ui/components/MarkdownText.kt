package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp

/**
 * Normalizes common LaTeX math snippets into crisp readable Unicode formulas so Arabic
 * students never see raw `\frac`, `\times`, `\sqrt`, or `$$` tokens in AI replies,
 * while strictly preserving fenced code blocks and inline code verbatim.
 */
fun normalizeAiMathAndSymbols(raw: String): String {
    val normalizedNewlines = raw.replace("\r\n", "\n").replace('\r', '\n')
    val protectedParts = mutableListOf<String>()
    // Protect fenced code blocks (```...```) and inline code (`...`) before math cleanup
    val codeRegex = Regex("""```[\s\S]*?(?:```|$)|`[^`\n]+`""")
    val tokenized = codeRegex.replace(normalizedNewlines) { match ->
        val token = "§§CODE_${protectedParts.size}§§"
        protectedParts.add(match.value)
        token
    }

    var out = tokenized
    // Unwrap display and inline math delimiters cleanly
    out = out.replace(Regex("""\$\$([\s\S]*?)\$\$""")) { m ->
        "\n" + cleanLatexBody(m.groupValues[1].trim()) + "\n"
    }
    out = out.replace(Regex("""\\\[([\s\S]*?)\\\]""")) { m ->
        "\n" + cleanLatexBody(m.groupValues[1].trim()) + "\n"
    }
    out = out.replace(Regex("""\\\(([\s\S]*?)\\\)""")) { m ->
        cleanLatexBody(m.groupValues[1].trim())
    }
    // Single $...$ inline math (avoid colliding with currency like $10)
    out = out.replace(Regex("""\$([^\n$]{1,120})\$""")) { m ->
        val inner = m.groupValues[1]
        if (inner.all { it.isDigit() || it == '.' || it == ',' || it == ' ' }) {
            m.value
        } else {
            cleanLatexBody(inner.trim())
        }
    }

    // Handle any stray standalone LaTeX commands even outside $ delimiters
    if (out.contains('\\')) {
        out = cleanLatexBody(out)
    }

    // Restore protected code blocks verbatim
    protectedParts.forEachIndexed { idx, original ->
        out = out.replace("§§CODE_${idx}§§", original)
    }
    return out
}

private fun cleanLatexBody(input: String): String {
    var s = input
    // \text{...}, \mathrm{...}, \mathbf{...}
    val wrapCmd = Regex("""\\(?:text|mathrm|mathbf|mathit|operatorname|textbf|textit)\{([^{}]*)\}""")
    repeat(3) { s = wrapCmd.replace(s) { it.groupValues[1] } }

    // \frac{a}{b} -> (a / b)
    val fracCmd = Regex("""\\d?frac\{([^{}]*)\}\{([^{}]*)\}""")
    repeat(3) { s = fracCmd.replace(s) { "(${it.groupValues[1].trim()} ÷ ${it.groupValues[2].trim()})" } }

    // \sqrt{x} -> √(x)
    val sqrtCmd = Regex("""\\sqrt\{([^{}]*)\}""")
    repeat(2) { s = sqrtCmd.replace(s) { "√(${it.groupValues[1].trim()})" } }

    val replacements = listOf(
        "\\times" to "×",
        "\\cdot" to "·",
        "\\div" to "÷",
        "\\pm" to "±",
        "\\mp" to "∓",
        "\\leq" to "≤",
        "\\le" to "≤",
        "\\geq" to "≥",
        "\\ge" to "≥",
        "\\neq" to "≠",
        "\\ne" to "≠",
        "\\approx" to "≈",
        "\\equiv" to "≡",
        "\\propto" to "∝",
        "\\infty" to "∞",
        "\\Rightarrow" to "⇒",
        "\\rightarrow" to "→",
        "\\to" to "→",
        "\\leftarrow" to "←",
        "\\leftrightarrow" to "↔",
        "\\alpha" to "α",
        "\\beta" to "β",
        "\\gamma" to "γ",
        "\\delta" to "δ",
        "\\Delta" to "Δ",
        "\\theta" to "θ",
        "\\lambda" to "λ",
        "\\mu" to "μ",
        "\\pi" to "π",
        "\\rho" to "ρ",
        "\\sigma" to "σ",
        "\\Sigma" to "Σ",
        "\\omega" to "ω",
        "\\Omega" to "Ω",
        "\\phi" to "φ",
        "\\degree" to "°",
        "^\\circ" to "°",
        "\\circ" to "°",
        "\\sum" to "∑",
        "\\int" to "∫",
        "\\partial" to "∂",
        "\\nabla" to "∇",
        "\\left" to "",
        "\\right" to "",
        "\\quad" to " ",
        "\\," to " ",
        "\\;" to " ",
        "\\!" to "",
    )
    for ((k, v) in replacements) {
        s = s.replace(k, v)
    }

    // Common exponents
    s = s.replace(Regex("""\^\{?2\}?(?![0-9])"""), "²")
    s = s.replace(Regex("""\^\{?3\}?(?![0-9])"""), "³")
    s = s.replace(Regex("""\^\{?0\}?(?![0-9])"""), "⁰")
    s = s.replace(Regex("""\^\{?1\}?(?![0-9])"""), "¹")
    // Strip leftover unmatched brace escapes around short tokens
    s = s.replace("\\{", "{").replace("\\}", "}").replace("\\%", "%")
    return s
}

/**
 * Strips markdown & LaTeX formatting so Copy and Text-to-Speech output clean natural Arabic.
 */
fun cleanAiTextForCopyOrSpeech(raw: String): String {
    val normalized = normalizeAiMathAndSymbols(raw)
    return normalized
        .replace(Regex("""```[a-zA-Z0-9]*\n?"""), "")
        .replace("```", "")
        .replace(Regex("""(?m)^\s*#{1,6}\s+"""), "")
        .replace(Regex("""(?m)^\s*>\s?"""), "")
        .replace(Regex("""(?m)^\s*[-*_]{3,}\s*$"""), "")
        .replace("***", "")
        .replace("**", "")
        .replace("*", "")
        .replace("`", "")
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()
}

/**
 * Production-grade Arabic/RTL markdown renderer for the AI tutor.
 * Handles headings, bold, italic, inline code, bullet & numbered lists, tables,
 * blockquotes, horizontal dividers, code fences, and LaTeX→Unicode math cleanup.
 */
@Composable
fun MarkdownText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val cleaned = remember(text) { normalizeAiMathAndSymbols(text) }
    val blocks = remember(cleaned) { parseMarkdown(cleaned) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> Text(
                    text = inline(block.text),
                    style = (if (block.level <= 2) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        MaterialTheme.typography.titleSmall
                    }).copy(textDirection = TextDirection.ContentOrRtl),
                    fontWeight = FontWeight.Bold,
                    color = color,
                )

                is MdBlock.Paragraph -> Text(
                    text = inline(block.text),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        textDirection = TextDirection.ContentOrRtl,
                    ),
                    color = color,
                )

                is MdBlock.Quote -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                            RoundedCornerShape(10.dp),
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .fillMaxHeight()
                            .background(
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp),
                            ),
                    )
                    Text(
                        text = inline(block.text),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDirection = TextDirection.ContentOrRtl,
                        ),
                        color = color,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }

                is MdBlock.Divider -> HorizontalDivider(
                    thickness = 0.8.dp,
                    color = color.copy(alpha = 0.16f),
                    modifier = Modifier.padding(vertical = 2.dp),
                )

                is MdBlock.Bullet -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    block.items.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = inline(item),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDirection = TextDirection.ContentOrRtl,
                                ),
                                color = color,
                                modifier = Modifier
                                    .padding(start = 7.dp)
                                    .weight(1f),
                            )
                        }
                    }
                }

                is MdBlock.Numbered -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    block.items.forEachIndexed { index, item ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${index + 1}.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(24.dp),
                            )
                            Text(
                                text = inline(item),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDirection = TextDirection.ContentOrRtl,
                                ),
                                color = color,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                is MdBlock.Code -> {
                    @Suppress("DEPRECATION")
                    val clipboard = LocalClipboardManager.current
                    var copied by remember(block.text) { mutableStateOf(false) }
                    LaunchedEffectReset(copied) { copied = false }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                                    .padding(start = 10.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = block.language.ifBlank { "code" }.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(block.text))
                                        copied = true
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                        contentDescription = "نسخ الكود",
                                        tint = if (copied) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = block.text,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDirection = TextDirection.Ltr,
                                ),
                                fontFamily = FontFamily.Monospace,
                                color = color,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(10.dp),
                            )
                        }
                    }
                }

                is MdBlock.Table -> Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                                .padding(vertical = 6.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            block.headers.forEach { h ->
                                Text(
                                    text = inline(h),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = color,
                                    modifier = Modifier.width(110.dp),
                                )
                            }
                        }
                        block.rows.forEachIndexed { rIdx, row ->
                            if (rIdx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                block.headers.indices.forEach { cIdx ->
                                    val cell = row.getOrElse(cIdx) { "" }
                                    Text(
                                        text = inline(cell),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = color,
                                        modifier = Modifier.width(110.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data object Divider : MdBlock
    data class Bullet(val items: List<String>) : MdBlock
    data class Numbered(val items: List<String>) : MdBlock
    data class Code(val text: String, val language: String = "") : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
}

private val NUMBERED = Regex("""^\s*(\d{1,2})[.)\-]\s+(.*)$""")
private val BULLET = Regex("""^\s*[-*•+]\s+(.*)$""")
private val HEADING = Regex("""^\s*(#{1,6})\s+(.*)$""")
private val HR_RULE = Regex("""^\s*([-*_]){3,}\s*$""")
private val TABLE_SEP = Regex("""^\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)+\|?$""")

private fun splitTableRow(line: String): List<String> =
    line.trim()
        .removePrefix("|")
        .removeSuffix("|")
        .split('|')
        .map { it.trim() }

private fun parseMarkdown(raw: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val paragraph = StringBuilder()
    val bullets = mutableListOf<String>()
    val numbers = mutableListOf<String>()
    val code = StringBuilder()
    var codeLang = ""
    var inCode = false

    fun flushParagraph() {
        if (paragraph.isNotBlank()) {
            blocks.add(MdBlock.Paragraph(paragraph.toString().trim()))
        }
        paragraph.setLength(0)
    }

    fun flushBullets() {
        if (bullets.isNotEmpty()) blocks.add(MdBlock.Bullet(bullets.toList()))
        bullets.clear()
    }

    fun flushNumbers() {
        if (numbers.isNotEmpty()) blocks.add(MdBlock.Numbered(numbers.toList()))
        numbers.clear()
    }

    fun flushLists() {
        flushBullets()
        flushNumbers()
    }

    val lines = raw.split('\n')
    var i = 0
    while (i < lines.size) {
        val line = lines[i].trimEnd()
        val trimmed = line.trim()

        if (trimmed.startsWith("```")) {
            if (inCode) {
                blocks.add(MdBlock.Code(code.toString().trimEnd(), codeLang))
                code.setLength(0)
                codeLang = ""
                inCode = false
            } else {
                flushParagraph()
                flushLists()
                codeLang = trimmed.removePrefix("```").trim().take(24)
                inCode = true
            }
            i++
            continue
        }
        if (inCode) {
            code.append(line).append('\n')
            i++
            continue
        }
        if (trimmed.isEmpty()) {
            flushParagraph()
            flushLists()
            i++
            continue
        }

        // Markdown Table detection: header line + separator line
        if (trimmed.contains('|') && i + 1 < lines.size && TABLE_SEP.matches(lines[i + 1].trim())) {
            flushParagraph()
            flushLists()
            val headers = splitTableRow(trimmed)
            val rows = mutableListOf<List<String>>()
            i += 2
            while (i < lines.size && lines[i].contains('|') && lines[i].isNotBlank()) {
                rows.add(splitTableRow(lines[i]))
                i++
            }
            if (headers.isNotEmpty()) {
                blocks.add(MdBlock.Table(headers, rows))
            }
            continue
        }

        if (HR_RULE.matches(trimmed)) {
            flushParagraph()
            flushLists()
            blocks.add(MdBlock.Divider)
            i++
            continue
        }

        if (trimmed.startsWith(">")) {
            flushParagraph()
            flushLists()
            blocks.add(MdBlock.Quote(trimmed.removePrefix(">").trim()))
            i++
            continue
        }

        val heading = HEADING.find(trimmed)
        if (heading != null) {
            flushParagraph()
            flushLists()
            blocks.add(MdBlock.Heading(heading.groupValues[1].length, heading.groupValues[2]))
            i++
            continue
        }
        val numbered = NUMBERED.find(trimmed)
        if (numbered != null) {
            flushParagraph()
            flushBullets()
            numbers.add(numbered.groupValues[2])
            i++
            continue
        }
        val bullet = BULLET.find(trimmed)
        if (bullet != null) {
            flushParagraph()
            flushNumbers()
            bullets.add(bullet.groupValues[1])
            i++
            continue
        }
        flushLists()
        if (paragraph.isNotEmpty()) paragraph.append(' ')
        paragraph.append(trimmed)
        i++
    }

    if (inCode && code.isNotBlank()) blocks.add(MdBlock.Code(code.toString().trimEnd(), codeLang))
    flushParagraph()
    flushLists()
    return blocks
}

@Composable
private fun LaunchedEffectReset(active: Boolean, onReset: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(active) {
        if (active) {
            kotlinx.coroutines.delay(1800L)
            onReset()
        }
    }
}

/**
 * Renders ***bold italic***, **bold**, *italic*, and `code` inside one line,
 * stripping unmatched markers so partial streaming responses always look clean.
 */
private fun inline(text: String): AnnotatedString = buildAnnotatedString {
    var index = 0
    while (index < text.length) {
        when {
            text.startsWith("***", index) -> {
                val end = text.indexOf("***", index + 3)
                if (end > index + 3) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                        append(text.substring(index + 3, end))
                    }
                    index = end + 3
                } else {
                    index += 3
                }
            }
            text.startsWith("**", index) -> {
                val end = text.indexOf("**", index + 2)
                if (end > index + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(index + 2, end).replace("`", ""))
                    }
                    index = end + 2
                } else {
                    index += 2
                }
            }
            text[index] == '*' -> {
                val end = text.indexOf('*', index + 1)
                if (end > index + 1 && !text.startsWith("**", index)) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(index + 1, end))
                    }
                    index = end + 1
                } else {
                    index += 1
                }
            }
            text[index] == '`' -> {
                val end = text.indexOf('`', index + 1)
                if (end > index + 1) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                        append(text.substring(index + 1, end))
                    }
                    index = end + 1
                } else {
                    index += 1
                }
            }
            else -> {
                append(text[index])
                index += 1
            }
        }
    }
}
