/* CRONCH Labs / crabcakes97; SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.activities.modernoms;

import android.content.Context;
import android.os.Build;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import projekt.substratum.modernoms.FoundryInstallPlan;
import projekt.substratum.modernoms.OmsReadOnlyProbe;

/** One explicitly approved compiler transaction. Uses Android's ordinary package
 * installer over an already authorized root command; never changes native
 * overlayable policies, package-manager verification, or unrelated overlays. */
public final class FoundryRootTransaction {
    private FoundryRootTransaction(){}
    public interface Progress{void update(String step);}
    private static final class Result{
        final int code;final String output;
        Result(int code,String output){this.code=code;this.output=output;}
        boolean succeeded(){return FoundryInstallPlan.success(code,output);}
        String detail(){String s=output.trim();return "exit "+code+(s.isEmpty()?"":": "+s.substring(0,Math.min(600,s.length())));}
    }
    private static Result rootCommand(String command,byte[] bytes,int timeout)throws Exception{
        OmsReadOnlyProbe.Result remote=OmsReadOnlyProbe.transportCommand(command,bytes,timeout);
        if(remote!=null)return new Result(remote.code,remote.out+"\n"+remote.err);
        Process p=new ProcessBuilder("su","-c",command).redirectErrorStream(true).start();
        ByteArrayOutputStream capture=new ByteArrayOutputStream();final boolean[] overflow={false},writeFailed={false};
        Thread reader=new Thread(()->{
            try(InputStream in=p.getInputStream()){
                byte[] b=new byte[4096];for(int n;(n=in.read(b))!=-1;){
                    if(capture.size()+n>65536){overflow[0]=true;p.destroyForcibly();return;}capture.write(b,0,n);
                }
            }catch(IOException e){overflow[0]=true;}
        },"Foundry package-manager output");
        Thread writer=new Thread(()->{
            try(OutputStream out=p.getOutputStream()){if(bytes!=null)out.write(bytes);}
            catch(IOException e){writeFailed[0]=true;}
        },"Foundry package-manager input");
        reader.setDaemon(true);writer.setDaemon(true);reader.start();writer.start();
        try{
            if(!p.waitFor(timeout,TimeUnit.SECONDS)){p.destroyForcibly();throw new IOException("Native package manager timed out; inspect installed package before retrying");}
            reader.join(4000);writer.join(4000);
            if(reader.isAlive()||writer.isAlive()||overflow[0])throw new IOException("Native package-manager output incomplete");
            String out=new String(capture.toByteArray(),StandardCharsets.UTF_8);
            if(writeFailed[0]&&p.exitValue()==0)throw new IOException("Compiler APK stream did not finish");
            return new Result(p.exitValue(),out);
        }finally{p.destroy();}
    }
    private static void verifyRoot()throws Exception{
        Result uid=rootCommand("/system/bin/id -u",null,45);
        if(!OmsReadOnlyProbe.uidAccepted(uid.code,uid.output))throw new IOException("Backend not authorized: "+uid.detail());
    }
    private static byte[] verifiedBytes(Context c,DeviceThemeCompiler.Compilation a)throws Exception{
        DeviceThemeCompiler.verifyArchive(c,a);
        byte[] bytes;try(InputStream in=new FileInputStream(a.apk);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[8192];for(int n;(n=in.read(b))!=-1;){if(out.size()+n>16*1024*1024)throw new IOException("Generated APK exceeds bound");out.write(b,0,n);}bytes=out.toByteArray();
        }
        StringBuilder sha=new StringBuilder();
        for(byte v:MessageDigest.getInstance("SHA-256").digest(bytes))sha.append(String.format(java.util.Locale.ROOT,"%02x",v&255));
        if(!a.apkSha.equals(sha.toString()))throw new IOException("Compiler APK bytes changed after verification");
        return bytes;
    }
    private static void install(Context c,DeviceThemeCompiler.Compilation a,int user)throws Exception{
        verifyRoot();byte[] bytes=verifiedBytes(c,a);
        Result result=rootCommand(FoundryInstallPlan.install(user,a.id,bytes.length),bytes,120);
        if(!result.succeeded())throw new IOException("Android PackageManager refused installation: "+result.detail());
        for(int i=0;i<5;i++){if(DeviceThemeCompiler.installedMatches(c,a)){DeviceThemeCompiler.register(c,a);return;}Thread.sleep(250);}
        throw new IOException("Android reported success, but installed package bytes, version or signer did not verify");
    }
    private static void set(Context c,String id,String target,int user,boolean enabled)throws Exception{
        if(!DeviceThemeCompiler.verifiedInstalled(c,id,target))throw new IOException("Local installed overlay ownership changed");
        String result=OmsReadOnlyProbe.setGenerated(Build.VERSION.SDK_INT,user,id,target,enabled);
        if(!result.equals("Verified OMS state: "+(enabled?"ENABLED":"DISABLED")))throw new IOException(result);
    }
    private static String rollback(Context c,DeviceThemeCompiler.Compilation attempted,
                                   DeviceThemeCompiler.InstalledRecord previous,boolean priorEnabled,int user){
        try{
            // A PackageManager failure can leave the previous APK intact.
            if(previous!=null&&DeviceThemeCompiler.verifiedInstalled(c,previous.id,previous.target)
                    &&DeviceThemeCompiler.installedRecord(c,previous.id).version==previous.version){
                set(c,previous.id,previous.target,user,priorEnabled);return "Prior package and OMS state verified unchanged";
            }
            if(!DeviceThemeCompiler.installedMatches(c,attempted)){
                if(previous==null&&!DeviceThemeCompiler.packageExists(c,attempted.id))return "No generated overlay installed";
                return "Native outcome uncertain; inspect Manager; no unverified package changed";
            }
            if(previous!=null){
                // Recompile previous approved values at a higher version. No
                // downgrade/force flag; the normal PackageManager still decides.
                DeviceThemeCompiler.Compilation restored=DeviceThemeCompiler.compile(c,previous.theme,previous.target,previous.values);
                install(c,restored,user);set(c,restored.id,restored.target,user,priorEnabled);
                return "Prior resource values and OMS state restored";
            }
            // Only remove a *new* exact compiler-signed APK created by this
            // confirmed transaction, never an earlier or unrelated package.
            verifyRoot();
            if(!DeviceThemeCompiler.installedMatches(c,attempted))return "New package changed; rollback refused";
            Result remove=rootCommand(FoundryInstallPlan.uninstallNew(user,attempted.id),null,45);
            if(!remove.succeeded()||DeviceThemeCompiler.packageExists(c,attempted.id))return "New generated package rollback not verified: "+remove.detail();
            DeviceThemeCompiler.forget(c,attempted.id);
            return "New generated overlay removed by native PackageManager";
        }catch(Exception e){return "Rollback not verified: "+e.getMessage();}
    }
    public static synchronized String compileAndInstall(Context c,String theme,String target,Map<String,String> values,boolean apply,Progress progress)throws Exception{
        try(OmsReadOnlyProbe.Session ignored=OmsReadOnlyProbe.pin()){
        int user=android.os.Process.myUid()/100000;
        verifyRoot();String id=DeviceThemeCompiler.packageFor(theme,target);
        OmsReadOnlyProbe.FoundryStatus state=OmsReadOnlyProbe.foundryStatus(user,id,target);
        if(apply&&state.conflict!=null)throw new IOException(state.conflict);
        DeviceThemeCompiler.InstalledRecord previous=null;boolean priorEnabled=state.enabled;
        if(DeviceThemeCompiler.packageExists(c,id)){
            if(!state.exists||!DeviceThemeCompiler.verifiedInstalled(c,id,target))throw new IOException("Installed generated package exists without exact local ownership/state; refusing replacement");
            previous=DeviceThemeCompiler.installedRecord(c,id);
            if(previous==null||previous.values.isEmpty())throw new IOException("Previous resource values missing; refusing replacement without rollback data");
        }else if(state.exists)throw new IOException("Native overlay state exists without matching installed package");
        progress.update("Inspecting public resources and compiling with Android AAPT2…");
        DeviceThemeCompiler.Compilation a=DeviceThemeCompiler.compile(c,theme,target,values);
        try{
            progress.update("Verifying signed resource APK and installing through Android PackageManager…");
            install(c,a,user);
            progress.update("Checking native overlay state…");
            set(c,id,target,user,apply||priorEnabled);
            return "Compiled, signature verified, installed; native OMS "+(apply||priorEnabled?"ENABLED":"DISABLED");
        }catch(Exception e){
            progress.update("Checking rollback…");
            String restored=rollback(c,a,previous,priorEnabled,user);
            throw new IOException(e.getMessage()+"\n"+restored,e);
        }
    }
    }
    /** Explicit uninstall of one verified Foundry-owned package only. */
    public static synchronized String uninstallOwned(Context c,String id,String target)throws Exception{
        try(OmsReadOnlyProbe.Session ignored=OmsReadOnlyProbe.pin()){
        int user=android.os.Process.myUid()/100000;verifyRoot();
        if(!DeviceThemeCompiler.verifiedInstalled(c,id,target))throw new IOException("Only a locally generated and signer-verified Foundry overlay may be uninstalled");
        OmsReadOnlyProbe.FoundryStatus state=OmsReadOnlyProbe.foundryStatus(user,id,target);
        if(!state.exists)throw new IOException("Native state not verified");
        if(state.enabled)set(c,id,target,user,false);
        try{
            if(!DeviceThemeCompiler.verifiedInstalled(c,id,target))throw new IOException("Overlay ownership changed");
            Result remove=rootCommand(FoundryInstallPlan.uninstallNew(user,id),null,45);
            if(remove.succeeded()&&!DeviceThemeCompiler.packageExists(c,id)){
                DeviceThemeCompiler.forget(c,id);return "Foundry overlay uninstalled by Android PackageManager";
            }
            throw new IOException("Android uninstall not verified: "+remove.detail());
        }catch(Exception ex){
            if(state.enabled&&DeviceThemeCompiler.verifiedInstalled(c,id,target)){
                try{set(c,id,target,user,true);}catch(Exception restore){throw new IOException(ex.getMessage()+"; prior enable state not restored: "+restore.getMessage());}
            }
            throw ex;
        }
    }

    }
}
