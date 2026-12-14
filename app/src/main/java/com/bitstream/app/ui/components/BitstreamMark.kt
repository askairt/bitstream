package com.bitstream.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bitstream.app.ui.theme.BrandBlue
import com.bitstream.app.ui.theme.BrandCyan
import com.bitstream.app.ui.theme.BrandViolet
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurfaceVariant

/**
 * The Bitstream mark: a rounded tile with four "bit bars" whose heights
 * form a streaming waveform. Drawn with Canvas so it has no asset deps.
 */
@Composable
fun BitstreamMark(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    tile: Boolean = true
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        if (tile) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(InkSurfaceVariant, Ink),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
            )
        }

        val barW = w * 0.11f
        val gap = w * 0.055f
        val total = barW * 4 + gap * 3
        var x = (w - total) / 2f

        val heights = listOf(0.24f, 0.44f, 0.64f, 0.34f)
        val colors = listOf(BrandBlue, BrandCyan, BrandViolet, BrandCyan)

        heights.forEachIndexed { i, frac ->
            val bh = h * frac
            val top = (h - bh) / 2f
            drawRoundRect(
                color = colors[i],
                topLeft = Offset(x, top),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
            x += barW + gap
        }
    }
}

/** Minimal magnifier glyph for the top bar, no icon dependency. */
@Composable
fun SearchGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    color: Color = Color.White
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension
        val stroke = s * 0.12f
        val r = s * 0.32f
        val c = Offset(s * 0.42f, s * 0.42f)
        drawCircle(
            color = color,
            radius = r,
            center = c,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke)
        )
        drawLine(
            color = color,
            start = Offset(s * 0.66f, s * 0.66f),
            end = Offset(s * 0.9f, s * 0.9f),
            strokeWidth = stroke,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    }
}
