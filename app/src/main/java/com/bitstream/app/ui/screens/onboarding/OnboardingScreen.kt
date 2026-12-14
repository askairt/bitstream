package com.bitstream.app.ui.screens.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bitstream.app.data.AppLanguage
import com.bitstream.app.data.InterfacePrefs
import com.bitstream.app.engine.AvailableProvider
import com.bitstream.app.engine.ProviderCategories
import com.bitstream.app.engine.ProviderPrefs
import com.bitstream.app.engine.installProvider
import com.bitstream.app.engine.loadProviderCatalog
import com.bitstream.app.ui.components.BitstreamMark
import com.bitstream.app.ui.components.BitToggle
import com.bitstream.app.ui.components.GhostButton
import com.bitstream.app.ui.components.GlassButton
import com.bitstream.app.ui.components.GlassSearchField
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.findActivity
import com.bitstream.app.ui.components.foldForSearch
import com.bitstream.app.ui.glass.glassSurface
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.BitBlue
import com.bitstream.app.ui.theme.BitCyan
import com.bitstream.app.ui.theme.BitViolet
import com.bitstream.app.ui.theme.CloudFaint
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.CloudWhite
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkOutline
import com.bitstream.app.ui.theme.InkSurface
import com.bitstream.app.ui.theme.InkSurfaceVariant
import com.bitstream.app.ui.theme.SmoothCornerShape
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.plugins.PluginManager
import kotlinx.coroutines.launch

/**
 * First-run setup.
 *
 * This is a setup wizard, not a marketing carousel: every step makes a decision
 * the app actually needs before the first screen is useful (language, which
 * sources are on, how dense the grids are). CloudStream does the same, and it is
 * why its first run feels like part of the product rather than an ad in front of
 * it. Each step writes straight to the real preference stores, so leaving early
 * keeps whatever was already chosen.
 */

private const val STEP_LANGUAGE = 0
private const val STEP_SOURCES = 1
private const val STEP_LOOK = 2
private const val STEP_COUNT = 3

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current

    var step by remember { mutableIntStateOf(STEP_LANGUAGE) }

    // The sources step shows the full catalog grouped by category, so the user can
    // pick by what a provider actually carries instead of seeing only what is
    // already installed (which at first launch is just the two bundled plugins).
    var catalog by remember { mutableStateOf<List<AvailableProvider>>(emptyList()) }
    var catalogLoading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        catalog = runCatching { loadProviderCatalog(context) }.getOrDefault(emptyList())
        catalogLoading = false
    }

    val driftTransition = rememberInfiniteTransition(label = "setupGlow")
    val drift by driftTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(11000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B0D12), Color(0xFF14161C), Color(0xFF0B0D12))
                )
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(BitBlue.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(520f + drift * 60f, 200f),
                        radius = 720f
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(BitViolet.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(100f - drift * 40f, 1500f),
                        radius = 620f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            SetupHeader(
                step = step,
                total = STEP_COUNT,
                onSkip = onFinish
            )

            Spacer(Modifier.height(20.dp))

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    val enter = slideInHorizontally { if (forward) it / 4 else -it / 4 } +
                        fadeIn(tween(240))
                    val exit = slideOutHorizontally { if (forward) -it / 4 else it / 4 } +
                        fadeOut(tween(160))
                    enter togetherWith exit
                },
                label = "setupStep",
                modifier = Modifier.weight(1f)
            ) { index ->
                when (index) {
                    STEP_LANGUAGE -> LanguageStep()
                    STEP_SOURCES -> SourcesStep(
                        loading = catalogLoading,
                        providers = catalog
                    )
                    else -> LookStep()
                }
            }

            SetupFooter(
                step = step,
                onBack = { if (step > 0) step-- },
                onNext = { if (step == STEP_COUNT - 1) onFinish() else step++ }
            )
        }
    }
}

@Composable
private fun SetupHeader(step: Int, total: Int, onSkip: () -> Unit) {
    val s = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BitstreamMark(size = 34.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = s.appName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = s.extra.setupStep(step + 1, total),
                style = MaterialTheme.typography.labelSmall,
                color = CloudFaint
            )
        }
        Spacer(Modifier.weight(1f))
        Pressable(onClick = onSkip) {
            Text(
                text = s.onboardSkip,
                color = CloudMuted,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    StepBar(step = step, total = total)
}

/** Segmented progress bar: one filled segment per completed step. */
@Composable
private fun StepBar(step: Int, total: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(total) { i ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (i <= step) {
                            Brush.horizontalGradient(listOf(BitBlue, BitCyan))
                        } else {
                            Brush.horizontalGradient(listOf(InkOutline, InkOutline))
                        }
                    )
            )
        }
    }
}

