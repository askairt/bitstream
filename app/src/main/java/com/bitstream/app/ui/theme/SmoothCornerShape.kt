package com.bitstream.app.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.toPath

/**
 * A rounded rectangle with continuous ("squircle") corners. A plain rounded
 * corner joins a straight edge to a circular arc, which shows a visible seam;
 * this curves the whole corner so the transition is smooth, the same way iOS
 * draws its surfaces.
 *
 * It is a [CornerBasedShape] so it can drop into Material's `Shapes`. The
 * per-corner sizes are ignored in favour of one [radius] because a continuous
 * corner is only well defined when all four match.
 *
 * The outline comes from [RoundedPolygon]. That is heavier than a plain rounded
 * rect, so this type implements [equals]/[hashCode]: without them every
 * recomposition looked like a brand new shape, and Compose recomputed the outline
 * for every row, which made pickers and lists stutter. With them the outline is
 * cached per size and only rebuilt when the size actually changes.
 */
class SmoothCornerShape(
    private val radius: Dp,
    private val smoothing: Float = 0.6f
) : CornerBasedShape(
    topStart = CornerSize(radius),
    topEnd = CornerSize(radius),
    bottomEnd = CornerSize(radius),
    bottomStart = CornerSize(radius)
) {
    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection
    ): Outline {
        if (size.width <= 0f || size.height <= 0f) {
            return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        }
        val r = maxOf(topStart, topEnd, bottomEnd, bottomStart)
            .coerceAtMost(size.minDimension / 2f)
        val polygon = RoundedPolygon.rectangle(
            width = size.width,
            height = size.height,
            rounding = CornerRounding(radius = r, smoothing = smoothing),
            centerX = size.width / 2f,
            centerY = size.height / 2f
        )
        return Outline.Generic(polygon.toPath().asComposePath())
    }

    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize
    ): CornerBasedShape = SmoothCornerShape(radius, smoothing)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SmoothCornerShape) return false
        return radius == other.radius && smoothing == other.smoothing
    }

    override fun hashCode(): Int = 31 * radius.hashCode() + smoothing.hashCode()

    override fun toString(): String = "SmoothCornerShape(radius=$radius, smoothing=$smoothing)"
}
