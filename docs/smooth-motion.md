# Smooth motion (frame interpolation)

An optional player feature that turns 24, 25 or 30 fps video into 60 fps by
drawing in-between frames on the GPU. It is off by default: it costs battery and
makes the phone warmer.

## What it uses

- Library: [Ivorisnoob/smoothmotion-android](https://github.com/Ivorisnoob/smoothmotion-android),
  Apache-2.0. It is a port of `open-svpflow`, an independent reimplementation of
  SmoothVideo Project's method. It estimates motion block by block on the GPU and
  warps each new frame along it; it does not blend two frames together.
- Needs OpenGL ES 3.2. On a phone without it, or with a driver that rejects the
  shaders, `SmoothMotion.isSupported(context)` is false and nothing is installed.
- It times frames to the display and asks for the higher refresh rate itself.
- It backs off by itself for live streams, HDR, battery saver, a warm phone, and
  when more than 10% of frames drop over about ten seconds.

## Costs it imposed on the app

- **Media3 1.9.3 to 1.11.0.** The library is tested against 1.11.0 and uses the
  effect pipeline. The app's `media3` version in `gradle/libs.versions.toml` was
  raised to match.
- **minSdk 23 to 24.** The library requires 24. The version catalog and
  `AGENTS.md` were updated.

## Where it is wired

`ui/screens/player/PlayerScreen.kt`:

- `SmoothMotion.install(player, context, SmoothMotionConfig(enabled, maxFps = 60))`
  runs right after `ExoPlayer.Builder(...).build()` and before the first
  `prepare()`. Media3 decides on the first prepare whether video goes through an
  effect pipeline, so installing later throws. The initial media item and
  `prepare()` were moved into a one-shot `LaunchedEffect` so the install still
  happens first.
- `smoothMotion?.release()` runs before `exo.release()`.
- The `PlayerView` is bound with `bindSmoothMotion` after its player is set, and
  unbound in `onRelease`.
- **The player reports a video size of 0x0 while the effect is in the pipeline**,
  so the resolution badge falls back to the selected video track's `Format`
  (`trackVideoSize` in `onTracksChanged`). `bindSmoothMotion` keeps the picture's
  aspect and zoom correct.

`ui/screens/settings/SmoothMotionSettingsScreen.kt`:

- A dedicated **Smooth motion** page under Settings > Playback owns every control:
  the support and panel status, the on/off switch, the frame rate cap with its
  trade-off, the automatic step-down and guard rules, the pause reasons, and the
  battery and engine notes. The quick switch in Player settings and the sheet in
  the player write the same two prefs.
- The stored choice is `SettingsPrefs.smoothMotion`; the cap is
  `SettingsPrefs.smoothMotionMaxFps` (0 = match screen).

## Panel matching

A 120 Hz phone does not have to run at 120: the system can keep the app at 90 or
60. If the engine targets 120 while the panel sits at 60, every output frame
lands on one or two refreshes and the picture hitches. While the player is open,
the app therefore sets the window's `preferredDisplayModeId` to the supported
mode closest to the engine target (the highest mode for Match screen) and clears
it on exit. The stats readout follows the panel's real mode through
`DisplayManager.DisplayListener`, so `screen` is the current mode, not the
capability.

If the readout still hitches with `output` and `screen` equal, the panel is not
the problem: the GPU is missing frames. Lower the cap (120 to 90 to 60) or the
video resolution until `output` holds steady.

## Adaptive tuning

The library has its own drop guard, but it only sees decoder drops and it pauses
the effect. The player adds a faster governor while a video plays, sampled every
500 ms:

- More than 5 fps below the target for 1.5 s steps the cap down: 120 to 90 to 60,
  with a 4 s cooldown so it does not thrash.
- At 60, more than 5 fps below for 3 s turns interpolation off for this video
  (session only) when **Stop instead of stutter** is on, rather than showing
  dropped frames. With it off, the player stays at 60.
- The rate that held is stored as the **learned rate**. Match screen starts there
  next time, so a phone that cannot do its panel maximum stops switching the
  panel mode mid-playback after the first video. The page shows the learned rate
  and resets it. Until a rate is learned, a low-RAM device starts at 60 rather
  than the panel maximum.
- The panel mode is chosen among modes at the current resolution, so a rate that
  only exists at another size cannot resize the panel and glitch the picture.

## In the player

- An icon-only chip sits in the bottom action bar. It tints cyan while
  interpolation is running. It is only shown when the effect was installed and
  the setting allows it.
- Tapping it opens a sheet with the live state, an on/off switch, a **Match
  screen / 60 / 90 / 120** cap, a **Stats on screen** switch and a two-column
  panel of live counters: source and output fps, target, screen Hz, frames
  drawn and emitted, frame pairs and the unmatched percentage.
- **Match screen** (the default) asks the engine for the display's own rate, so
  the output equals the panel and every frame is shown for the same time. A cap
  below the panel's rate is the usual cause of judder: 60 output on a 90 Hz
  screen gives each frame one or two refreshes, alternating.
- **Stats on screen** shows a plain two-line monospace readout while a video
  plays, independent of the controls, so it can be watched with the chrome
  hidden. Tapping it opens the sheet.
- The counters come from `smoothMotion.control`, which the GPU writes; the
  overlay and the sheet poll it every 500 ms into Compose state.
- The cap is stored in `SettingsPrefs.smoothMotionMaxFps` (0 = match screen).

## Interface settings

Settings > Interface > Player now also covers the title, the lock, the settings
gear, the smooth motion chip, the live stats overlay and an **Icon-only
buttons** switch. With icon-only on, the player chips drop their labels and
their icons grow from 20 dp to 22 dp over a stronger scrim, so an unlabelled row
still reads clearly.

## Device check

The emulator cannot run the engine (no ES 3.2); test on a phone with a 90 or
120 Hz screen.

```bash
adb logcat -s SmoothMotion
```

Look for `Installed`, `Motion engine: compute (GLES 3.2)`, `Interpolating up to
60 fps`, then a counters line every ten seconds with `out=` near the screen rate.

Then confirm the acceptance points:

1. With it off, playback is exactly as before: seek, quality switch, next
   episode, picture-in-picture and rotation.
2. With it on, a 24 or 30 fps video plays at 60 and the status line says so.
3. Subtitles do not regress: delay, a side-loaded track, the sync screen, and the
   embedded caption position.
4. The resolution badge still shows the real size.
5. A 60 fps video reads "Not needed"; battery saver reads "Paused: battery
   saver"; a live stream reads "Paused: live stream".

## Removing it

Delete the `smoothmotion` version and libraries from the catalog, the two
`implementation` lines, the install/release/bind/unbind calls, the
`trackVideoSize` fallback, the settings switch and its strings, and the credit
line. Put Media3 and minSdk back if nothing else needs them.