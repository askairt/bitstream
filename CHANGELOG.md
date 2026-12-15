# Changelog

All notable changes to this project are documented here.
Version format: `YYYY.MM.DD-HHMM` (full date + time).

## 2026.12.15-1816

### Changed
- The bottom bar's selection pill is one motion now: it condenses while it
  travels, opens its label once it has mostly arrived, and during a drag the
  label and the bright icon move with it instead of staying on the old tab.
- Every page change slides sideways: a tab change, a pushed detail page, a
  picker sheet and a setup step share one push, entering from the right when
  moving forward and from the left when going back. A centred card such as the
  gesture hints pops instead of sliding.
- Dialog and picker overlays arrive and leave as one surface: the dimmed page
  fades with the card, and a dismissal plays out instead of the window vanishing
  between frames.
- Press feedback is a scale and a dim, without the platform ripple on top of it.
- Selection colours on the season, segment, sort and search filter chips run on
  the same 180 ms curve, and a selected chip keeps its width.
- A notice crossfades its text when a second message replaces the first.

### Added
- Back has an order: it closes the page on top, goes Home from another tab, and
  only leaves the app after a second back inside two seconds. The first back
  shows a notice and a light haptic, so one edge swipe with gesture navigation
  no longer closes the app. Translated for Indonesian, Spanish, Portuguese and
  French.
- Shared motion tokens for the app's durations and springs.
- Unit tests for subtitle format detection and cue timing, and a dex register
  guard that runs on every build.

### Fixed
- The navigation pill no longer flashes a one pixel sliver before the tabs are
  measured.

## 2026.12.15-1304

### Added
- Smooth motion, optional GPU frame interpolation for 24-30 fps video: a chip in
  the player, a draggable live stats readout, and a dedicated Settings > Smooth
  motion page with the panel rate, the frame rate cap, the learned rate, the
  automatic step down and a stop-instead-of-stutter fallback.
- A player rebuilt around one bottom action bar and a settings gear, inspired by
  ExoPlayer and MX Player. The top band holds back, title, resolution, lock and
  the gear; the bottom band holds the seek bar, a centred action row and the
  contextual skip chip. The gear groups Playback, Tracks, Motion and Tools.
- Pinch to zoom the video from fit to 3x, with the factor in the centre HUD.
- External players now receive a formatted title (SxxExx, Exx or year), the
  request headers including Referer, and the current playback position.
- Trakt: device-code sign-in, an account store, scrobbling start, pause and stop,
  token refresh and an in-app scrobble switch.
- The Sources screen is rebuilt as Extensions, with sorting, filtering,
  multi-select, bulk uninstall, enable, disable and update, and an Extensions tab.
- A translation workbench, with Indonesian, Spanish, Portuguese and French at
  100% and the remaining languages falling back to English per key.
- Telegram community links in the app.

### Changed
- The player stats readout is a dense two-column monospace table instead of
  separate metric cards.
- Media3 is 1.11.0 and minSdk is 24, both required by the interpolation engine.
- While the player is open the display mode is locked to the engine target, at
  the panel's current resolution, so output and panel stay aligned.

### Fixed
- A player VerifyError on some devices: the back handler now lives in a small
  composable and the chrome is split into smaller ones, keeping the main method
  under ART's verification limits.
- Haptics: the app now declares VIBRATE, so the haptics switch actually vibrates.
- The duplicate smooth motion switch was removed from Player settings; the
  dedicated page is the single entry point.

### Performance
- Smooth motion steps 120 to 90 to 60 within about 1.5 s when the phone cannot
  hold the target, then stops instead of dropping frames, and remembers the rate
  the phone held so the next video starts there.

## 2026.12.14-2021

### Added
- Online subtitles now cover four providers instead of two: OpenSubtitles, SubDL
  (sign in to fetch a free API key, or paste one), SubSource and subtitles.website.
  Settings > Online subtitles is a card per provider with its own switch, status
  and credentials, and the player's download sheet searches every enabled provider
  at once, tagging each row with where it came from.
- Ratings on the poster, CloudStream style: a small score pill in the top-right
  corner, taken from the provider's score, with a Settings > Interface switch.
- The nav bar folds away while scrolling down and returns on the way up.
- The selected nav pill refracts the bar's own glass instead of a flat fill.
- Long titles fade out at the trailing edge instead of a hard ellipsis.
- The player header formats a series like CloudStream: Series "S1:E3" - Episode.
- Onboarding: liquid-glass Back and Continue buttons, and a search field on the
  provider step.
- Settings > Interface has an Effects switch for the liquid glass, off by default
  on low-end phones.

### Changed
- The app is written BitStream everywhere. The package and class names are
  unchanged.
- Sources are called Extensions now, and only the megarepo is pre-installed: the
  second, hardcoded repository and the bundled StreamPlay extension are gone.
- The dark theme pins every Material colour role and opts out of OEM force-dark,
  so cards and their text keep their contrast on MIUI, ColorOS and One UI. Poster
  placeholders are neutral, the detail hero folds the poster hue towards the dark
  ink, and the primary button is a light glass pill with dark text.

### Performance
- The source picker is a lazy list and its rows no longer run the stepping
  auto-size, so a long source list opens without the freeze.
- On low-end phones the backdrop glass and the shimmer animation are skipped.

### Fixed
- Fixed a startup crash: the string table had grown past the dex 255 argument
  limit, which ART rejected as a VerifyError in the i18n initialiser.

## 2026.12.14-1220

### Performance
- Smoother pickers and lists. The source, subtitle and quality pickers no longer
  rebuilt their rounded outlines or registered a system listener for every row,
  which is what made a long source list stutter.
- The Home hero no longer recomposes on every swipe frame, and the feed cache is
  read off the main thread.
- The detail screen strips an episode's HTML once per season instead of on every
  redraw, and the similar row is computed once.
- The Library stops polling the download index every second when nothing is
  downloading, and reads it off the main thread.
- The subtitle sync screen finds the active line with a binary search.
- Loading placeholders redraw instead of recomposing every frame, and the
  swipe-to-remove row no longer starts work on every drag frame.

## 2026.12.14-1018

