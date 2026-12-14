package com.bitstream.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * The app's single dark scheme, with **every** Material 3 role pinned.
 *
 * Unset roles fall back to Material's baseline palette, which differs between
 * Material versions and carries a purple tint, so a component that reached for
 * one of them (a card, an elevated surface, a bottom sheet) could come out a
 * different shade than the rest of the app. Pinning them all keeps every surface
 * on the same greys on every device.
 *
 * `surfaceTint` is transparent on purpose: Material 3 tints elevated surfaces
 * with it, and with the monochrome accent (near-white primary) that overlay made
 * cards lighter the higher they sat. With flat, explicit surfaces instead, a card
 * is the same grey everywhere.
 */
private val BitDarkColors = darkColorScheme(
    primary = BitBlue,
    onPrimary = Ink,
    primaryContainer = BitBlueDim,
    onPrimaryContainer = CloudWhite,
    inversePrimary = Ink,
    secondary = BitCyan,
    onSecondary = Ink,
    secondaryContainer = InkSurfaceVariant,
    onSecondaryContainer = CloudWhite,
    tertiary = BitViolet,
    onTertiary = Ink,
    tertiaryContainer = InkSurfaceVariant,
    onTertiaryContainer = CloudWhite,
    background = Ink,
    onBackground = CloudWhite,
    surface = InkSurface,
    onSurface = CloudWhite,
    surfaceVariant = InkSurfaceVariant,
    onSurfaceVariant = CloudMuted,
    surfaceTint = Color.Transparent,
    surfaceBright = InkSurfaceVariant,
    surfaceDim = Ink,
    surfaceContainerLowest = Ink,
    surfaceContainerLow = InkSurface,
    surfaceContainer = InkSurfaceVariant,
    surfaceContainerHigh = InkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF22252E),
    inverseSurface = CloudWhite,
    inverseOnSurface = Ink,
    outline = InkOutline,
    outlineVariant = InkOutline,
    scrim = Color.Black,
    error = BitMagenta,
    onError = Ink,
    errorContainer = Color(0xFF3A3A3A),
    onErrorContainer = Color(0xFFF2F2F2)
)

@Composable
fun BitstreamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BitDarkColors,
        typography = BitTypography,
        shapes = BitShapes,
        content = content
    )
}
