#!/usr/bin/env python3
"""Modern navigation, palette and blueprint UI entrypoint guard."""
import pathlib,xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[2];code=root/'app/src/main/java/projekt/substratum';modern=code/'activities/modernoms';native=code/'modernoms'
main=(code/'MainActivity.java').read_text();nav=(modern/'FoundryNavigation.java').read_text();culr=(modern/'CulrForgeFragment.java').read_text()
backend=(modern/'CulrSystemPalette.java').read_text();service=(modern/'NativeShellService.java').read_text();probe=(native/'OmsReadOnlyProbe.java').read_text();manager=(modern/'ModernOmsFragment.java').read_text()
assert 'bottomBar.setVisibility(View.GONE);foundryNavigation.setVisibility(View.VISIBLE);' in main
assert 'foundryNavigation.setListener(this::openModernTab)' in main and 'else if(tab==R.id.tab_culr_forge)' in main and 'new projekt.substratum.activities.modernoms.CulrForgeFragment()' in main
assert 'bundle.putInt(SELECTED_TAB_ITEM, selectedTab())' in main and 'foundryNavigation.select(selected,false)' in main and 'openModernTab(selectedTab())' in main
assert 'R.id.tab_settings,R.id.tab_culr_forge' in nav and 'R.drawable.foundry_crucible' in nav and '"CULR FORGE"' in nav
assert 'FoundryNavigationPlan.columns' in nav and 'cell.setMinimumHeight(dp(64))' in nav and 'info.setCheckable(true)' in nav and 'info.setChecked(current==key)' in nav
assert 'setPositiveButton("Apply"' in culr and 'palette.apply(expected,hex,variant)' in culr and 'palette::restore' in culr
assert 'FoundryPaletteEditor.show(requireActivity())' in culr and 'Android generates Material You colors' in culr
assert 'culr_system_palette_journal_v1' in backend and 'foundry_native_restore' not in backend and 'foundry_generated' not in backend
assert 'SystemPalettePolicy.compatibleInventory(entries)' in backend and 'SystemPalettePolicy.declaredCategoriesPresent' in backend and 'SystemPalettePolicy.categoryPreserved' in backend
assert 'SystemPalettePolicy.command(request,user)' in probe and 'SystemPalettePolicy.command(command,user)' in service and 'SystemPalettePolicy.expected(command)' in service
assert 'SystemPalettePolicy.outputValue(small(' in service and 'SystemPalettePolicy.outputValue(old.out)' in probe
assert 'SystemPalettePolicy.encode(before)' in backend and 'SystemPalettePolicy.transition' in backend
assert 'setNative(' not in backend and 'setGenerated(' not in backend and 'fabricate ' not in backend
assert 'R.layout.foundry_profile_library' in manager and '()->backup()' not in manager # existing listener v->backup() must continue
assert 'v->backup()' in manager and 'v->review()' in manager and 'Restore one saved overlay state' in manager
res=root/'app/src/main/res';ns='{http://schemas.android.com/apk/res/android}'
layout=ET.parse(res/'layout/main_activity.xml')
assert len(list(layout.iter('projekt.substratum.activities.modernoms.FoundryNavigation')))==1
legacy=ET.parse(res/'menu/bottombar_tabs.xml')
assert len(legacy.getroot())==5
profiles=ET.parse(res/'layout/foundry_profile_library.xml')
for key in ('backup_card_action_button','restore_card_action_button','restore_card_delete_button'):
    view=next(v for v in profiles.iter() if v.get(ns+'id')=='@id/'+key)
    assert view.get(ns+'minHeight')=='48dp' or view.get(ns+'layout_height')=='48dp'
print('PASS six-destination modern tab / retained five-tab legacy, actual system confirmation/transport/journal/readback, and scoped blueprint entrypoints')
