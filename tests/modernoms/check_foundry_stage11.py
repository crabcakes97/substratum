#!/usr/bin/env python3
"""Source and packaged-input checks; these do NOT execute Android root commands."""
import pathlib,json,hashlib,subprocess,xml.etree.ElementTree as ET,re,os
root=pathlib.Path(__file__).resolve().parents[2]; b=root/'app/src/main/java/projekt/substratum'
read=lambda p:(b/p).read_text()
theme=read('activities/modernoms/ModernThemeActivity.java');mgr=read('activities/modernoms/ModernOmsFragment.java');settings=read('activities/modernoms/ModernSettingsFragment.java')
compiler=read('activities/modernoms/DeviceThemeCompiler.java');actions=read('activities/modernoms/ThemeCompilerActions.java');txn=read('activities/modernoms/FoundryRootTransaction.java')
probe=read('modernoms/OmsReadOnlyProbe.java');plan=read('modernoms/FoundryInstallPlan.java');main=read('MainActivity.java')
manifest=(root/'qa/modernoms/FullAppManifest.xml').read_text();gradle=(root/'app/build.gradle.kts').read_text()
catalog=read('fragments/ThemeFragment.java');adapter=read('adapters/fragments/themes/ThemeAdapter.java')
checks={
'five real controlled presets and passed selection':all(n in catalog for n in ['CRONCH Purple','CRONCH Blue','CRONCH Rose','CRONCH Green','CRONCH Amber']) and 'fixture_color_index' in adapter and 'fixture_color_index' in theme,
'Material You reads only published palette': '@android:color/system_accent1' in (root/'app/src/main/res/values-v31/foundry_palette.xml').read_text() and 'Theme.Material3.DayNight.NoActionBar' in (root/'app/src/main/res/values/styles.xml').read_text(),
'dedicated bounded header and insets':next(e for e in ET.parse(root/'app/src/main/res/layout/foundry_theme_detail.xml').iter() if e.get('{http://schemas.android.com/apk/res/android}id')=='@+id/collapsing_toolbar_tabbed_layout').get('{http://schemas.android.com/apk/res/android}layout_height')==('140dp' if int(os.environ.get('FOUNDRY_EXPECTED_VERSION','1030'))>=1037 else '170dp') and 'WindowInsets.Type.systemBars()' in theme and 'WindowInsets.Type.displayCutout()' in theme,
'five real art vectors':all((root/'app/src/main/res/drawable'/('foundry_palette_'+n+'.xml')).exists() for n in ['purple','blue','rose','green','amber']),

'original Theme and Manager circular sheets':'MaterialSheetFab<' in theme and 'showSheet()' in theme and 'MaterialSheetFab<' in mgr and 'showSheet()' in mgr,
'original targets and selected checkbox/card':'R.layout.foundry_target_card' in theme and 'R.id.checkBox' in theme and 'R.id.optionsSpinner' in theme,
'original direct compile, install, enable and disable actions':all(x in theme for x in ['R.id.compile_enable_selected','R.id.compile_update_selected','R.id.enable_selected','R.id.disable_selected']),
'no manual APK installation from generated action':'FoundryRootTransaction.compileAndInstall' in actions and 'Intent.ACTION_VIEW' not in actions,
'explicit compile/apply confirmation':'setPositiveButton(label' in actions and 'Compile & apply' in actions,
'bounds PackageManager stream to exact generated id/user/size':'--pkg "+pkg' in plan and ' -S "+size' in plan and ' --user "+user' in plan,
'Android 16 stdin install uses size and no positional dash':' -S \"+size;' in plan and '+size+\" -\"' not in plan,
'no install bypass options':all(x not in plan for x in [' -g ',' -d ',' -t ','--force','--disable-verification']),
'verify exact archive before streaming':'verifyArchive(c,a)' in txn and 'compiled.apkSha.equals(digest(compiled.apk))' in compiler and 'APK v2 signature verification failed' in compiler,
'verify native target/group and resource-only APK':'FoundryManifestPolicy.verify' in compiler and 'empty(info.requestedPermissions)' in compiler and 'FLAG_HAS_CODE' in compiler,
'private journal after actual install':'installedMatches(c,a)' in compiler and 'registry(c).edit().putString(a.id' in compiler,
'local signer retained, no key exported':'AndroidKeyStore' in compiler and 'privateKey.getEncoded' not in compiler and 'getPrivateKey().getEncoded' not in compiler,
'rollback prior values at higher version':'DeviceThemeCompiler.compile(c,previous.theme,previous.target,previous.values)' in txn and 'oldVersion+1' in compiler,
'rollback only exact new generated APK':'installedMatches(c,attempted)' in txn and 'FoundryInstallPlan.uninstallNew(user,attempted.id)' in txn,
'older fixture and stage9 preserved':'Older test overlay enabled' in theme and 'org.cronch.generated.o' in probe and 'conflict' in txn,
'foreground root retained':'ModernOmsFragment.ensureRoot(this)' in main and 'automaticRetryBudget=1' in mgr,
'settings summary dynamic and original sheet':'getString(R.string.app_theme_text,getString(label))' in settings and 'getString(R.string.grid_size_text,' in settings and 'R.layout.app_theme_sheet_dialog' in settings,
'separate QA identity and new original icon':('stage'+os.environ.get('FOUNDRY_EXPECTED_STAGE','12')) in gradle and ('versionCode = '+os.environ.get('FOUNDRY_EXPECTED_VERSION','1030')) in gradle and '@mipmap/foundry_launcher' in manifest and 'Overlay Foundry' in manifest,
'no network permission':'android.permission.INTERNET' not in manifest,
}
for k,v in checks.items():assert v,k;print('PASS',k)
for layout, view in (("manager_fragment.xml", "no_themes_enabled"), ("priority_loader_fragment.xml", "no_themes_installed")):
    ns="{http://schemas.android.com/apk/res/android}"
    mascot=next(e for e in ET.parse(root/'app/src/main/res/layout'/layout).iter() if e.get(ns+'id')=='@+id/'+view)
    assert mascot.tag=='TextView' and mascot.get(ns+'text')=='🐔' and mascot.get(ns+'textSize')=='100sp',layout
    assert len([e for e in ET.parse(root/'app/src/main/res/layout'/layout).iter() if e.get(ns+'text')=='🐔'])==1,layout
    nodes=ET.parse(root/'app/src/main/res/layout'/layout)
    brand=next(e for e in nodes.iter() if e.get(ns+'id')=='@+id/foundry_empty_brand')
    title=next(e for e in nodes.iter() if e.get(ns+'id')=='@+id/no_themes_title')
    assert brand.get(ns+'text')=='CRONCH LABS' and float(brand.get(ns+'alpha'))<0.6,layout
    assert brand.get(ns+'layout_below')=='@+id/'+view and title.get(ns+'layout_below')=='@+id/foundry_empty_brand',layout
