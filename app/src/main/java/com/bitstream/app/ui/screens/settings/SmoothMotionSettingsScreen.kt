package com.bitstream.app.ui.screens.settings

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bitstream.app.data.InterfacePrefs
import com.bitstream.app.data.SettingsPrefs
import com.bitstream.app.ui.components.BackPill
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.RowDivider
import com.bitstream.app.ui.components.SettingsGroup
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurfaceVariant
import io.github.ivorisnoob.smoothmotion.media3.SmoothMotion
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The dedicated smooth motion page. The player sheet is a quick remote while a
 * video plays; this page is where every option, its trade-off and the automatic
 * behaviour are explained in one place.
 */
@Composable
fun SmoothMotionSettingsScreen(onBack: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current

    val supported = remember { SmoothMotion.isSupported(context) }
    var enabled by remember { mutableStateOf(SettingsPrefs.smoothMotion(context)) }
    var cap by remember { mutableIntStateOf(SettingsPrefs.smoothMotionMaxFps(context)) }
    var showStats by remember { mutableStateOf(InterfacePrefs.playerShowStats(context)) }
    var fallbackOff by remember { mutableStateOf(SettingsPrefs.smoothMotionFallbackOff(context)) }
    var stable by remember { mutableIntStateOf(SettingsPrefs.smoothMotionStableFps(context)) }
    val panelHz = rememberPanelHz(context)
    val maxHz = remember { maxPanelHz(context) }

    val maxRounded = maxHz
    val lowRam = remember {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
            ?.isLowRamDevice == true
    }
    val matchStart = when {
        stable > 0 -> min(stable, maxRounded)
        lowRam -> min(60, maxRounded)
        else -> maxRounded
    }
    val effective = when {
        cap == 0 -> matchStart
        maxRounded <= 0 -> cap
        else -> min(cap, maxRounded)
    }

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
            text = s.extra2.smoothMotion,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = s.extra2.smoothMotionDesc,
            style = MaterialTheme.typography.bodyMedium,
            color = CloudMuted
        )

        // ---- Status ----
        Spacer(Modifier.height(18.dp))
        SettingsGroup(s.extra2.smStatusSection) {
            InfoRow(
                label = s.extra2.smoothMotion,
                value = if (supported) s.extra2.smSupportedDevice else s.extra2.smoothMotionUnsupported,
                accent = supported
            )
            RowDivider()
            InfoRow(
                label = s.extra2.smScreen,
                value = s.extra2.smPanelNow(panelHz.roundToInt().toString()) +
                    "  ·  " + s.extra2.smPanelMax(maxRounded.toString())
            )
            RowDivider()
            InfoRow(
                label = s.extra2.smRateCap,
                value = s.extra2.smCapEffective(effective)
            )
            RowDivider()
            InfoRow(
                label = s.extra2.smLearnedLabel,
                value = if (stable > 0) {
                    s.extra2.smFpsText(stable.toString())
                } else {
                    s.extra2.smLearnedUnknown
                }
            )
            RowDivider()
            LinkRow(s.extra2.smLearnedReset) {
                stable = 0
                SettingsPrefs.setSmoothMotionStableFps(context, 0)
            }
        }

        // ---- Interpolation ----
        Spacer(Modifier.height(18.dp))
        SettingsGroup(s.extra2.smInterpolationSection) {
            ToggleRow(
                title = s.extra2.smoothMotion,
                desc = if (supported) {
                    s.extra2.smToggleDesc
                } else {
                    s.extra2.smoothMotionUnsupported
                },
                checked = enabled,
                enabled = supported
            ) {
                enabled = it
                SettingsPrefs.setSmoothMotion(context, it)
            }
            RowDivider()
            ToggleRow(
                title = s.extra2.smShowStats,
                desc = s.extra2.smToggleStatsDesc,
                checked = showStats,
                enabled = true
            ) {
                showStats = it
                InterfacePrefs.setPlayerShowStats(context, it)
            }
            RowDivider()
            ToggleRow(
                title = s.extra2.smFallbackLabel,
                desc = s.extra2.smFallbackDesc,
                checked = fallbackOff,
                enabled = true
            ) {
                fallbackOff = it
                SettingsPrefs.setSmoothMotionFallbackOff(context, it)
            }
        }

        // ---- Frame rate ----
        Spacer(Modifier.height(18.dp))
        SettingsGroup(s.extra2.smRateCap) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CapPill(
                        label = s.extra2.smMatchScreen,
                        selected = cap == 0
                    ) {
                        cap = 0
                        SettingsPrefs.setSmoothMotionMaxFps(context, 0)
                    }
                    listOf(60, 90, 120).forEach { value ->
                        CapPill(
                            label = "$value",
                            selected = cap == value
                        ) {
                            cap = value
                            SettingsPrefs.setSmoothMotionMaxFps(context, value)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = s.extra2.smCapEffective(effective),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = s.extra2.smCapOptionDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudMuted
                )
                if (cap != 0 && maxRounded > cap) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = s.extra2.smCapJudder(cap, maxRounded),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFB74D)
                    )
                }
            }
        }

        // ---- Automatic step down ----
        Spacer(Modifier.height(18.dp))
        SettingsGroup(s.extra2.smAutoSection) {
            SectionText(s.extra2.smAutoNote)
            RowDivider()
            SectionText(s.extra2.smGuardNote)
        }

        // ---- When it pauses ----
        Spacer(Modifier.height(18.dp))
        SettingsGroup(s.extra2.smPauseSection) {
            Column(modifier = Modifier.padding(16.dp)) {
                listOf(
                    s.extra2.smLive,
                    s.extra2.smHdr,
                    s.extra2.smHot,
                    s.extra2.smBattery,
                    s.extra2.smCannotKeepUp,
                    s.extra2.smGpuUnsupported
                ).forEach { line ->
                    Text(
                        text = "• $line",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CloudMuted,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }
            }
        }

        // ---- Notes ----
        Spacer(Modifier.height(18.dp))
        SettingsGroup(s.extra2.smNotesSection) {
            SectionText(s.extra2.smLearnedNote)
            RowDivider()
            SectionText(s.extra2.smPixelHint)
            RowDivider()
            SectionText(s.extra2.smBatteryNote)
            RowDivider()
            SectionText(s.extra2.smEngineNote(SmoothMotion.TESTED_MEDIA3_VERSION))
        }

        Spacer(Modifier.height(120.dp))
    }
}

