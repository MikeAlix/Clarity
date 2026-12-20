#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TOOLING="$ROOT/.tooling"
CACHE="$TOOLING/cache"
mkdir -p "$CACHE"

# JDK 17 (Temurin)
if [ ! -x "$TOOLING/jdk/bin/java" ]; then
  echo "[download] JDK 17"
  curl -fL --retry 3 -o "$CACHE/jdk17.tar.gz" "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"
  echo "[extract] JDK"
  rm -rf "$TOOLING/jdk" "$TOOLING/jdk.tmp"
  mkdir -p "$TOOLING/jdk.tmp"
  tar -xzf "$CACHE/jdk17.tar.gz" -C "$TOOLING/jdk.tmp"
  inner="$(find "$TOOLING/jdk.tmp" -mindepth 1 -maxdepth 1 -type d | head -1)"
  mv "$inner" "$TOOLING/jdk"
  rm -rf "$TOOLING/jdk.tmp"
fi
export JAVA_HOME="$TOOLING/jdk"
export PATH="$JAVA_HOME/bin:$PATH"
echo "[ok] JDK: $("$JAVA_HOME/bin/java" -version 2>&1 | head -1)"

# Android command line tools
SDK="$TOOLING/android-sdk"
if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "[download] Android cmdline-tools"
  curl -fL --retry 3 -o "$CACHE/cmdline-tools.zip" "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
  echo "[extract] cmdline-tools"
  rm -rf "$SDK/cmdline-tools" "$TOOLING/cmd.tmp"
  mkdir -p "$TOOLING/cmd.tmp" "$SDK/cmdline-tools"
  unzip -q "$CACHE/cmdline-tools.zip" -d "$TOOLING/cmd.tmp"
  mv "$TOOLING/cmd.tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
  rm -rf "$TOOLING/cmd.tmp"
fi
export ANDROID_HOME="$SDK"
export ANDROID_SDK_ROOT="$SDK"
SDKMANAGER="$SDK/cmdline-tools/latest/bin/sdkmanager"
if [ ! -f "$SDK/platforms/android-35/android.jar" ] || [ ! -x "$SDK/build-tools/35.0.0/aapt2" ]; then
  echo "[sdk] accepting licenses"
  (yes || true) | "$SDKMANAGER" --sdk_root="$SDK" --licenses >/dev/null 2>&1 || true
  echo "[sdk] installing platform 35 and build-tools 35.0.0"
  "$SDKMANAGER" --sdk_root="$SDK" "platforms;android-35" "build-tools;35.0.0" "platform-tools"
fi
echo "[ok] Android SDK ready"
echo "TOOLCHAIN_READY"