### Added
- Pull to refresh on Home and on a provider's category list.
- A shared glass notice for in-app messages. Removing a title from Continue
  watching or My list now offers Undo, and a Continue row can also be swiped
  away.
- Select mode on My list to remove several titles at once.
- Download controls: pause, resume and retry a download, see the free space
  left, and clear finished downloads in one tap.
- Search in Settings to jump to a group instead of scrolling the whole page.
- Search that ignores accents and punctuation, and remembers the last query
  when you leave and return to the tab.
- A preferred subtitle language, used before the device language when automatic
  subtitles are on.
- A one-time player gesture guide, and a long press on an episode in the picker
  to mark it watched or unwatched.
- Haptic feedback for taps, toggles and picker choices, with a switch in
  Settings.
- Softer, continuous corners on cards, dialogs and sheets, and a detail hero
  tinted from the poster.

### Fixed
- Switching episodes no longer keeps the previous episode's side-loaded
  subtitle, briefly reloads the old episode from the start, or keeps its quality
  cap.
- Embedded TTML subtitles survive the uppercase option.
- Web subtitle search sends a correctly padded IMDb id.
- Uninstalling a default provider now survives a restart instead of the
  provider reinstalling itself.
- Sources without an advertised quality no longer sort above real low
  resolutions.
- The Home hero keeps rotating after a swipe.
- Pull to refresh on a category page can no longer leave a spinner stuck
  forever.
- Home no longer shows the previous provider's feed after switching provider.
- A search that is only spaces no longer runs.
- The Library no longer reads the download database on the main thread.
- Backup import is validated before anything is written, and device-to-device
  transfer no longer carries the OpenSubtitles key or network preferences.

## 2026.12.13-2005

### Fixed: repository import and provider links
- Repository manifests are parsed with kotlinx.serialization, but the app module
  never applied the serialization compiler plugin. `Repository`, `SitePlugin`
  and `RepositoryData` had no generated serializer, so decoding any repo.json
  returned null and the Add repository dialog rejected every URL. The plugin is
  applied and the three serializers ship in the APK; added repositories are also
  persisted across restarts now.
- A manifest fetch only accepts a 2xx body, so a mirror 404 page is no longer
  mistaken for a manifest and the raw GitHub fallback runs.
- Providers whose `mainUrl` is not an http(s) URL (multi-source extensions use the
  literal "NONE") show a proper label instead of the raw value.

## 2026.12.13-1559

### Changed: continue watching on Home
- The progress bar is inset from the poster edge and rounded at both ends. At
  the poster's 18dp corner radius the old bar was clipped, so a low progress
  could vanish into the corner, and a stream with an unknown duration drew an
  empty 0% track. No bar is drawn without a duration now.
- The card is a little wider and carries the details under the title: season and
  episode, time left, the rounded percentage and when it was last watched, plus a
  play badge on the poster.

## 2026.12.13-1532

### Fixed: the update prompt only appeared once
- The auto-check ran once per process and was throttled to one request every 15
  minutes, so dismissing the prompt and reopening the app within that window
  skipped the check and the prompt did not come back. The activity now reports
  every resume and the host re-checks on each foreground entry. Dismissing with
  Later still does not pin the version, so the next open offers the update again;
  "Skip this version" still hides that version.

## 2026.12.13-1531

### Fixed: subtitle downloads and the side-loaded cache
- Downloaders inspect the payload before saving it. A VTT or ASS body is stored
  with the extension its parser expects, and an HTML error page or an empty
  response is rejected instead of being written as a broken .srt that media3
  then disabled with "Disabling track due to error".
- The subtitle cache is sanitized at startup: files from older builds that are
  empty, not a subtitle, or whose content does not match their extension are
  deleted.
- A subtitle restored from the per-title memory is validated first. A file that
  is gone or does not parse is dropped and its memory entry cleared, so it is not
  re-attached on every resume.
- OpenSubtitles downloads log the HTTP status and reply, and an expired bearer
  token is refreshed from the saved account and retried once.

## 2026.12.13-1510

### Changed: a calmer update prompt
- The in-app update popup renders the release notes instead of pasting the raw
  body: headings, bullets with a marker and paragraphs, with the notes area
  scaling to the screen so it still fits in landscape over the player. The
  version and the APK size moved into the header row, and Cancel sits centred
  under the primary action.

### Fixed: player performance and notification teardown
- The sheet bodies moved out of the PlayerScreen composable. The method had
  grown past ART's 16K instruction limit (18418 code units), so ART left it
  interpreted: the player UI could stutter and every recomposition logged
  "Method exceeds compiler instruction limit". It is 14735 now, under the
  limit, with 217 registers instead of 276.
- The playback notification paused the player while the player screen was being
  released, because PlayerNotificationManager reports a cancellation with
  dismissedByUser false during teardown. Only a deliberate swipe pauses now.
- Update packages no longer pile up in app storage. At startup the app deletes
  an APK whose version is at least the running one (the file that installed the
  update), plus any download left for more than a day.

## 2026.12.13-1500

### Added: player pickers, subtitle memory and a CloudStream-style hero
- One picker layout for every choice: a fixed left panel and a flexible right
  list. The subtitle download sheet puts the query, language and search on the
  left and the results on the right; the episode picker puts seasons on the left
  and episodes, with progress and a watched tick, on the right; the subtitle
  picker splits libraries and tracks.
- Subtitle choice is remembered per title and re-applied on resume. Side-loaded
  files come back too; an automatic language pick is not saved.
- Settings > Interface can hide each player element (source, episode name,
  resolution, side rails, progress bar, quick actions).
- Home hero follows CloudStream's banner: backdrop art, the title logo when the
  provider has one, tags, and a fixed action row. It loops and fades the
  neighbours for depth.
- Library shows a summary line and per-tab counts, continue rows with the
  season/episode, last watched time, percentage and time left, saved time on My
  list cards, and download state chips with storage size, progress and speed.
- Search has a clear button, an IME search action, a Clear action for the history
  and no "no results" state for a single character.
- Every dialog uses the liquid-glass surface, including the repository input.

