#!/usr/bin/env bash
# CRONCH Labs / crabcakes97 — source-only development QA, not production.
# SPDX-License-Identifier: GPL-3.0-or-later
set -euo pipefail
cd "$(dirname "$0")/../.."
test "$#" -eq 1 || { echo "Usage: ANDROID_JAR=… BUILD_TOOLS=… JAVA_HOME=… $0 <output-directory>"; exit 1; }
: "${ANDROID_JAR:?}" "${BUILD_TOOLS:?}" "${JAVA_HOME:?}"
export PATH="$JAVA_HOME/bin:$PATH"
out="$(realpath -m "$1")"; mkdir -p "$out"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/classes" "$work/dex"
if [ -x "$JAVA_HOME/bin/javac" ]; then compiler=("$JAVA_HOME/bin/javac" --release 8); else compiler=("$JAVA_HOME/bin/java" -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8); fi
if [ -x "$JAVA_HOME/bin/jar" ]; then jar_command=("$JAVA_HOME/bin/jar"); else jar_command=("$JAVA_HOME/bin/java" -m jdk.jartool/sun.tools.jar.Main); fi
"${compiler[@]}" -classpath "$ANDROID_JAR" -d "$work/classes" \
    app/src/main/java/projekt/substratum/modernoms/*.java \
    app/src/main/java/projekt/substratum/activities/modernoms/OmsDiagnosticsActivity.java
"${jar_command[@]}" cf "$work/classes.jar" -C "$work/classes" .
"$BUILD_TOOLS/d8" --release --min-api 31 --lib "$ANDROID_JAR" --output "$work/dex" "$work/classes.jar"
"$BUILD_TOOLS/aapt2" compile --dir qa/modernoms/res -o "$work/res.zip"
"$BUILD_TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest qa/modernoms/AndroidManifest.xml -o "$work/unsigned.apk" "$work/res.zip"
(cd "$work/dex"; zip -q -0 "$work/unsigned.apk" classes.dex)
"$BUILD_TOOLS/zipalign" -p -f 4 "$work/unsigned.apk" "$work/aligned.apk"
# Ephemeral QA certificate, separate diagnostic package. Never production.
export QA_FIXTURE_PASS="$(python3 -c 'import secrets; print(secrets.token_urlsafe(32))')"
keytool -genkeypair -alias oms-qa -keyalg RSA -keysize 2048 -validity 365 -storetype PKCS12 \
    -keystore "$work/qa.p12" -storepass:env QA_FIXTURE_PASS -keypass:env QA_FIXTURE_PASS \
    -dname 'CN=CRONCH Labs Modern OMS QA only' >/dev/null 2>&1
apk="$out/CRONCH-Substratum-Modern-OMS-stage5-QA.apk"
"$BUILD_TOOLS/apksigner" sign --ks "$work/qa.p12" --ks-key-alias oms-qa \
    --ks-pass env:QA_FIXTURE_PASS --key-pass env:QA_FIXTURE_PASS --out "$apk" "$work/aligned.apk"
rm -f "$apk.idsig"
unset QA_FIXTURE_PASS
"$BUILD_TOOLS/apksigner" verify --verbose --print-certs "$apk" > "$out/apk-signing.txt"
"$BUILD_TOOLS/zipalign" -c -p 4 "$apk"
"$BUILD_TOOLS/aapt2" dump badging "$apk" > "$out/apk-badging.txt"
"$BUILD_TOOLS/aapt2" dump permissions "$apk" > "$out/apk-permissions.txt"
grep -F "package: name='org.cronch.substratum.modernoms.qa.stage5'" "$out/apk-badging.txt"
grep -E "^(sdkVersion|minSdkVersion):'31'" "$out/apk-badging.txt"
grep -F "targetSdkVersion:'35'" "$out/apk-badging.txt"
if grep -q 'uses-permission' "$out/apk-permissions.txt"; then echo "Unexpected permissions"; exit 1; fi
(cd "$out"; sha256sum "$(basename "$apk")" > SHA256SUMS.txt)
echo "PASS: QA-only signed and aligned Android application, separate package, zero manifest permissions."
