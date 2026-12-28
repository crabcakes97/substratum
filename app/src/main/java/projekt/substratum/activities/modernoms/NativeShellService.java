/* CRONCH Labs, GPL-3.0-or-later. */
package projekt.substratum.activities.modernoms;

import android.os.Binder;
import android.content.Context;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import projekt.substratum.modernoms.NativeOverlayPolicy;
import projekt.substratum.modernoms.SystemPalettePolicy;

/** Shizuku UserService, started only through the official user-granted API.
 * The Binder interface accepts the bounded Foundry command grammar, not a shell script. */
public final class NativeShellService extends IFoundryShell.Stub {
    private final int callerUid;
    public NativeShellService(Context c){callerUid=c.getApplicationInfo().uid;}
    @Override public void destroy(){int uid=Binder.getCallingUid();if(uid==0||uid==2000||uid==callerUid)android.os.Process.killProcess(android.os.Process.myPid());}
    private static final int LIMIT=262144;
    @Override public Bundle execute(String command,ParcelFileDescriptor input,int timeout) {
        Bundle result=new Bundle();result.putInt("code",-1);result.putString("out","");result.putString("err","");
        Process process=null;
        try {
            int serviceUid=android.os.Process.myUid();if(serviceUid!=0&&serviceUid!=2000)throw new SecurityException("Unexpected service UID");
            int uid=Binder.getCallingUid();
            if(uid!=callerUid||callerUid<10000)throw new SecurityException("Unexpected caller identity");
            int user=uid/100000;
            String[] args;
            if(command!=null&&command.startsWith("culr ")){
                if(input!=null)throw new SecurityException("Palette does not accept input streams");
                args=SystemPalettePolicy.command(command,user);
                String expected=SystemPalettePolicy.expected(command);
                if(expected!=null){
                    if(!"0".equals(small("/system/bin/am","get-current-user").trim())||
                        !SystemPalettePolicy.singlePrimaryUser(small("/system/bin/pm","list","users"))||
                        !expected.equals(SystemPalettePolicy.outputValue(small("/system/bin/settings","--user","0","get","secure",SystemPalettePolicy.SETTING))))
                        throw new SecurityException("Palette state or user changed");
                }
            }else args=NativeOverlayPolicy.command(command,user,input!=null);
            final int expected=input==null?0:Integer.parseInt(args[8]);
            if(timeout<1||timeout>120)throw new IOException("Timeout outside allowed range");
            process=new ProcessBuilder(args).start();
            final Process p=process;
            byte[][] streams={new byte[0],new byte[0]};
            boolean[] failed={false,false,false};
            Thread stdout=new Thread(()->{try{streams[0]=capture(p.getInputStream());}catch(Exception e){failed[0]=true;p.destroyForcibly();}});
            Thread stderr=new Thread(()->{try{streams[1]=capture(p.getErrorStream());}catch(Exception e){failed[1]=true;p.destroyForcibly();}});
            Thread writer=new Thread(()->{try(OutputStream out=p.getOutputStream()){
                if(input!=null)try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(input)){
                    int n,total=0;byte[] b=new byte[8192];while((n=in.read(b))!=-1){total+=n;if(total>expected)throw new IOException("Input exceeds declared size");out.write(b,0,n);}if(total!=expected)throw new IOException("Incomplete APK stream");
                }
            }catch(Exception e){failed[2]=true;p.destroyForcibly();}});
            stdout.setDaemon(true);stderr.setDaemon(true);writer.setDaemon(true);stdout.start();stderr.start();writer.start();
            if(!p.waitFor(timeout,TimeUnit.SECONDS)){p.destroyForcibly();throw new IOException("Native operation timed out");}
            stdout.join(2500);stderr.join(2500);writer.join(2500);
            if(stdout.isAlive()||stderr.isAlive()||writer.isAlive()||failed[0]||failed[1]||failed[2])throw new IOException("Native stream incomplete");
            result.putInt("code",p.exitValue());result.putString("out",new String(streams[0],StandardCharsets.UTF_8));result.putString("err",new String(streams[1],StandardCharsets.UTF_8));
        }catch(Exception e){result.putString("err",String.valueOf(e.getMessage()));}
        finally{if(process!=null)process.destroy();if(input!=null)try{input.close();}catch(Exception ignored){}}
        return result;
    }
    private static String small(String... args)throws Exception{
        Process p=new ProcessBuilder(args).redirectErrorStream(true).start();
        try{
            if(!p.waitFor(5,TimeUnit.SECONDS)||p.exitValue()!=0)throw new IOException("Palette preflight unavailable");
            return new String(capture(p.getInputStream()),StandardCharsets.UTF_8);
        }finally{p.destroyForcibly();}
    }
    private static byte[] capture(InputStream in)throws IOException{
        try(InputStream stream=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            int n;byte[] b=new byte[4096];while((n=stream.read(b))!=-1){if(out.size()+n>LIMIT/2)throw new IOException("Native output exceeds cap");out.write(b,0,n);}return out.toByteArray();
        }
    }
}
