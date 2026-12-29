#!/usr/bin/env bash
# Source-only reproducible QA build; physical Android execution is not claimed.
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${JAVA_HOME:?}" "${ANDROID_HOME:?}"
bt="$ANDROID_HOME/build-tools/35.0.0"
test -x "$bt/aapt2"; test -f "$ANDROID_HOME/platforms/android-35/android.jar"
patchelf --version | grep -Fx 'patchelf 0.18.0'
w=$(mktemp -d); trap 'rm -rf "$w"' EXIT
cp qa/modernoms/aapt2-package-lock.json "$w/exact-lock.json"
python3 qa/modernoms/bundle-android-aapt2.py "$w/native" "$(command -v patchelf)"
python3 - "$w/exact-lock.json" <<'PY'
import json,pathlib,sys
old=json.loads(pathlib.Path(sys.argv[1]).read_text());new=json.loads(pathlib.Path('qa/modernoms/aapt2-package-lock.json').read_text())
key=lambda j:{r['file']:r for r in j['repacked_elf']}
assert old['source_packages']==new['source_packages'] and key(old)==key(new)
assert len(key(new))==54
print('PASS exact locked 54 native ELF hashes, dependency closure, and source-package provenance')
PY
cp "$w/exact-lock.json" qa/modernoms/aapt2-package-lock.json
# Extract only the three known demonstration APKs, from an already-public,
# SHA-256-pinned 1027 QA APK. Never introduce a changed fixture identity.
curl --fail --silent --show-error --location --retry 2 --max-time 180 'https://github.com/crabcakes97/substratum/releases/download/overlay-foundry-1027-qa/Overlay-Foundry-1027-QA-arm64.apk' -o "$w/1027.apk"
printf '%s  %s\n' 970a1213c8266b2a86af31d6091ce483834c86586b57add33f41d493b2b34df3 "$w/1027.apk" |sha256sum -c
python3 - "$w/1027.apk" <<'PY'
import hashlib,pathlib,sys,zipfile
p=pathlib.Path('app/src/main/assets/cronch_fixture');p.mkdir(parents=True,exist_ok=True)
expected={'CRONCH-Color-Preview.apk':'f30ff0dc65c246659aad8556a2bfe6c9d65d1cae98e4f91d3e456db142ed3bfa','CRONCH-Purple-Theme.apk':'2e0c0ceac3d21f0b8ee626f8d5593330464466369ede26e956e954fb8e6bb8b9','CRONCH-Purple-Overlay.apk':'30072ec54343f9649cb4b4634da1ba2134d3513ca73dd11d71d1816e2a3f7d75'}
with zipfile.ZipFile(sys.argv[1]) as z:
 for name,sha in expected.items():
  d=z.read('assets/cronch_fixture/'+name);assert hashlib.sha256(d).hexdigest()==sha,name;(p/name).write_bytes(d)
