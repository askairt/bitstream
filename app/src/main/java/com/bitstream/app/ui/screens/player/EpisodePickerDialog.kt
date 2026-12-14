package com.bitstream.app.ui.screens.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitstream.app.data.EpisodeProgress
import com.bitstream.app.data.EpisodeRef
import com.bitstream.app.ui.components.FitTitle
import com.bitstream.app.ui.components.Haptic
import com.bitstream.app.ui.components.PickerBadge
import com.bitstream.app.ui.components.PickerRow
import com.bitstream.app.ui.components.PickerSectionLabel
import com.bitstream.app.ui.components.PickerSplitOverlay
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.rememberHaptics
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape

/**
 * Episode picker laid out left/right: the seasons sit in a fixed panel on the
 * left and the episodes of the selected season fill the right. Each episode
 * shows its number, a progress bar when it is partway watched, and a tick when
 * it is finished, so multi-season shows are easy to navigate.
 *
 * When the provider exposes no season numbers the panel is hidden and every
 * episode is listed in one column.
 */
@Composable
fun EpisodePickerOverlay(
    playingTitle: String,
    episodes: List<EpisodeRef>,
    currentIndex: Int,
    progress: Map<String, EpisodeProgress>,
    onPick: (Int) -> Unit,
    onClose: () -> Unit,
    onToggleWatched: ((Int) -> Unit)? = null
) {
    val s = LocalStrings.current
    val seasons = remember(episodes) {
        episodes.mapNotNull { it.season }.distinct().sorted()
    }
    val hasSeasons = seasons.isNotEmpty()
    var selectedSeason by remember(episodes, hasSeasons) {
        mutableIntStateOf(episodes.getOrNull(currentIndex)?.season ?: seasons.firstOrNull() ?: 0)
    }
    val rows = remember(episodes, selectedSeason, hasSeasons) {
        episodes.withIndex().filter { !hasSeasons || it.value.season == selectedSeason }
    }

    PickerSplitOverlay(
        title = s.episodes,
        subtitle = playingTitle,
        onClose = onClose,
        showPanel = hasSeasons,
        panel = {
            item { PickerSectionLabel(s.episodes) }
            item { Spacer(Modifier.height(8.dp)) }
            seasons.forEach { seasonNumber ->
                item {
                    PickerRow(
                        title = s.season(seasonNumber),
                        selected = seasonNumber == selectedSeason,
                        onClick = { selectedSeason = seasonNumber }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        },
        content = {
            rows.forEach { (index, ep) ->
                val entry = progress[ep.data]
                item {
                    EpisodeRow(
                        number = ep.episode ?: (index + 1),
                        title = ep.title.ifBlank { "Episode ${index + 1}" },
                        subtitle = if (ep.season != null && ep.episode != null) {
                            s.extra.episodeLabel(ep.season, ep.episode)
                        } else {
                            null
                        },
                        isCurrent = index == currentIndex,
                        fraction = entry?.fraction,
                        finished = entry?.isFinished == true,
                        onClick = { onPick(index) },
                        onLongClick = onToggleWatched?.let { toggle -> { toggle(index) } }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    )
}

/** One episode row: number badge, title, optional progress bar, watched tick. */
@Composable
private fun EpisodeRow(
    number: Int,
    title: String,
    subtitle: String?,
    isCurrent: Boolean,
    fraction: Float?,
    finished: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val haptics = rememberHaptics()
    val bg by animateColorAsState(
        targetValue = if (isCurrent) BitCyan.copy(alpha = 0.14f) else InkSurfaceVariant.copy(alpha = 0.45f),
        animationSpec = tween(180),
        label = "episodeBg"
    )
    val fg by animateColorAsState(
        targetValue = if (isCurrent) BitCyan else Color.White,
        animationSpec = tween(180),
        label = "episodeFg"
    )
    Pressable(
        onClick = onClick,
        onLongClick = onLongClick?.let { toggle ->
            {
                haptics.play(if (finished) Haptic.ToggleOff else Haptic.ToggleOn)
                toggle()
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(SmoothCornerShape(16.dp), tint = bg)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PickerBadge(text = number.toString(), accent = isCurrent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                FitTitle(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = fg,
                    maxLines = 1,
                    minFontSize = 12.sp
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        color = CloudMuted,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val part = fraction?.takeIf { it > 0.01f && it < 0.95f }
                if (part != null) {
                    Spacer(Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(InkSurfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(part)
                                .height(3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(BitCyan)
                        )
                    }
                }
            }
            if (isCurrent) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "✓",
                    color = BitCyan,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            } else if (finished) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "✓",
                    color = CloudMuted,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
