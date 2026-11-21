#!/usr/bin/env bash
# Gaia's release checks (PRD Phase 8 task 4, plus PICO's upload and review rules). Run from the repo root on a release APK:
#   bash tools/release_checks.sh app/build/outputs/apk/release/app-release.apk > docs/evidence/phase-8/release_checks.txt
# PASS and FAIL lines are checks. NOTE lines record what a person still has to do (the release key, placeholder art).
# Exits 1 when a check fails. Needs the Android SDK's build-tools (aapt2, dexdump, apksigner), unzip and python3.
set -u

APK="${1:?usage: release_checks.sh <release apk>}"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
TOOLS="$SDK/build-tools/$(ls "$SDK/build-tools" | sort -t. -k1,1n | tail -1)"
export JAVA_HOME="${JAVA_HOME:-$HOME/.pico/primer-cli/jdk/jdk-21.0.12.1+1/Contents/Home}"
PERF_11_BYTES=$((60 * 1024 * 1024))
PICO_MAX_BYTES=$((3 * 1024 * 1024 * 1024))
# PICO's upload page rejects these package prefixes (developer.picoxr.com/document/distribute/upload-a-build/).
BANNED_PREFIXES="com.epicgames. com.unity. com.test. com.defaultcompany. com.unity-technologies. com.vr. com.xr. com.unitytechnologies."
# The template's sample launcher icon (mipmap-xxxhdpi/ic_spatial_launcher.png), which `gen_icon.py --launcher` replaced.
TEMPLATE_ICON_SHA=3044d2ef10d9c2551a3956e71db9c56973ffb37a0ce83d001c6f3fa4af4f6cce
fails=0

pass() { echo "PASS $*"; }
fail() { echo "FAIL $*"; fails=$((fails + 1)); }
note() { echo "NOTE $*"; }
indent() { sed 's/^/    /'; }

echo "# Gaia release checks, $(date '+%Y-%m-%d %H:%M %Z')"
echo "# APK: $APK (SHA-256 $(shasum -a 256 "$APK" | cut -c1-16)…), build-tools $(basename "$TOOLS")"

echo
echo "## Package (PERF-11; PICO: upload-a-build, PXRC-Package-R1002, PXRC-Security-R5002)"
bytes=$(wc -c < "$APK" | tr -d ' ')
mb=$(python3 -c "print(f'{$bytes / 1048576:.1f}')")
if [ "$bytes" -le "$PERF_11_BYTES" ]; then pass "size $mb MB, within PERF-11's 60 MB"; else fail "size $mb MB, over PERF-11's 60 MB"; fi
if [ "$bytes" -le "$PICO_MAX_BYTES" ]; then pass "size within PICO's 3 GB upload limit"; else fail "size over PICO's 3 GB upload limit"; fi
abis=$(unzip -Z1 "$APK" | awk -F/ '/^lib\//{print $2}' | sort -u | tr '\n' ' ' | sed 's/ $//')
if [ "$abis" = "arm64-v8a" ]; then pass "native code is 64-bit only ($abis)"; else fail "native ABIs: $abis"; fi
badging=$("$TOOLS/aapt2" dump badging "$APK" 2>/dev/null)
echo "$badging" | grep -E "^package:|^(min)?[sS]dkVersion|^targetSdkVersion|^application-label:" | indent
pkg=$(echo "$badging" | sed -n "s/^package: name='\([^']*\)'.*/\1/p")
lower=$(echo "$pkg" | tr 'A-Z' 'a-z')
banned=""
for prefix in $BANNED_PREFIXES; do case "$lower" in "$prefix"*) banned="$prefix" ;; esac; done
if [ -z "$banned" ]; then pass "package $pkg isn't one of PICO's unsupported prefixes"; else fail "package $pkg starts with $banned"; fi
target=$(echo "$badging" | sed -n "s/^targetSdkVersion:'\([0-9]*\)'.*/\1/p")
if [ "${target:-0}" -ge 23 ]; then pass "targetSdkVersion $target, at least 23"; else fail "targetSdkVersion ${target:-?}"; fi