print('PASS exact previously public signed fixture bytes')
PY
for f in app/src/main/assets/cronch_fixture/*.apk; do
 "$bt/apksigner" verify --verbose --print-certs "$f" > "$w/fixture.txt"
 grep -q 'Signer #1 certificate SHA-256 digest: e533a812fc04fa37eeeda7d2161462134f031b80287fc5a95b5044bf30e3b37e' "$w/fixture.txt"
done
python3 tests/modernoms/check_startup_theme.py
python3 tests/modernoms/check_foundry_batch.py
python3 tests/modernoms/check_manager_1032.py
python3 tests/modernoms/check_foundry_1033.py
python3 tests/modernoms/check_foundry_1034.py
python3 tests/modernoms/check_foundry_1035.py
bash tests/modernoms/run_legacy_variants.sh
python3 tests/modernoms/check_theme_catalog_1037.py
python3 tests/modernoms/check_legacy_authorization_1038.py
python3 tests/modernoms/check_culr_backend_1039.py
FOUNDRY_EXPECTED_VERSION=1039 FOUNDRY_EXPECTED_STAGE=21 bash tests/modernoms/run_foundry_1028.sh
# Native manager command grammar and dump verification regression
mkdir -p "$w/native-tests"
"$JAVA_HOME/bin/javac" --release 8 -d "$w/native-tests" app/src/main/java/projekt/substratum/modernoms/*.java tests/modernoms/NativeOverlayPolicyTest1031.java tests/modernoms/NativeManagerSelectionTest1032.java tests/modernoms/NativeOverlayDiagnosticTest1033.java tests/modernoms/CronchTonalPaletteTest1033.java tests/modernoms/FoundryAppearanceRolesTest1034.java tests/modernoms/OverlayDisplayLabelTest1034.java tests/modernoms/SystemPaletteTransactionTest1035.java tests/modernoms/FoundryNavigationPlanTest1035.java tests/modernoms/Foundry1036Test.java
"$JAVA_HOME/bin/java" -cp "$w/native-tests" projekt.substratum.modernoms.NativeOverlayPolicyTest1031
"$JAVA_HOME/bin/java" -cp "$w/native-tests" projekt.substratum.modernoms.NativeManagerSelectionTest1032
"$JAVA_HOME/bin/java" -cp "$w/native-tests" projekt.substratum.modernoms.NativeOverlayDiagnosticTest1033
"$JAVA_HOME/bin/java" -cp "$w/native-tests" projekt.substratum.modernoms.CronchTonalPaletteTest1033
"$JAVA_HOME/bin/java" -cp "$w/native-tests" projekt.substratum.modernoms.FoundryAppearanceRolesTest1034
"$JAVA_HOME/bin/java" -cp "$w/native-tests" projekt.substratum.modernoms.OverlayDisplayLabelTest1034
"$JAVA_HOME/bin/java" -cp "$w/native-tests" projekt.substratum.modernoms.SystemPaletteTransactionTest1035
"$JAVA_HOME/bin/java" -cp "$w/native-tests" projekt.substratum.modernoms.FoundryNavigationPlanTest1035
"$JAVA_HOME/bin/java" -cp "$w/native-tests" projekt.substratum.modernoms.Foundry1036Test
# Independent migration safety host test.
mkdir "$w/test"
"$JAVA_HOME/bin/javac" --release 8 -d "$w/test" app/src/main/java/projekt/substratum/modernoms/OmsInventory.java app/src/main/java/projekt/substratum/modernoms/LegacyMigrationPolicy.java tests/modernoms/LegacyMigrationPolicyTest.java
"$JAVA_HOME/bin/java" -cp "$w/test" projekt.substratum.modernoms.LegacyMigrationPolicyTest
./gradlew --no-daemon :app:assembleDebug
in=app/build/outputs/apk/debug/app-debug.apk
test -f "$in"
python3 tests/modernoms/check_startup_theme.py "$in"
# Compare every packaged native ELF and exact fixture byte to known inputs.
python3 - "$in" <<'PY'
import json,hashlib,pathlib,zipfile,sys
root=pathlib.Path('app/src/main');l=json.loads(pathlib.Path('qa/modernoms/aapt2-package-lock.json').read_text())
with zipfile.ZipFile(sys.argv[1]) as z:
 expected={r['file']:r['sha256'] for r in l['repacked_elf']};native={n.removeprefix('lib/arm64-v8a/'):hashlib.sha256(z.read(n)).hexdigest() for n in z.namelist() if n.startswith('lib/arm64-v8a/') and n.endswith('.so')};assert native==expected
 for f in (root/'assets/cronch_fixture').glob('*.apk'): assert z.read('assets/cronch_fixture/'+f.name)==f.read_bytes(),f
print('PASS packaged 54 exact native ELF and three fixture APKs')
PY
# New disposable CI QA signing identity. No private signing data is retained.
export FOUNDRY_EPHEMERAL_PASS
FOUNDRY_EPHEMERAL_PASS=$(openssl rand -hex 32)
"$JAVA_HOME/bin/keytool" -genkeypair -keystore "$w/qa.p12" -storetype PKCS12 -alias qa -keyalg RSA -keysize 3072 -validity 3650 -dname 'CN=Overlay Foundry 1039 disposable QA' -storepass:env FOUNDRY_EPHEMERAL_PASS -keypass:env FOUNDRY_EPHEMERAL_PASS >/dev/null 2>&1
"$bt/zipalign" -p -f 4 "$in" "$w/aligned.apk"
mkdir -p foundry-verified
out=foundry-verified/Overlay-Foundry-1039-QA-arm64.apk
"$bt/apksigner" sign --ks "$w/qa.p12" --ks-key-alias qa --ks-pass env:FOUNDRY_EPHEMERAL_PASS --key-pass env:FOUNDRY_EPHEMERAL_PASS --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled false --out "$out" "$w/aligned.apk"
unset FOUNDRY_EPHEMERAL_PASS
"$bt/apksigner" verify --verbose --print-certs "$out" | tee foundry-verified/signature.txt
grep -Fq 'Verified using v2 scheme (APK Signature Scheme v2): true' foundry-verified/signature.txt
"$bt/zipalign" -c -p 4 "$out"
"$bt/aapt2" dump badging "$out" | tee foundry-verified/badging.txt
grep -q "package: name='projekt.substratum.cronchqa.stage21' versionCode='1039'" foundry-verified/badging.txt
# Signing cannot change resources; confirm actual final artifact too.
python3 tests/modernoms/check_startup_theme.py "$out"
(cd foundry-verified && sha256sum Overlay-Foundry-1039-QA-arm64.apk > SHA256SUMS)
git rev-parse HEAD > foundry-verified/source-commit.txt
printf '%s\n' 'Signed with new disposable QA certificate; cannot update prior differently signed QA build. Host/linked APK checks only; physical launch remains unverified.' > foundry-verified/QA-NOTES.txt
