#!/usr/bin/env python3
"""Exercise selected-target and per-target result logic from the real Java source.
Android UI/OMS and compiler transactions still need the signed APK/device test.
"""
import pathlib, re, shutil, subprocess, tempfile
import xml.etree.ElementTree as ET

root = pathlib.Path(__file__).resolve().parents[2]
base = root/'app/src/main/java/projekt/substratum/activities/modernoms'
theme = (base/'ModernThemeActivity.java').read_text()
actions = (base/'ThemeCompilerActions.java').read_text()
txn = (base/'FoundryRootTransaction.java').read_text()

def block(source, signature):
    start = source.index(signature)
    at = source.index('{', start)
    depth = 1
    for end in range(at + 1, len(source)):
        c = source[end]
        if c == '{':
            depth += 1
        elif c == '}':
            depth -= 1
            if depth == 0:
                return source[start:end + 1]
    raise AssertionError(signature)

# Compile the exact production selection and serial result helpers in a host-only harness.
methods = [block(theme, x) for x in (
    'private List<String> selectedSnapshot()',
    'private void toggleSelectAll()',
    'private void select(String target,boolean checked)',
)]
batch_code = [block(actions, x) for x in (
    'private interface BatchStep ',
    'private static final class BatchOutcome ',
    'private static BatchOutcome runSelected(',
    'private static String error(',
)]
harness = '''
import java.util.*;
public final class FoundryBatchHostTest {
    private final List<String> targets=Arrays.asList("a","b","c","android");
    private final List<String> eligibleTargets=Arrays.asList("a","b","c");
    private final LinkedHashSet<String> selectedTargets=new LinkedHashSet<>();
    private String selected;
    private final Set<String> blocked=new HashSet<>();
    private boolean compatibleSelection(String target){return eligibleTargets.contains(target)&&!blocked.contains(target);}
    private void selectionChanged(){}
    private static void check(boolean pass,String label){if(!pass)throw new AssertionError(label);}
''' + '\n'.join(methods+batch_code) + '''
    public static void main(String[] args){
        FoundryBatchHostTest ui=new FoundryBatchHostTest();
        ui.select("b",true);ui.select("a",true);
        check(ui.selectedSnapshot().equals(Arrays.asList("a","b")),"second select retains first and stable order");
        ui.select("b",false);
        check(ui.selectedSnapshot().equals(Collections.singletonList("a")),"uncheck only one");
        ui.select("missing",true);ui.select("android",true);
        check(ui.selectedSnapshot().equals(Collections.singletonList("a")),"unlisted target refused");
        ui.toggleSelectAll();
        check(ui.selectedSnapshot().equals(Arrays.asList("a","b","c")),"select all adds eligible targets only, not system");
        List<String> snapshot=ui.selectedSnapshot();
        ui.toggleSelectAll();
        check(ui.selectedSnapshot().isEmpty()&&ui.selected==null,"clear all leaves no action target");
        check(snapshot.equals(Arrays.asList("a","b","c")),"snapshot isolated from future selection");
        ui.select("c",true);ui.select("c",false);
        check(ui.selectedSnapshot().isEmpty()&&ui.selected==null,"last uncheck leaves no selection");

        ui.blocked.add("b");ui.toggleSelectAll();
        check(ui.selectedSnapshot().equals(Arrays.asList("a","c")),"skip incompatible variant in bulk");
        ui.blocked.add("a");check(ui.selectedSnapshot().equals(Collections.singletonList("c")),"snapshot excludes stale unavailable variant");
        List<String> operated=new ArrayList<>();
        BatchOutcome report=runSelected(snapshot,target->{
            operated.add(target);
            if(target.equals("b"))throw new java.io.IOException("rollback verified");
            return "verified "+target;
        });
        check(operated.equals(snapshot),"each selected target exactly once, including after failure");
        check(report.ok==2&&report.total==3,"partial success accurately counted");
        check(report.report.contains("a\\nOK: verified a")&&report.report.contains("b\\nSTOPPED: IOException: rollback verified")&&report.report.contains("c\\nOK: verified c"),"independent exact result text");
        BatchOutcome empty=runSelected(Collections.emptyList(),target->{throw new AssertionError("empty batch executed");});
        check(empty.total==0&&empty.ok==0&&empty.report.isEmpty(),"empty batch no action");
        System.out.println("PASS 13 selected-target and batch result host assertions");
    }
}
'''
with tempfile.TemporaryDirectory() as temp:
    source = pathlib.Path(temp)/'FoundryBatchHostTest.java'
    source.write_text(harness)
    if shutil.which('javac'):
        compiler=['javac','--release','8']
    else:
        compiler=['java','-m','jdk.compiler/com.sun.tools.javac.Main','-source','8','-target','8']
    subprocess.run(compiler+['-d',temp,str(source)],check=True)
    subprocess.run(['java','-cp',temp,'FoundryBatchHostTest'],check=True)

ns='{http://schemas.android.com/apk/res/android}'
page=ET.parse(root/'app/src/main/res/layout/foundry_target_page.xml')
assert any(e.get(ns+'id')=='@+id/foundry_select_all' for e in page.iter())
assert 'selectAllButton.setOnClickListener(v->toggleSelectAll())' in theme
assert 'putStringArrayList("foundry_targets"' in theme and 'getStringArrayList("foundry_targets"' in theme
assert 'putBundle("foundry_variants"' in theme and 'getBundle("foundry_variants"' in theme
assert 'row.checkbox.setOnCheckedChangeListener((button,isChecked)->select(target,isChecked))' in theme
assert 'Collections.unmodifiableList(new ArrayList<>(targets.keySet()))' in actions
assert '.setMessage(confirmation.toString()).setPositiveButton(label' in actions
assert 'FoundryRootTransaction.compileAndInstall(app,theme,target,input,apply,progress)' in actions
assert 'DeviceThemeCompiler.verifiedInstalled(app,pkg,target)' in actions
assert 'DeviceThemeCompiler.packageFor(theme,target)' in actions
assert 'OmsReadOnlyProbe.setGenerated(Build.VERSION.SDK_INT,user,pkg,target,enabled)' in actions
assert 'rollback(c,a,previous,priorEnabled,user)' in txn
assert 'setNative(' not in actions and 'ProcessBuilder' not in actions
print('PASS batch UI wiring, immutable confirmation snapshot, scoped owned-only native path and existing per-target rollback (source checks)')
