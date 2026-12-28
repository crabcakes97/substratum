#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
w=$(mktemp -d); trap 'rm -rf "$w"' EXIT
if command -v javac >/dev/null; then compiler=(javac --release 8)
else compiler=(java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8); fi
"${compiler[@]}" -d "$w" app/src/main/java/projekt/substratum/modernoms/{PublicScalarCompiler,LegacyThemeVariants}.java tests/modernoms/LegacyThemeVariantsTest1035.java
java -cp "$w" projekt.substratum.modernoms.LegacyThemeVariantsTest1035
python3 - <<'PY'
from pathlib import Path
m=Path('app/src/main/java/projekt/substratum/activities/modernoms')
theme=(m/'ModernThemeActivity.java').read_text(); action=(m/'ThemeCompilerActions.java').read_text(); compiler=(m/'DeviceThemeCompiler.java').read_text()
assert 'LegacyThemeVariants.baseOptions(legacyAssets)' in theme and 'LegacyThemeVariants.targetOptions(legacyAssets,target)' in theme
assert 'ThemeCompilerActions.compileVariantBatch(this,theme,requested' in theme
assert 'eligibleTargets.contains(target)' in theme and 'DeviceThemeCompiler.targetLimitation(this,target)' in theme
assert 'LegacyThemeVariants.Selection exact=fixture?LegacyThemeVariants.Selection.defaults():selectedLegacy(target)' in theme
assert 'Collections.unmodifiableMap(new LinkedHashMap<>(requested))' in action and 'target,request.variants)' in action
assert 'FoundryRootTransaction.compileAndInstall(app,theme,target,input,apply,progress)' in action
assert 'ordinaryTarget(c,target);\n        return LegacyThemeVariants.assemble' in compiler
assert 'FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP' in compiler and 'a.splitSourceDirs==null||a.splitSourceDirs.length==0' in compiler
assert 'PublicScalarCompiler.render(policy,values)' in compiler
print('PASS live UI/confirmation/immutable choice/unchanged target-policy compiler wiring')
PY