### Fixed: stability pass
- Android 6 to 8.1: opening the player read the display-cutout field before the
  version check and crashed; the foreground playback service and the episode
  channel used Android 8+ APIs unguarded; air dates used java.time, which those
  versions do not have.
- Player: picking a source, cancelling the subtitle file picker or opening an
  external player no longer leaves playback paused (or double-playing); a
  forward seek on an unknown-duration stream no longer jumps to the start; auto
  next and the preferred quality stay correct after switching episodes; progress
  is saved with the season and episode that is actually playing; two subtitle
  tracks with the same label are both selectable.
- Home: a failed sync no longer leaves the feed on the loading shimmer, load
  more no longer appends a different section, and hero art is keyed by provider.
- Sources: DNS over HTTPS choices now map to the resolver shown in settings
  (AdGuard and the later entries were off by one); uninstalling a plugin no
  longer leaves the provider index stale; the add-repository dialog can be
  closed while it resolves.
- Updates: a running download can be cancelled, a failure no longer stacks two
  dialogs, and the byte loop honours cancellation.
- Notifications: the new-episode check reads the episode that aired, does not
  mark one as delivered when it cannot post, and respects the runtime permission.
- Extensions: the plugin-loaded event is fired, event observers are called
  outside the lock, and stored keys keep their type.
- Downloads: the request is enqueued once through the service and the cache and
  the download index share one database. Library download counts update on every
  tab.
- Also: resolved links are capped in memory, web subtitles are pruned, and the
  home feed cache no longer loses an update when two providers cache together.

## 2026.12.13-0901

### Added: tamper guard
- Release builds now run a native guard at startup. It verifies the signing
  certificate against an obfuscated SHA-256 reference, validates every
  `classes*.dex` (header, Adler-32, SHA-1) and folds them into a per-build digest,
  and scans for Frida, Xposed and LSPosed plus basic root signals. Every check,
  key and threshold lives in native code; Kotlin only supplies raw inputs.
- When a tamper is detected, streaming degrades silently: link resolution stops
  returning links, so playback fails with the ordinary "no playable link"
  message and nothing points at the guard. Root alone cannot trip it.

## 2026.12.13-0233

### Changed: controls spread across the bar and side rails
- The bottom bar keeps the actions that belong together (quality, source, next
  episode, episodes). Subtitles and audio (CC, audio, subtitle delay, subtitle
  style) sit in a rail on the left edge, and the short playback settings (speed,
  volume boost, aspect ratio) in a rail on the right edge, both vertically
  centred.

### Fixed: glass nav on Home
- The navigation pill looked like a solid dark panel on Home, where the content
  behind it is often flat. The blur is stronger (26dp), the tint lighter (34%)
  so the blurred page stays visible, refraction is a touch stronger, and a soft
  top sheen makes the surface read as glass even over low-detail content.

## 2026.12.13-0200

### Changed: calmer player controls
- The player no longer frames the video with three clusters of buttons. The
  scrolling side rails are gone. The playback controls (subtitles, audio,
  subtitle delay, subtitle style, quality, speed, volume boost, episodes, next
  episode, sources, aspect ratio) sit in one tidy bottom row.
- The rarely-used tools (download, sleep timer, picture-in-picture, play in
  another app) moved into a More sheet, opened from a small vertical-dots
  button tucked under the lock on the top-right.

### Added: clear series header
- The player header now shows the season and episode after the title (for
  example "Show · S1 E5") with the episode name, resolution and provider on the
  meta line, so a series is no longer indistinguishable from a movie.

### Improved: download details
- The Downloads tab now shows the downloaded and total size, the percentage and
  the live speed for each download, not just a bare percentage.

## 2026.12.12-2151

### Fixed: download service crash on start
- `OfflineDownloadService` crashed with an NPE the moment a download started
  because `DownloadNotificationHelper` was built as a field initializer, before
  the service's context was attached. It is now created in `onCreate`, where
  media3 itself sets up its notification helper.

## 2026.12.12-2144

### Fixed: offline download progress
- The download chip no longer claims the video is downloaded the moment you tap
  it. It now shows the live media3 state: **Download**, **Downloading x%** while
  in flight, or **Downloaded** when finished, and tapping while downloading
  cancels the job.
- The download service now posts a real foreground notification with a progress
  bar, so downloads stay visible in the status bar and keep running in the
  background.

## 2026.12.12-1942

### Added: offline download
- **Download any source and watch it offline.** A chip on the player rail saves
  the current source through media3's download machinery (SimpleCache + a
  foreground DownloadService); progress lives in a new **Downloads** tab in
  Library with live progress and remove. Downloaded URLs play from disk with no
  network, and a read-through cache keeps streaming from filling the store.
- Library now has three tabs: Continue watching, My list, and Downloads.

### Added: new episode notifications
- **Alerts when a series in your list airs a new episode.** A periodic
  WorkManager check resolves each watchlist series on TMDB, compares its
  next-to-air episode with the last notified one, and posts a notification only
  for episodes that have actually aired. Toggle under Settings -> App.

### Added: subtitles without an account
- **A keyless subtitle provider** (subtitles.website) joins OpenSubtitles in the
  player's download sheet, so online subtitles work on a fresh install with no
  API key or login. Episode filtering is done locally from the release name.

### Added: first-run setup wizard
- The intro is now a real setup wizard instead of a promo carousel: pick the
  language, choose providers from the full catalog grouped by category
  (Indonesian, Anime, Asian drama, Movies & series, Multi-genre, Other) with a
  content description and install/toggle per provider, and pick poster density.
- **Indonesian providers** are verified and bundled (Idlix, LayarKaca,
  Pencurimovie, Pmsm) plus the full catalog is browsable from onboarding.
- StreamPlay is no longer prioritised in the home feed.

### Added: player
- **Sleep timer**: pause playback after 15/30/45/60 minutes or at the end of the
  current episode, with a live countdown on the rail chip.
- **Playback survives the background**: the player takes a wake lock and audio
  focus, and the media notification is promoted to a foreground notification, so
  audio keeps playing when the screen is off or the app is backgrounded.
- **Monochrome toggle** replaces the cyan material switch on every settings row.

