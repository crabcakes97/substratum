#!/usr/bin/env python3
"""Source wiring checks; host transport test independently exercises the exact native probe."""
import pathlib, xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[2]
base=root/'app/src/main/java/projekt/substratum/activities/modernoms'
m=(base/'ModernOmsFragment.java').read_text()
s=(base/'FoundryShowcase.java').read_text()
assert "boolean can=manager&&eligible(e);" in m
assert "holder.checkbox.setVisibility(can?View.VISIBLE:View.GONE)" in m
assert "OmsReadOnlyProbe.inspectNative(Build.VERSION.SDK_INT,e);" in m
assert "eligibility.record(e,failure)" in m
assert "eligibilitySnapshot==latest" in m and "ticket!=generation" in m
assert "!stock(e)&&eligible(e)" in m and "selections.clear();bulkPending=true" in m
assert 'clearMenu=menu.add("Clear selection")' in m and 'selectAllMenu=menu.add("Select all eligible themes")' in m
assert "root.findViewById(R.id.foundry_manager_bulk).setVisibility(View.GONE)" in m
assert "Native mIsMutable is not eligible: false" in m
assert "entries.stream().anyMatch(e->!eligible(e))" in m
assert "saved.edit().putString(key(e),e.state.name()).commit()" in m
assert "OmsReadOnlyProbe.setNative(Build.VERSION.SDK_INT,e,target)" in m
assert "String result=OmsReadOnlyProbe.inspectNative(Build.VERSION.SDK_INT,e)" in m
ns='{http://schemas.android.com/apk/res/android}'
layout=ET.parse(root/'app/src/main/res/layout/manager_fragment.xml')
for name,label in (('foundry_manager_select','Select all eligible themes'),('foundry_manager_clear','Clear all')):
    element=next(e for e in layout.iter() if e.get(ns+'id')=='@+id/'+name)
    assert element.get(ns+'text')==label
assert 'ThemeCompilerActions.compile(host,FixtureActions.THEME,FixtureActions.TARGET,ThemeCompilerActions.COLOR_VALUES' in s
assert 'ThemeCompilerActions.applyFor(host,FixtureActions.THEME,FixtureActions.TARGET,true' in s
assert 'ThemeCompilerActions.applyFor(host,FixtureActions.THEME,FixtureActions.TARGET,false' in s
assert 'ThemeCompilerActions.openPreview(host,FixtureActions.TARGET)' in s
assert 'getResourcesForApplication(FixtureActions.TARGET)' in s
assert 'getIdentifier("preview_accent","color",FixtureActions.TARGET)' in s
assert 'FixtureActions.previewReady(host)' in s
assert 'simulated widgets do not change Android system settings' in s
print("PASS Manager verified eligibility/selection, saved-state confirmation, overflow bulk controls and actual owned Showcase wiring (source checks)")
