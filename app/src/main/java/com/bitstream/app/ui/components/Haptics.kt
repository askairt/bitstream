package com.bitstream.app.ui.components

import android.content.ContentResolver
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
        // Predefined effects exist from API 29; below that a short one-shot.
        // Guarded here as well as at the call site, so this function stays safe
        // on its own and the API level is visible where the effect is created.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val id = when (haptic) {
                Haptic.Tick -> VibrationEffect.EFFECT_TICK
                Haptic.Tap, Haptic.Select, Haptic.ToggleOn -> VibrationEffect.EFFECT_CLICK
                Haptic.ToggleOff -> VibrationEffect.EFFECT_TICK
            }
            // areEffectsSupported only exists from API 30 and returns one status
            // per requested id. On API 29 createPredefined is already valid, so
            // skip the probe rather than letting a missing method kill the buzz.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val supported = runCatching { vibrator?.areEffectsSupported(id) }
                    .getOrNull()
                    ?.firstOrNull() == Vibrator.VIBRATION_EFFECT_SUPPORT_YES
                if (!supported) return null
            }
            return VibrationEffect.createPredefined(id)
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
    return remember(context) { HapticsProvider.get(context) }
}

/**
 * One [Haptics] for the whole app.
 *
 * It used to be created per control, so every picker row registered its own
 * ContentObserver. Opening a list of sources meant a binder call and a live
 * observer per row, which is what made long pickers stutter. The observer and the
 * vibrator are made once for the process instead; the app switch and the system
 * setting are still read live.
 */
private object HapticsProvider {
    @Volatile
    private var instance: Haptics? = null

    fun get(context: Context): Haptics {
        instance?.let { return it }
        synchronized(this) {
            instance?.let { return it }
            val app = context.applicationContext
            val resolver = app.contentResolver
            val enabled = AtomicBoolean(readSystemHaptics(resolver))
            val observer = object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) {
                    enabled.set(readSystemHaptics(resolver))
                }
            }
            runCatching {
                resolver.registerContentObserver(
                    Settings.System.getUriFor(Settings.System.HAPTIC_FEEDBACK_ENABLED),
                    false,
                    observer
                )
            }
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                    ?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }?.takeIf { it.hasVibrator() }
            val haptics = Haptics(
                vibrator = vibrator,
                systemEnabled = { enabled.get() },
                appEnabled = { SettingsPrefs.haptics(app) }
            )
            instance = haptics
            return haptics
        }
    }
}

/**
 * Reads the system "Touch feedback" switch, the same preference the OS uses.
 * From API 33 the USAGE_TOUCH attribute lets the platform apply it itself, but
 * the app also needs the value to decide whether to buzz at all.
 */
private fun readSystemHaptics(resolver: ContentResolver): Boolean = runCatching {
    Settings.System.getInt(resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
}.getOrDefault(true)
