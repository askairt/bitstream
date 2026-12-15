# AGENTS.md

Operating guide for any AI agent (or new contributor) working on **Bitstream**.
Read this before changing anything. It is specific about this repository's
conventions, build and release process, and the subsystems that are easy to
break.

## 1. What Bitstream is

- An Android media center. Package `com.bitstream.app`, repo `itswill00/bitstream`,
  license **GPL-3.0**.
- **Extension-based**: it runs real CloudStream `.cs3` extensions through a
  vendored extension API plus a host-compatibility layer. It ships **no media
  sources**.
- It must **work out of the box**: a community megarepo is planted and a default
  provider set auto-installs on first sync; the user only toggles providers
  on/off.
- The UI is built from scratch in **Compose**; the app language follows the
  system locale by default, with an optional in-app language override in
  Settings (see `data/AppLanguage.kt`).
- Goal: match or exceed CloudStream's player and polish. When unsure, read the
  upstream **CloudStream** source as a reference.

## 2. Hard rules (do not break)

### Builds
- **Always do dirty / incremental builds.** Never run `clean`, and never delete
  `build/`, `.gradle/`, caches, `dist/`, etc. `scripts/build.sh --clean` exists
  but is opt-in and only for a real reason. Ask the maintainer first if a clean
  build seems necessary.
- Build only what you need (e.g. `:app:compileDebugKotlin`), not the whole
  workspace, unless it is actually required.

### Git
- **Commits are small and atomic: one logical change per commit.** Never batch
  unrelated work.
- Use **Conventional Commits**: `<type>(<scope>): <subject>` where type is one of
  `feat`, `fix`, `refactor`, `chore`, `test`, `docs`, `build`, `ci`, `perf`,
  `style`. Subject is lowercase, imperative, at most ~72 chars, no trailing
  period.
- **Never `git add .`** blindly. Stage explicit files (`git add <file>` or
  `git add -p`).
- **Never commit secrets**: keys, tokens, passwords, `.env`, keystores. They are
  gitignored; keep it that way.
- **Do not push or open a pull request unless asked.** Never force-push `main`.
- Verify the build (and tests/lint when present) before committing. Never commit
  code that does not build.

### Content
- **All repository artifacts are in English**: code, comments, commit messages,
  docs, changelog, release notes.
- **Chat replies to the maintainer are in Indonesian.**
- **Never use an em dash (U+2014, the long dash) in authored text.** Use a
  hyphen, a colon, or restructure the sentence.
- **Do not bundle third-party API keys** in app code. Secrets are single-sourced
  and supplied by the user (see OpenSubtitles below).

## 3. Repository map

```
app/                         Android application (com.bitstream.app)
  src/main/java/com/bitstream/app/
    BitstreamApp.kt          Application: starts the engine
    MainActivity.kt          root Compose, navigation, locale, updater host
    data/                    models + local stores (watch, list, prefs, info)
    engine/                  sync, search, link resolution, subtitles, updater
    ui/glass/                vendored liquid-glass engine (Kyant0/backdrop)
    ui/components/           design system, skeletons, PlayerSeekBar
    ui/i18n/                 34 languages (English + 33), stringsFor(lang)
    ui/navigation/           tab + overlay navigator
    ui/screens/              onboarding, home, search, detail, player, library,
                             providers, settings, update
    ui/theme/                color, type, shape
  src/main/java/com/lagradost/cloudstream3/   CloudStream compatibility layer
    plugins/                 extension loader + registry (host compatibility)
    syncproviders/ utils/ network/ ui/settings/   compatibility stubs
  src/main/assets/plugins/   bundled default extensions (.cs3)
assets/                      repository assets (logo)
docs/                        guides (telegram-release.md)
library/                     vendored CloudStream extension API (GPL-3.0)
scripts/build.sh             the only supported build entry point
scripts/make-release-banner.py  Telegram release banner generator
scripts/telegram-release.sh  sends (and pins) the Telegram release post
gradle/libs.versions.toml    version catalog (SDK levels, dependencies)
```

Gradle modules (`settings.gradle.kts`): `:app`, `:library`.

## 4. Build, test, release

