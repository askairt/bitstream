package com.bitstream.app.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitstream.app.R
import com.bitstream.app.engine.AudioEnvelope
import com.bitstream.app.engine.SubtitleAutoSync
import com.bitstream.app.engine.SubtitleCue
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.i18n.BitStrings
import com.bitstream.app.ui.i18n.LocalStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape

/**
 * CloudStream-style subtitle sync screen.
 *
 * Always left/right: the cue list fills the left, the delay panel sits on the
 * right. Playback is paused while this is open; tapping a cue line aligns it to
 * the current position, which is how the delay is set.
 */
@Composable
fun SubtitleSyncDialog(
    cues: List<SubtitleCue>,
    loading: Boolean,
    positionMs: Long,
    offsetMs: Long,
    onOffsetChange: (Long) -> Unit,
    onAlignCue: (SubtitleCue) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
    onCancel: () -> Unit
) {
    val effectivePosition = positionMs + offsetMs
    val activeIndex = cues.indexOfLast { it.startMs <= effectivePosition }

    val panelWidth = (LocalConfiguration.current.screenWidthDp * 0.44f).coerceIn(280f, 400f).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(Modifier.fillMaxSize()) {
            CueList(
                cues = cues,
                loading = loading,
                effectivePosition = effectivePosition,
                activeIndex = activeIndex,
                scrollKey = offsetMs,
                onAlignCue = onAlignCue,
                modifier = Modifier.weight(1f)
            )
            DelayPanel(
                cues = cues,
                offsetMs = offsetMs,
                onOffsetChange = onOffsetChange,
                onApply = onApply,
                onReset = onReset,
                onCancel = onCancel,
                modifier = Modifier
                    .width(panelWidth)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun CueList(
    cues: List<SubtitleCue>,
    loading: Boolean,
    effectivePosition: Long,
    activeIndex: Int,
    scrollKey: Long,
    onAlignCue: (SubtitleCue) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val listState = rememberLazyListState()

    // Re-centre on the active line only when the delay changes (or on open), like
    // CloudStream. Following the live position instead would fight a manual drag.
    LaunchedEffect(scrollKey, cues.size) {
        if (activeIndex in cues.indices) listState.scrollToItem(activeIndex)
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            loading -> CircularProgressIndicator(
                color = BitCyan,
                modifier = Modifier.align(Alignment.Center)
            )
            cues.isEmpty() -> Text(
                text = s.extra.noSubtitlesLoaded,
                color = CloudMuted,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.align(Alignment.Center)
            )
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(vertical = 10.dp)
            ) {
                itemsIndexed(cues) { _, cue ->
                    val started = effectivePosition >= cue.startMs
                    val withinCue = cue.durationMs > 0 &&
                        effectivePosition >= cue.startMs &&
                        effectivePosition < cue.startMs + cue.durationMs
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAlignCue(cue) }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = cue.text,
                            color = Color.White.copy(alpha = if (started) 1f else 0.5f),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        // Progress is only shown while the position is inside this
                        // cue, like CloudStream; otherwise a gap would leave a
                        // full bar stuck on the previous line.
                        if (withinCue) {
                            Spacer(Modifier.height(4.dp))
                            val fraction =
                                ((effectivePosition - cue.startMs).toFloat() / cue.durationMs)
                                    .coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { fraction },
                                color = BitCyan,
                                trackColor = Color(0x33FFFFFF),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(SmoothCornerShape(2.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DelayPanel(
    cues: List<SubtitleCue>,
    offsetMs: Long,
    onOffsetChange: (Long) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val hint = when {
        offsetMs > 0 -> s.extra.subtitleDelayTooLate(offsetMs)
        offsetMs < 0 -> s.extra.subtitleDelayTooEarly(-offsetMs)
        else -> s.extra.subtitleDelayNone
    }

    Column(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))

        Text(
            text = s.extra.subtitleDelayTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = CloudMuted,
            textAlign = TextAlign.Center
        )

        // Uniform row: four same-size icon buttons flanking the value field.
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SyncIconButton(R.drawable.ic_sync_left) { onOffsetChange(offsetMs - 1000) }
            SyncIconButton(R.drawable.ic_sync_minus) { onOffsetChange(offsetMs - 100) }
            OffsetField(offsetMs, onOffsetChange, Modifier.weight(1f))
            SyncIconButton(R.drawable.ic_sync_plus) { onOffsetChange(offsetMs + 100) }
            SyncIconButton(R.drawable.ic_sync_right) { onOffsetChange(offsetMs + 1000) }
        }

        Spacer(Modifier.height(14.dp))
        AutoSyncButton(cues = cues, s = s, onOffsetChange = onOffsetChange)

        Spacer(Modifier.weight(1f))

        // Equal-width actions, primary first.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PrimaryButton(s.extra.applyBtn, Modifier.weight(1f), onClick = onApply)
            GhostButton(s.reset, Modifier.weight(1f), onClick = onReset)
            GhostButton(s.cancel, Modifier.weight(1f), onClick = onCancel)
        }
    }
}

/**
 * Runs the audio-envelope auto sync for the current cues and, on a confident
 * match, puts the suggested delay into the field. It never applies on its own;
 * the user still presses Apply.
 */
@Composable
private fun AutoSyncButton(
    cues: List<SubtitleCue>,
    s: BitStrings,
    onOffsetChange: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    var syncing by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Pressable(
            onClick = {
                if (syncing || cues.isEmpty()) return@Pressable
                scope.launch {
                    syncing = true
                    note = null
                    val snapshot = AudioEnvelope.snapshot()
                    val result = withContext(Dispatchers.Default) {
                        snapshot?.let {
                            SubtitleAutoSync.estimate(it.levels, it.binMs, it.baseMediaMs, cues)
                        }
                    }
                    syncing = false
                    note = when {
                        result == null -> s.extra.autoSyncNoData to false
                        result.confidence >= SubtitleAutoSync.MIN_CONFIDENCE -> {
                            onOffsetChange(result.offsetMs)
                            s.extra.autoSyncApplied(result.offsetMs) to true
                        }
                        else -> s.extra.autoSyncWeak to false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(SmoothCornerShape(12.dp))
                    .background(InkSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (syncing) {
                    CircularProgressIndicator(
                        color = BitCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = s.extra.autoSync,
                        color = BitCyan,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        note?.let { (text, ok) ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = text,
                color = if (ok) BitCyan else CloudMuted,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun OffsetField(
    offsetMs: Long,
    onOffsetChange: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    var text by remember(offsetMs) { mutableStateOf(offsetMs.toString()) }
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(SmoothCornerShape(12.dp))
            .background(InkSurface),
        contentAlignment = Alignment.Center
    ) {
        if (text.isEmpty()) {
            Text(s.extra.subtitleOffsetMsHint, color = CloudMuted, style = MaterialTheme.typography.bodyMedium)
        }
        BasicTextField(
            value = text,
            onValueChange = { raw ->
                text = raw.filter { it.isDigit() || it == '-' }.take(8)
                text.toLongOrNull()?.let(onOffsetChange)
            },
            singleLine = true,
            textStyle = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                textAlign = TextAlign.Center
            ),
            cursorBrush = SolidColor(BitCyan),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SyncIconButton(icon: Int, onClick: () -> Unit) {
    Pressable(onClick = onClick) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(SmoothCornerShape(12.dp))
                .background(InkSurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun PrimaryButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Pressable(onClick = onClick, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(SmoothCornerShape(12.dp))
                .background(BitCyan),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = Ink,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GhostButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Pressable(onClick = onClick, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(SmoothCornerShape(12.dp))
                .background(InkSurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
        }
    }
}