@Composable
private fun StepTitle(title: String, desc: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        fontWeight = FontWeight.Bold
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = desc,
        style = MaterialTheme.typography.bodyMedium,
        color = CloudMuted
    )
    Spacer(Modifier.height(22.dp))
}

// ---- Step 1: language -------------------------------------------------------

@Composable
private fun LanguageStep() {
    val s = LocalStrings.current
    val context = LocalContext.current
    val current = AppLanguage.tag(context).orEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        StepTitle(s.extra.setupLanguageTitle, s.extra.setupLanguageDesc)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            AppLanguage.choices.forEach { choice ->
                SetupRow(
                    title = if (choice.tag.isEmpty()) s.extra.languageSystemDefault else choice.label,
                    selected = choice.tag == current
                ) {
                    if (choice.tag != current) {
                        // The locale is read in attachBaseContext, so the activity has
                        // to be recreated for the strings and layout direction to
                        // switch. The setup state survives because it is remembered
                        // per composition, and the step is not persisted anyway.
                        AppLanguage.set(context, choice.tag)
                        context.findActivity()?.recreate()
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

// ---- Step 2: sources --------------------------------------------------------

@Composable
private fun SourcesStep(
    loading: Boolean,
    providers: List<AvailableProvider>
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var installing by remember { mutableStateOf<String?>(null) }
    var version by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    val providerVersion = ProviderPrefs.version

    // The megarepo can bring hundreds of extensions, so a search field keeps the
    // step usable instead of one enormous scroll.
    val foldedQuery = foldForSearch(query)
    val visible = remember(providers, foldedQuery) {
        if (foldedQuery.isBlank()) {
            providers
        } else {
            providers.filter {
                foldForSearch(it.name).contains(foldedQuery) ||
                    foldForSearch(it.language.orEmpty()).contains(foldedQuery)
            }
        }
    }

    // Installed set refreshes whenever something is installed or toggled.
    val installed = remember(version, providerVersion) {
        providers.filter { it.installed || PluginManager.getPluginPath(
            context, it.internalName, it.repoUrl
        ).exists() }
    }
    val grouped = remember(visible) {
        ProviderCategories.ORDER.mapNotNull { cat ->
            val list = visible.filter { ProviderCategories.categoryFor(it.tvTypes, it.language) == cat }
            if (list.isEmpty()) null else cat to list
        }
    }
    val totalEnabled = installed.count { ProviderPrefs.isEnabled(it.name, context) }

    Column(modifier = Modifier.fillMaxSize()) {
        StepTitle(s.extra.setupSourcesTitle, s.extra.setupSourcesDesc)

        if (loading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = BitCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(28.dp)
                )
            }
            return@Column
        }

        if (providers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = s.extra.setupSourcesNone,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CloudMuted
                )
            }
            return@Column
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = s.extra.setupEnabledCount(totalEnabled, installed.size),
                style = MaterialTheme.typography.labelLarge,
                color = CloudFaint,
                modifier = Modifier.weight(1f)
            )
            Pressable(onClick = {
                installed.forEach { ProviderPrefs.setEnabled(it.name, true, context) }
            }) {
                Text(
                    text = s.extra.enableAll,
                    style = MaterialTheme.typography.labelLarge,
                    color = BitCyan,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }

        if (providers.size > 8) {
            GlassSearchField(
                value = query,
                placeholder = s.extra2.setupSearchProviders,
                onChange = { query = it }
            )
            Spacer(Modifier.height(10.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            grouped.forEach { (cat, list) ->
                ProviderCategoryHeader(label = s.extra.setupCategoryName(cat))
                list.forEach { provider ->
                    ProviderSetupRow(
                        provider = provider,
                        installed = provider in installed,
                        enabled = ProviderPrefs.isEnabled(provider.name, context),
                        installing = installing == provider.internalName,
                        onToggle = {
                            ProviderPrefs.setEnabled(provider.name, !ProviderPrefs.isEnabled(provider.name, context), context)
                        },
                        onInstall = {
                            installing = provider.internalName
                            scope.launch {
                                val ok = runCatching { installProvider(context, provider) }.getOrDefault(false)
                                installing = null
                                if (ok) version++
                            }
                        }
                    )
                }
            }
            if (installed.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = s.extra.setupSomeAvailable,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudFaint
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** Small label above each provider group. */
@Composable
private fun ProviderCategoryHeader(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        color = CloudWhite,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 8.dp)
    )
}

/** One provider: name, what it carries, install/toggle on the right. */
@Composable
private fun ProviderSetupRow(
    provider: AvailableProvider,
    installed: Boolean,
    enabled: Boolean,
    installing: Boolean,
    onToggle: () -> Unit,
    onInstall: () -> Unit
) {
    val s = LocalStrings.current
    val content = remember(provider) { ProviderCategories.describe(provider.tvTypes) }

    Pressable(
        onClick = { if (!installed && !installing) onInstall() },
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(SmoothCornerShape(14.dp), tint = InkSurface)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = provider.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (installed) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (content.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = content.joinToString(" · ") { c -> s.extra.setupContentName(c) },
                        style = MaterialTheme.typography.bodySmall,
                        color = CloudMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                provider.language?.takeIf { it.isNotBlank() && it != "en" }?.let { lang ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = lang.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = CloudFaint
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            when {
                installing -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = BitCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = s.extra.setupInstalling,
                        style = MaterialTheme.typography.labelMedium,
                        color = BitCyan
                    )
                }
                installed -> BitToggle(checked = enabled, onCheckedChange = { onToggle() })
                else -> {
                    Text(
                        text = s.extra.setupInstall,
                        style = MaterialTheme.typography.labelMedium,
                        color = BitCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

// ---- Step 3: look -----------------------------------------------------------

@Composable
private fun LookStep() {
    val s = LocalStrings.current
    val context = LocalContext.current
    var posterSize by remember { mutableIntStateOf(InterfacePrefs.posterSize(context)) }

    Column(modifier = Modifier.fillMaxSize()) {
        StepTitle(s.extra.setupLookTitle, s.extra.setupLookDesc)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = s.extra.posterSize,
                style = MaterialTheme.typography.titleSmall,
                color = CloudMuted,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
            )
            PosterSizePreview(
                selected = posterSize,
                onSelect = {
                    posterSize = it
                    InterfacePrefs.setPosterSize(context, it)
                }
            )
            Spacer(Modifier.height(18.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(SmoothCornerShape(18.dp), tint = InkSurface)
                    .padding(16.dp)
            ) {
                Text(
                    text = s.extra.setupChangeLater,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudFaint
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/**
 * Live preview of the three poster densities, so the choice is made by looking
 * at it instead of reading "Compact / Normal / Large".
 */
@Composable
private fun PosterSizePreview(selected: Int, onSelect: (Int) -> Unit) {
    val s = LocalStrings.current
    val labels = listOf(
        s.extra.posterSizeCompact,
        s.extra.posterSizeNormal,
        s.extra.posterSizeLarge
    )
    // Column counts that mirror POSTER_SIZES_DP (84 / 96 / 112 dp) on a phone.
    val columns = listOf(4, 3, 2)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val isSelected = index == selected
            Pressable(onClick = { onSelect(index) }, modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(
                            SmoothCornerShape(16.dp),
                            tint = if (isSelected) BitCyan.copy(alpha = 0.22f) else InkSurface
                        )
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Mini grid preview.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val rows = (columns[index] + 1) / 2
                        repeat(rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                repeat(columns[index]) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(max = 34.dp)
                                            .background(
                                                if (isSelected) BitCyan.copy(alpha = 0.5f)
                                                else InkSurfaceVariant,
                                                SmoothCornerShape(4.dp)
                                            )
                                            .height(34.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) BitCyan else CloudMuted,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ---- Shared rows and footer -------------------------------------------------

/** A selectable row with an optional check or custom trailing content. */
@Composable
private fun SetupRow(
    title: String,
    selected: Boolean,
    showCheck: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(SmoothCornerShape(14.dp), tint = InkSurface)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected) CloudWhite else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.weight(1f)
            )
            if (trailing != null) {
                trailing()
            } else if (showCheck && selected) {
                Text(
                    text = "✓",
                    style = MaterialTheme.typography.titleMedium,
                    color = BitCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SetupFooter(step: Int, onBack: () -> Unit, onNext: () -> Unit) {
    val s = LocalStrings.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        GlassButton(
            text = if (step == STEP_COUNT - 1) s.extra.setupFinish else s.extra.setupNext,
            onClick = onNext
        )
        Spacer(Modifier.height(10.dp))
        AnimatedContent(
            targetState = step > 0,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "setupBack"
        ) { showBack ->
            if (showBack) {
                GhostButton(text = s.back, onClick = onBack)
            } else {
                Box(Modifier.height(48.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
