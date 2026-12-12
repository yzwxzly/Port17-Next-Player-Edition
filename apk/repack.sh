#!/bin/bash
# Builds the APK with the launcher from the released Port17 APK: only classes.dex and AndroidManifest.xml are made
# again, everything else (native libraries, assets, the runtime) stays as it was. No game files and no NDK needed,
# so it runs on any Linux x86_64 machine (GitHub Actions, Codespaces).
#
# usage (from the repository root):
#   BASE_APK=rw-port.apk \
#   ANDROID_SDK=/path/to/sdk \
#   DOTNET_DEX=/path/to/libSystem.Security.Cryptography.Native.Android.dex \
#   KEYSTORE=port17-launcher.keystore PORT17_KS_PASS=... KS_ALIAS=port17 \
#   apk/repack.sh
#
# outputs: build/port17-launcher.apk (and build/port17-launcher-unsigned.apk)
set -euo pipefail
cd "$(dirname "$0")/.."

BASE_APK=${BASE_APK:?set BASE_APK to the released Port17 APK}
ANDROID_SDK=${ANDROID_SDK:?set ANDROID_SDK}
DOTNET_DEX=${DOTNET_DEX:?set DOTNET_DEX to the runtime's libSystem.Security.Cryptography.Native.Android.dex}
KEYSTORE=${KEYSTORE:?set KEYSTORE to the signing keystore}
: "${PORT17_KS_PASS:?set PORT17_KS_PASS to the keystore's password}"
KS_ALIAS=${KS_ALIAS:-port17}
OUT_DIR=${OUT_DIR:-build}
BT="$ANDROID_SDK/build-tools/34.0.0"
JAR="$ANDROID_SDK/platforms/android-34/android.jar"

for f in "$BASE_APK" "$BT/aapt2" "$BT/zipalign" "$BT/apksigner" "$BT/lib/d8.jar" "$JAR" "$DOTNET_DEX" "$KEYSTORE"; do
  [ -e "$f" ] || { echo "missing: $f"; exit 2; }
done

WORK=$OUT_DIR/repack
rm -rf "$WORK"
mkdir -p "$WORK/classes" "$WORK/dex" "$OUT_DIR"

echo "=== javac"
javac -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "$JAR" -d "$WORK/classes" \
  host/java/com/local/waylith/port/*.java

echo "=== d8"
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 26 --lib "$JAR" \
  --output "$WORK/dex" \
  "$WORK"/classes/com/local/waylith/port/*.class "$DOTNET_DEX"

echo "=== aapt2 link (manifest only; the APK has no resources of its own)"
"$BT/aapt2" link -o "$WORK/manifest.apk" --manifest host/AndroidManifest.xml -I "$JAR" \
  --min-sdk-version 26 --target-sdk-version 34

echo "=== merging into the released APK"
python3 - "$BASE_APK" "$WORK/manifest.apk" "$WORK/dex/classes.dex" "$WORK/merged.apk" <<'PY'
import sys, zipfile
base, manifest_apk, dex, out = sys.argv[1:5]
with zipfile.ZipFile(manifest_apk) as m:
    manifest = m.read("AndroidManifest.xml")
with zipfile.ZipFile(base) as src, zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as dst:
    seen = set()
    for item in src.infolist():
        name = item.filename
        # The old signature; apksigner writes a new one.
        if name.startswith("META-INF/") and name.upper().endswith((".SF", ".RSA", ".DSA", ".EC", ".MF")):
            continue
        info = zipfile.ZipInfo(item.filename, date_time=item.date_time)
        info.compress_type = item.compress_type
        info.external_attr = item.external_attr
        if item.filename == "AndroidManifest.xml":
            dst.writestr(info, manifest); seen.add("manifest")
        elif item.filename == "classes.dex":
            with open(dex, "rb") as f:
                dst.writestr(info, f.read())
            seen.add("dex")
        else:
            dst.writestr(info, src.read(item.filename))
    print("replaced:", sorted(seen))
PY

echo "=== zipalign"
"$BT/zipalign" -p -f 4 "$WORK/merged.apk" "$OUT_DIR/port17-launcher-unsigned.apk"

echo "=== apksigner"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$PORT17_KS_PASS" --key-pass "pass:$PORT17_KS_PASS" \
  --ks-key-alias "$KS_ALIAS" --out "$OUT_DIR/port17-launcher.apk" "$OUT_DIR/port17-launcher-unsigned.apk"
"$BT/apksigner" verify --print-certs "$OUT_DIR/port17-launcher.apk" | head -3

ls -la "$OUT_DIR/port17-launcher.apk"
