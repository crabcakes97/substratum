/* CRONCH Labs / crabcakes97. SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.activities.modernoms;
import android.app.*;
import android.content.Intent;
import android.content.Context;
import android.os.Build;
import java.util.*;
import projekt.substratum.modernoms.OmsReadOnlyProbe;
import projekt.substratum.modernoms.LegacyThemeVariants;

/** Original theme-sheet actions backed by an explicitly confirmed native transaction. */
public final class ThemeCompilerActions {
    private ThemeCompilerActions(){}
    public static final String[] COLOR_NAMES={"Theme default (purple)  #C59BFF","Blue  #4C9DFF","Pink  #FF77B7","Green  #42C878","Amber  #FFC04C"};
    public static final String[] COLOR_VALUES={"#C59BFF","#4C9DFF","#FF77B7","#42C878","#FFC04C"};
    public static boolean isFixture(String theme,String target){return FixtureActions.THEME.equals(theme)&&FixtureActions.TARGET.equals(target);}
    private static String error(Exception e){String m=e.getMessage();return e.getClass().getSimpleName()+": "+(m==null?"Operation failed":m);}
    static void message(Activity host,String title,String text,Runnable done){
        if(!host.isFinishing()&&!host.isDestroyed())new AlertDialog.Builder(host).setTitle(title).setMessage(text).setPositiveButton(android.R.string.ok,(d,w)->{if(done!=null)done.run();}).setOnCancelListener(d->{if(done!=null)done.run();}).show();
    }
    /** Used by legacy settings convenience link only; normal theme screen uses original sheet. */
    public static void show(Activity host,String theme,String target){
        boolean fixture=isFixture(theme,target);
        String[] choices=fixture?new String[]{"Choose color and compile & apply","Enable Foundry overlay","Disable Foundry overlay","Open Color Preview","Original test fixture tools"}:
            new String[]{"Compile & apply public resources","Enable Foundry overlay","Disable Foundry overlay"};
        new AlertDialog.Builder(host).setTitle(target).setItems(choices,(d,n)->{
            if(n==0&&fixture)new AlertDialog.Builder(host).setTitle("Preview color").setItems(COLOR_NAMES,(dlg,i)->compile(host,theme,target,COLOR_VALUES[i],true,null)).show();
            else if(n==0)compile(host,theme,target,null,true,null);
            else if(n==1||n==2)applyFor(host,theme,target,n==1,null);
            else if(n==3&&fixture)openPreview(host,target);
            else if(n==4&&fixture)FixtureActions.themeDialog(host);
        }).setNegativeButton(android.R.string.cancel,null).show();
    }
    public static void openPreview(Activity host,String target){
        Intent launch=host.getPackageManager().getLaunchIntentForPackage(target);
        if(launch==null)message(host,"Preview unavailable","Install the selected target or open it from Android if it has no launch activity.",null);else host.startActivity(launch);
    }
    private static final java.util.concurrent.atomic.AtomicBoolean BATCH_ACTIVE=new java.util.concurrent.atomic.AtomicBoolean();
    private interface BatchStep { String execute(String target)throws Exception; }
    private interface BatchWork {
        String execute(Context app,String target,FoundryRootTransaction.Progress progress)throws Exception;
    }
    private static final class BatchOutcome {
        final String report;final int ok,total;
        BatchOutcome(String report,int ok,int total){this.report=report;this.ok=ok;this.total=total;}
    }
    /** Serial, explicitly selected target operations. Continue on per-target errors;
     * the lower layer verifies the actual native state and handles that target's rollback. */
    private static BatchOutcome runSelected(List<String> targets,BatchStep step){
        int ok=0;StringBuilder report=new StringBuilder();
        for(String target:targets){
            String outcome;
            try{outcome="OK: "+step.execute(target);ok++;}
            catch(Exception e){outcome="STOPPED: "+error(e);}
            report.append(target).append("\n").append(outcome).append("\n\n");
        }
        return new BatchOutcome(report.toString(),ok,targets.size());
    }
    private static void confirmedBatch(Activity host,String label,LinkedHashMap<String,String> targets,String details,BatchWork work,Runnable done){
        if(targets.isEmpty()){message(host,"No selected targets","Select one or more theme targets.",done);return;}
        final List<String> snapshot=Collections.unmodifiableList(new ArrayList<>(targets.keySet()));
        StringBuilder confirmation=new StringBuilder(details).append("\n\nSelected targets:");
        for(String target:snapshot){
            confirmation.append("\n• ").append(target);
            if(targets.get(target)!=null)confirmation.append(" • ").append(targets.get(target));
        }
        confirmation.append("\n\nEach target is checked independently. A rejected target is reported; other successful targets remain as requested. No other overlay is selected.");
        new AlertDialog.Builder(host).setTitle(label+" • "+snapshot.size()+" target(s)?")
            .setMessage(confirmation.toString()).setPositiveButton(label,(d,w)->{
                if(!BATCH_ACTIVE.compareAndSet(false,true)){message(host,"Batch busy","Wait for the current Foundry batch to finish.",null);return;}
                ProgressDialog progress=new ProgressDialog(host);progress.setMessage("Preparing selected targets…");progress.setCancelable(false);progress.show();
                Context app=host.getApplicationContext();
                new Thread(()->{
                    final BatchOutcome result;
                    try{
                        int[] index={0};
                        // Coordinate with existing synchronized compiler/install/uninstall paths.
                        synchronized(FoundryRootTransaction.class){
                            result=runSelected(snapshot,target->{
                                int current=++index[0];String title=current+"/"+snapshot.size()+" • "+target;
                                FoundryRootTransaction.Progress update=step->host.runOnUiThread(()->{
                                    if(!host.isFinishing()&&!host.isDestroyed())progress.setMessage(title+"\n"+step);
                                });
                                update.update("Verifying target and native backend…");
                                return work.execute(app,target,update);
                            });
                        }
                    }finally{BATCH_ACTIVE.set(false);}
                    host.runOnUiThread(()->{
                        if(host.isFinishing()||host.isDestroyed())return;
                        progress.dismiss();if(done!=null)done.run();
                        message(host,label+" • "+result.ok+"/"+result.total+" completed",result.report,null);
                    });
                },"Foundry selected target batch").start();
            }).setNegativeButton(android.R.string.cancel,null).show();
    }
    /** Exact immutable variant selection captured at confirmation, never inferred after consent. */
    public static final class Request {
        final String fixtureColor;
        final LegacyThemeVariants.Selection variants;
        public Request(String fixtureColor,LegacyThemeVariants.Selection variants){
            this.fixtureColor=fixtureColor;
            this.variants=Objects.requireNonNull(variants);
        }
        String label(){return fixtureColor!=null?fixtureColor:variants.summary();}
    }
    public static void compileBatch(Activity host,String theme,Map<String,String> requested,boolean apply,Runnable done){
        Map<String,Request> typed=new LinkedHashMap<>();
        for(Map.Entry<String,String> e:requested.entrySet())typed.put(e.getKey(),new Request(e.getValue(),LegacyThemeVariants.Selection.defaults()));
        compileVariantBatch(host,theme,typed,apply,done);
    }
    public static void compileVariantBatch(Activity host,String theme,Map<String,Request> requested,boolean apply,Runnable done){
        final Map<String,Request> snapshot=Collections.unmodifiableMap(new LinkedHashMap<>(requested));
        if(snapshot.size()==1){
            Map.Entry<String,Request> one=snapshot.entrySet().iterator().next();
            if(one.getValue().fixtureColor!=null&&one.getValue().variants.snapshot().isEmpty()){
                compile(host,theme,one.getKey(),one.getValue().fixtureColor,apply,done);return;
            }
        }
        LinkedHashMap<String,String> labels=new LinkedHashMap<>();
        for(Map.Entry<String,Request> e:snapshot.entrySet())labels.put(e.getKey(),e.getValue().label());
        String label=apply?"Compile & apply":"Compile & install";
        confirmedBatch(host,label,labels,
            "Compile only the exact selected compatible public scalar resources. Unsupported options will stop their target rather than fall back to default. Sign locally and install only generated overlays through the verified Android backend. "+
            (apply?"Enable each successfully verified overlay.":"Preserve prior enabled states, or leave new overlays disabled.")+
            " Android retains resource and overlay enforcement. On failure the individual transaction verifies or restores its prior state.",
            (app,target,progress)->compileOne(app,theme,target,snapshot.get(target),apply,progress),done);
    }
    /** Batch enable/disable only overlays verified against our calculated exact package and local record. */
    public static void applyBatch(Activity host,String theme,List<String> requested,boolean enabled,Runnable done){
        LinkedHashMap<String,String> snapshot=new LinkedHashMap<>();
        for(String target:requested){
            try{snapshot.put(target,DeviceThemeCompiler.packageFor(theme,target));}
            catch(Exception e){message(host,"Overlay unavailable",error(e),done);return;}
        }
        if(snapshot.size()==1){
            Map.Entry<String,String> only=snapshot.entrySet().iterator().next();
            apply(host,only.getValue(),only.getKey(),enabled,done);return;
        }
        confirmedBatch(host,enabled?"Enable selected":"Disable selected",snapshot,
            "Change only these signer- and record-verified Foundry overlays. Native OMS retains its policy checks; no system, OEM, exclusive or unrelated overlay commands.",
            (app,target,progress)->applyOwned(app,snapshot.get(target),target,enabled),done);
    }
    private static String compileOne(Context app,String theme,String target,String color,boolean apply,FoundryRootTransaction.Progress progress)throws Exception {
        return compileOne(app,theme,target,new Request(color,LegacyThemeVariants.Selection.defaults()),apply,progress);
    }
    private static String compileOne(Context app,String theme,String target,Request request,boolean apply,FoundryRootTransaction.Progress progress)throws Exception {
        String color=request.fixtureColor;
        if(color!=null&&(!isFixture(theme,target)||!FixtureActions.previewReady(app)))
            throw new java.io.IOException("Install the exact original signed CRONCH fixture first.");
        if(color!=null&&!request.variants.snapshot().isEmpty())throw new java.io.IOException("Fixture color and legacy variants cannot be combined");
        Map<String,String> input=color==null?DeviceThemeCompiler.themeResources(app,theme,target,request.variants):Collections.singletonMap("color/preview_accent",color);
        return FoundryRootTransaction.compileAndInstall(app,theme,target,input,apply,progress);
    }
    private static String applyOwned(Context app,String pkg,String target,boolean enabled)throws Exception {
        synchronized(FoundryRootTransaction.class){
            if(!DeviceThemeCompiler.verifiedInstalled(app,pkg,target))throw new java.io.IOException("Overlay not installed or signer/local record changed; compile this target first");
            int user=android.os.Process.myUid()/100000;
            OmsReadOnlyProbe.FoundryStatus state=OmsReadOnlyProbe.foundryStatus(user,pkg,target);
            if(enabled&&state.conflict!=null)throw new java.io.IOException(state.conflict);
            String result=OmsReadOnlyProbe.setGenerated(Build.VERSION.SDK_INT,user,pkg,target,enabled);
            if(!result.equals("Verified OMS state: "+(enabled?"ENABLED":"DISABLED")))throw new java.io.IOException(result);
            return result;
        }
    }
    public static void compile(Activity host,String theme,String target,String color,boolean apply,Runnable done){
        if(color!=null&&(!isFixture(theme,target)||!FixtureActions.previewReady(host))){message(host,"Install the preview","Install the exact original signed CRONCH fixture first.",done);return;}
        String label=apply?"Compile & apply":"Compile & install";
        new AlertDialog.Builder(host).setTitle(label+"?")
            .setMessage("Overlay Foundry will compile "+(color==null?"the selected theme's eligible public resources":color)+" for "+target+
                ", sign locally, and use Android's package manager through your granted backend session to install only the generated overlay. "+
                (apply?"It then enables the verified overlay.":"It preserves the prior enable state, or leaves a new overlay disabled.")+
                " Android still checks overlay permissions. If application fails, Foundry verifies or restores the previous overlay state.")
            .setPositiveButton(label,(d,w)->compileNow(host,theme,target,color,apply,done))
            .setNegativeButton(android.R.string.cancel,null).show();
    }
    private static void compileNow(Activity host,String theme,String target,String color,boolean apply,Runnable done){
        ProgressDialog progress=new ProgressDialog(host);progress.setMessage("Verifying backend and selected target…");progress.setCancelable(false);progress.show();
        new Thread(()->{
            try{
                String result=compileOne(host.getApplicationContext(),theme,target,color,apply,
                    step->host.runOnUiThread(()->{if(!host.isFinishing()&&!host.isDestroyed())progress.setMessage(step);}));
                host.runOnUiThread(()->{if(host.isFinishing()||host.isDestroyed())return;progress.dismiss();
                    if(done!=null)done.run();
                    AlertDialog.Builder resultDialog=new AlertDialog.Builder(host).setTitle("Overlay Foundry").setMessage(result).setPositiveButton(android.R.string.ok,null);
                    if(isFixture(theme,target))resultDialog.setNeutralButton("Open preview",(d,w)->openPreview(host,target));
                    resultDialog.show();
                });
            }catch(Exception ex){host.runOnUiThread(()->{if(host.isFinishing()||host.isDestroyed())return;progress.dismiss();message(host,"Foundry transaction stopped",error(ex),done);});}
        },"Foundry compile-install-apply").start();
    }
    public static void applyFor(Activity host,String theme,String target,boolean enabled,Runnable done){
        try{apply(host,DeviceThemeCompiler.packageFor(theme,target),target,enabled,done);}
        catch(Exception ex){message(host,"Overlay unavailable",error(ex),done);}
    }
    public static void apply(Activity host,String pkg,String target,boolean enabled,Runnable done){
        if(!DeviceThemeCompiler.verifiedInstalled(host,pkg,target)){message(host,"Overlay not installed","Compile & apply or compile & install this target first.",done);return;}
        new AlertDialog.Builder(host).setTitle(enabled?"Enable selected overlay":"Disable selected overlay").setMessage("Only this Foundry-owned overlay will change. Native Android OMS retains permission decisions.")
            .setPositiveButton(enabled?"Enable":"Disable",(d,w)->{
                ProgressDialog progress=new ProgressDialog(host);progress.setMessage("Checking native OMS…");progress.setCancelable(false);progress.show();
                new Thread(()->{
                    String result;
                    try{
                        result=applyOwned(host.getApplicationContext(),pkg,target,enabled);
                    }catch(Exception ex){result=error(ex);}
                    final String answer=result;
                    host.runOnUiThread(()->{if(host.isFinishing()||host.isDestroyed())return;progress.dismiss();if(done!=null)done.run();message(host,"Overlay result",answer,null);});
                },"Foundry native overlay apply").start();
            }).setNegativeButton(android.R.string.cancel,null).show();
    }
    public static void uninstall(Activity host,String pkg,String target,Runnable done){
        if(!DeviceThemeCompiler.verifiedInstalled(host,pkg,target)){message(host,"Not eligible","Only a locally generated and signer-verified Foundry overlay can be uninstalled.",done);return;}
        new AlertDialog.Builder(host).setTitle("Uninstall selected Foundry overlay?")
            .setMessage("Only "+pkg+" will be removed for the current Android user; the targeted app and other overlays remain installed.")
            .setPositiveButton("Uninstall",(d,w)->{
                ProgressDialog progress=new ProgressDialog(host);progress.setMessage("Verifying native state and uninstalling…");progress.setCancelable(false);progress.show();
                new Thread(()->{String result;try{result=FoundryRootTransaction.uninstallOwned(host.getApplicationContext(),pkg,target);}catch(Exception ex){result=error(ex);}
                    final String answer=result;host.runOnUiThread(()->{if(host.isFinishing()||host.isDestroyed())return;progress.dismiss();if(done!=null)done.run();message(host,"Overlay result",answer,null);});
                },"Foundry uninstall").start();
            }).setNegativeButton(android.R.string.cancel,null).show();
    }

}