### Improved: liquid glass
- The navigation bar blurs at 20dp with a lens refraction (Android 13+), and the
  shared glass surface default is stronger, so the glass reads as real liquid
  glass instead of a flat frosted panel.

### Improved: resilience
- **Update signature verification**: downloads are rejected unless the APK is
  signed by the installed app's key.
- **Backup hardening**: the OpenSubtitles API key, password and bearer token, and
  the proxy address, are excluded from Android cloud backup; the manual Backup
  screen now also covers interface and network preferences.
- The resolver cache is bounded, and progress saves moved off the main thread.
- The git revision is no longer embedded in the APK.
- Documented the Play Protect warning and added a ready-to-paste appeal template.

### i18n
- All 32 languages plus Indonesian are complete for every optional string,
  including the new wizard, downloads and notification strings.

## 2026.12.12-1524

### Added: network
- **DNS over HTTPS.** Settings -> Network offers Google, Cloudflare, AdGuard,
  DNS.WATCH, Quad9, DNS.SB and Canadian Shield, so an ISP DNS block or a captive
  resolver can be bypassed. It applies to every request: providers, playback,
  subtitles and images.
- **Proxy.** Send requests through an HTTP or SOCKS proxy by host and port.

### Added: subtitles
- **Import a subtitle** from a pasted link or a local file, straight from the
  subtitle picker's Online section. Files are copied into the same cache folder
  the downloads use; the existing provider and OpenSubtitles paths are untouched.

### Changed: settings
- **A calmer settings page**: a compact app card, letter-spaced section labels
  and one grouped card per section with hairline dividers, instead of a flat list
  of identical cards. The new Network entry opens the DNS and proxy screen.

### Project
- **Test builds ship one universal APK** (`scripts/build.sh -t release -s -u`);
  release builds keep the arm64, armeabi-v7a and universal variants.

## 2026.12.12-1415

### Fixed: subtitles
- **The delay is remembered per title.** It used to be one global value, so
  syncing one title shifted the subtitles of every other title and forced a
  manual re-sync each time.
- **Downloading a subtitle no longer deletes the one in use.** Fetching a second
  track cleared the whole subtitle cache folder first, which could drop the
  captions of the track already playing.
- **Flags resolve far more languages.** When the track language is a raw name or
  a filename, the flag is now also derived from the row's display label.
- **Numbers stay ASCII.** Timecodes, the delay readout and the KB/MB sizes no
  longer switch to non-Latin digits and comma decimals in app languages such as
  Arabic, Persian or Bengali.

### Changed: subtitle sync, rebuilt like CloudStream
- **Left/right layout**: the cue list on the left and the delay panel on the
  right, with the screen kept in landscape while open so the panel always fits.
- The list is plain subtitle text, dimmed until a line starts, with a thin
  progress bar only while the position is inside that line, and it scrolls
  freely without being pulled back to the active line.
- The panel holds the value field between -1s / -0.1s and +0.1s / +1s steps and
  equal-width Apply, Reset and Cancel, and opening it no longer stutters.

### Changed: detail page
- **Continue resumes directly** from the saved position, like Home's
  continue-watching, instead of asking to pick a source again.
- **The source picker is the same fullscreen glass picker as the player's**, with
  the probed resolution shown as the leading badge.

### Changed: interface
- Back buttons on the detail page and the settings screens use the shared glass
  surface.

## 2026.12.12-1204

### Added: player
- **Lock-screen and notification controls.** A media session and a media-style
  notification appear while the player is open, with play, pause, seek and stop,
  so the lock screen, the notification shade and headset buttons drive playback.
  On Android 13+ the notification permission is requested the first time the
  player opens.
- **Screen orientation setting** with Auto, Landscape and Portrait; Landscape
  stays the default.
- **Play in another app.** A control on the player rail hands the current stream
  to any installed video app (VLC, MX Player) through the system chooser.
- **Next-episode preload.** With about two minutes left, the next episode's link
  is resolved in the background, so "Next episode" starts from the cache.

### Added: library and browsing
- **In-app language picker** in Settings: choose any of the 34 languages
  regardless of the system locale, RTL included.
- **Backup and restore.** Export and import settings, lists, watch history,
  episode progress and enabled providers as a JSON file. The OpenSubtitles
  account is excluded.
- **Watched episode markers** on the detail page: a tick for finished episodes
  and a progress bar for the one in progress, tracked per episode.
- **Shareable deep links.** Sharing a title emits a `bitstream://` link that
  opens the same title in the app.
- **Adaptive poster grids.** Library, Category and Search add columns on wider
  windows instead of stretching three oversized posters.

### Changed: interface
- **Liquid glass everywhere it makes sense.** A shared `GlassSurface` and
  `Modifier.glassSurface` now back the settings cards, the player pickers and
  chips, the detail call to action and icon buttons, the player transport
  controls, and the redesigned Sources and Online subtitles screens.
- **Buffering moved onto the play/pause button**, like CloudStream, with a
  fallback spinner only while the controls are hidden.
- **The player bottom bar sits higher and the seek bar is thicker** (4dp track,
  larger scrub thumb, taller hit area).
- **Sources and providers redesigned**: a segmented Installed/Available control
  with counts, a separate actions row, a provider/enabled summary with bulk
  enable and disable, a filter for long lists, glass cards, a shimmer while the
  catalog loads, real empty states, and clean plugin names.
- **Online subtitles redesigned**: a status card, the sign-in form only when
  needed with labelled fields, a masked password, a "Get an API key" link, and
  errors shown in a tinted card.
- **Branded cold-start window** through the SplashScreen API.
- **Themed-icon (monochrome) launcher icon** for Android 13+.

### Fixed
- **Subtitle flags now cover far more languages.** They are derived from the
  CloudStream language tables instead of a hand-written map, so three-letter
  codes and provider names resolve correctly.

### Accessibility
- The seek bar reports slider semantics (label, position and a set-progress
  action), and the icon-only buttons (player back, lock and skip, detail save
  and share, home search) carry content descriptions.

### Project
- Continuous integration builds the debug APKs on every push and pull request.
- Added a bug report issue form, a security policy, a sponsor-button scaffold
  and an updated README.