echo
echo "## Manifest (§5.2, PRIV-01, PRIV-03; PICO: experimental APIs, sign-your-app)"
perms=$("$TOOLS/aapt2" dump permissions "$APK" 2>/dev/null | grep -v '^package:')
if [ -z "$perms" ]; then
  pass "no permission or uses-permission: without INTERNET, nothing in the APK, the SDK included, can reach the network"
else
  fail "permissions:"
  echo "$perms" | indent
fi
xml=$("$TOOLS/aapt2" dump xmltree --file AndroidManifest.xml "$APK" 2>/dev/null)
absent() { # absent <description> <text>
  if echo "$xml" | grep -qF -- "$2"; then fail "$1"; else pass "$1"; fi
}
absent "no DebugCommandReceiver" "DebugCommandReceiver"
absent "no Compose PreviewActivity (exported debug tooling from ui-tooling)" "androidx.compose.ui.tooling.PreviewActivity"
absent "no pico.spatial.use_experimental_api (PICO Store review rejects it)" "pico.spatial.use_experimental_api"
absent "no android:sharedUserId (PICO checks it before publishing)" "sharedUserId"
if echo "$xml" | grep -q "debuggable(0x0101000f)=true"; then fail "the APK is debuggable"; else pass "not debuggable"; fi
if echo "$xml" | grep -q "allowBackup(0x01010280)=false"; then pass "allowBackup is false"; else fail "allowBackup isn't false"; fi
echo "  Components:"
echo "$xml" | awk '
  /E: (activity|activity-alias|service|receiver|provider) /{ kind = $2; next }
  /E: /{ kind = "" }
  kind != "" && /:name\(0x01010003\)="/ { match($0, /="[^"]*"/); print "    " kind " " substr($0, RSTART + 2, RLENGTH - 3); kind = "" }'

echo
echo "## Code and assets (TECH-03; PXRC-Functionalities-R9002)"
dex_dir=$(mktemp -d)
unzip -q -o "$APK" 'classes*.dex' -d "$dex_dir"
classes=$(for dex in "$dex_dir"/classes*.dex; do
  "$TOOLS/dexdump" -n "$dex" 2>/dev/null | sed -n "s/^  Class descriptor  : 'L\(.*\);'$/\1/p"
done | tr '/' '.')
rm -rf "$dex_dir"
echo "  $(echo "$classes" | wc -l | tr -d ' ') classes, $(echo "$classes" | grep -c '^com\.uaybalam\.gaia\.') of them Gaia's"
debug_classes=$(echo "$classes" | grep '^com\.uaybalam\.gaia\.debug\.' | grep -vE '^com\.uaybalam\.gaia\.debug\.DebugHooksImpl($|\$)')
if [ -z "$debug_classes" ]; then pass "com.uaybalam.gaia.debug holds only the release no-op DebugHooksImpl"; else fail "debug classes:"; echo "$debug_classes" | indent; fi
dev_only=$(echo "$classes" | grep '^com\.uaybalam\.gaia\.' | grep -E 'Fake|Headless|Probe|DebugCommandReceiver|DebugSettings')
if [ -z "$dev_only" ]; then pass "no fakes, probes, headless garden host or debug receiver"; else fail "debug-only classes:"; echo "$dev_only" | indent; fi
gms=$(echo "$classes" | grep -E '^com\.google\.(android\.gms|firebase)\.')
if [ -z "$gms" ]; then pass "no Google Play services or Firebase classes"; else fail "Google services classes: $(echo "$gms" | wc -l | tr -d ' ')"; fi
fixtures=$(unzip -Z1 "$APK" | grep '^assets/fixtures/')
if [ -z "$fixtures" ]; then pass "no debug fixtures in assets"; else fail "debug fixtures:"; echo "$fixtures" | indent; fi
echo "  Asset folders: $(unzip -Z1 "$APK" | awk -F/ '/^assets\//{print $2}' | sort -u | tr '\n' ' ')"

