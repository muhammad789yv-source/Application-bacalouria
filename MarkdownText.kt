package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/**
 * A small markdown renderer for the AI tutor's answers.
 * Handles headings, bold, inline code, bullet and numbered lists, and code fences.
 * Anything it does not understand is shown as plain text, never as stray markers.
 */
@Composable
fun MarkdownText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(text) { parseMarkdown(text) }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> Text(
                    text = inline(block.text),
                    style = if (block.level <= 2) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        MaterialTheme.typography.titleSmall
                    },
                    fontWeight = FontWeight.Bold,
                    color = color,
                )

                is MdBlock.Paragraph -> Text(
                    text = inline(block.text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = color,
                )

                is MdBlock.Bullet -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    block.items.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodyMedium,
                                color = color,
                            )
                            Text(
                                text = inline(item),
                                style = MaterialTheme.typography.bodyMedium,
                                color = color,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .weight(1f),
                            )
                        }
                    }
                }

                is MdBlock.Numbered -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    block.items.forEachIndexed { index, item ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${index + 1}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = color,
                                modifier = Modifier.width(22.dp),
                            )
                            Text(
                                text = inline(item),
                                style = MaterialTheme.typography.bodyMedium,
                                color = color,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                is MdBlock.Code -> Text(
                    text = block.text,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = color,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(8.dp),
                        )
                        .padding(8.dp),
                )
            }
        }
    }
}

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Bullet(val items: List<String>) : MdBlock
    data class Numbered(val items: List<String>) : MdBlock
    data class Code(val text: String) : MdBlock
}

private val NUMBERED = Regex("^\\s*(\\d{1,2})[.)-]\\s+(.*)$")
private val BULLET = Regex("^\\s*[-*•+]\\s+(.*)$")
private val HEADING = Regex("^\\s*(#{1,6})\\s+(.*)$")

private fun parseMarkdown(raw: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val paragraph = StringBuilder()
    val bullets = mutableListOf<String>()
    val numbers = mutableListOf<String>()
    val code = StringBuilder()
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

    for (rawLine in raw.split('\n')) {
        val line = rawLine.trimEnd()
        val trimmed = line.trim()

        if (trimmed.startsWith("```")) {
            if (inCode) {
                blocks.add(MdBlock.Code(code.toString().trim()))
                code.setLength(0)
                inCode = false
            } else {
                flushParagraph()
                flushLists()
                inCode = true
            }
            continue
        }
        if (inCode) {
            code.append(line).append('\n')
            continue
        }
        if (trimmed.isEmpty()) {
            flushParagraph()
            flushLists()
            continue
        }
        val heading = HEADING.find(trimmed)
        if (heading != null) {
            flushParagraph()
            flushLists()
            blocks.add(MdBlock.Heading(heading.groupValues[1].length, heading.groupValues[2]))
            continue
        }
        val numbered = NUMBERED.find(trimmed)
        if (numbered != null) {
            flushParagraph()
            flushBullets()
            numbers.add(numbered.groupValues[2])
            continue
        }
        val bullet = BULLET.find(trimmed)
        if (bullet != null) {
            flushParagraph()
            flushNumbers()
            bullets.add(bullet.groupValues[1])
            continue
        }
        flushLists()
        if (paragraph.isNotEmpty()) paragraph.append(' ')
        paragraph.append(trimmed)
    }

    if (inCode && code.isNotBlank()) blocks.add(MdBlock.Code(code.toString().trim()))
    flushParagraph()
    flushLists()
    return blocks
}

/** Renders **bold** and `code` inside one line, and drops unmatched markers. */
private fun inline(text: String): AnnotatedString = buildAnnotatedString {
    var index = 0
    while (index < text.length) {
        if (text.startsWith("**", index)) {
            val end = text.indexOf("**", index + 2)
            if (end > index + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(text.substring(index + 2, end))
                }
                index = end + 2
            } else {
                index += 2
            }
        } else if (text[index] == '`') {
            val end = text.indexOf('`', index + 1)
            if (end > index + 1) {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                    append(text.substring(index + 1, end))
                }
                index = end + 1
            } else {
                index += 1
            }
        } else {
            append(text[index])
            index += 1
        }
    }
}
