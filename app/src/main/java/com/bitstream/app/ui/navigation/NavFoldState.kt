package com.bitstream.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tracks whether the glass nav should fold out of the way.
 *
 * Every tab page's scroll is dispatched into this one connection, so the bar
 * folds on all of them without any screen knowing about it. Scrolling down (the
 * content moving up, a negative delta) folds the bar once the accumulated travel
 * passes [threshold]; scrolling up unfolds it. A direction change clears the
 * accumulator, so a small jitter never folds it.
 */
class NavFoldState(private val thresholdPx: Float) : NestedScrollConnection {

    var isFolded by mutableStateOf(false)
        private set

    private var accumulated = 0f

    /** Unfold and clear the accumulator, for example after a tab change. */
    fun reset() {
        isFolded = false
        accumulated = 0f
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val dy = available.y
        if ((accumulated > 0f && dy < 0f) || (accumulated < 0f && dy > 0f)) accumulated = 0f
        accumulated += dy
        if (accumulated <= -thresholdPx && !isFolded) {
            isFolded = true
            accumulated = 0f
        } else if (accumulated >= thresholdPx && isFolded) {
            isFolded = false
            accumulated = 0f
        }
        // Never consume: the page keeps its scroll, this only watches it.
        return Offset.Zero
    }
}

@Composable
fun rememberNavFoldState(threshold: Dp = 50.dp): NavFoldState {
    val thresholdPx = with(LocalDensity.current) { threshold.toPx() }
    return remember(thresholdPx) { NavFoldState(thresholdPx) }
}
