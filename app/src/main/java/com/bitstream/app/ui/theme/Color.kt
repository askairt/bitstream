package com.bitstream.app.ui.theme

import androidx.compose.ui.graphics.Color

/** Brand: the mark and the launcher keep their identity, so these stay colourful. */
val BrandBlue = Color(0xFF5B8CFF)
val BrandCyan = Color(0xFF22D3EE)
val BrandViolet = Color(0xFFA78BFA)

/**
 * UI accents are black and white. The old names stay so call sites do not change,
 * but each now resolves to white or a grey, which removes the neon blue from the
 * interface while leaving the logo alone.
 */
val BitBlue = Color(0xFFE8E8E8)
val BitCyan = Color(0xFFFFFFFF)
val BitViolet = Color(0xFFBDBDBD)
val BitMagenta = Color(0xFFF2F2F2)
val BitBlueDim = Color(0xFF2A2A2A)

/** Surfaces (dark-first) */
val Ink = Color(0xFF0B0D12)
val InkSurface = Color(0xFF12141A)
val InkSurfaceVariant = Color(0xFF1A1D26)
val InkOutline = Color(0xFF2A2E3A)

/** Text */
val CloudWhite = Color(0xFFE6E9F0)
val CloudMuted = Color(0xFF9AA0AE)
val CloudFaint = Color(0xFF5F6675)