### Requirements
- JDK 17 toolchain; `jvmTarget` 11.
- Android SDK: `compileSdk 37`, `minSdk 24` (Android 7.0), `targetSdk 36`.
- `ANDROID_HOME` must point at the SDK (on the maintainer's machine:
  `/opt/android-sdk`).
- Toolchain: Kotlin 2.4.0, AGP 9.1.1, Media3 1.11.0, Compose Multiplatform 1.12.0
  artifacts (`org.jetbrains.compose.*`).

### Build
Always go through the script:

```bash
scripts/build.sh                         # incremental debug
scripts/build.sh -t release -s           # incremental release + auto-sign
scripts/build.sh -t release -v 2026.12.10-2230 -s
scripts/build.sh -i                      # incremental debug, then install via adb
```

Fast compile check while iterating (cheaper than a full APK):

```bash
cd /root/bitstream && ANDROID_HOME=/opt/android-sdk ./gradlew :app:compileDebugKotlin --console=plain
```

The app's unit tests cover subtitle format detection and cue timing, and CI runs
them on every push and pull request:

```bash
cd /root/bitstream && ANDROID_HOME=/opt/android-sdk ./gradlew :app:testDebugUnitTest --console=plain
```

Every `scripts/build.sh` run also guards the produced APK with
`scripts/dex_guard.py`, and CI does the same on the debug APK. The guard fails
when a method declares more argument registers (`ins`) than the verifier
accepts, which is the limit that once shipped a player `VerifyError`. Treat a
failure as a build failure: split the method. Run it by hand on any APK or dex:

```bash
scripts/dex_guard.py app/build/outputs/apk/debug/app-universal-debug.apk
```

### Versioning
Format `YYYY.MM.DD-HHMM`, generated at build time, overridable with `-v`. The
in-app updater compares the numeric stamp.

### Testing builds
- **Test builds ship a single universal APK**: run
  `scripts/build.sh -t release -s -u`. The `-u/--universal` flag turns off the ABI
  splits, so only `dist/bitstream-<version>-release.apk` is produced. This is the
  default way to hand a build to the maintainer.
- **Release builds keep the ABI variants**: without `-u`, the build emits
  `-arm64-v8a`, `-armeabi-v7a` and a universal `-release.apk`.
- For hands-on testing, **upload the test APK to gofile** and share the link(s).
  Do not create a GitHub release for a test build.
- Upload pattern:
  ```bash
  SERVER=$(curl -s https://api.gofile.io/servers | python3 -c "import sys,json;print(json.load(sys.stdin)['data']['servers'][0]['name'])")
  curl -s -F "file=@dist/bitstream-<ver>-release.apk" "https://$SERVER.gofile.io/uploadFile"
  ```

### Releasing (GitHub)
Only when the maintainer explicitly asks.

1. Add a `CHANGELOG.md` entry (newest first, one entry per release, heading
   `## YYYY.MM.DD-HHMM`).
2. Commit it (`docs(changelog): add <version>`) and push `main`.
3. Create the release with all three APKs:
   ```bash
   gh release create v<version> dist/bitstream-<version>-*.apk \
     --title "Bitstream <version>" --target main --notes-file <notes.md>
   ```
4. **The release notes must NOT repeat the title.** GitHub already prints the
   release title above the body, so the body must start directly with the summary
   sentence, with no `## Bitstream <version>` heading (otherwise the title shows
   up twice on the page).

### Signing
- Keystore path: `$BITSTREAM_KEYSTORE` (default
  `~/.bitstream-keys/bitstream-release.jks`), alias `$BITSTREAM_KEY_ALIAS`
  (default `bitstream`), password `$BITSTREAM_KEY_PASS`.
- The password is supplied via the environment. **Never hardcode or commit it.**
  `*.jks`, `*.keystore`, `*.apk`, and `dist/` are gitignored.

### Announcing (Telegram)
The public channel is **@bitstreamapp**. Release announcements are English only.
See `docs/telegram-release.md` for the full workflow. Two scripts cover it:

- `scripts/make-release-banner.py` renders the landscape banner (Pillow; numpy
  optional) from `--version`, `--tagline` and `--chips`.
