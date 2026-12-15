# Player overlay layout

The player is a full-screen video with a set of overlays on top. They are placed
by one zone system instead of being dropped wherever they fit, so nothing lands
on top of anything else and the same slot is reused as the chrome changes.

```
┌──────────────────────────────────────────────────────────────┐
│  TOP BAND: back · title/source · resolution · lock           │
├──────────────────────────────────────────────────────────────┤
│  [telemetry]                                                 │  top-left readout
│  [resume / auto-next]                                        │  top-centre notices
│                                                              │
│  LEFT RAIL                CENTRE                RIGHT RAIL    │
│  smooth                  transport              more          │
│  CC                      (rewind/play/forward)  speed         │
│  audio                                          volume        │
│  subtitle sync                                  aspect        │
│  subtitle style                                              │
│                                                              │
│                     [seek / gesture feedback]                 │  centre, -104 dp
├──────────────────────────────────────────────────────────────┤
│  BOTTOM BAND: skip · progress · quality/source/next/episodes │
└──────────────────────────────────────────────────────────────┘
```

## The zones

- **Top band** (`TopStart`, gradient): back, title and source (optional), the
  resolution pill, the lock (optional). It is one row, so it never grows taller
  than the content it is set to show.
- **Telemetry** (`TopStart`, draggable, optional): a two-line monospace readout of
  the interpolation stats. It is outside the controls, so it can be watched with
  the chrome hidden. Drag it anywhere on the screen (the position is remembered);
  tap it to expand into the full counters, with a link to the sheet.
- **Transient notices** (`TopCenter`): resume and auto-next share one column
  with an 8 dp gap. They used to sit at the same offset and overlap.
- **Left rail** (`CenterStart`, between the telemetry and the bottom band):
  smooth motion, CC, audio, subtitle sync and subtitle style.
- **Right rail** (`CenterEnd`, between the More button and the bottom band):
  speed, volume boost and aspect.
- **Centre**: the transport controls. Transient feedback (seek pill, gesture
  HUD, scrub preview) sits at the same centred slot, `-104 dp` up, above the
  transport.
- **Bottom band** (`BottomStart`, gradient): skip, seek bar and quick actions.

## Rules that keep it tidy

1. **Every element belongs to a band or a rail.** Nothing is positioned at a
   guessed `y` in the middle of the screen.
2. **The rails reserve the bands.** They fill the height and pad past the top
   and bottom content (`top = 72/104/116 dp`, `bottom = 160 dp`), and scroll when
   a short landscape screen cannot hold every chip. A long rail can never run
   under the bottom bar.
3. **Dynamic top offsets follow what is actually on screen.** The left rail
   starts below the telemetry when it is on; the right rail starts below the More
   button when that is on.
4. **Notices share one column.** Resume and auto-next stack instead of colliding.
   When the telemetry is on, the column starts at 120 dp, under it.
5. **Feedback shares one slot.** Seek, gesture and scrub feedback all use the
   centred slot above the transport, so two of them cannot draw in different
   places.
6. **Compact mode is a width change, not a new layout.** Icon-only hides labels
   and grows the icons (20 to 22 dp) over a stronger scrim. The zones do not move.

## What Settings can hide

Every element above has a switch under Settings > Interface > Player: source,
episode title, resolution, left rail, right rail, progress, quick actions, title,
lock, More, smooth motion chip, stats overlay and icon-only. Hiding an element
removes it from its zone and the neighbours close the gap; the offsets of the
rails follow the telemetry and More switches.