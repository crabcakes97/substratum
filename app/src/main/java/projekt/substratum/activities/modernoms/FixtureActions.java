/* CRONCH Labs / crabcakes97; SPDX-License-Identifier: GPL-3.0-or-later. */
package projekt.substratum.activities.modernoms;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import java.io.*;
import java.security.MessageDigest;
import java.util.Locale;
import projekt.substratum.modernoms.OmsReadOnlyProbe;
/** Only the three known, signed CRONCH demonstration packages are eligible for built-in install or apply. */
public final class FixtureActions {
    private FixtureActions(){}
    public static final String TARGET="org.cronch.fixtures.colorpreview";
    public static final String THEME="org.cronch.fixtures.purpletheme";
    public static final String OVERLAY="org.cronch.fixtures.purpletheme.overlay";
    private static final String CERT="e533a812fc04fa37eeeda7d2161462134f031b80287fc5a95b5044bf30e3b37e";
    private static final String[] PKGS={TARGET,THEME,OVERLAY};
    private static final String[] FILES={"CRONCH-Color-Preview.apk","CRONCH-Purple-Theme.apk","CRONCH-Purple-Overlay.apk"};
    private static final String[] SHA={"f30ff0dc65c246659aad8556a2bfe6c9d65d1cae98e4f91d3e456db142ed3bfa","2e0c0ceac3d21f0b8ee626f8d5593330464466369ede26e956e954fb8e6bb8b9","30072ec54343f9649cb4b4634da1ba2134d3513ca73dd11d71d1816e2a3f7d75"};
    private static String hex(byte[] bytes){StringBuilder b=new StringBuilder();for(byte v:bytes)b.append(String.format(Locale.ROOT,"%02x",v&255));return b.toString();}
    public static boolean verified(Context c,String pkg){
        try{
            android.content.pm.PackageInfo p=c.getPackageManager().getPackageInfo(pkg,PackageManager.GET_SIGNING_CERTIFICATES);
            if(p.applicationInfo==null||(p.applicationInfo.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0
                    ||p.signingInfo==null||p.signingInfo.hasMultipleSigners())return false;
            android.content.pm.Signature[] ss=p.signingInfo.getApkContentsSigners();
            return ss.length==1&&CERT.equals(hex(MessageDigest.getInstance("SHA-256").digest(ss[0].toByteArray())));
        }catch(Exception ex){return false;}
    }
    public static boolean previewReady(Context c){return verified(c,TARGET)&&verified(c,THEME);}
    public static boolean ready(Context c){for(String p:PKGS)if(!verified(c,p))return false;return true;}
    public static String status(Context c){StringBuilder b=new StringBuilder();for(int i=0;i<PKGS.length;i++)b.append(verified(c,PKGS[i])?"✓ ":"○ ").append(FILES[i]).append('\n');return b.toString();}
    public static void installDialog(Activity host){
        String[] rows=new String[3];for(int i=0;i<3;i++)rows[i]=(verified(host,PKGS[i])?"Installed • ":"Install • ")+FILES[i].replace(".apk","")+(i==2?" (optional legacy overlay)":"");
        new AlertDialog.Builder(host).setTitle("CRONCH Color Preview • two required APKs")
            .setItems(rows,(d,i)->{if(verified(host,PKGS[i])){Toast.makeText(host,"Already installed and signed correctly",Toast.LENGTH_SHORT).show();return;}install(host,i);})
            .setNegativeButton(android.R.string.cancel,null).show();
    }
    private static void install(Activity host,int i){
        if(i<0||i>=FILES.length)return;
        if(!host.getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(host).setTitle("Android package installer")
                .setMessage("Allow Substratum to request installations, then install the selected fixture again.")
                .setPositiveButton("Settings",(d,w)->host.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+host.getPackageName()))))
                .setNegativeButton(android.R.string.cancel,null).show();return;
        }
        try{
            File folder=new File(host.getCacheDir(),"cronch_fixture");
            if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("Cannot create cache");
            File f=new File(folder,FILES[i]);
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            try(InputStream in=host.getAssets().open("cronch_fixture/"+FILES[i]);OutputStream out=new FileOutputStream(f)){
                byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0){out.write(buf,0,n);digest.update(buf,0,n);}
            }
            if(!SHA[i].equals(hex(digest.digest()))){f.delete();throw new IOException("Fixture hash mismatch");}
            Uri uri=FileProvider.getUriForFile(host,host.getPackageName()+".fixturefiles",f);
            host.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(Exception ex){new AlertDialog.Builder(host).setTitle("Install failed").setMessage(ex.getClass().getSimpleName()+": "+ex.getMessage()).setPositiveButton(android.R.string.ok,null).show();}
    }
    public static void changeDialog(Activity host,boolean enable,Runnable done){
        if(!ready(host)){new AlertDialog.Builder(host).setTitle("Install and verify the three fixture packages")
            .setMessage(status(host)).setPositiveButton("Install packages",(d,w)->installDialog(host)).setNegativeButton(android.R.string.cancel,null).show();return;}
        new AlertDialog.Builder(host).setTitle(enable?"Enable CRONCH Purple":"Disable CRONCH Purple")
            .setMessage("Only the signed color preview fixture is affected. Android retains overlayable policy checks.")
            .setPositiveButton(enable?"Enable":"Disable",(d,w)->{
                if(!ready(host)){Toast.makeText(host,"Fixture signature or package changed",Toast.LENGTH_LONG).show();return;}
                android.app.ProgressDialog progress=new android.app.ProgressDialog(host);progress.setMessage("Connecting root and checking native OMS…");progress.setCancelable(false);progress.show();
                new Thread(()->{String result=OmsReadOnlyProbe.setColorFixture(Build.VERSION.SDK_INT,android.os.Process.myUid()/100000,enable);
                    host.runOnUiThread(()->{if(host.isFinishing()||host.isDestroyed())return;progress.dismiss();
                        new AlertDialog.Builder(host).setTitle("CRONCH fixture").setMessage(result).setPositiveButton(android.R.string.ok,(dialog,which)->{if(done!=null)done.run();}).show();});},"CRONCH fixture apply").start();
            }).setNegativeButton(android.R.string.cancel,null).show();
    }
    public static void themeDialog(Activity host){
        new AlertDialog.Builder(host).setTitle("CRONCH Purple • signed fixture")
            .setMessage(status(host)+"\nThis uses the bundled, host-compiled overlay. Use theme actions to compile new public resource overlays.")
            .setItems(new String[]{"Install fixture APKs","Enable Purple","Disable Purple","Open Color Preview"},(d,i)->{
                if(i==0)installDialog(host);else if(i==1||i==2)changeDialog(host,i==1,null);
                else if(verified(host,TARGET)){Intent launch=host.getPackageManager().getLaunchIntentForPackage(TARGET);if(launch!=null)host.startActivity(launch);}
                else installDialog(host);
            }).setNegativeButton(android.R.string.cancel,null).show();
    }
}
