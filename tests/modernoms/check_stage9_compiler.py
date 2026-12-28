import pathlib,json,hashlib,subprocess,re
root=pathlib.Path(__file__).resolve().parents[2]
base=root/'app/src/main/java/projekt/substratum'
main=(base/'MainActivity.java').read_text()
manager=(base/'activities/modernoms/ModernOmsFragment.java').read_text()
theme=(base/'activities/modernoms/ModernThemeActivity.java').read_text()
compiler=(base/'activities/modernoms/DeviceThemeCompiler.java').read_text()
actions=(base/'activities/modernoms/ThemeCompilerActions.java').read_text()
probe=(base/'modernoms/OmsReadOnlyProbe.java').read_text()
policy=(base/'modernoms/GeneratedOverlayPolicy.java').read_text()
manifest=(root/'qa/modernoms/FullAppManifest.xml').read_text()
checks={
'automatic foreground root': 'ModernOmsFragment.ensureRoot(this)' in main and 'lastCheckStart=now' in manager and 'public void onResume(){super.onResume();if(isAdded())ensureRoot' in manager,
 'bounded automatic root retry': 'automaticRetryBudget=1' in manager and 'automaticRetryBudget--' in manager and 'ROOT_RECHECK_MS' in manager,
'root status before OMS list': 'RootObserver' in probe and 'observer.checked(root,rootStatus)' in probe and 'Root verified • loading overlays' in manager,
'no unprivileged swipe refresh': 'setOnRefreshListener(()->scan(true))' in manager,
'normal grant verification': 'Process.myUid()/100000,true' in manager and 'uidWasRoot(id.code,id.out)' in probe,
'original theme overlay card': 'R.layout.tab_overlays_item' in theme and 'R.layout.tab_overlays' in theme,
'actual local native AAPT2': 'libcronch_aapt2.so' in compiler and 'exec(c,"compile"' in compiler and 'exec(c,"link"' in compiler,
'public policy derived from actual installed APK': 'exec(c,"dump","overlayable",application.sourceDir)' in compiler and 'PublicScalarCompiler.render(policy,values)' in compiler,
'AndroidKeyStore generated signing': 'AndroidKeyStore' in compiler and 'new ApkSigner.Builder' in compiler,
'normal installer confirmation': 'Intent.ACTION_VIEW' in actions and 'FLAG_GRANT_READ_URI_PERMISSION' in actions,
'private registry and actual installed signer': 'getSharedPreferences("cronch_generated",0)' in compiler and 'record[2].equals(signer(p))' in compiler,
'platform target exclusion': 'FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP' in compiler and 'entry.protectedTarget()' in probe,
'native exact package target user mutability category verification': all(field in policy for field in ['mPackageName','mTargetPackageName','mUserId','mIsMutable','mCategory','mIsFabricated']) and 'GeneratedOverlayPolicy.check' in probe,
'direct targeted native inventory, no help parser gate': 'targetedList(user,target)' in probe and 'uidWasRoot(identity.code,identity.out)' in probe and 'caps.canManageOwned()' not in probe.split('public static String setGenerated',1)[1],
'verified mutation and rollback': 'findTargeted(targetedList(user,target),pkg,target,user)' in probe and 'prior state confirmed' in probe,
'five exact colors':all(c in actions for c in ['#C59BFF','#4C9DFF','#FF77B7','#42C878','#FFC04C']),
'original fixture preserved':all(hashlib.sha256(p.read_bytes()).hexdigest() in (base/'activities/modernoms/FixtureActions.java').read_text() for p in (root/'app/src/main/assets/cronch_fixture').glob('*.apk')),
'fileprovider nonexported':'android:exported="false" android:grantUriPermissions="true"' in manifest,
}
for k,v in checks.items():assert v,k; print("PASS",k)
lock=json.loads((root/'qa/modernoms/aapt2-package-lock.json').read_text())
lib=root/'app/src/main/jniLibs/arm64-v8a'; names={i['file'] for i in lock['repacked_elf']}; system={'libc.so','libm.so','libdl.so','liblog.so','libandroid.so','libz.so','libstdc++.so'}
for row in lock['repacked_elf']:
 p=lib/row['file'];assert hashlib.sha256(p.read_bytes()).hexdigest()==row['sha256'],p
 assert set(row['dependencies'])<=names|system,p
 data=subprocess.check_output(['readelf','-h',p],text=True)
 assert 'AArch64' in data,p
print("PASS",len(lock['repacked_elf']),"locked Android AArch64 compiler dependency files")
print("Source and ELF checks only. Phone execution still needs validation.")
