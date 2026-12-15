package com.bitstream.app.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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

    /** How far a page travels, as a fraction of its width. */
    const val PageTravel = 3

    /** How far the page being covered travels, slightly less than the newcomer. */
    const val PageCoverTravel = 4

    /**
     * The push used by every screen change and every full-screen sheet: the
     * incoming page comes from the side it belongs to while easing up from a hair
     * smaller, and the outgoing page leaves the other way while dimming. The
     * small scale is what makes the two read as depth instead of a strip of the
     * same picture sliding past. One definition, so a tab change, a pushed
     * detail page and a picker sheet all move alike.
     */
    fun pageEnter(forward: Boolean = true): EnterTransition =
        fadeIn(fade(Standard)) +
            slideInHorizontally(travel()) { width ->
                if (forward) width / PageTravel else -width / PageTravel
            } +
            scaleIn(initialScale = 0.96f, animationSpec = travel())

    fun pageExit(forward: Boolean = true): ExitTransition =
        fadeOut(fade(Exit)) +
            slideOutHorizontally(settle()) { width ->
                if (forward) -width / PageCoverTravel else width / PageCoverTravel
            } +
            scaleOut(targetScale = 0.98f, animationSpec = settle())

    /** A popup or a centered card: a small pop, no travel. */
    fun popupEnter(): EnterTransition =
        fadeIn(fade(Standard)) + scaleIn(initialScale = 0.94f, animationSpec = settle())

    fun popupExit(): ExitTransition =
        fadeOut(fade(Exit)) + scaleOut(targetScale = 0.96f, animationSpec = settle())
}