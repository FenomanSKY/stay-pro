// [Diubah oleh Gemini - 2026-12-06] Komponen UI bersama Stay Pro Android (Maskot Sora SVG, Rank Chip E-S, Daily EXP Bar, & Grafik 7 Hari)
package com.staypro.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.staypro.android.data.DailyHistoryEntry
import com.staypro.android.engine.MascotState
import com.staypro.android.ui.theme.LocalStayProColors

@Composable
fun SoraMascotImage(
    mascotState: MascotState,
    modifier: Modifier = Modifier,
    assetOverride: String? = null,
) {
    val fileName = assetOverride ?: mascotState.svgAssetName
    val ctx = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(ctx)
            .data("file:///android_asset/mascot/sora/$fileName")
            .decoderFactory(SvgDecoder.Factory())
            .build(),
        contentDescription = "Sora ($fileName)",
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalStayProColors.current
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = c.bgCard),
        border = BorderStroke(1.dp, c.border),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            content = content,
        )
    }
}

@Composable
fun StatusTag(
    text: String,
    bg: Color,
    border: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun RankChip(rank: String, modifier: Modifier = Modifier) {
    val c = LocalStayProColors.current
    val (bg, border, fg) = when (rank.uppercase()) {
        "E" -> Triple(c.bgRaised, c.borderStrong, c.textSecondary)
        "D" -> Triple(c.frostSoft, c.frostBorder, c.frost)
        "C" -> Triple(c.positiveSoft, c.positiveBorder, c.positive)
        "B", "A" -> Triple(c.amberSoft, c.amberBorder, c.amber)
        else -> Triple(c.accentSoft, c.accentBorder, c.accent)
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 22.dp, minHeight = 20.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = rank.uppercase(),
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
fun XpPill(text: String, earned: Boolean, modifier: Modifier = Modifier) {
    val c = LocalStayProColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (earned) c.positiveSoft else c.bgCanvas)
            .border(1.dp, if (earned) c.positiveBorder else c.border, RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            color = if (earned) c.positive else c.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
fun GradientProgressTrack(
    progress: Float,
    startColor: Color,
    endColor: Color,
    modifier: Modifier = Modifier,
    heightDp: Int = 8,
) {
    val c = LocalStayProColors.current
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(c.bgRaised)
            .border(1.dp, c.border, RoundedCornerShape(4.dp)),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .background(Brush.horizontalGradient(listOf(startColor, endColor))),
            )
        }
    }
}

@Composable
fun SevenDayScrollChart(
    history: List<DailyHistoryEntry>,
    dailyLimit: Int,
    modifier: Modifier = Modifier,
) {
    val c = LocalStayProColors.current
    val maxVal = maxOf(
        dailyLimit.coerceAtLeast(10),
        history.maxOfOrNull { it.totalScroll } ?: 0,
    ).toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp),
        ) {
            val padTop = 8.dp.toPx()
            val padBot = 6.dp.toPx()
            val chartH = (size.height - padTop - padBot).coerceAtLeast(1f)
            val count = history.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = (slotW * 0.48f).coerceAtMost(34.dp.toPx())

            // Garis batas scroll harian
            val limitY = padTop + chartH * (1f - (dailyLimit / maxVal).coerceIn(0f, 1f))
            drawLine(
                color = c.amber,
                start = Offset(0f, limitY),
                end = Offset(size.width, limitY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )

            history.forEachIndexed { idx, entry ->
                val x = idx * slotW + (slotW - barW) / 2f
                val andH = chartH * (entry.androidScroll / maxVal).coerceIn(0f, 1f)
                val winH = chartH * (entry.windowsScroll / maxVal).coerceIn(0f, 1f)
                val baseY = padTop + chartH

                if (andH > 0f) {
                    drawRoundRect(
                        color = c.accent,
                        topLeft = Offset(x, baseY - andH),
                        size = Size(barW, andH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                }
                if (winH > 0f) {
                    drawRoundRect(
                        color = c.focus,
                        topLeft = Offset(x, baseY - andH - winH),
                        size = Size(barW, winH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            history.forEach { entry ->
                val dayNum = entry.scoreDate.takeLast(2)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = dayNum,
                        color = c.textMuted,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        text = "${entry.totalScroll}",
                        color = c.textSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
    }
}

fun formatTimerSec(sec: Int): String {
    val safe = sec.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return "%02d:%02d".format(m, s)
}

fun formatBytesKb(bytes: Long): String =
    if (bytes < 1024L) "${bytes.coerceAtLeast(1L)} B"
    else "%.1f KB".format(bytes.toDouble() / 1024.0)
