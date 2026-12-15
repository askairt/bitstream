package com.bitstream.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bitstream.app.data.SettingsPrefs
import io.github.ivorisnoob.smoothmotion.media3.SmoothMotion
import com.bitstream.app.ui.components.BackPill
import com.bitstream.app.ui.components.SectionLabel
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape

@Composable
fun PlayerSettingsScreen(onBack: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current

    var resume by remember { mutableStateOf(SettingsPrefs.resume(context)) }
    var autoPlay by remember { mutableStateOf(SettingsPrefs.autoPlay(context)) }
    var autoNextSource by remember { mutableStateOf(SettingsPrefs.autoPlayNextSource(context)) }
    var autoNextEpisode by remember { mutableStateOf(SettingsPrefs.autoNextEpisode(context)) }
    var keepScreenOn by remember { mutableStateOf(SettingsPrefs.keepScreenOn(context)) }
    var longPressSpeed by remember { mutableStateOf(SettingsPrefs.longPressSpeed(context)) }
    var seekMs by remember { mutableIntStateOf(SettingsPrefs.doubleTapSeekMs(context)) }
    var quality by remember { mutableIntStateOf(SettingsPrefs.defaultQualityHeight(context)) }
    var timeout by remember { mutableIntStateOf(SettingsPrefs.controlsTimeoutSec(context)) }
    var skipIntro by remember { mutableIntStateOf(SettingsPrefs.skipIntroSeconds(context)) }
    var skipStampsEnabled by remember { mutableStateOf(SettingsPrefs.skipStamps(context)) }
    var bufferProfile by remember { mutableIntStateOf(SettingsPrefs.bufferProfile(context)) }
    var gestureSeek by remember { mutableStateOf(SettingsPrefs.gestureSeek(context)) }
    var gestureBrightness by remember { mutableStateOf(SettingsPrefs.gestureBrightness(context)) }
    var gestureVolume by remember { mutableStateOf(SettingsPrefs.gestureVolume(context)) }
    var autoSubtitle by remember { mutableStateOf(SettingsPrefs.autoSubtitle(context)) }
    var orientation by remember { mutableIntStateOf(SettingsPrefs.orientation(context)) }
    val smoothMotionSupported = remember { SmoothMotion.isSupported(context) }
    var smoothMotion by remember { mutableStateOf(SettingsPrefs.smoothMotion(context)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        BackPill(label = "‹ ${s.back}", onClick = onBack)
        Spacer(Modifier.height(20.dp))
        Text(
            text = s.playerTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(s.playerDesc, style = MaterialTheme.typography.bodyMedium, color = CloudMuted)

        // ---- Playback ----
        Spacer(Modifier.height(20.dp))
        SectionLabel(s.sectionPlayback)
        ToggleCard(s.resumePlayback, null, resume) {
            resume = it
            SettingsPrefs.setResume(context, it)
        }
        ToggleCard(s.autoPlayFirst, null, autoPlay) {
            autoPlay = it
            SettingsPrefs.setAutoPlay(context, it)
        }
        ToggleCard(s.autoPlayNextSource, null, autoNextSource) {
            autoNextSource = it
            SettingsPrefs.setAutoPlayNextSource(context, it)
        }
        ToggleCard(s.autoNextEpisode, null, autoNextEpisode) {
            autoNextEpisode = it
            SettingsPrefs.setAutoNextEpisode(context, it)
        }
        ToggleCard(
            title = s.extra2.smoothMotion,
            desc = if (smoothMotionSupported) {
                s.extra2.smoothMotionDesc
            } else {
                s.extra2.smoothMotionUnsupported
            },
            checked = smoothMotion && smoothMotionSupported,
            enabled = smoothMotionSupported
        ) {
            smoothMotion = it
            SettingsPrefs.setSmoothMotion(context, it)
        }
        SegmentedCard(
            title = s.defaultQuality,
            desc = s.defaultQualityDesc,
            options = SettingsPrefs.QUALITY_OPTIONS,
            selected = quality
        ) {
            quality = it
            SettingsPrefs.setDefaultQualityHeight(context, it)
        }

        // ---- Controls ----
        Spacer(Modifier.height(20.dp))
        SectionLabel(s.sectionControls)
        ToggleCard(s.keepScreenOn, s.keepScreenOnDesc, keepScreenOn) {
            keepScreenOn = it
            SettingsPrefs.setKeepScreenOn(context, it)
        }
        ToggleCard(s.longPressSpeed, s.longPressSpeedDesc, longPressSpeed) {
            longPressSpeed = it
            SettingsPrefs.setLongPressSpeed(context, it)
        }
        ToggleCard(s.autoSubtitle, s.autoSubtitleDesc, autoSubtitle) {
            autoSubtitle = it
            SettingsPrefs.setAutoSubtitle(context, it)
        }
        SegmentedCard(
            title = s.extra.orientation,
            desc = s.extra.orientationDesc,
            options = SettingsPrefs.ORIENTATION_OPTIONS,
            selected = orientation
        ) {
            orientation = it
            SettingsPrefs.setOrientation(context, it)
        }
        SegmentedCard(
            title = s.doubleTapSeek,
            desc = s.doubleTapSeekDesc,
            options = SettingsPrefs.SEEK_OPTIONS_MS,
            selected = seekMs
        ) {
            seekMs = it
            SettingsPrefs.setDoubleTapSeekMs(context, it)
        }
        SegmentedCard(
            title = s.controlsTimeout,
            desc = s.controlsTimeoutDesc,
            options = SettingsPrefs.TIMEOUT_OPTIONS_S,
            selected = timeout
        ) {
            timeout = it
            SettingsPrefs.setControlsTimeoutSec(context, it)
        }
        SegmentedCard(
            title = s.skipIntro,
            desc = s.skipIntroDesc,
            options = SettingsPrefs.SKIP_INTRO_OPTIONS_S,
            selected = skipIntro
        ) {
            skipIntro = it
            SettingsPrefs.setSkipIntroSeconds(context, it)
        }
        ToggleCard(s.extra.skipStamps, s.extra.skipStampsDesc, skipStampsEnabled) {
            skipStampsEnabled = it
            SettingsPrefs.setSkipStamps(context, it)
        }
        SegmentedCard(
            title = s.extra.bufferTitle,
            desc = s.extra.bufferDesc,
            options = SettingsPrefs.BUFFER_PROFILES.indices.toList(),
            selected = bufferProfile
        ) {
            bufferProfile = it
            SettingsPrefs.setBufferProfile(context, it)
        }

        // ---- Gestures ----
        Spacer(Modifier.height(20.dp))
        SectionLabel(s.sectionGestures)
        ToggleCard(s.gestureSeek, null, gestureSeek) {
            gestureSeek = it
            SettingsPrefs.setGestureSeek(context, it)
        }
        ToggleCard(s.gestureBrightness, null, gestureBrightness) {
            gestureBrightness = it
            SettingsPrefs.setGestureBrightness(context, it)
        }
        ToggleCard(s.gestureVolume, null, gestureVolume) {
            gestureVolume = it
            SettingsPrefs.setGestureVolume(context, it)
        }

        Spacer(Modifier.height(120.dp))
    }
}

@Composable
private fun ToggleCard(
    title: String,
    desc: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .padding(vertical = 5.dp)
            .clip(SmoothCornerShape(18.dp))
            .background(InkSurface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!desc.isNullOrBlank()) {
                Text(text = desc, style = MaterialTheme.typography.bodySmall, color = CloudMuted)
            }
        }
        Spacer(Modifier.width(12.dp))
        BitToggle(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun SegmentedCard(
    title: String,
    desc: String?,
    options: List<Int>,
    selected: Int,
    onChange: (Int) -> Unit
) {
    val s = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(SmoothCornerShape(18.dp))
            .background(InkSurface)
            .padding(16.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (!desc.isNullOrBlank()) {
            Text(text = desc, style = MaterialTheme.typography.bodySmall, color = CloudMuted)
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                Segment(
                    label = segmentLabel(s, title, option),
                    selected = option == selected
                ) { onChange(option) }
            }
        }
    }
}

/** Renders a value the way its group expects (quality "Auto", timeout "Never"…). */
private fun segmentLabel(
    s: com.bitstream.app.ui.i18n.BitStrings,
    group: String,
    value: Int
): String = when (group) {
    s.defaultQuality -> when {
        value <= 0 -> s.auto
        value >= 2160 -> "4K"
        else -> "${value}p"
    }
    s.controlsTimeout -> if (value <= 0) s.never else s.secondsShort(value)
    s.skipIntro -> if (value <= 0) s.subtitlesOff else s.secondsShort(value)
    s.extra.bufferTitle -> when (value) {
        0 -> s.extra.bufferLow
        1 -> s.extra.bufferBalanced
        2 -> s.extra.bufferSmooth
        else -> s.extra.bufferMax
    }
    s.doubleTapSeek -> s.secondsShort(value / 1000)
    s.extra.orientation -> when (value) {
        0 -> s.auto
        1 -> s.extra.orientationLandscape
        else -> s.extra.orientationPortrait
    }
    else -> value.toString()
}

@Composable
private fun Segment(label: String, selected: Boolean, onClick: () -> Unit) {
    Pressable(onClick = onClick) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) BitCyan else InkSurfaceVariant)
                .padding(horizontal = 16.dp, vertical = 9.dp)
        ) {
            Text(
                text = label,
                color = if (selected) Ink else Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}
