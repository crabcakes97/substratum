#!/usr/bin/env python3
"""Source checks for the real entrypoints from the 1033 device report."""
import pathlib,xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[2];code=root/'app/src/main/java/projekt/substratum';modern=code/'activities/modernoms'
main=(code/'MainActivity.java').read_text();editor=(modern/'FoundryPaletteEditor.java').read_text();local=(modern/'FoundryLocalAppearance.java').read_text()
manager=(modern/'ModernOmsFragment.java').read_text();settings=(modern/'ModernSettingsFragment.java').read_text();theme=(modern/'ModernThemeActivity.java').read_text();showcase=(modern/'FoundryShowcase.java').read_text()
assert 'Apply selected tone to Foundry' in editor and 'currentTone.get()' in editor
assert '.putString("appearance_primary",CronchTonalPalette.hex(pick))' in editor
assert '.putBoolean("use_local_appearance",true).commit()' in editor and '.putBoolean("use_local_appearance",false).commit()' in editor
assert '((projekt.substratum.MainActivity)host).applyModernAppearance()' in editor and 'editor[0].dismiss()' in editor
assert 'paintModernChrome();\n        openModernTab(bottomBar.getSelectedItemId());' in main
assert 'toolbarColor=custom?primary:surface' in main and 'bottomBar.setItemActiveIndicatorColor' in main
assert 'FoundryAppearanceRoles.derive' in local and '(resource>>>24)==0x7f' in local and 'return c.getColor(resource)' in local
assert 'ColorResourcesOverride' not in local and 'wrapContextIfPossible' not in local
assert 'FoundryLocalAppearance.color(c,R.color.foundry_primary)' in theme and 'return;' in theme
assert 'setCardBackgroundColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_surface_container))' in manager
assert 'themeCard.setCardBackgroundColor(projekt.substratum.activities.modernoms.FoundryLocalAppearance.color' in (code/'adapters/fragments/themes/ThemeAdapter.java').read_text()
assert 'FoundryLocalAppearance.color(host,colors[i])' in showcase and 'paintPreferenceRow(child)' in settings
assert 'selectAllMenu=menu.add("Select all eligible themes")' in manager and 'clearMenu=menu.add("Clear selection")' in manager
assert 'root.findViewById(R.id.foundry_manager_bulk).setVisibility(View.GONE)' in manager
assert 'showExactDetails(e,manager)' in manager and 'Copy details' in manager and 'Overlay: "+e.identifier()' in manager
assert 'holder.itemView.setOnLongClickListener' in manager and 'OverlayDisplayLabel.title(overlayLabel,e.identifier(),targetLabel)' in manager
assert 'Foundry lore • Hot Dog' in settings and 'https://github.com/crabcakes97/CRONCH-Labs/tree/main/hot-dog' in settings
assert 'Poultry Overlay Engine' in (modern/'OmsDiagnosticsActivity.java').read_text()
assert 'setLayoutResource(R.layout.foundry_preference_category)' in settings
assert 'OS and device details' not in settings
assert 'setTitle("CULR FORGE")' in settings and 'icon(paletteLab,R.drawable.foundry_crucible)' in settings
assert '🐔 CRONCH Palette Lab' not in settings and '🐔 CRONCH Color Preview kit' not in settings
ns='{http://schemas.android.com/apk/res/android}'
res=root/'app/src/main/res'
row=ET.parse(res/'layout/foundry_manager_item.xml')
checkbox=next(x for x in row.iter() if x.get(ns+'id')=='@id/chkSelected')
assert checkbox.get(ns+'layout_width')=='48dp' and checkbox.get(ns+'layout_height')=='48dp'
menu=ET.parse(res/'menu/bottombar_tabs.xml')
assert len(menu.getroot())==5
cat=ET.parse(res/'layout/foundry_preference_category.xml').getroot()
assert cat.get(ns+'paddingStart')=='16dp'
icon=next(x for x in cat.iter() if x.get(ns+'id')=='@android:id/icon')
assert icon.get(ns+'layout_width')=='24dp' and icon.get(ns+'layout_height')=='24dp'
print('PASS actual 1034 palette entrypoint/repaint, direct local color roles, compact manager and priorities, menu selection, chicken category icons and lore link wiring')
