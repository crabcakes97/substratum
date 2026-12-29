"""Source checks for the compact catalog; existing compiler/ownership guards remain separate."""
from pathlib import Path
import xml.etree.ElementTree as ET
root=Path('app/src/main')
s=(root/'java/projekt/substratum/activities/modernoms/ModernThemeActivity.java').read_text()
assert 'protectedCatalog=legacyAssets.encrypted()' in s
assert 'protectedCatalog?View.GONE:View.VISIBLE' in s
assert 'protectedCatalog?option.label:option.toString()' in s
assert 'if(protectedCatalog)return;' in s and 'if(protectedCatalog||targets.isEmpty()' in s
assert 'if(!expanded)return;' in s and 'toggleVariantDetails(row,target)' in s
assert 'setMinHeight(px(48))' in s and 'foundry_expanded_variants' in s
assert 'eligibleTargets.remove(target)' in s and 'pruneSelection()' in s
assert 'ThemeCompilerActions.compileVariantBatch(this,theme,requested' in s
ns='{http://schemas.android.com/apk/res/android}'
page=ET.parse(root/'res/layout/foundry_target_page.xml')
assert len([e for e in page.iter() if e.get(ns+'id')=='@+id/foundry_protected_notice'])==1
card=ET.parse(root/'res/layout/foundry_target_card.xml')
check=next(x for x in card.iter() if x.get(ns+'id')=='@+id/checkBox')
assert check.get(ns+'layout_width')==check.get(ns+'layout_height')=='48dp'
print('PASS compact catalog: one protected notice, hidden unavailable controls, expandable variants, unchanged compiler safeguards')
