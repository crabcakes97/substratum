import pathlib,hashlib,xml.etree.ElementTree as E
root=pathlib.Path(__file__).resolve().parents[2]
base=root/'app/src/main/java/projekt/substratum'
manager=(base/'activities/modernoms/ModernOmsFragment.java').read_text()
theme=(base/'activities/modernoms/ModernThemeActivity.java').read_text()
installer=(base/'activities/modernoms/FixtureActions.java').read_text()
manifest=(root/'qa/modernoms/FullAppManifest.xml').read_text()
checks={
'root connection visible':'R.id.toggle_zone).setVisibility(View.VISIBLE)' in manager,
'root connection routes to root scan':'R.id.toggle_zone).setOnClickListener(v->scan(true))' in manager,
'old manager sheet hidden':'sheet.getParent()).setVisibility(View.GONE)' in manager,
'old theme sheet hidden':'sheet.getParent()).setVisibility(View.GONE)' in theme,
'root request queue':'pendingRoot=true' in manager and 'pendingRoot=false' in manager,
'fixture theme action':'FixtureActions.themeDialog(this)' in theme,
'fixture install shares cache file only':'FileProvider.getUriForFile' in installer and 'FLAG_GRANT_READ_URI_PERMISSION' in installer,
'fileprovider nonexported':'android:exported="false" android:grantUriPermissions="true"' in manifest,
'named profile save':'getSharedPreferences("cronch_profiles",0)' in manager and 'populateProfiles(name)' in manager,
'exact fixture restore':'Restore CRONCH fixture' in manager and 'FixtureActions.changeDialog' in manager,
'fixture signer check':'CERT.equals(hex' in installer and 'ready(host)' in installer,
}
for p in (root/'app/src/main/assets/cronch_fixture').glob('*.apk'):
 checks['embedded digest '+p.name]=hashlib.sha256(p.read_bytes()).hexdigest() in installer
for key,passed in checks.items():
 assert passed,key
 print('PASS',key)
print(len(checks),'source integration guards passed; not a device UI test')
