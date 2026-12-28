#!/usr/bin/env bash
# System-side QA: actual SDK AAPT2 compiles mapped colors, but does not claim Android execution.
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${ANDROID_HOME:?set ANDROID_HOME}" "${JAVA_HOME:?set JAVA_HOME}"
bt="$ANDROID_HOME/build-tools/35.0.0"
w=$(mktemp -d); trap 'rm -rf "$w"' EXIT
"$JAVA_HOME/bin/javac" --release 8 -d "$w" app/src/main/java/projekt/substratum/modernoms/PublicScalarCompiler.java app/src/main/java/projekt/substratum/modernoms/GeneratedOverlayPolicy.java tests/modernoms/PublicScalarCompilerTest.java tests/modernoms/GeneratedOverlayPolicyTest.java app/src/main/java/projekt/substratum/modernoms/FoundryManifestPolicy.java app/src/main/java/projekt/substratum/modernoms/FoundryInstallPlan.java tests/modernoms/FoundryTransactionPolicy1028Test.java
"$JAVA_HOME/bin/java" -cp "$w" projekt.substratum.modernoms.PublicScalarCompilerTest "$w/colors"
"$JAVA_HOME/bin/java" -cp "$w" projekt.substratum.modernoms.GeneratedOverlayPolicyTest
export QA_COLOR_PASS
QA_COLOR_PASS=$(openssl rand -hex 32)
"$JAVA_HOME/bin/keytool" -genkeypair -alias qa -keystore "$w/qa.p12" -storetype PKCS12 -keyalg RSA -keysize 2048 -validity 1 -dname "CN=Host color QA" -storepass:env QA_COLOR_PASS -keypass:env QA_COLOR_PASS >/dev/null 2>&1
for d in "$w/colors"/*; do
    color="${d##*/}"
    printf '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="org.cronch.foundry1028.o94a9f9db0bc54ec4294aa2c8"><uses-sdk android:minSdkVersion="31" android:targetSdkVersion="35"/><overlay android:targetPackage="org.cronch.fixtures.colorpreview" android:targetName="CronchPublic" android:category="org.cronch.generated.public_resources" android:isStatic="false" android:resourcesMap="@xml/overlays"/><application android:hasCode="false" android:allowBackup="false"><meta-data android:name="foundry_qa" android:value="true"/></application></manifest>' >"$d/AndroidManifest.xml"
    "$bt/aapt2" compile --dir "$d/res" -o "$d/compiled.zip"
    "$bt/aapt2" link -I "$ANDROID_HOME/platforms/android-35/android.jar" -I "$PWD/app/src/main/assets/cronch_fixture/CRONCH-Color-Preview.apk" --manifest "$d/AndroidManifest.xml" --no-resource-removal --no-resource-deduping -o "$d/out.apk" "$d/compiled.zip"
    "$bt/aapt2" dump xmltree "$d/out.apk" --file AndroidManifest.xml > "$d/manifest.txt"
    "$JAVA_HOME/bin/java" -cp "$w" projekt.substratum.modernoms.FoundryTransactionPolicy1028Test "$d/manifest.txt"
    "$bt/aapt2" dump resources "$d/out.apk" | grep -i "#ff$color"
    "$bt/zipalign" -p -f 4 "$d/out.apk" "$d/aligned.apk"
    "$bt/apksigner" sign --ks "$w/qa.p12" --ks-key-alias qa --ks-pass env:QA_COLOR_PASS --key-pass env:QA_COLOR_PASS --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled false --out "$d/signed.apk" "$d/aligned.apk"
    "$bt/apksigner" verify --verbose "$d/signed.apk" | grep 'Verified using v2.*true'
    "$bt/zipalign" -c -p 4 "$d/signed.apk"
done
unset QA_COLOR_PASS
python tests/modernoms/check_foundry_stage11.py
bash tests/modernoms/run.sh
echo "PASS five exact mapped color APKs host linked, signed, aligned and verified. Physical phone test still pending."
