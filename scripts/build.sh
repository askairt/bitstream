#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Bitstream smart build script
#
#   - Dirty / incremental build by DEFAULT (fast: keeps Gradle daemon + build cache).
#   - Clean is opt-in only (--clean) and prints a warning, because it is slower.
#   - Version defaults to a full date-time stamp: YYYY.MM.DD-HHMM
#
# Examples:
#   scripts/build.sh                      # incremental debug build
#   scripts/build.sh -t release           # incremental release + auto-sign (if keystore)
#   scripts/build.sh -t release -s -u     # TEST build: one universal APK only
#   scripts/build.sh -t release -v 2026.12.10-2152 -s
#   scripts/build.sh -i                   # build debug and install via adb
#   scripts/build.sh --config-cache       # enable Gradle configuration cache
#   scripts/build.sh --clean              # explicit clean (slower)
# ---------------------------------------------------------------------------
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_DIR"

TYPE="debug"
VERSION=""
DO_SIGN="-1"        # -1 = auto, 1 = force, 0 = never
DO_INSTALL=0
DO_CLEAN=0
CONFIG_CACHE=0
# Test builds ship a single universal APK; releases build the per-ABI variants.
UNIVERSAL_ONLY=0

DIST="$PROJECT_DIR/dist"
KEYSTORE="${BITSTREAM_KEYSTORE:-$HOME/.bitstream-keys/bitstream-release.jks}"
KS_ALIAS="${BITSTREAM_KEY_ALIAS:-bitstream}"
# Never hardcode the password: export BITSTREAM_KEY_PASS to sign release builds.
KS_PASS="${BITSTREAM_KEY_PASS:-}"

usage() {
  sed -n '2,20p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
}

while [ $# -gt 0 ]; do
  case "$1" in
    -t|--type)        TYPE="${2:-}"; shift 2 ;;
    -v|--version)     VERSION="${2:-}"; shift 2 ;;
    -s|--sign)        DO_SIGN=1; shift ;;
    --no-sign)        DO_SIGN=0; shift ;;
    -i|--install)     DO_INSTALL=1; shift ;;
    -u|--universal)   UNIVERSAL_ONLY=1; shift ;;
    -c|--clean)       DO_CLEAN=1; shift ;;
    --config-cache)   CONFIG_CACHE=1; shift ;;
    -h|--help)        usage; exit 0 ;;
    *) echo "Argumen tidak dikenal: $1"; usage; exit 1 ;;
  esac
done

case "$TYPE" in
  debug)   TASK=":app:assembleDebug" ;;
  release) TASK=":app:assembleRelease" ;;
  *) echo "Tipe harus 'debug' atau 'release'"; exit 1 ;;
esac

# --- SDK detection -----------------------------------------------------------
if [ -z "${ANDROID_HOME:-}" ]; then
  for candidate in "$HOME/Android/Sdk" /opt/android-sdk /usr/lib/android-sdk; do
    if [ -d "$candidate/platforms" ]; then ANDROID_HOME="$candidate"; break; fi
  done
fi
if [ -z "${ANDROID_HOME:-}" ] || [ ! -d "$ANDROID_HOME" ]; then
  echo "Android SDK tidak ditemukan. Set ANDROID_HOME." >&2
  exit 1
fi
export ANDROID_HOME
export ANDROID_SDK_ROOT="$ANDROID_HOME"

# --- Version (date + time) ---------------------------------------------------
[ -n "$VERSION" ] || VERSION="$(date +%Y.%m.%d-%H%M)"
VCODE="$(date +%s)"

# --- Gradle args -------------------------------------------------------------
GRADLE_ARGS=(
  "$TASK"
  "-PbitstreamVersion=$VERSION"
  "-PbitstreamVersionCode=$VCODE"
  "--build-cache"
  "--parallel"
  "--console=plain"
)
[ "$CONFIG_CACHE" = 1 ] && GRADLE_ARGS+=("--configuration-cache")
[ "$UNIVERSAL_ONLY" = 1 ] && GRADLE_ARGS+=("-PbitstreamUniversalOnly=true")

# --- Dex reference (release only) -------------------------------------------
# The native guard compares classes*.dex against a digest baked in at build
# time. That digest depends on the dex, which the build itself produces, so a
# release build reconciles it in a small loop: build, read the digest from the
# packaged APK, and rebuild with it embedded when it changed.
GUARD_REF_FILE="$PROJECT_DIR/build/guard/dexref.txt"
GUARD_REF=""
if [ "$TYPE" = "release" ] && [ -f "$GUARD_REF_FILE" ]; then
  GUARD_REF="$(cat "$GUARD_REF_FILE")"
fi

gradle_build() {
  local extra=()
  if [ "$TYPE" = "release" ] && [ -n "$GUARD_REF" ]; then
    extra+=("-PguardDexRef=$GUARD_REF")
  fi
  ./gradlew "${GRADLE_ARGS[@]}" "${extra[@]}"
}

if [ "$DO_CLEAN" = 1 ]; then
  echo "⚠️  Clean build diminta: ini membuang cache dan lebih lambat."
  ./gradlew :app:clean --console=plain
else
  echo "⚡ Dirty / incremental build (cache dipakai)."
fi

echo "▶ Building $TYPE  version=$VERSION  code=$VCODE  $([ "$UNIVERSAL_ONLY" = 1 ] && echo '(universal APK, test build)' || echo '(ABI variants, release)')"
START=$(date +%s)
gradle_build

