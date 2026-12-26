#!/bin/bash
# 本机重打带原生启动器（LauncherActivity）的 APK（只换 classes.dex，manifest 不变）。
# 工具：JDK17 在 /root/jdk17（apt 解包）、r8/d8 在 /tmp/r8.jar、apksigner 在 /tmp/btools（apt 解包）。
# 用法: bash build-Launcher.sh   → /tmp/launcher-build/launcher-new.apk
# 背景：本机没有 Android SDK；2026-12-19 用 apt-get download 解包方式凑齐了 javac17 + r8 9.6.3 + apksigner 31。
#       内存很紧，java 必须加 -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -Xmx320m。
set -u
ROOT=/root/workspace/port17-next
J=/root/jdk17/usr/lib/jvm/java-17-openjdk-arm64
JAVA="$J/bin/java"; JAVAC="$J/bin/javac"; JAR="$J/bin/jar"
AJAR=/root/workspace/tools/android.jar
BASE=${BASE:-$ROOT/port17-launcher-workbench.apk}
SIGN=/root/workspace/port17-next/signing/port17-launcher.p12
# .NET 的 Android 加密后门：libSystem.Security.Cryptography.Native.Android.so 启动时要找 net/dot/android/crypto/*
# （DotnetProxyTrustManager），这些类在这个 dex 里，必须和 classes.jar 一起进 classes.dex，否则游戏一进就 abort。
DOTNET_DEX=/root/workspace/tools/dotnet-android-coreclr/runtimes/android-arm64/native/libSystem.Security.Cryptography.Native.Android.dex
PASS=$(cat /root/workspace/port17-next/signing/password.txt | tr -d '\n')
W=/tmp/launcher-build
export JAVA_TOOL_OPTIONS="-Xmx320m -XX:+UseSerialGC -XX:ActiveProcessorCount=1"

rm -rf "$W" && mkdir -p "$W/classes" "$W/dex"
echo "=== javac"
$JAVAC -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "$AJAR" -d "$W/classes" \
  "$ROOT"/port-src/host/java/com/local/waylith/port/*.java 2>&1 | grep -v "Picked up" | head -5
echo "=== jar"
$JAR cf "$W/classes.jar" -C "$W/classes" . 2>&1 | grep -v "Picked up"
echo "=== d8"
$JAVA -cp /tmp/r8.jar com.android.tools.r8.D8 --release --min-api 26 --lib "$AJAR" \
  --output "$W/dex" "$W/classes.jar" "$DOTNET_DEX" 2>&1 | grep -v "Picked up" | head -5
ls -la "$W/dex/classes.dex"
echo "=== merge (aligned: resources.arsc 4-byte / .so 4096, ZIP extra 0xD935)"
python3 /root/workspace/port17-next/build-test/align-apk.py "$BASE" "$W/dex/classes.dex" "$W/merged.apk"
echo "=== sign"
$JAVA -cp /tmp/btools/usr/share/java/apksigner.jar:/tmp/btools/usr/share/java/apksig.jar \
  com.android.apksigner.ApkSignerTool sign --ks "$SIGN" --ks-pass "pass:$PASS" --key-pass "pass:$PASS" \
  --ks-key-alias port17 --out "$W/launcher-new.apk" "$W/merged.apk" 2>&1 | grep -v "Picked up"
ls -la "$W/launcher-new.apk"
echo "=== verify"
$JAVA -cp /tmp/btools/usr/share/java/apksigner.jar:/tmp/btools/usr/share/java/apksig.jar \
  com.android.apksigner.ApkSignerTool verify --print-certs "$W/launcher-new.apk" 2>&1 | grep -v "Picked up" | head -3