@Composable
private fun InfoRow(label: String, value: String, accent: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (accent) BitCyan else CloudMuted,
            fontWeight = if (accent) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = BitCyan,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    desc: String?,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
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
private fun SectionText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = CloudMuted,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    )
}

@Composable
private fun CapPill(label: String, selected: Boolean, onClick: () -> Unit) {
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

/** The highest refresh rate the panel advertises at its current resolution. */
private fun maxPanelHz(context: Context): Int {
    val display = context.getSystemService(DisplayManager::class.java)
        ?.getDisplay(Display.DEFAULT_DISPLAY) ?: return 120
    return runCatching {
        val current = display.mode
        display.supportedModes
            .filter {
                it.physicalWidth == current.physicalWidth &&
                    it.physicalHeight == current.physicalHeight
            }
            .maxOf { it.refreshRate }
            .roundToInt()
    }.getOrDefault(120)
}

/** The panel's current refresh rate, updated when the system switches modes. */
@Composable
private fun rememberPanelHz(context: Context): Float {
    val manager = remember(context) { context.getSystemService(DisplayManager::class.java) }
    var hz by remember {
        mutableFloatStateOf(
            manager?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 0f
        )
    }
    DisposableEffect(manager) {
        if (manager == null) return@DisposableEffect onDispose { }
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    hz = manager.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: hz
                }
            }
        }
        manager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.unregisterDisplayListener(listener) }
    }
    return hz
}