- `scripts/telegram-release.sh -c <caption.html> -p <banner.png> [--pin]` sends
  the photo plus caption and optionally pins it. Credentials come from
  `TELEGRAM_BOT_TOKEN` and `TELEGRAM_CHAT_ID` (env only, never committed).

Photo captions are capped at **1024 characters**, so keep the caption short and
link to the release for the full notes.

## 5. Architecture

### App module (`:app`)
- `BitstreamApp` starts `Engine`. `MainActivity` hosts the Compose tree, resolves
  the system locale, and hosts the updater.
- Navigation: five tabs (Home, Search, Library, Sources, Settings) plus an
  overlay navigator for pushed routes.

### Engine (`engine/`)
- `Engine` orchestrates extension loading: bundled and installed plugins load
  from disk on every launch (fast, local, so providers are available
  immediately), and the network repo sync is throttled to once per 24h or on
  explicit "Resync".
- `ProviderCatalog` fetches the full provider list from every configured repo;
  `ProviderPrefs` stores which are enabled.
- `PlaybackResolver`, `LinkCache`, `LinkUtils`, `QualityProbe` resolve and cache
  stream links.
- `HomeFeed` (+ `HomeFeedCache`), `LiveSearch`, `TmdbMeta` (metadata),
  `OpenSubtitles` (subtitles), `Updater` (self-update).
- `AppLog` is the app logger.

### CloudStream compatibility (`com.lagradost.cloudstream3.*`)
- A host-compatibility layer so real `.cs3` CloudStream extensions load and run
  unchanged. The extension loader/registry lives in
  `com.lagradost.cloudstream3.plugins`.
- One extension is bundled as an asset: `MegaProvider.cs3`, the megarepo bootstrap
  that adds every community repository. It is the only pre-installed repository.
- The default provider set that is auto-installed then togglable is the
  `Engine.DEFAULT_PROVIDERS` list.

### `:library`
- The vendored CloudStream extension API (GPL-3.0), multi-platform (common,
  android, jvm, web, plus tests). Treat it as upstream-derived: keep the upstream
  notices and do not strip the GPL headers.

### UI
- `ui/glass/` is the vendored Kyant0/backdrop liquid-glass engine. Treat it as
  third-party vendored code; avoid editing it unless the task is explicitly about
  the glass effect.
- `ui/components/` holds the design system, skeletons, and `PlayerSeekBar`.
- `ui/theme/` holds color, type, and shape.

## 6. Subsystem notes and gotchas

### Subtitles are the flagship feature (do not regress)
Subtitles are the most sensitive part of the app and the maintainer's priority.
Treat any change touching `engine/Subtitle*.kt`, `engine/OpenSubtitles.kt`,
`engine/LinkUtils.kt` subtitle helpers, `data/SubtitleAccountPrefs.kt`,
`ui/i18n/LanguageFlags.kt`, the subtitle parts of `PlayerScreen.kt`, or
`ui/screens/player/SubtitleSyncDialog.kt` as **high risk**: keep the diff minimal
and verify these invariants still hold before committing.

- The delay is **per title** (keyed by the watch key), never one global value.
- The delay is applied at render time for side-loaded tracks; the parser is
  passed `{ 0L }` and only does the uppercase transform.
- Downloaded subtitle files are **never deleted while they may still be in use**
  (the cache only prunes the oldest files past its cap).
- The sync screen is always **left/right** (cue list left, delay panel right) and
  keeps the screen landscape while open; the list scrolls freely and is not
  pulled back to the active line.
- Tapping a cue sets the delay to `cue.start - position`; positive means earlier.
- Two behaviours are pinned by `app/src/test/java/com/bitstream/app/engine/`:
  format detection (`SubtitleFiles.extensionFor`, which decides the parser and
  the cached extension) and the render-time timing (`subtitleLineAt`, where a
  positive offset shows the line earlier). Keep them passing. The media3 parse
  path itself is device-verified: the parsers initialise Android framework
  classes, so a plain JVM test cannot run them.

### Player and subtitles (`ui/screens/player/`)
The most delicate area. Key facts:

