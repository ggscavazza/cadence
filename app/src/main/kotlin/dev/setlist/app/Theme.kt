package dev.setlist.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Ink {
    val background = Color(0xFF0B0C0E)
    val surface = Color(0xFF15171A)
    val surfaceHigh = Color(0xFF1E2126)
    val line = Color(0xFF2A2E34)
    val text = Color(0xFFF2F4F3)
    val muted = Color(0xFF8B9299)
    val accent = Color(0xFFC8F169)
    val warn = Color(0xFFFFB74D)
}

private val SetlistColors = darkColorScheme(
    primary = Ink.accent,
    onPrimary = Ink.background,
    background = Ink.background,
    onBackground = Ink.text,
    surface = Ink.surface,
    onSurface = Ink.text,
    surfaceVariant = Ink.surfaceHigh,
    onSurfaceVariant = Ink.muted,
    outline = Ink.line,
    error = Ink.warn
)

@Composable
fun SetlistTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SetlistColors, content = content)
}

/** A small label in a rounded box, used for muscles and equipment. */
@Composable
fun Chip(text: String, highlight: Boolean = false) {
    Box(
        modifier = Modifier
            .background(
                color = if (highlight) Ink.accent.copy(alpha = 0.16f) else Ink.surfaceHigh,
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = if (highlight) Ink.accent else Ink.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