print('PASS single giant system chicken glyph and subtle CRONCH LABS wordmark in each prior drooling empty state')
for p in (root/'app/src/main/res/mipmap-anydpi-v26').glob('foundry_*.xml'):
 t=ET.parse(p).getroot();assert t.tag=='adaptive-icon' and {c.tag for c in t}=={'foreground','background','monochrome'}
for p in (root/'app/src/main/res/drawable').glob('foundry_launcher_*.xml'):assert ET.parse(p).getroot().tag=='vector'
print('PASS original adaptive/vector Foundry icon (round, adaptive, fallback, monochrome)')
lock=json.loads((root/'qa/modernoms/aapt2-package-lock.json').read_text())
lib=root/'app/src/main/jniLibs/arm64-v8a'
if lib.is_dir():
 for r in lock['repacked_elf']:
  p=lib/r['file'];assert hashlib.sha256(p.read_bytes()).hexdigest()==r['sha256'],p
 assert len(list(lib.glob('*.so')))==len(lock['repacked_elf'])
 print('PASS',len(lock['repacked_elf']),'exact native ELF hashes')
else:print('Native compiler binary input not present; run pinned preparation recipe')
fixtures=root/'app/src/main/assets/cronch_fixture'
if fixtures.exists():
 fixtureSrc=read('activities/modernoms/FixtureActions.java')
 for p in fixtures.glob('*.apk'):assert hashlib.sha256(p.read_bytes()).hexdigest() in fixtureSrc
 print('PASS private test APK pin hashes')
else:print('No optional packaged test APKs in source-only checkout')