## 2026.12.11-2214

### Added: player
- **Continue watching everywhere.** Resuming now works from any screen, not
  only Home. The detail page shows a Continue button with the saved episode,
  progress and remaining time, and the player restores the exact position only
  when the season and episode match.
- **In-player episode list.** Jump to any episode of the current series without
  leaving the player.
- **Skip intro, recap and credits.** Uses community timestamps (TheIntroDB) when
  available, with a manual fallback, behind a setting.
- **Volume booster** that lifts quiet audio without clipping.
- **Buffering profiles** in Settings: low latency, balanced, smooth or max
  stability, so slow networks can buffer more ahead.
- **Language flags** in the subtitle picker and the online subtitle sheet,
  instead of bare codes like EN and ID.

### Changed: player
- **Fullscreen pickers.** Source, subtitle, episode, quality, audio, speed,
  subtitle style and download open as full-page overlays instead of bottom
  sheets, and the controls are laid out so nothing overlaps.
- **Live subtitle preview** in Settings shows the current style while editing.
- **Micro-animations**: press feedback, animated chip and row colours, a
  play/pause crossfade, overlay fade and slide, and an animated glass nav label.
- A slimmer seek bar and a tighter bottom bar.

### Changed: performance
- **The player no longer recomposes on every tick.** The live position updates
  only the progress row and the skip button, the gesture HUD and the scrub
  preview have their own scopes, and the track lists and gradients are memoized.
- **Showing the controls is smooth.** The system bars no longer animate with
  them (the player stays immersive), and the player body is no longer recomposed
  on each tap.
- **The glass backdrop layer is skipped while an overlay is open** (the player,
  detail, settings), so the player does not pay for a full-screen offscreen pass
  on every frame.

### Fixed
- **Volume boost no longer garbles the audio.** The processed PCM was written
  big-endian while the sink reads little-endian.
- A launch crash from a stale string-table constructor signature (the earlier
  `VerifyError`) is gone; optional strings now live in the nested table.

### Project
- Added a landing page at https://itswill00.github.io/bitstream with robots,
  sitemap, `llms.txt` and Search Console verification, plus repository topics,
  for search indexing.

## 2026.12.11-1629

### Changed: titles
- **Long titles are no longer cut off.** Cards rendered the name on a single
  line with an ellipsis, so anything long became "The Lord of the Rings: The
  Fellow...". Titles now shrink their font automatically and take up to two
  lines, so the full name shows while cards stay aligned. Applied to the home
  shelves, continue watching, the search and category grids, the library list,
  the episode and similar rows, the home hero and the player title.

### Changed: icon
- The **launcher icon** now uses the same four separated bars as the mark inside
  the app and the README, instead of the older touching-bar version.

## 2026.12.11-1525

### Fixed: subtitle sync
- **The subtitle delay now actually applies.** It used to be baked into the
  subtitle parser and re-applied by toggling the text track, which media3 never
  re-parses, so the value silently did nothing. The delay is now applied when
  choosing the line to draw, so it updates live with no stream reload.
- **Subtitles no longer vanish in Zoom.** The caption view lived inside the
  aspect-ratio frame, which grows past the screen when zoomed and dragged the
  captions below the bottom edge. It is now a direct child of the player view.
- The sync button only shows for the active side-loaded track; embedded tracks
  cannot be offset.

### Fixed: player
- **Tap to seek** on the progress bar (only dragging worked before).
- **Fullscreen cutout.** The player now uses the display cutout area and keeps
  every centred element (subtitles, transport, chips) centred even when the
  cutout is only on one side, instead of drifting to the other side.
- Captions are lifted above the controls and kept clear of the system bars.

### Changed: performance
- Showing and hiding the controls is smooth again: the caption position no longer
  recomposes the whole screen while the system bars animate.

## 2026.12.11-1412

### Changed: subtitle sync (CloudStream-style)
- The sync screen now lists **every subtitle line**, highlights the active one
  with a progress bar and dims upcoming lines. **Tapping a line aligns it** to
  the current playback position.
- Delay is edited in **milliseconds** with -1s/-0.1s/+0.1s/+1s nudges and
  Apply/Reset/Cancel; playback keeps running so the timing can be judged by ear.
- The sync button only shows for side-loaded subtitles (embedded can't be
  offset). Fixed the direction wording: **positive = subtitles appear earlier**.

### Changed: player
- **Slimmer seek bar** (3dp track, thumb only while scrubbing) so it no longer
  covers the picture.

## 2026.12.11-1340

### Fixed: subtitles
- **Downloading a subtitle did nothing.** Local files were handed to the player
  with a track id that media3 prefixes with the list index (`287:content://…`),
  which no longer matched the URL used to select them. Side-loaded ids are now
  compared without the index prefix, so downloaded **and** provider subtitles
  apply.
- **Provider subtitles dropped after a re-prepare.** Signed provider URLs rotate
  on every reload; when the exact URL is gone the selection now falls back to the
  track label and then the language instead of being lost.
- **OpenSubtitles sign-in.** The sign-in button no longer renders a squashed
  spinner, blocks double taps, and shows the real reason a login was rejected
  (also logged).
- **Clear download feedback.** A spinner on the tapped result and a proper
  failure message instead of the update error.
- **Crash on odd provider data.** Link and subtitle callbacks are guarded, so a
  provider exception can no longer take down the app.

### Added: subtitle sync comfort
- The sync panel now shows the **live subtitle line** on screen, with play,
  pause, 5s replay and 5s forward, so the timing can be nudged against the audio.
- **Sync no longer re-buffers the video**: the offset re-parses only the text
  track instead of rebuilding the media item.

### Added: in-app update
- Checks for a newer build **automatically on launch** and shows a **themed
  popup** (update or skip this version). The manual check stays in Settings.

### Changed: settings
- Removed items that were not settings (subtitle sync, the engine card and the
  share-device-info row) and moved "Show intro again" into About.

### Added: languages
- **32 new UI languages** (34 in total with English and Indonesian), following
  the system language.

## 2026.12.11-1119

