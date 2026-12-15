# Player controls layout

The player is a full-screen video with one set of overlays on top. The design
follows ExoPlayer's `PlayerControlView` and MX Player: a title bar at the top, the
transport in the centre, and a single bottom band for the seek bar and the
frequent buttons. Everything else lives in one settings gear, so the video stays
clear on both sides.

```
┌──────────────────────────────────────────────────────────────┐
│  TOP BAND: back · title/source · resolution · lock · gear     │
├──────────────────────────────────────────────────────────────┤
│  [telemetry]                                                 │  draggable readout
│  [resume / auto-next]                                        │  top-centre notices
│                                                              │
│                        CENTRE                                 │
│                      rewind / play / forward                 │
│                                                              │
│                  [seek / gesture feedback]                    │  centre, -104 dp
├──────────────────────────────────────────────────────────────┤
│  BOTTOM BAND: skip · seek + times · action bar (right)        │
└──────────────────────────────────────────────────────────────┘
```

## The zones

- **Top band** (`TopStart`, gradient): one row with back, title and source
  (optional), the resolution pill, the lock and the settings gear (optional). It
  only grows as tall as what it is set to show.
- **Telemetry** (`TopStart`, draggable, optional): a two-line monospace readout of
  the interpolation stats. It is outside the controls, so it can be watched with
  the chrome hidden; tap it to expand into the full counters.
- **Transient notices** (`TopCenter`): resume and auto-next share one column.
- **Centre**: the transport (rewind, play/pause, forward). Transient feedback
  (seek pill, gesture HUD, scrub preview) uses the same centred slot, `-104 dp`
  up. A pinch shows the zoom factor in that slot too.
- **Bottom band** (`BottomStart`, gradient): the contextual skip button, then the
  seek bar with the elapsed time on the left and the duration on the right, then
  the action bar. The action bar is one right-aligned, scrollable row of the
  frequent buttons: smooth motion (optional), subtitles, audio, speed, aspect,
  quality, source, next episode and episodes.

## The settings gear

The gear in the top-right corner opens one sheet for everything the player can
change, grouped as ExoPlayer and MX Player group their menus:

- **Playback**: speed, aspect, quality, source, volume boost.
- **Tracks**: subtitles, audio, subtitle style, subtitle sync.
- **Smooth motion**: the interpolation sheet.
- **Tools**: episodes, download, sleep timer, picture-in-picture, external player.

Each row opens the same sheet the direct buttons use, so a concern has one
implementation and two entry points.

## Gestures

Tap toggles the chrome, double-tap the sides seeks by the configured step,
double-tap the centre toggles play/pause, a horizontal drag scrubs, a vertical
drag on the right changes the volume and on the left the brightness, a long press
boosts the speed, and a two-finger pinch zooms the video from fit to 3x. The
side-loaded captions are a separate overlay, so zoom does not move them.

## Rules that keep it tidy

1. **Every element belongs to a band or the centre.** Nothing is positioned at a
   guessed `y` in the middle of the screen.
2. **The action bar is the only button row.** It is right-aligned and scrolls when
   a narrow screen cannot hold every chip, so it never runs under the seek bar.
3. **Notices share one column.** Resume and auto-next stack instead of colliding.
4. **Feedback shares one slot.** Seek, gesture, zoom and scrub feedback all use
   the centred slot, so two of them cannot draw in different places.
5. **Compact mode is a width change, not a new layout.** Icon-only hides labels
   and grows the icons (20 to 22 dp) over a stronger scrim. The zones do not move.

## What Settings can hide

Every element above has a switch under Settings > Interface > Player: source,
episode title, resolution, action bar, seek bar, title, lock, settings gear,
smooth motion chip, stats overlay and icon-only. Hiding an element removes it from
its zone and the neighbours close the gap.
