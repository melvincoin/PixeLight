#!/usr/bin/env bash
# Compiles the shared renderer core into a standalone dex for the ADB transport.
#
# Only needed for the "push a dex" flow kept for development. The normal ADB path runs the same
# classes straight out of the installed APK (see ADB_COMMAND in the app), so nothing is pushed.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
if [ -n "${PIXELIGHT_API_JAR:-}" ]; then
  API_JAR="$PIXELIGHT_API_JAR"
else
  API_JAR="$(find "$SDK/platforms" -maxdepth 2 -path '*/android-37*/android.jar' -print \
    | sort -V | tail -1)"
fi
BT="$SDK/build-tools/36.1.0"
JAVAC="${JAVAC:-$(command -v javac || echo "/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/javac")}"

[ -n "$API_JAR" ] && [ -f "$API_JAR" ] \
  || { echo "missing an Android 17 / API 37 android.jar"; exit 1; }
case "$API_JAR" in
  */platforms/android-37*/android.jar) ;;
  *) [ -n "${PIXELIGHT_API_JAR:-}" ] \
       || { echo "selected platform is not Android 37: $API_JAR"; exit 1; } ;;
esac
echo "using $API_JAR"

OUT="$ROOT/helper/build"
mkdir -p "$OUT"
TMP="$(mktemp -d "$OUT/compile.XXXXXXXX")"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/classes"

"$JAVAC" --release 17 -nowarn -classpath "$API_JAR" -d "$TMP/classes" \
  "$ROOT"/core/src/nl/linkedtoday/pixellight/core/*.java

"$BT/d8" --min-api 37 --lib "$API_JAR" --output "$TMP" "$TMP"/classes/nl/linkedtoday/pixellight/core/*.class

mv "$TMP/classes.dex" "$OUT/pixelight-helper.dex"
echo "built $OUT/pixelight-helper.dex"
