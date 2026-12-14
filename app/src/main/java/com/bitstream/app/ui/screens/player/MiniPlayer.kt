package com.bitstream.app.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.bitstream.app.R
import com.bitstream.app.ui.components.FadingText
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.glass.Backdrop
import com.bitstream.app.ui.glass.GlassSurface
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.InkSurfaceVariant

/**
 * The compact now-playing bar shown above the nav whenever a stream is loaded but
 * the full player is not on screen. It keeps the stream reachable and controllable
 * after the user leaves the player: tap reopens it, the button toggles playback and
 * the trailing button ends the session.
 *
 * The artwork and the labels fade at their edges rather than cut, and the whole
 * card is liquid glass over the page when the app backdrop is available.
 */
@Composable
fun MiniPlayer(
    nowPlaying: NowPlaying,
    isPlaying: Boolean,
    isBuffering: Boolean,
    progress: () -> Float,
    backdrop: Backdrop?,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { RoundedCornerShape(18.dp) }
    Pressable(onClick = onOpen, modifier = modifier) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            backdrop = backdrop,
            blurRadius = 20.dp,
            backdropScale = 0.5f
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Progress hairline, inset so it hugs the rounded top corners.
                Box(
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .padding(top = 10.dp)
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress().coerceIn(0f, 1f))
                            .height(2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.85f))
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(InkSurfaceVariant)
                    ) {
                        val poster = nowPlaying.posterUrl
                        if (!poster.isNullOrBlank()) {
                            AsyncImage(
                                model = poster,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        FadingText(
                            text = nowPlaying.title,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        val subtitle = nowPlaying.subtitle
                        if (!subtitle.isNullOrBlank()) {
                            FadingText(
                                text = subtitle,
                                color = CloudMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    Pressable(onClick = onToggle, modifier = Modifier.size(40.dp)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    painter = painterResource(
                                        if (isPlaying) R.drawable.ic_player_pause
                                        else R.drawable.ic_player_play
                                    ),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Pressable(onClick = onClose, modifier = Modifier.size(36.dp)) {
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✕",
                                color = CloudMuted,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
