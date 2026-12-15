package com.bitstream.app.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * The app's motion, in one place.
 *
 * Every surface that appears, moves or resizes takes its timing from here, so
 * nothing runs on a private clock: a sheet and the scrim under it settle
 * together, a page and the pill that selected it finish together, and a
 * dismissal is shorter than the entrance because the user has already decided.
 *
 * The durations match the values the app already used most, so adopting a token
 * does not change the feel for its own sake: [Standard] is the 180 ms that most
 * state changes ran on, and [Emphasized] is the travel a full-screen surface
 * needed.
 */
object Motion {
    /** A small state change inside a surface: a colour, a tick, a label. */
    const val Fast = 120

    /** The standard transition: a selection, a row, a page. */
    const val Standard = 180

    /** A larger surface moving further, such as a full-screen sheet. */
    const val Emphasized = 260

    /** Dismissals: quicker than the entrance, because the choice is made. */
    const val Exit = 160

    /** Travel: quick, softly damped, no visible bounce. */
    fun <T> travel(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.85f,
        stiffness = Spring.StiffnessMedium
    )

    /** A surface settling into place: the same curve, slightly softer. */
    fun <T> settle(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.9f,
        stiffness = Spring.StiffnessMediumLow
    )

    /** Press feedback: fast enough to feel like the touch itself. */
    fun <T> press(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.8f,
        stiffness = 900f
    )

    /** A plain fade, for surfaces that should not move while they appear. */
    fun fade(durationMillis: Int = Standard): FiniteAnimationSpec<Float> =
        tween(durationMillis = durationMillis)
}