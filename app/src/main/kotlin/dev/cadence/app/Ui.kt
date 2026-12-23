package dev.cadence.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A small label in a rounded box, used for muscles, equipment and categories. */
@Composable
fun Chip(text: String, highlight: Boolean = false, onClick: (() -> Unit)? = null) {
    val base = Modifier
        .background(
            color = if (highlight) Ink.accent.copy(alpha = 0.16f) else Ink.surfaceHigh,
            shape = RoundedCornerShape(8.dp)
        )
    Box(
        modifier = (if (onClick != null) base.clickable(onClick = onClick) else base)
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

/** A label in small caps, the app's one section marker. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        color = Ink.muted,
        fontSize = 11.sp,
        letterSpacing = 1.5.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
    )
}

/** A number with a label under it. */
@Composable
fun Stat(value: String, label: String) {
    Column {
        Text(value, color = Ink.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(label, color = Ink.muted, fontSize = 12.sp)
    }
}

/** A rounded card on the dark background. */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val base = Modifier
        .fillMaxWidth()
        .background(Ink.surface, RoundedCornerShape(18.dp))
    Box(modifier = if (onClick != null) base.clickable(onClick = onClick) else base) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

/** The app's one big action button. */
@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Ink.accent,
            contentColor = Ink.background,
            disabledContainerColor = Ink.surfaceHigh,
            disabledContentColor = Ink.muted
        )
    ) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A quieter action, for the second choice on a screen. */
@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Ink.surfaceHigh,
            contentColor = Ink.text
        )
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/** A selectable pill, used for lengths, levels and filters. */
@Composable
fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Ink.accent else Ink.surfaceHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Ink.background else Ink.text,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

/** A thin bar, used for weekly volume against a band. */
@Composable
fun Bar(fraction: Float, color: Color, height: Int = 6) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(RoundedCornerShape(height.dp / 2))
            .background(Ink.surfaceHigh)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(height.dp)
                .clip(RoundedCornerShape(height.dp / 2))
                .background(color)
        )
    }
}

/** A screen's title row: the title on the left, one quiet action on the right. */
@Composable
fun ScreenHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(title, color = Ink.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        if (action != null && onAction != null) {
            TextButton(onClick = onAction) { Text(action, color = Ink.accent) }
        }
    }
}

/** A horizontal row of small chips that wraps onto as many lines as it needs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipRow(labels: List<String>, highlightFirst: Boolean = true) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        labels.forEachIndexed { index, label ->
            Chip(label, highlight = highlightFirst && index == 0)
        }
    }
}

/**
 * Chips that wrap. Used wherever a fixed set of options is wider than the
 * screen: a row that clips its last chip is the one outcome that is always wrong.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WrappingChoices(labels: List<String>, selected: (String) -> Boolean, onClick: (String) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        labels.forEach { label ->
            Choice(label, selected(label)) { onClick(label) }
        }
    }
}

/** A dot used for the training calendar strip. */
@Composable
fun Dot(filled: Boolean, size: Int = 10) {
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(size.dp))
            .background(if (filled) Ink.accent else Ink.surfaceHigh)
    )
}
