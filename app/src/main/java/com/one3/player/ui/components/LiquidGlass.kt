package com.one3.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.one3.player.ui.theme.AccentCyan
import com.one3.player.ui.theme.AccentGold
import com.one3.player.ui.theme.AccentMint
import com.one3.player.ui.theme.GlassBorder
import com.one3.player.ui.theme.GlassBorderBright
import com.one3.player.ui.theme.TextMuted
import com.one3.player.ui.theme.TextPrimary
import com.one3.player.ui.theme.TextSecondary

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    highlightBorder: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0x22FFFFFF),
            Color(0x0EFFFFFF),
            Color(0x08FFFFFF)
        )
    )
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            if (highlightBorder) AccentCyan.copy(alpha = 0.65f) else GlassBorderBright,
            GlassBorder
        )
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, borderBrush, shape),
        content = content
    )
}

@Composable
fun LiquidGlassChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentColor: Color = AccentCyan
) {
    val shape = RoundedCornerShape(50)
    val bg = if (selected) accentColor.copy(alpha = 0.22f) else Color(0x14FFFFFF)
    val border = if (selected) accentColor.copy(alpha = 0.85f) else GlassBorder
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) TextPrimary else TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
fun LabeledSlider(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    enabled: Boolean = true,
    accentColor: Color = AccentCyan
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = if (enabled) TextPrimary else TextMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueText,
                color = if (enabled) accentColor else TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = TextPrimary,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color(0x26FFFFFF),
                disabledThumbColor = TextMuted,
                disabledActiveTrackColor = Color(0x22FFFFFF)
            )
        )
    }
}

@Composable
fun GlassToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color = AccentCyan
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, color = TextSecondary, fontSize = 11.sp, lineHeight = 14.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = Color(0x26FFFFFF),
                uncheckedBorderColor = GlassBorder
            )
        )
    }
}

@Composable
fun EqCurveCanvas(
    bandsDb: List<Float>,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val curveColor = if (enabled) AccentCyan else TextMuted
    Canvas(modifier = modifier.fillMaxWidth().height(84.dp)) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        // Zero dB center reference line
        drawLine(
            color = Color(0x33FFFFFF),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.5f
        )

        if (bandsDb.isEmpty()) return@Canvas

        val pts = bandsDb.mapIndexed { idx, db ->
            val x = if (bandsDb.size == 1) w / 2f else (idx.toFloat() / (bandsDb.size - 1)) * w
            val y = midY - (db.coerceIn(-12f, 12f) / 12f) * (h * 0.42f)
            Offset(x, y)
        }

        val path = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 0 until pts.size - 1) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(path)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(curveColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = path,
            color = curveColor,
            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
        )
        pts.forEach { pt ->
            drawCircle(color = TextPrimary, radius = 4.5f, center = pt)
        }
    }
}

@Composable
fun PeakMeterBar(
    peakDb: Float,
    limiterTriggered: Boolean,
    gainReductionDb: Float
) {
    val norm = ((peakDb + 60f) / 60f).coerceIn(0f, 1f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Output Peak: ${String.format("%.1f", peakDb)} dBFS",
                color = TextSecondary,
                fontSize = 11.sp
            )
            Text(
                text = if (limiterTriggered) {
                    "LIMITER ACTIVE (${String.format("%.1f", gainReductionDb)} dB)"
                } else {
                    "CLEAN • ZERO CLIP"
                },
                color = if (limiterTriggered) AccentGold else AccentMint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))) {
            drawRect(color = Color(0x1EFFFFFF))
            val barBrush = Brush.horizontalGradient(
                colors = listOf(AccentMint, AccentCyan, AccentGold)
            )
            drawRect(
                brush = barBrush,
                size = size.copy(width = size.width * norm)
            )
        }
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) {
        String.format("%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format("%d:%02d", mins, secs)
    }
}