if [ "$TYPE" = "release" ]; then
  OUTDIR_GUARD="$PROJECT_DIR/app/build/outputs/apk/release"
  pick_guard_apk() {
    local f
    for f in "$OUTDIR_GUARD"/*universal*.apk "$OUTDIR_GUARD"/*.apk; do
      [ -f "$f" ] && { echo "$f"; return; }
    done
  }
  mkdir -p "$(dirname "$GUARD_REF_FILE")"
  NEW_REF="$(python3 "$PROJECT_DIR/scripts/guard_ref.py" "$(pick_guard_apk)")"
  for attempt in 1 2; do
    [ "$NEW_REF" = "$GUARD_REF" ] && break
    GUARD_REF="$NEW_REF"
    printf '%s' "$GUARD_REF" > "$GUARD_REF_FILE"
    echo "  dex reference changed; rebuilding with it (pass $attempt)"
    gradle_build
    NEW_REF="$(python3 "$PROJECT_DIR/scripts/guard_ref.py" "$(pick_guard_apk)")"
  done
  if [ "$NEW_REF" != "$GUARD_REF" ]; then
    echo "✗ Dex reference did not stabilize; aborting." >&2
    exit 1
  fi
  printf '%s' "$GUARD_REF" > "$GUARD_REF_FILE"
fi
ELAPSED=$(( $(date +%s) - START ))

# --- Collect + sign ----------------------------------------------------------
mkdir -p "$DIST"
shopt -s nullglob

BUILD_TOOLS="$(ls -d "$ANDROID_HOME"/build-tools/* 2>/dev/null | sort -V | tail -1)"
APKSIGNER="$BUILD_TOOLS/apksigner"
if [ "$DO_SIGN" != "0" ] && [ -f "$KEYSTORE" ] && [ -z "$KS_PASS" ]; then
  echo "⚠️  Keystore found but BITSTREAM_KEY_PASS is not set; building unsigned."
fi
CAN_SIGN=0
if [ "$DO_SIGN" != "0" ] && [ -f "$KEYSTORE" ] && [ -n "$KS_PASS" ] && [ -x "$APKSIGNER" ]; then
  CAN_SIGN=1
fi

emit() { # $1 = input apk, $2 = output basename
  local input="$1" name="$2" out="$DIST/$2"
  if [ "$CAN_SIGN" = 1 ]; then
    "$APKSIGNER" sign \
      --ks "$KEYSTORE" --ks-key-alias "$KS_ALIAS" \
      --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" \
      --out "$out" "$input"
    "$APKSIGNER" verify "$out" >/dev/null 2>&1 && echo "  ✓ signed $name"
  else
    cp "$input" "$out"
    echo "  • $name (unsigned)"
  fi
}

if [ "$TYPE" = "release" ]; then
  OUTDIR="$PROJECT_DIR/app/build/outputs/apk/release"
  DEFAULT_OUT="$DIST/bitstream-$VERSION-release.apk" # universal (updater default)
  ARM64_OUT=""
  FOUND=0
  for apk in "$OUTDIR"/*.apk; do
    FOUND=1
    base="$(basename "$apk")"
    case "$base" in
      *armeabi-v7a*) name="bitstream-$VERSION-armeabi-v7a-release.apk" ;;
      *arm64-v8a*)   name="bitstream-$VERSION-arm64-v8a-release.apk"; ARM64_OUT="$DIST/$name" ;;
      *x86_64*)      name="bitstream-$VERSION-x86_64-release.apk" ;;
      *x86*)         name="bitstream-$VERSION-x86-release.apk" ;;
      *)             name="bitstream-$VERSION-release.apk" ;;
    esac
    emit "$apk" "$name"
  done
  [ "$FOUND" = 1 ] || { echo "APK release tidak ditemukan." >&2; exit 1; }

  # Always provide a universal/default APK for the updater and older clients.
  if [ ! -f "$DEFAULT_OUT" ] && [ -n "$ARM64_OUT" ]; then
    cp "$ARM64_OUT" "$DEFAULT_OUT"
  fi
  OUTPUT="$DEFAULT_OUT"
  echo "▶ Artifacts:"
  for f in "$DIST"/bitstream-"$VERSION"-*.apk; do echo "  $(basename "$f")"; done
else
  OUTDIR="$PROJECT_DIR/app/build/outputs/apk/debug"
  APK_IN=""
  for cand in "$OUTDIR"/*universal*debug*.apk "$OUTDIR"/*arm64-v8a*debug*.apk "$OUTDIR"/*debug*.apk; do
    [ -f "$cand" ] && APK_IN="$cand" && break
  done
  [ -n "$APK_IN" ] || { echo "APK debug tidak ditemukan." >&2; exit 1; }
  OUTPUT="$DIST/bitstream-$VERSION-debug.apk"
  cp "$APK_IN" "$OUTPUT"
fi

# --- Dex register guard ------------------------------------------------------
# The player chrome is one large composable, and a method that grows past the
# register limit is accepted by D8 but rejected by the verifier on device (the
# VerifyError the player once shipped). Fail here instead of on a phone.
echo "▶ Dex register guard"
python3 "$PROJECT_DIR/scripts/dex_guard.py" "$OUTPUT"

# --- Install (optional) ------------------------------------------------------
if [ "$DO_INSTALL" = 1 ]; then
  ADB="$ANDROID_HOME/platform-tools/adb"
  [ -x "$ADB" ] || ADB="adb"
  "$ADB" install -r "$OUTPUT"
fi

# --- Summary -----------------------------------------------------------------
SIZE="$(du -h "$OUTPUT" | cut -f1)"
echo ""
echo "────────────────────────────────────────────"
echo " Bitstream $TYPE build"
echo " version : $VERSION"
echo " output  : $OUTPUT  ($SIZE)"
echo " time    : ${ELAPSED}s ($([ "$DO_CLEAN" = 1 ] && echo clean || echo incremental))"
echo "────────────────────────────────────────────"
echo "$OUTPUT" > "$DIST/latest-$TYPE.txt"