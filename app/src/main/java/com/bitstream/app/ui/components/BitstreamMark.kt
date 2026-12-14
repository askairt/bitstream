package com.bitstream.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bitstream.app.R

/**
 * The BitStream mark, drawn from the app artwork so the launcher icon and the
 * in-app brand match. When [tile] is set the image is clipped to the same
 * rounded square the launcher uses.
 */
@Composable
fun BitstreamMark(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    tile: Boolean = true
) {
    Image(
        painter = painterResource(R.drawable.logo_app),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .then(if (tile) Modifier.clip(RoundedCornerShape(size * 0.28f)) else Modifier)
    )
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