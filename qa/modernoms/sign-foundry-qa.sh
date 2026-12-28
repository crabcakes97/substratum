#!/usr/bin/env bash
# Local QA resigning recipe. Do not use set -x or echo credentials.
set -euo pipefail
: "${JAVA_HOME:?JAVA_HOME must be the verified host JDK}"
: "${ANDROID_HOME:?ANDROID_HOME must be the verified host Android SDK}"
: "${FOUNDRY_QA_KEYSTORE:?path to encrypted QA key store}"
: "${FOUNDRY_QA_PASSWORD_FILE:?path to private password file}"
if [ "$#" -ne 2 ]; then echo "Usage: sign-foundry-qa.sh input.apk output.apk" >&2; exit 2; fi
in="$1"; out="$2"
test -f "$in"; test ! -e "$out"
export PATH="$JAVA_HOME/bin:$PATH"
expected=b90541d179a5f9a4e3db858651c9ed2d755c8836382feb8ed8abd6f0c5e4466d
bt="$ANDROID_HOME/build-tools/35.0.0"
w=$(mktemp -d); trap 'rm -rf "$w"' EXIT
keytool -exportcert -alias foundry-qa -keystore "$FOUNDRY_QA_KEYSTORE" -storepass:file "$FOUNDRY_QA_PASSWORD_FILE" -file "$w/public.der" >/dev/null 2>&1
test "$(sha256sum "$w/public.der"|cut -d' ' -f1)" = "$expected"
"$bt/apksigner" sign --ks "$FOUNDRY_QA_KEYSTORE" --ks-key-alias foundry-qa --ks-pass "file:$FOUNDRY_QA_PASSWORD_FILE" --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled false --out "$out" "$in"
"$bt/apksigner" verify --verbose --print-certs "$out" > "$w/verify.txt"
grep -q "Signer #1 certificate SHA-256 digest: $expected" "$w/verify.txt"
grep -q 'Verified using v2 scheme (APK Signature Scheme v2): true' "$w/verify.txt"
"$bt/zipalign" -c -p 4 "$out"
sha256sum "$out"
echo "PASS stable QA signing certificate $expected"