### Added: bigger catalog on Home
- **Provider picker** on Home: "All" plus every enabled provider.
- The "All" feed **merges several providers** (sections labelled `Provider · Section`).
- Every main-page section is loaded, and each row has a **See all** grid with
  **pagination** (the next pages load as you scroll).

### Added: settings & diagnostics
- **Confirmation dialogs** for the destructive data tools.
- **Logs** screen with the in-app app log and a **logcat reader** (only-this-app
  filter, copy/share/refresh/clear).
- **Report a bug**: description plus device info and logs, with copy, share and a
  prefilled GitHub issue.
- **Share device info** and last-crash capture.

### Build
- Release builds ship **per-ABI APKs** (`arm64-v8a`, `armeabi-v7a`) plus a
  **universal** APK; the in-app updater picks the one matching the device.

## 2026.12.11-1048

### Fixed
- **Adding a CloudStream repository** failed with "couldn't read that repository"
  because CloudStream moved its official `repo.json` to the `master` branch at the
  root (it was on `builds`). Pasted GitHub repo links now try the common default
  branches (`master`, `main`, `builds`) and fall back to the branch GitHub reports
  as default.

## 2026.12.11-1033

### Fixed
- **Switching source no longer freezes the video.** The player keeps a single
  ExoPlayer and swaps the media item (like CloudStream) instead of rebuilding the
  player, which had left the video surface bound to a released player (audio kept
  playing while the picture froze).
- **Crash when a provider resolves links from several threads at once**
  (`ConcurrentModificationException`): results are collected in thread-safe maps.
- **Subtitle selected but not showing**: the choice is tracked by a stable key and
  re-applied whenever the media is rebuilt.

### Added: player
- **Picture-in-picture**, **skip intro**, **next episode** and a dedicated
  **speed sheet** (0.5x to 2x, remembered).
- Subtitle **sync** is now its own editor and side panel (large readout,
  commit-on-release slider, quick nudges), separate from the subtitle style.
- On error: **retry** and **try another source**, with automatic source fallback.
- Layout: primary actions centered under the seek bar, secondary actions on the
  side rails; playback position is kept across source switches.

### Added: detail page
- **Cast** section (provider data, enriched from TMDB when missing), placed above
  the episode list.
- **Episode thumbnails** (16:9 with an episode-number badge), from the provider's
  poster or bundled **TMDB** metadata.

## 2026.12.11-0930

### Added: richer player controls & settings
- Player settings are grouped into **Playback / Controls / Gestures**: default
  quality, double-tap seek duration, controls auto-hide delay, keep-screen-on,
  long-press 2x, skip-intro length and per-gesture toggles.
- New in-player menu entries: a **Speed sheet** (0.5x to 2x, remembered),
  **Picture-in-picture**, **Skip intro** and **Next episode**.

### Added: auto-play next episode
- Starting an episode from the detail page queues the episode list, so the player
  auto-advances when a stream ends (also after resuming from Continue watching).

### Fixed: subtitles not showing after selection
- The chosen subtitle is tracked by a stable key and re-applied whenever the media
  is rebuilt (sync/uppercase change, source switch, download), so a selected track
  no longer silently drops out, and it no longer targets the wrong track when the
  list is rebuilt between opening the picker and tapping an entry.

### Changed
- Replaced em dashes with standard punctuation across the UI text and docs.

## 2026.12.11-0203: First public release

## Unreleased

### Added: import repository & online subtitles
- **Add repository from URL** (Sources → Add repository): paste a `repo.json`,
  GitHub repo or blob/tree link (auto-normalized), it is validated and added.
- **Online subtitles** via **OpenSubtitles**: a "Download subtitles" action in
  the player's subtitle sheet searches by title/language, downloads (unzipping
  when needed) and attaches the track, selecting it automatically. Sign in with a
  free OpenSubtitles account under Settings → Online subtitles.
- The player can now load **local subtitle files** (composite data source).

### Fixed: duplicate subtitle/language options
- The resolver now **dedupes links and subtitles by URL** (mirroring CloudStream's
  unique-track handling), so the Sources and Subtitle lists no longer repeat
  entries.
- The subtitle picker collapses tracks that share the same visible label, and
  providers are deduped by name in the Sources tab.

### Fixed: sources & subtitles when resuming from Continue watching
- The player now **self-heals subtitles**: if a resumed stream has none attached
  (e.g. an entry saved before subtitles were stored), it resolves them from the
  provider and attaches them so the subtitle picker is populated. Subscribing
  also **warms the source list** so it opens instantly.
- Continue watching entries now also store the **detail-page URL**, and legacy
  entries without resolve-data **reopen the detail page** instead of a player
  that could not list sources.

### Added: in-app updater
- **Self-updating from GitHub Releases**: checks `releases/latest` (stable only),
  compares the date-time version stamp, and shows the changelog with the download
  size. Downloads with progress and installs through the system package installer
  (with the unknown-sources permission flow). Auto-checks at most every 12 hours,
  supports **skip this version**, and can be triggered from Settings.

### Fixed: episode runtime, loading states and misc bugs
- **Episode duration** now shows correctly (providers give minutes, not seconds);
  it is hidden instead of showing "0 menit", and long ones read "1h 24m".
- **Loading animations** wherever data comes from the network: source resolution
  badges, the player's resolution pill, the subtitle picker, the detail
  "finding a link" state and the provider catalog all show spinners.
- **Volume swipe** now accumulates properly (it barely moved before);
  **brightness is restored** when leaving the player.
- Subtitle **position** now works (raises captions by translation, not padding).
- Autoplay starts as soon as resolution finishes (no longer waits the full
  subtitle window), and failed resolutions are retried instead of cached.
- Search queries providers **in parallel** (much faster); the Sources button is
  hidden when a stream has no resolve-data.

### Fixed: continue watching
- **Finished titles no longer linger**: an entry is dropped once playback passes
  ~95%, and near-start entries (<10 s) are ignored.
- Continue watching now **dedupes by title** (one card even if a title was
  opened from several providers) and shows **time remaining** with a progress bar
  on the poster instead of a raw percentage.
- Resuming saves and restores the **active source** (and resolve-data), so it no
  longer reopens a stale stream after switching sources, and it never resumes
  near the end.

