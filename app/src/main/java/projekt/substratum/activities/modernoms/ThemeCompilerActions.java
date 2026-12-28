/* CRONCH Labs / crabcakes97. SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.activities.modernoms;
import android.app.*;
import android.content.Intent;
import android.os.Build;
import java.util.*;
import projekt.substratum.modernoms.OmsReadOnlyProbe;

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
        if(launch==null)message(host,"Preview unavailable","Install the original signed test fixture first.",null);else host.startActivity(launch);
    }
    public static void compile(Activity host,String theme,String target,String color,boolean apply,Runnable done){
        if(color!=null&&(!isFixture(theme,target)||!FixtureActions.previewReady(host))){message(host,"Install the preview","Install the exact original signed CRONCH fixture first.",done);return;}
        String label=apply?"Compile & apply":"Compile & install";
        new AlertDialog.Builder(host).setTitle(label+"?")
            .setMessage("Overlay Foundry will compile "+(color==null?"the selected theme's eligible public resources":color)+" for "+target+
                ", sign locally, and use Android's package manager through your granted root session to install only the generated overlay. "+
                (apply?"It then enables the verified overlay.":"It preserves the prior enable state, or leaves a new overlay disabled.")+
                " Android still checks overlay permissions. If application fails, Foundry verifies or restores the previous overlay state.")
            .setPositiveButton(label,(d,w)->compileNow(host,theme,target,color,apply,done))
            .setNegativeButton(android.R.string.cancel,null).show();
    }
    private static void compileNow(Activity host,String theme,String target,String color,boolean apply,Runnable done){
        ProgressDialog progress=new ProgressDialog(host);progress.setMessage("Verifying root and selected target…");progress.setCancelable(false);progress.show();
        new Thread(()->{
            try{
                Map<String,String> input=color==null?DeviceThemeCompiler.themeResources(host,theme,target):Collections.singletonMap("color/preview_accent",color);
                String result=FoundryRootTransaction.compileAndInstall(host.getApplicationContext(),theme,target,input,apply,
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
                        if(!DeviceThemeCompiler.verifiedInstalled(host,pkg,target))throw new java.io.IOException("Signer or local record changed");
                        int user=android.os.Process.myUid()/100000;
                        OmsReadOnlyProbe.FoundryStatus state=OmsReadOnlyProbe.foundryStatus(user,pkg,target);
                        if(enabled&&state.conflict!=null)throw new java.io.IOException(state.conflict);
                        result=OmsReadOnlyProbe.setGenerated(Build.VERSION.SDK_INT,user,pkg,target,enabled);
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
