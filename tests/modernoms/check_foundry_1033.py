#!/usr/bin/env python3
"""Source/resource checks and exact stable FAB method extraction with a JVM view shim."""
import pathlib, shutil, subprocess, tempfile, xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[2]
code=root/'app/src/main/java/projekt/substratum'
modern=code/'activities/modernoms'
fab=(code/'util/views/FloatingActionMenu.java').read_text()
mgr=(modern/'ModernOmsFragment.java').read_text()
theme=(modern/'ModernThemeActivity.java').read_text()
settings=(modern/'ModernSettingsFragment.java').read_text()
palette=(modern/'FoundryPaletteEditor.java').read_text()
appearance=(modern/'FoundryLocalAppearance.java').read_text()
def block(source, signature):
    start=source.index(signature); at=source.index('{',start); depth=1
    for end in range(at+1,len(source)):
        if source[end]=='{':depth+=1
        elif source[end]=='}':
            depth-=1
            if depth==0:return source[start:end+1]
    raise AssertionError(signature)
methods=[block(fab,x) for x in ['public void useStableVisibility()', 'public void setStableActionAvailable(', 'private void applyStablePresence(']]
harness='''public class StableFabHost {
 static class View { static int VISIBLE=0,INVISIBLE=4; }
 static class Animator { void cancel(){} }
 private boolean stableMode,stableActionAvailable=true;
 int visibility=View.INVISIBLE;float x=.1f,y=.1f,alpha=.1f,tx,ty;
 void clearAnimation(){} Animator animate(){return new Animator();}
 int getVisibility(){return visibility;} void setVisibility(int v){visibility=v;}
 void setScaleX(float v){x=v;} void setScaleY(float v){y=v;} void setAlpha(float v){alpha=v;}
 void setTranslationX(float v){tx=v;} void setTranslationY(float v){ty=v;}
'''+ '\n'.join(methods)+'''
 void show(float x,float y){if(stableMode)applyStablePresence(stableActionAvailable,x,y);}
 void hide(){if(stableMode)applyStablePresence(false,0,0);}
 void assertFull(){if(x!=1||y!=1||alpha!=1)throw new AssertionError("partial scale");}
 public static void main(String[] args){
   StableFabHost f=new StableFabHost();f.useStableVisibility();f.assertFull();
   for(int i=0;i<200;i++){f.show(0,0);f.assertFull();if(f.visibility!=View.VISIBLE)throw new AssertionError("show");f.hide();f.assertFull();if(f.visibility!=View.INVISIBLE)throw new AssertionError("hide");}
   f.setStableActionAvailable(false);f.show(8,8);f.assertFull();if(f.visibility!=View.INVISIBLE||f.tx!=0||f.ty!=0)throw new AssertionError("stale callback");
   f.setStableActionAvailable(true);f.show(4,5);f.assertFull();if(f.visibility!=View.VISIBLE||f.tx!=4||f.ty!=5)throw new AssertionError("sheet translation");
   System.out.println("PASS stable FAB transforms across 400 show/hide transitions and stale callbacks (host view shim)");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
    path=pathlib.Path(t)/'StableFabHost.java';path.write_text(harness)
    compiler=['javac','--release','8'] if shutil.which('javac') else ['java','-m','jdk.compiler/com.sun.tools.javac.Main','-source','8','-target','8']
    subprocess.run(compiler+['-d',t,str(path)],check=True);subprocess.run(['java','-cp',t,'StableFabHost'],check=True)
assert 'if(stableMode){applyStablePresence(stableActionAvailable,translationX,translationY);return;}' in fab
assert 'if(stableMode){applyStablePresence(false,0,0);return;}' in fab
assert 'managerSheet.isSheetVisible()' in mgr and 'managerFab.setStableActionAvailable(present)' in mgr
assert 'managerFab.useStableVisibility()' in mgr and 'fab.useStableVisibility()' in theme
assert 'inspectUnknownNative(Build.VERSION.SDK_INT,e)' in mgr and 'e.state!=OmsInventory.State.UNKNOWN' in mgr
assert 'Native list ---' in mgr and 'holder.statusIcon.setImageTintList' in mgr
assert 'selections.size()+" selected":managerRows.size()+" overlays"' in mgr
assert 'holder.checkbox.setContentDescription("Select "+title+"; "+stateLabel)' in mgr
ns='{http://schemas.android.com/apk/res/android}';app='{http://schemas.android.com/apk/res-auto}'
res=root/'app/src/main/res'
for n in ['manager_fragment.xml','foundry_theme_detail.xml']:
    e=next(x for x in ET.parse(res/'layout'/n).iter() if x.get(ns+'id')=='@+id/apply_fab')
    assert e.get(app+'fabSize')=='normal' and e.get(app+'maxImageSize')=='24dp'
row=ET.parse(res/'layout/foundry_manager_item.xml')
check=next(x for x in row.iter() if x.get(ns+'id')=='@id/chkSelected')
assert check.get(ns+'layout_width')=='48dp' and check.get(ns+'layout_height')=='48dp' and check.get(ns+'button')=='@drawable/foundry_anvil_choice'
selector=ET.parse(res/'drawable/foundry_anvil_choice.xml').getroot()
assert selector[0].get(ns+'state_checked')=='true' and selector[0].get(ns+'drawable')!=selector[1].get(ns+'drawable')
assert 'Preference showcase=' not in settings and 'FoundryPaletteEditor.show(requireActivity())' in settings
assert 'getApplicationIcon("moe.shizuku.privileged.api")' in settings
assert 'https://github.com/crabcakes97' in settings and 'https://github.com/substratum/substratum' in settings
assert 'cronch_foundry_LICENSE.txt' in settings and (root/'app/src/main/assets/cronch_foundry_LICENSE.txt').read_bytes()==(root/'LICENSE.txt').read_bytes()
assert 'ThemeCompilerActions.compile(host,FixtureActions.THEME,FixtureActions.TARGET,CronchTonalPalette.hex(pick)' in palette
assert 'ThemeCompilerActions.applyFor(host,FixtureActions.THEME,FixtureActions.TARGET,false' in palette
assert 'getIdentifier(name,"color","android")' in palette and 'Intent.ACTION_SET_WALLPAPER' in palette
assert 'FoundryAppearanceRoles.derive' in appearance and '(resource>>>24)==0x7f' in appearance and 'return c.getColor(resource)' in appearance
assert 'wrapContextIfPossible' not in appearance
assert 'use_local_appearance' in palette and 'appearance_seed' in appearance
assert 'FoundryLocalAppearance.color(this,id)' in (code/'MainActivity.java').read_text() and 'FoundryLocalAppearance.color(c,R.color.foundry_primary)' in theme and 'FoundryLocalAppearance.color(this,R.color.foundry_surface)' in (modern/'OmsDiagnosticsActivity.java').read_text()
menu=ET.parse(res/'menu/bottombar_tabs.xml')
assert len(menu.getroot())==5 and all(x.get(ns+'icon').startswith('@drawable/foundry_nav_') for x in menu.getroot())
for p in list((res/'drawable').glob('foundry_pref_*.xml'))+list((res/'drawable').glob('foundry_nav_*.xml')):
    assert ET.parse(p).getroot().tag=='vector'
for n in ['main_activity.xml','foundry_theme_detail.xml']:
    assert any(x.get(app+'popupTheme')=='@style/FoundryPopupTheme' for x in ET.parse(res/'layout'/n).iter())
print('PASS stable FAB, native eligibility, direct app-local palette roles, credits, navigation and accessible indicator source checks')