### Changed: settings polish, subtitle controls, system language
- **Language now follows the system** (English / Indonesian auto-selected); the
  in-app language picker was removed.
- **About app is now the first card in Settings** and opens a dedicated
  **About** screen (logo, version, developer card with GitHub avatar, credits,
  "built with" list, disclaimer). Section labels are normal case, not all caps.
- New **Data & storage** section: clear watch history / searches / home cache /
  my list, plus **Check for updates** (GitHub releases).
- **Subtitle style is its own player button** (no longer nested in the subtitle
  picker), and the style now actually applies; it is driven by an effect
  instead of AndroidView's update block.
- **Pickers auto-pause** playback (sources, quality, subtitles, subtitle style)
  and resume when closed.
- **Subtitle sync matches CloudStream**: millisecond offset applied by shifting
  cue times, shown as "earlier / later", stepped by ±100 ms and ±1000 ms.

### Added: CloudStream-style player gestures & lock
- **Full gesture model**: single tap toggles the UI, **double-tap left/right**
  seeks ±10s (with side feedback) and **double-tap center** toggles play/pause,
  **horizontal swipe** seeks with a live time preview, **vertical swipe** adjusts
  **brightness** (left) / **volume** (right) with a HUD, and **long-press** gives
  a temporary **2× speed boost**.
- **Lock control**: hide all controls and gestures; a single Unlock pill restores
  them (handy to avoid accidental taps).
- Gestures back off automatically when a control (slider/button) is being used.

### Added: redesigned Settings with About & credits
- **Settings overhaul**: grouped sections (Playback / App / About) with a proper
  engine status card, language switcher, and one-tap entries.
- **About app**: app logo, version, tagline, *Open repository* / *Share app*, a
  **developer card** with the GitHub avatar and profile link (`itswill00`), and
  a **credits** block (CloudStream, Kyant0/backdrop, community repositories)
  plus a not-affiliated disclaimer.
- **Subtitle style screen** in Settings, reusing the same editor as the player
  (shared `SubtitleStyleEditor`).

### Added: subtitle style & sync, in-player source/quality switching
- **Subtitle appearance controls** (in the player, via CC → Subtitle style):
  text size, text color, outline, background, bold, and vertical position; all
  applied live and persisted.
- **Subtitle sync (offset)** −10s…+10s in 0.5s steps, applied by a custom media3
  `SubtitleParser` that shifts cue times (side-loaded tracks) and persisted.
- **Switch source and quality while watching**: the player's control bar now has
  **Sources** (re-resolve and switch stream in place, keeping position, with a
  reload action) and **Quality** (Auto / 1080p / 720p …) menus, like CloudStream.
- **Cleaner subtitle names**: provider filenames like `moviesdrive.mov` are
  resolved to a real language (tag → language name → URL hints), falling back to
  `Subtitle N`; the language tag is preserved through the pipeline.
- **UI consistency pass**: unified 20dp screen gutters (home hero, library grid,
  bottom nav), 18dp card corners, and matched selector/action pill sizes across
  screens.
- **Subtitle picker in the player**: the CC control opens a sheet listing every
  available text track (side-loaded and embedded) plus Off, with the active
  track highlighted, mirroring CloudStream's track selection. Autoplay now
  waits briefly so subtitles are attached to the stream it starts.
- **Episodes grouped by season**: multi-season shows now show a season selector
  (with episode counts) and only list the selected season's episodes, sorted by
  episode number, instead of one long merged list.
- **Resolution shown in the source picker**: each source now shows its quality
  (`1080p`, `720p`, `4K`, `Auto`). It uses the link's declared quality/name
  first, then probes the HLS/DASH manifest for the real highest resolution.
- **Liquid glass navigation bar**: the floating bottom bar now renders a real
  backdrop blur with a directional glass rim and soft shadow (vendored
  Kyant0/backdrop engine, Apache-2.0), sampling the page content behind it. On
  Android < 12 it falls back to a solid translucent surface.
- **Home hero**: a full-bleed, auto-advancing featured carousel with page dots,
  provider/type chips, title and Watch/Save actions.
- **Continue watching now sits below the hero** (layout reordered).

### Changed: onboarding, navigation & player refresh
- **Onboarding no longer reappears.** Completion is persisted in
  `SharedPreferences`, which survives app updates; it only shows on a fresh
  install (or when replayed from Settings).
- Onboarding redesigned as a 3-step tour with animated page transitions, a
  progress-dots indicator, Skip and Back actions.
- Bottom navigation now has **five tabs** (Home, Search, Library, Sources,
  Settings) with a new **Library** screen (continue watching + My list) and a
  native **Sources** tab; icons are vector-based.
- Live detail pages gained a bookmark (**Save / Saved**) action wired to a new
  `WatchlistStore`.
- **Faster playback start.** Links now resolve **incrementally** through
  `PlaybackResolver`: the first working link is surfaced (or auto-played)
  immediately while the remaining sources keep loading. Resolutions launched as
  soon as a detail page opens (prefetch) and results are cached for 10 minutes.
- **Player rebuild**: auto-rotates to landscape, hides system bars when idle,
  shows the **video resolution** (e.g. `1920×1080`) and source, adds Fit/Zoom/Fill
  aspect modes, seek feedback, and a redesigned vector control layout.
- Fixed subtitles: correct SubRip/VTT/TTML mime detection, protocol-relative
  (`//`) URL fixing, and a readable default caption style.
- Skeleton loaders now mirror the real layouts (hero + sections, result grid,
  detail page) and always fit the screen width.

### Added
- Host-compatibility layer for extensions: `CloudStreamApp`, `CommonActivity`,
  `MainActivity`, `CloudflareKiller`, `WebViewResolver`, `DataStore`, `Event`,
  `UiText`, `SyncAPI`, `SyncRepo`, `AuthUser`, `AccountManager`, `AniListApi`.
- Bundled default providers in `assets/plugins/` (MegaProvider + StreamPlay) so
  they install deterministically on first launch.
