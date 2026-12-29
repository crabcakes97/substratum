from pathlib import Path
import xml.etree.ElementTree as ET
root=Path('app/src/main')
t=(root/'java/projekt/substratum/activities/modernoms/ModernThemeActivity.java').read_text()
a=t[t.index('private void requestPublisherAuthorization'):t.index('private String displayOption')]
for x in ('setPackage(theme)','handler.activityInfo.exported','theme.equals(handler.activityInfo.packageName)','THEME_CALLER,getPackageName()', 'THEME_CERTIFIED,false','startActivityForResult(request,LEGACY_AUTH_REQUEST)','resultCode==requestedPublisherSignature','current.lastUpdateTime==requestedPublisherUpdate','THEME_PID','THEME_PIRACY_CHECK','getLaunchIntentForPackage(pkg)'):
    assert x in a,x
for x in ('GET_KEYS','RECEIVE_KEYS','getByteArrayExtra','getExtras()','sendBroadcast'):
    assert x not in a,x
assert 'eligibleTargets.remove(target)' in t and 'ThemeCompilerActions.compileVariantBatch' in t
ns='{http://schemas.android.com/apk/res/android}'
page=ET.parse(root/'res/layout/foundry_target_page.xml')
for key in ('foundry_authorize_theme','foundry_open_legacy_engine'):
    e=next(e for e in page.iter() if e.get(ns+'id')=='@+id/'+key)
    assert e.get(ns+'minHeight')=='48dp'
print('PASS genuine publisher launcher, actual caller identity, exact result checks, original engine handoff, no credential read or native-policy changes')
