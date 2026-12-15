package com.bitstream.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A transient in-app message, optionally with one action such as Undo. */
data class Notice(
    val id: Long,
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

/**
 * A single global notice channel. A new notice replaces the current one and
 * restarts its lifetime (the unique id), so repeating an action does not stack
 * messages.
 */
object NoticeBus {
    private val state = MutableStateFlow<Notice?>(null)
    val current: StateFlow<Notice?> = state
    private var counter = 0L

    fun show(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        state.value = Notice(++counter, message, actionLabel, onAction)
    }

    fun dismiss() {
        state.value = null
    }
}

/**
 * Draws the current [NoticeBus] message as a glass pill, above the nav bar. An
 * Undo action is offered when the caller supplied one, which is how reversible
 * actions (remove from a list) are made safe without a confirmation dialog.
 */
@Composable
fun NoticeHost(modifier: Modifier = Modifier) {
    val notice by NoticeBus.current.collectAsState()

    // Keep the last message around while it animates out, so the exit does not
    // collapse to an empty pill for a frame. Updated in an effect rather than
    // written during composition.
    var shown by remember { mutableStateOf<Notice?>(null) }
    LaunchedEffect(notice) { if (notice != null) shown = notice }

    // The auto-dismiss timer lives here, so leaving composition (entering the
    // player) must not strand a live notice or its action lambda.
    DisposableEffect(Unit) { onDispose { NoticeBus.dismiss() } }

    LaunchedEffect(notice?.id) {
        val id = notice?.id ?: return@LaunchedEffect
        delay(4_000)
        if (NoticeBus.current.value?.id == id) NoticeBus.dismiss()
    }

    AnimatedVisibility(
        visible = notice != null,
        enter = fadeIn(Motion.fade(Motion.Standard)) +
            slideInVertically(Motion.travel()) { it / 2 },
        exit = fadeOut(Motion.fade(Motion.Exit)) +
            slideOutVertically(Motion.settle()) { it / 2 },
        modifier = modifier
    ) {
        val current = shown ?: return@AnimatedVisibility
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .glassSurface(RoundedCornerShape(50), tint = InkSurface)
                .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // A second notice replaces the first in place: crossfade the message
            // instead of swapping the text under the user while the pill stays.
            Crossfade(
                targetState = current.message,
                animationSpec = Motion.fade(Motion.Standard),
                modifier = Modifier.weight(1f),
                label = "noticeText"
            ) { message ->
                Text(
                    text = message,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val action = current.onAction
            if (current.actionLabel != null && action != null) {
                Spacer(Modifier.width(10.dp))
                Pressable(onClick = {
                    action.invoke()
                    NoticeBus.dismiss()
                }) {
                    Text(
                        text = current.actionLabel,
                        color = BitCyan,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