- In-app engine log (Settings) for diagnosing plugin loading.
- i18n: English (default) and Bahasa Indonesia, with a runtime language switch.
- Micro-interactions: press-scale buttons, animated bottom navigation.
- Shimmer skeletons for loading states.
- Crossfade route transitions.
- Working share / add-to-list actions.

### Fixed
- Double status-bar inset that pushed the top header down.
- Providers failing to register because host classes were missing.
- **Root cause of empty providers:** extensions call `PluginManager.getPluginsOnline()`,
  which the compatibility loader did not expose (`NoSuchMethodError`). Added it
  (plus `getPluginsLocal` and a plugin-data registry). The StreamPlay dex is now
  verified 100% binary-compatible (0 missing classes, 0 missing members).

### Changed
- Rebuilt navigation: Material 3 `NavigationBar` with three tabs (Home / Search /
  Settings) and a separate full-screen overlay stack for detail and player.
- Engine log now captures the failing step plus the top of the stack trace, and
  can be shared from Settings.
- **Home now loads live content** from provider main pages (StreamPlay first)
  instead of the hardcoded sample list. Posters load from the provider, with a
  gradient fallback. Empty/loading/retry states are handled.

### Fixed (plugin loader)
- Read `manifest.json` directly from the `.cs3` zip instead of relying on
  class-loader resource lookup.
- Parse the manifest with `org.json` instead of Jackson.
- Mark the dex file **read-only** before `PathClassLoader`; Android 14+ refuses
  to load writable dex files (this was aborting every plugin load).
- Remove a plugin from the registry when its `load()` throws.
- Add `Plugin.openSettings` compatibility; extensions call the inherited
  `setOpenSettings(Function1)` (this was the last failure for StreamPlay).

### Player & discovery (latest)
- **Detail**: "Watch"/episode now opens a **source & quality picker** (bottom sheet)
  listing every extractor link; subtitles are collected from the provider.
- **Player**: sends `Referer`/custom headers, attaches sidecar subtitles, resumes
  from the saved position, custom controls with **double-tap seek ±10s**, tap to
  toggle controls, 10s buttons, and progress auto-saved every 5s.
- **Home**: "Continue watching" row backed by local progress; tap to resume.
- **Search**: removed all hardcoded content; persisted **recent searches** and a
  live **Trending** grid from the provider main page.
- **Removed** the hardcoded sample dataset and the sample detail screen.

### Caching & settings (latest)
- **Throttled sync**: repository updates run at most once per 24h. On launch,
  installed/bundled plugins load from disk immediately, so there is no wait.
- **Home feed cache**: persisted to disk (6h TTL) and shown instantly on cold
  start; "Resync" clears it.
- **Provider switcher**: Settings → Sources & providers lists every provider
  with an enable/disable toggle (persisted). Search and Home respect it.
- **Actionable settings**: Sources, Player settings and About are now clickable
  (Player settings has resume + auto-play toggles; About shows a dialog).
- **Fix**: poster cards swallowed taps (inner `clickable`), so opening a title
  did nothing; removed; tapping a poster now opens detail.
- **Fix**: detail now shows an error/retry state instead of spinning forever
  when a provider fails to load.

### Player parity & UI (latest)
- **Player now mirrors CloudStream**: `OkHttpDataSource` backed by the app's
  OkHttp client, provider `User-Agent`, provider video interceptor, custom
  `DefaultLoadControl`, explicit HLS/DASH MIME, buffering spinner, and an error
  overlay with an **"Open in browser"** fallback.
- Playback controls: speed (1x/1.25x/1.5x/2x), zoom (fit/zoom), subtitles
  on/off, double-tap seek, resume and auto-save.
- **Floating pill navigation** with refined Material icons (icon + label when
  selected).
- **More default providers** installed on first sync: SuperStream, IdlixProvider,
  LayarKacaProvider, Pencurimovie, KisskhProvider, Anichi, AnimePahe, Cinefreak
  (in addition to StreamPlay), all toggleable in Settings.

### Manual provider catalog & player hardening (latest)
- **Provider catalog**: Settings → Sources & providers has **Installed** and
  **Available** tabs. Available lists every provider from all configured repos
  with search + **Install**; Installed lets you enable/disable providers and
  **uninstall** plugins.
- Only **MegaProvider + StreamPlay** are auto-installed; everything else is
  chosen manually (dozens of providers available).
- **Allow cleartext HTTP** for media (fixes many links that failed silently).
- Player error overlay now shows the failing **URL** with **Copy link** /
  **Open in browser**, and errors are appended to the engine log.

### Planted megarepo & provider picking (latest)
- Megarepo is planted and a broad provider set is **auto-installed** on first
  sync: StreamPlay, SuperStream, Cinefreak, Goojara, HDhub4u, MoviesDrive,
  VegaMovies, MovieBoxProvider, UHDmoviesProvider, YTS, IdlixProvider,
  LayarKacaProvider, Pencurimovie, KisskhProvider, Anichi, AnimePahe, HiAnime,
  Kickassanime.
- Users simply **pick which providers to use** (toggle) in Settings → Sources.
- Any remaining provider can still be installed from the Available catalog.

### Network reliability & catalog snapshot (latest)
- Raw GitHub URLs are now fetched through **jsDelivr** (with a raw fallback) for
  repo metadata, plugin lists and `.cs3` downloads. Fixes the **empty Available
  catalog** on networks that block `raw.githubusercontent.com`.
- Bundled an **offline provider catalog snapshot** so `Available` is never empty.

### Search parity with CloudStream (latest)
- Provider search now calls the **paginated `search(query, 1)`** first (like
  CloudStream) and falls back to the single-arg variant. This fixes **empty
  results** for providers that only implement paginated search (e.g. StreamPlay).
- Provider search errors are written to the engine log for diagnostics.

## 2026.12.10-2152: Initial public build

### Added
- Bitstream app (Kotlin + Jetpack Compose, Material 3, dark-first).
- Design system, navigation, onboarding, home, search, detail, player, settings.
- CloudStream extension engine (repository registry + plugin loader).
- Prebuilt megarepo and automatic provider install.
- Live provider search, live detail, ExoPlayer playback.
- Smart build script (incremental by default, date-time versioning).