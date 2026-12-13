package com.bitstream.app.ui.components

import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.bitstream.app.data.SettingsPrefs
import java.util.concurrent.atomic.AtomicBoolean

/**
 * What a touch *meant*, not what it should feel like. Call sites say
 * `haptics.play(Haptic.Select)` so a screen never has to know what the motor
 * under it can do.
 */
enum class Haptic {
    /** The lightest single beat, for a frequent or continuous interaction. */
    Tick,

    /** A plain button press with no state behind it. */
    Tap,

    /** A discrete choice landing: a tab, a picker row. */
    Select,

    /** Switching something on. */
    ToggleOn,

    /** Switching it back off. */
    ToggleOff
}

/**
 * A handle on the device motor, obtained with [rememberHaptics]. Cheap to hold
 * and cheap to call. No-ops when the app's own switch is off or the user turned
 * the system "Touch feedback" setting off, the same preference the OS uses.
 */
class Haptics internal constructor(
    private val vibrator: Vibrator?,
    private val systemEnabled: () -> Boolean,
    private val appEnabled: () -> Boolean
) {
    fun play(haptic: Haptic) {
        val vibrator = vibrator ?: return
        if (!systemEnabled() || !appEnabled()) return
        runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                @Suppress("DEPRECATION")
                vibrator.vibrate(if (haptic == Haptic.Tick) 8L else 16L)
                return
            }
            val effect = effectFor(haptic) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attributes = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_TOUCH)
                    .build()
                vibrator.vibrate(effect, attributes)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect)
            }
        }
    }

    private fun effectFor(haptic: Haptic): VibrationEffect? {
        // Predefined effects only exist from API 29; below that a short one-shot.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val id = when (haptic) {
                Haptic.Tick -> VibrationEffect.EFFECT_TICK
                Haptic.Tap, Haptic.Select, Haptic.ToggleOn -> VibrationEffect.EFFECT_CLICK
                Haptic.ToggleOff -> VibrationEffect.EFFECT_TICK
            }
            val supported = runCatching { vibrator?.areEffectsSupported(id) }
                .getOrNull()
                ?.isNotEmpty() == true
            return if (supported) VibrationEffect.createPredefined(id) else null
        }
        @Suppress("DEPRECATION")
        return VibrationEffect.createOneShot(
            if (haptic == Haptic.Tick) 8L else 16L,
            VibrationEffect.DEFAULT_AMPLITUDE
        )
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val context = LocalContext.current
    return remember(context) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                ?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }?.takeIf { it.hasVibrator() }
        Haptics(
            vibrator = vibrator,
            systemEnabled = systemHapticsWatcher(context),
            appEnabled = { SettingsPrefs.haptics(context) }
        )
    }
}

/**
 * Reads the system "Touch feedback" switch once and then only when it changes,
 * rather than making a binder call on every tap. From API 33 the USAGE_TOUCH
 * attribute lets the platform apply the same preference itself.
 */
private fun systemHapticsWatcher(context: Context): () -> Boolean {
    val resolver = context.contentResolver
    fun read(): Boolean = runCatching {
        Settings.System.getInt(resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
    }.getOrDefault(true)

    val enabled = AtomicBoolean(read())
    val observer = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean) {
            enabled.set(read())
        }
    }
    runCatching {
        resolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.HAPTIC_FEEDBACK_ENABLED),
            false,
            observer
        )
    }
    return { enabled.get() }
}
