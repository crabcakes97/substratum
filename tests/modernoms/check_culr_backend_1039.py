#!/usr/bin/env python3
"""Regression checks at the actual CULR navigation and backend entry points."""
from pathlib import Path
root=Path(__file__).resolve().parents[2]/'app/src/main/java/projekt/substratum'
p=root/'activities/modernoms'
ui=(p/'CulrForgeFragment.java').read_text()
manager=(p/'ModernOmsFragment.java').read_text()
adapter=(p/'CulrSystemPalette.java').read_text()
probe=(root/'modernoms/OmsReadOnlyProbe.java').read_text()
assert 'onResume()' in ui and 'ModernOmsFragment.ensureRoot' in ui
assert 'else if(f instanceof CulrForgeFragment)((CulrForgeFragment)f).onBackendChanged();' in manager
assert 'if(!busy&&!backend.equals(attemptedBackend))' in ui and 'attemptedBackend=backend;refresh();' in ui
assert 'if(backendVerified){verified=null;attemptedBackend=null;}' in ui
assert 'backendVerified&&verified!=null&&verified.ready()&&OmsReadOnlyProbe.backend().equals(verified.backend)' in ui
assert 'apply.setEnabled(!busy&&ready&&!palette.hasRecord())' in ui and 'restore.setEnabled(!busy&&ready&&palette.hasRecord())' in ui
assert 'nativePanel.addView(status);' in ui and ui.index('nativePanel.addView(status);')<ui.index('apply=button(nativePanel')
assert 'ModernOmsFragment.refreshBackend' in ui and 'requestScan(host,true)' in manager
assert 'ShizukuBridge.connected()?"Shizuku connected":"Connect Shizuku"' in ui
assert 'OmsReadOnlyProbe.paletteIdentity()' in adapter and 'uidAccepted(identity.code,identity.out)' in adapter
assert 'public static Result paletteIdentity()' in probe and 'return run(30,"su","-c","/system/bin/id -u")' in probe
assert 'SystemPalettePolicy.compatibleInventory(entries)' in adapter and 'SystemPalettePolicy.declaredCategoriesPresent' in adapter
assert 'palette.apply(expected,hex,variant)' in ui and 'palette::restore' in ui
print('PASS CULR: shared backend verification, auto inspection, stale state invalidation, visible reason, scoped transactions')
# Run actual callback and button code against a small host UI shim.
import shutil, subprocess, tempfile
def method(sig):
    start=ui.index(sig); at=ui.index('{',start); depth=1
    for end in range(at+1,len(ui)):
        if ui[end]=='{':depth+=1
        elif ui[end]=='}':
            depth-=1
            if not depth:return ui[start:end+1]
    raise AssertionError(sig)
source='''public class CulrBackendHost {
 static class Text { String text; void setText(String t){text=t;} }
 static class Button extends Text { boolean enabled;void setEnabled(boolean b){enabled=b;} }
 static class ModernOmsFragment {
   static boolean verified; static boolean hasVerifiedBackend(){return verified;}
   static String backendStatus(){return verified?"verified":"not verified";}
 }
 static class OmsReadOnlyProbe { static String selection="Root (su)"; static String backend(){return selection;} }
 static class ShizukuBridge { static boolean connected(){return OmsReadOnlyProbe.selection.startsWith("Shizuku");} static boolean pending(){return false;} }
 static class Snapshot { String backend; boolean good; Snapshot(String b,boolean g){backend=b;good=g;} boolean ready(){return good;} }
 static class Palette { boolean record;boolean hasRecord(){return record;} }
 private Button inspect=new Button(),apply=new Button(),restore=new Button(),connect=new Button();
 private Text status=new Text(),backendStatus=new Text();
 private Snapshot verified;private String attemptedBackend;private boolean backendVerified,busy;
 private Palette palette=new Palette(); int refreshes;
 boolean isAdded(){return true;} void refresh(){refreshes++;busy=true;}
 void finish(boolean ready){busy=false;verified=new Snapshot(OmsReadOnlyProbe.backend(),ready);onBackendChanged();}
 static void check(boolean c){if(!c)throw new AssertionError("backend transition");}
'''+method('public void onBackendChanged()')+'\n'+method('private void updateButtons()')+'''
 public static void main(String[] args){
  CulrBackendHost f=new CulrBackendHost();
  f.onBackendChanged();check(!f.apply.enabled&&f.refreshes==0);
  ModernOmsFragment.verified=true;f.onBackendChanged();check(f.refreshes==1&&!f.apply.enabled);
  f.onBackendChanged();check(f.refreshes==1);
  f.finish(true);check(f.apply.enabled&&!f.restore.enabled);
  f.palette.record=true;f.updateButtons();check(!f.apply.enabled&&f.restore.enabled);
  ModernOmsFragment.verified=false;f.onBackendChanged();check(!f.apply.enabled&&!f.restore.enabled&&f.verified==null);
  OmsReadOnlyProbe.selection="Shizuku (shell 2000)";ModernOmsFragment.verified=true;f.onBackendChanged();
  check(f.refreshes==2&&!f.connect.enabled);
  f.finish(false);check(!f.apply.enabled&&!f.restore.enabled&&f.refreshes==2);
  f.onBackendChanged();check(f.refreshes==2);
  f.attemptedBackend=null;f.onBackendChanged();check(f.refreshes==3);
  f.finish(true);check(f.restore.enabled&&!f.apply.enabled);
  System.out.println("PASS 10 callback/authorization/restore UI transitions using actual fragment methods");
 }
}'''
with tempfile.TemporaryDirectory() as d:
    path=Path(d)/'CulrBackendHost.java';path.write_text(source)
    compiler=['javac','--release','8'] if shutil.which('javac') else ['java','-m','jdk.compiler/com.sun.tools.javac.Main','-source','8','-target','8']
    subprocess.run(compiler+['-d',d,str(path)],check=True)
    subprocess.run(['java','-cp',d,'CulrBackendHost'],check=True)
