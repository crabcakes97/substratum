#!/usr/bin/env python3
"""Regression check for 1028 Android 16 BottomNavigationView inflation failure."""
from pathlib import Path
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[2]/'app/src/main/res'
styles=[]
for path in root.glob('values*/*.xml'):
    t=ET.parse(path).getroot()
    for style in t.findall('style'):
        if style.attrib.get('name')=='AppTheme': styles.append((path,style))
assert len(styles)==1, f'qualified AppTheme overrides: {[(str(p), s.attrib) for p,s in styles]}'
p,style=styles[0]
assert p.parent.name=='values'
assert style.attrib['parent']=='Theme.Material3.DayNight.NoActionBar'
items={i.attrib['name']:i.text for i in style.findall('item')}
assert items['colorPrimaryContainer']=='@color/foundry_primary_container'
assert items['colorOnPrimaryContainer']=='@color/foundry_on_container'
assert items['android:navigationBarDividerColor']=='@color/navigation_bar_divider'
all_styles={s.attrib['name']:s for s in ET.parse(p).getroot().findall('style')}
indicator=all_styles['FoundryNavigationIndicator']
assert {i.attrib['name']:i.text for i in indicator.findall('item')}['android:color']=='@color/foundry_primary_container'
assert {i.attrib['name']:i.text for i in indicator.findall('item')}['shapeAppearance']=='@style/FoundryNavigationIndicatorShape'
nav=next(ET.parse(root/'layout/main_activity.xml').getroot().iter('com.google.android.material.bottomnavigation.BottomNavigationView'))
assert nav.attrib['{http://schemas.android.com/apk/res-auto}itemActiveIndicatorStyle']=='@style/FoundryNavigationIndicator'
for qualifier in ('values','values-night','values-v31','values-night-v31'):
    values={c.attrib['name'] for c in ET.parse(root/qualifier/'foundry_palette.xml').getroot().findall('color')}
    assert {'foundry_primary_container','foundry_on_container'}<=values,qualifier
for p in root.glob('values*/*.xml'):
    for style in ET.parse(p).getroot().findall('style'):
        if style.attrib.get('name')=='AppTheme.InformationActivity':
            assert style.attrib.get('parent')=='AppTheme',p
print('PASS single Material3 AppTheme across all qualifier sets; explicit indicator color/shape, palette day/night and API31+, detail inherits AppTheme.')
import sys,os,subprocess,re
if len(sys.argv)==2:
    apk=sys.argv[1]
    aapt=Path(os.environ['ANDROID_HOME'])/'build-tools/35.0.0/aapt2'
    table=subprocess.check_output([str(aapt),'dump','resources',apk],text=True)
    def entry(name):
        m=re.search(r'(?m)^    resource 0x[\da-f]+ '+re.escape(name)+r'\s*$\n(.*?)(?=^    resource |\Z)',table,re.M|re.S)
        assert m,name
        return m.group(1)
    app=entry('style/AppTheme')
    assert 'parent=style/Theme.Material3.DayNight.NoActionBar' in app,app
    assert 'parent=style/Theme.AppCompat.' not in app,app
    indicator=entry('style/FoundryNavigationIndicator')
    assert '0x010101a5=@color/foundry_primary_container' in indicator,indicator
    assert 'shapeAppearance(' in indicator and '@style/FoundryNavigationIndicatorShape' in indicator,indicator
    nav_xml=subprocess.check_output([str(aapt),'dump','xmltree',apk,'--file','res/layout/main_activity.xml'],text=True)
    assert 'BottomNavigationView' in nav_xml
    print('PASS linked APK AppTheme and active indicator independently resolve concrete colors and shape.')
