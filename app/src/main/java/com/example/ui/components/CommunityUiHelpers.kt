package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.firebase.Timestamp
import kotlin.math.abs

private val AvatarPalette = listOf(
    Color(0xFF4F46E5), // Royal Indigo
    Color(0xFF0D9488), // Teal
    Color(0xFFD97706), // Amber
    Color(0xFF7C3AED), // Violet
    Color(0xFF0284C7), // Sky
    Color(0xFFDC2626), // Rose Red
    Color(0xFF059669), // Emerald
    Color(0xFF9333EA), // Purple
)

@Composable
fun AuthorAvatarCircle(
    name: String,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    val clean = name.trim().ifBlank { "ط" }
    val initials = remember(clean) {
        val parts = clean.split(" ").filter { it.isNotBlank() }
        if (parts.size >= 2) {
            "${parts[0].first()}${parts[1].first()}"
        } else {
            clean.take(1)
        }
    }
    val bgColor = remember(clean) {
        AvatarPalette[abs(clean.hashCode()) % AvatarPalette.size]
    }
    Surface(
        shape = CircleShape,
        color = bgColor,
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}

fun formatArabicRelativeTime(timestamp: Timestamp?): String {
    val timeMs = timestamp?.toDate()?.time ?: return "الآن"
    val diffMs = (System.currentTimeMillis() - timeMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        minutes < 1L -> "الآن"
        minutes == 1L -> "منذ دقيقة"
        minutes < 60L -> "منذ $minutes د"
        hours == 1L -> "منذ ساعة"
        hours < 24L -> "منذ $hours س"
        days == 1L -> "أمس"
        days < 7L -> "منذ $days أيام"
        else -> "منذ ${days / 7} أسبوع"
    }
}

/**
 * Lightweight parser converting **bold** markers and leading "- " / "* " bullets
 * into clean, readable Arabic AnnotatedString without adding heavy markdown libs.
 */
fun formatArabicRichText(raw: String): AnnotatedString = buildAnnotatedString {
    val lines = normalizeAiMathAndSymbols(raw).replace("* ", "• ").lines()
    lines.forEachIndexed { lineIdx, line ->
        val trimmedStart = line.trimStart()
        val normalized = when {
            trimmedStart.startsWith("### ") -> trimmedStart.removePrefix("### ")
            trimmedStart.startsWith("## ") -> trimmedStart.removePrefix("## ")
            trimmedStart.startsWith("# ") -> trimmedStart.removePrefix("# ")
            trimmedStart.startsWith("- ") -> "• " + trimmedStart.removePrefix("- ")
            else -> line
        }
        var cursor = 0
        while (cursor < normalized.length) {
            val startBold = normalized.indexOf("**", cursor)
            if (startBold == -1) {
                append(normalized.substring(cursor).replace("`", ""))
                break
            }
            if (startBold > cursor) {
                append(normalized.substring(cursor, startBold).replace("`", ""))
            }
            val endBold = normalized.indexOf("**", startBold + 2)
            if (endBold == -1) {
                append(normalized.substring(startBold + 2).replace("`", ""))
                break
            }
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(normalized.substring(startBold + 2, endBold).replace("`", ""))
            }
            cursor = endBold + 2
        }
        if (lineIdx < lines.lastIndex) {
            append('\n')
        }
    }
}