- A **single ExoPlayer**. Switching source or quality swaps the `MediaItem`; it
  does not rebuild the player, so the position is preserved.
- **Subtitle delay is applied at render time, not baked into the parser.** media3
  does not re-parse cues when you toggle the text track, so an offset passed to
  the parser silently does nothing. Side-loaded subtitles are drawn by the
  Compose `PlayerSubtitleOverlay`, which adds the delay when choosing the line;
  embedded tracks render through media3's `SubtitleView`. Positive delay means
  subtitles appear earlier. `SubtitleParserFactoryImpl` is passed `{ 0L }` and
  only performs the uppercase transform.
- The `SubtitleView` is **reparented out of the `AspectRatioFrameLayout`** into
  the `PlayerView`, so Zoom mode cannot grow the frame and drag captions
  off-screen.
- While the player is open it sets
  `layoutInDisplayCutoutMode = LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` and
  restores the previous value on dispose.
- `SymmetricHorizontalInsets` mirrors the **larger** horizontal inset to both
  sides, so centered content stays centered when the cutout is only on one side
  (landscape). Use `rememberSymmetricSafeDrawing()` instead of raw
  `WindowInsets.safeDrawing`.
- `SubtitleLayout` plus `ViewCompat.setOnApplyWindowInsetsListener` and an
  animated `translationY` position the captions. **Never read WindowInsets values
  (`.getLeft` / `.getRight` / `.getBottom`) inside a composable body**: the insets
  change every frame while the system bars animate, which recomposes the whole
  screen (jank). Use insets modifiers or a View insets listener instead.
- Side-loaded subtitle ids are matched after stripping media3's index prefix
  (`^\d+:`). Do not compare raw ids.
- `SubtitleSyncDialog.kt` is the CloudStream-style sync screen (cue list,
  millisecond nudges).
- Only OpenSubtitles is implemented, and its **download requires a logged-in
  account plus a user-provided API key** (never bundled). A login-free subtitle
  provider and import-from-URL are known gaps.

### Internationalization (`ui/i18n/`)
- `BitStrings` is one large data class; `EnglishStrings` (in `Strings.kt`) is the
  default; `stringsFor(lang)` maps locale codes; `LocalStrings` is the
  `CompositionLocal`.
- 34 languages total (English plus 33).
- **When adding a new UI string, add it to `BitStrings` with an English default
  value**, placed at the end, so the other 33 language files keep compiling
  without edits. Do not hand-edit every language file for a new key.

### Updater (`engine/Updater.kt`)
- Reads GitHub `releases/latest` (stable only), compares numeric version stamps,
  and picks the APK matching `Build.SUPPORTED_ABIS`, falling back to the
  universal APK. Keep asset naming compatible
  (`bitstream-<version>[-<abi>]-release.apk`).

## 7. Conventions

- Kotlin, Compose, and coroutines; use `Dispatchers.IO` for I/O.
- Match the surrounding code's structure, naming, and style. Prefer focused,
  minimal diffs over broad rewrites.
- Keep user-facing strings in `BitStrings`; never hardcode user-facing text in
  composables.
- Comments explain "why", not "what".
- Docs and commits in English; chat in Indonesian; no em dashes.

## 8. Sensitive / do not touch
- `ui/glass/` (vendored backdrop) and `library/` (vendored CloudStream API),
  unless the task is explicitly about them.
- Signing material, and anything under gitignored paths (`dist/`, `build/`,
  `local.properties`, `*.jks`, `*.apk`).
- Do not add bundled API keys.

## 9. Task recipes

**Add a UI string**: add the field plus an English default to `BitStrings`, then
use it via `LocalStrings.current`.

**Quick check after an edit**:
```bash
cd /root/bitstream && ANDROID_HOME=/opt/android-sdk ./gradlew :app:compileDebugKotlin --console=plain
```

**Ship a test build**:
```bash
BITSTREAM_KEY_PASS=<pass> scripts/build.sh -t release -s
```
then upload the ABI APKs to gofile.

**Ship a release (only when asked)**: add a changelog entry, commit, push, then
`gh release create` with the title once and a body that does not repeat the
heading.