echo
echo "## Signature (TECH-10; PICO: sign-your-app)"
signature=$("$TOOLS/apksigner" verify --verbose --print-certs "$APK" 2>&1)
echo "$signature" | grep -E "^Verifies|^DOES NOT VERIFY|Verified using v[0-9]" | indent
echo "$signature" | grep -m1 "certificate DN" | indent
if echo "$signature" | grep -q "^Verifies"; then pass "the APK verifies"; else fail "the APK doesn't verify"; fi
if echo "$signature" | grep -q "CN=Android Debug"; then
  note "signed with the debug key, because TECH-10's env vars weren't set: rebuild with the release key before uploading"
elif echo "$signature" | grep -q "^Verifies"; then
  pass "signed with a release key"
fi

echo
echo "## Sources (DATA-08, AUD-01, PRIV-03, D-18)"
grep_none() { # grep_none <description> <regex>: over Gaia's main sources, text files only
  local hits
  hits=$(grep -rnIE "$2" app/src/main core/src/main)
  if [ -z "$hits" ]; then pass "$1"; else fail "$1"; echo "$hits" | indent; fi
}
grep_none "no networking code (HttpURLConnection, openConnection, java.net.Socket, okhttp, ktor, retrofit, WebView)" \
  'HttpURLConnection|openConnection|java\.net\.Socket|okhttp|ktor|retrofit|WebView'
grep_none "no app audio (MediaPlayer, SoundPool, AudioTrack, ExoPlayer)" 'MediaPlayer|SoundPool|AudioTrack|ExoPlayer'
grep_none "no camera access (CameraManager, Camera2, CameraX, ImageReader)" 'CameraManager|Camera2|CameraX|ImageReader'
tags=$(grep -E 'val ASSOCIATE_TAG' core/src/main/kotlin/com/uaybalam/gaia/core/config/LinkConfig.kt)
if echo "$tags" | grep -qE 'to "[^"]+"'; then fail "an ASSOCIATE_TAG isn't blank: $tags"; else pass "every ASSOCIATE_TAG is blank (OQ-04; LinkConfigTest asserts it too)"; fi

echo
echo "## Placeholders (the studio's art replaces each before submission)"
if grep -q 'PH_' app/src/main/java/com/uaybalam/gaia/ui/windows/planner/Header.kt; then
  note "PlannerWindow's header app mark is the PH_ square with \"G\" (UI-02, Header.kt)"
fi
icon_sha=$(shasum -a 256 app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png | cut -d' ' -f1)
store_sha=$(shasum -a 256 design/icon/icon_store.png | cut -d' ' -f1)
if [ "$icon_sha" = "$TEMPLATE_ICON_SHA" ]; then
  note "the launcher icon is still PICO's template sample (ic_spatial_launcher): run tools/gen_icon.py --launcher app/src/main/res"
elif [ "$icon_sha" = "$store_sha" ]; then
  note "the launcher icon is design/icon/icon_store.png, flat, with no layered icon (gen_icon.py --launcher)"
else
  note "the launcher icon isn't design/icon/icon_store.png: rerun tools/gen_icon.py --launcher app/src/main/res"
fi
for file in design/icon/PH_*; do [ -e "$file" ] && note "placeholder art: $file"; done
note "store art (the console icon, both covers, the detail images, the video) isn't captured yet: docs/store/capture-plan.md"
note "PH_ item boxes are a runtime fallback for a model that fails to load, not a shipped asset"

echo
echo "## Catalog (§6.3, or a content pass recorded in docs/PROGRESS.md)"
if catalog=$(python3 -I tools/check_catalog.py); then
  summary=$(echo "$catalog" | tail -1)
  case "$summary" in
    *"accepted by the content pass"*) pass "catalog.json differs from §6.3 as a recorded content pass says ($summary)"
      echo "$catalog" | grep '^INFO ' | indent ;;
    *) pass "catalog.json matches §6.3 ($summary)" ;;
  esac
else
  fail "catalog.json differs from §6.3, and no content pass in docs/PROGRESS.md records this file"
  echo "$catalog" | grep -v '^NOTE ' | indent
fi
while IFS= read -r line; do note "$line"; done < <(echo "$catalog" | sed -n 's/^NOTE //p')

echo
echo "## Result: $fails failed"
[ "$fails" -eq 0 ]
