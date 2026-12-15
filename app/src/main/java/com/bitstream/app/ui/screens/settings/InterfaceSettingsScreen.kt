package com.bitstream.app.ui.screens.settings

import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bitstream.app.data.InterfacePrefs
import com.bitstream.app.ui.glass.GlassPolicy
import com.bitstream.app.ui.components.BackPill
import com.bitstream.app.ui.components.RowDivider
import com.bitstream.app.ui.components.SettingsGroup
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.SmoothCornerShape

@Composable
fun InterfaceSettingsScreen(onBack: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current

    var posterSize by remember { mutableIntStateOf(InterfacePrefs.posterSize(context)) }
    var glassEffects by remember { mutableStateOf(GlassPolicy.effectsEnabled(context)) }
    var showTitle by remember { mutableStateOf(InterfacePrefs.showPosterTitle(context)) }
    var showProvider by remember { mutableStateOf(InterfacePrefs.showPosterProvider(context)) }
    var showRating by remember { mutableStateOf(InterfacePrefs.showPosterRating(context)) }
    var heroRotate by remember { mutableStateOf(InterfacePrefs.heroAutoRotate(context)) }
    var showContinue by remember { mutableStateOf(InterfacePrefs.showContinueWatching(context)) }
    var showMyList by remember { mutableStateOf(InterfacePrefs.showMyList(context)) }
    var showCast by remember { mutableStateOf(InterfacePrefs.showCast(context)) }
    var showSimilar by remember { mutableStateOf(InterfacePrefs.showSimilar(context)) }
    var playerSource by remember { mutableStateOf(InterfacePrefs.playerShowSource(context)) }
    var playerEpisode by remember { mutableStateOf(InterfacePrefs.playerShowEpisode(context)) }
    var playerResolution by remember { mutableStateOf(InterfacePrefs.playerShowResolution(context)) }
    var playerTrackRail by remember { mutableStateOf(InterfacePrefs.playerShowTrackRail(context)) }
    var playerToolRail by remember { mutableStateOf(InterfacePrefs.playerShowToolRail(context)) }
    var playerProgress by remember { mutableStateOf(InterfacePrefs.playerShowProgress(context)) }
    var playerChips by remember { mutableStateOf(InterfacePrefs.playerShowChips(context)) }
    var playerIconsOnly by remember { mutableStateOf(InterfacePrefs.playerIconsOnly(context)) }
    var playerStats by remember { mutableStateOf(InterfacePrefs.playerShowStats(context)) }
    var playerSmooth by remember { mutableStateOf(InterfacePrefs.playerShowSmooth(context)) }
    var playerTitle by remember { mutableStateOf(InterfacePrefs.playerShowTitle(context)) }
    var playerLock by remember { mutableStateOf(InterfacePrefs.playerShowLock(context)) }
    var playerMore by remember { mutableStateOf(InterfacePrefs.playerShowMore(context)) }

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
            text = s.extra.interfaceSettings,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(s.extra.interfaceDesc, style = MaterialTheme.typography.bodyMedium, color = CloudMuted)

        Spacer(Modifier.height(22.dp))
        SettingsGroup(s.extra2.sectionEffects) {
            ToggleRow(s.extra2.glassEffects, s.extra2.glassEffectsDesc, glassEffects) { on ->
                glassEffects = on
                InterfacePrefs.setEffectsMode(context, if (on) 1 else 2)
            }
        }

        Spacer(Modifier.height(18.dp))
        SettingsGroup(s.extra.sectionPosters) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(
                    text = s.extra.posterSize,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SizeChip(s.extra.posterSizeCompact, posterSize == 0, Modifier.weight(1f)) {
                        posterSize = 0
                        InterfacePrefs.setPosterSize(context, 0)
                    }
                    SizeChip(s.extra.posterSizeNormal, posterSize == 1, Modifier.weight(1f)) {
                        posterSize = 1
                        InterfacePrefs.setPosterSize(context, 1)
                    }
                    SizeChip(s.extra.posterSizeLarge, posterSize == 2, Modifier.weight(1f)) {
                        posterSize = 2
                        InterfacePrefs.setPosterSize(context, 2)
                    }
                }
            }
            RowDivider()
            ToggleRow(s.extra.showPosterTitle, s.extra.showPosterTitleDesc, showTitle) {
                showTitle = it
                InterfacePrefs.setShowPosterTitle(context, it)
            }
            RowDivider()
            ToggleRow(s.extra.showPosterProvider, s.extra.showPosterProviderDesc, showProvider) {
                showProvider = it
                InterfacePrefs.setShowPosterProvider(context, it)
            }
            RowDivider()
            ToggleRow(s.extra.showPosterRating, s.extra.showPosterRatingDesc, showRating) {
                showRating = it
                InterfacePrefs.setShowPosterRating(context, it)
            }
        }

        Spacer(Modifier.height(18.dp))
        SettingsGroup(s.extra.sectionHome) {
            ToggleRow(s.extra.heroAutoRotate, null, heroRotate) {
                heroRotate = it
                InterfacePrefs.setHeroAutoRotate(context, it)
            }
            RowDivider()
            ToggleRow(s.extra.showContinueWatching, null, showContinue) {
                showContinue = it
                InterfacePrefs.setShowContinueWatching(context, it)
            }
            RowDivider()
            ToggleRow(s.extra.showMyList, s.extra.showMyListDesc, showMyList) {
                showMyList = it
                InterfacePrefs.setShowMyList(context, it)
            }
        }

        Spacer(Modifier.height(18.dp))
        SettingsGroup(s.extra.sectionDetails) {
            ToggleRow(s.extra.showCast, null, showCast) {
                showCast = it
                InterfacePrefs.setShowCast(context, it)
            }
            RowDivider()
            ToggleRow(s.extra.showSimilar, null, showSimilar) {
                showSimilar = it
                InterfacePrefs.setShowSimilar(context, it)
            }
        }

        Spacer(Modifier.height(18.dp))
        SettingsGroup(s.extra.sectionPlayer) {
            ToggleRow(s.extra.playerShowSource, s.extra.playerShowSourceDesc, playerSource) {
                playerSource = it
                InterfacePrefs.setPlayerShowSource(context, it)
            }
            RowDivider()
            ToggleRow(s.extra.playerShowEpisode, s.extra.playerShowEpisodeDesc, playerEpisode) {
                playerEpisode = it
                InterfacePrefs.setPlayerShowEpisode(context, it)
            }
            RowDivider()
            ToggleRow(
                s.extra.playerShowResolution,
                s.extra.playerShowResolutionDesc,
                playerResolution
            ) {
                playerResolution = it
                InterfacePrefs.setPlayerShowResolution(context, it)
            }
            RowDivider()
            ToggleRow(
                s.extra.playerShowTrackRail,
                s.extra.playerShowTrackRailDesc,
                playerTrackRail
            ) {
                playerTrackRail = it
                InterfacePrefs.setPlayerShowTrackRail(context, it)
            }
            RowDivider()
            ToggleRow(
                s.extra.playerShowToolRail,
                s.extra.playerShowToolRailDesc,
                playerToolRail
            ) {
                playerToolRail = it
                InterfacePrefs.setPlayerShowToolRail(context, it)
            }
            RowDivider()
            ToggleRow(
                s.extra.playerShowProgress,
                s.extra.playerShowProgressDesc,
                playerProgress
            ) {
                playerProgress = it
                InterfacePrefs.setPlayerShowProgress(context, it)
            }
            RowDivider()
            ToggleRow(s.extra.playerShowChips, s.extra.playerShowChipsDesc, playerChips) {
                playerChips = it
                InterfacePrefs.setPlayerShowChips(context, it)
            }
            RowDivider()
            ToggleRow(s.extra2.playerShowTitleLabel, s.extra2.playerShowTitleDesc, playerTitle) {
                playerTitle = it
                InterfacePrefs.setPlayerShowTitle(context, it)
            }
            RowDivider()
            ToggleRow(s.extra2.playerShowLockLabel, s.extra2.playerShowLockDesc, playerLock) {
                playerLock = it
                InterfacePrefs.setPlayerShowLock(context, it)
            }
            RowDivider()
            ToggleRow(s.extra2.playerShowMoreLabel, s.extra2.playerShowMoreDesc, playerMore) {
                playerMore = it
                InterfacePrefs.setPlayerShowMore(context, it)
            }
            RowDivider()
            ToggleRow(s.extra2.playerIconsOnlyLabel, s.extra2.playerIconsOnlyDesc, playerIconsOnly) {
                playerIconsOnly = it
                InterfacePrefs.setPlayerIconsOnly(context, it)
            }
            RowDivider()
            ToggleRow(s.extra2.playerStatsLabel, s.extra2.playerStatsDesc, playerStats) {
                playerStats = it
                InterfacePrefs.setPlayerShowStats(context, it)
            }
            RowDivider()
            ToggleRow(s.extra2.playerSmoothChipLabel, s.extra2.playerSmoothChipDesc, playerSmooth) {
                playerSmooth = it
                InterfacePrefs.setPlayerShowSmooth(context, it)
            }
        }

        Spacer(Modifier.height(120.dp))
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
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
            if (!subtitle.isNullOrBlank()) {
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = CloudMuted)
            }
        }
        Spacer(Modifier.width(12.dp))
        BitToggle(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SizeChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Pressable(onClick = onClick, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(
                    SmoothCornerShape(14.dp),
                    tint = if (selected) BitCyan.copy(alpha = 0.24f) else InkSurface
                )
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) BitCyan else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

