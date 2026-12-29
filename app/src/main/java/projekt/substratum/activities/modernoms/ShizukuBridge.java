/* CRONCH Labs, GPL-3.0-or-later. */
package projekt.substratum.activities.modernoms;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import java.io.*;
import rikka.shizuku.Shizuku;
import projekt.substratum.modernoms.OmsReadOnlyProbe;

public final class ShizukuBridge {
    private static Context context;
    private static volatile IFoundryShell shell;
    private static volatile int uid=-1;
    private static boolean binding,failedBinding;
    private static Runnable onChange;
    private static final int REQUEST=1031;
    private ShizukuBridge(){}
    private static final ServiceConnection connection=new ServiceConnection(){
        @Override public void onServiceConnected(ComponentName name,IBinder binder){
            binding=false;failedBinding=false;
            if(binder==null||!binder.pingBinder())return;
            try{
                int actual=Shizuku.getUid();if(actual!=0&&actual!=2000)return;
                IFoundryShell remote=IFoundryShell.Stub.asInterface(binder);
                binder.linkToDeath(()->new Handler(Looper.getMainLooper()).post(ShizukuBridge::clear),0);
                shell=remote;uid=actual;
                OmsReadOnlyProbe.setTransport(new OmsReadOnlyProbe.Transport(){
                    public int uid(){return actual;}
                    public OmsReadOnlyProbe.Result execute(String command,byte[] bytes,int seconds)throws Exception{return invoke(remote,command,bytes,seconds);}
                });changed();
            }catch(Exception ex){clear();}
        }
        @Override public void onServiceDisconnected(ComponentName name){clear();}
    };
    public static void initialize(Context c,Runnable listener){
        if(listener!=null)onChange=listener;
        if(context!=null){if(shell!=null&&!connected())clear();connectGranted();return;}
        context=c.getApplicationContext();
        Shizuku.addBinderReceivedListenerSticky(()->{failedBinding=false;connectGranted();});
        Shizuku.addBinderDeadListener(ShizukuBridge::clear);
        Shizuku.addRequestPermissionResultListener((code,grant)->{if(code==REQUEST){if(grant==PackageManager.PERMISSION_GRANTED){failedBinding=false;connectGranted();}else changed();}});
        connectGranted();
    }
    private static void changed(){if(onChange!=null)new Handler(Looper.getMainLooper()).post(onChange);}
    private static void clear(){shell=null;uid=-1;binding=false;OmsReadOnlyProbe.setTransport(null);changed();}
    public static boolean connected(){try{return shell!=null&&shell.asBinder().pingBinder()&&Shizuku.pingBinder()&&Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED;}catch(Exception ex){return false;}}
    public static boolean pending(){return binding;}
    public static String status(){
        if(connected())return uid==2000?"Shizuku • shell UID 2000 • connected":"Shizuku • root UID 0 • connected";
        try{if(!Shizuku.pingBinder())return "Shizuku not running";if(Shizuku.getVersion()<13)return "Shizuku v13 or newer required";if(Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED)return "Shizuku permission required";return binding?"Shizuku connecting…":failedBinding?"Shizuku service not connected; tap to retry":"Shizuku available; tap to connect";}catch(Exception e){return "Shizuku unavailable";}
    }
    public static void request(Context c){
        initialize(c,null);
        try{if(!Shizuku.pingBinder()||Shizuku.getVersion()<13)return;if(Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED){failedBinding=false;connectGranted();}else Shizuku.requestPermission(REQUEST);}catch(Exception ignored){}
    }
    private static void connectGranted(){
        if(context==null||binding||connected()||failedBinding)return;
        try{
            if(!Shizuku.pingBinder()||Shizuku.getVersion()<13||Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED)return;
            binding=true;
            Shizuku.bindUserService(new Shizuku.UserServiceArgs(new ComponentName(context,NativeShellService.class.getName())).tag("foundry_oms_"+(android.os.Process.myUid()/100000)).processNameSuffix("foundry_oms").daemon(false).version(1037),connection);
            new Handler(Looper.getMainLooper()).postDelayed(()->{if(binding&&!connected()){binding=false;failedBinding=true;changed();}},12000);
        }catch(Exception e){binding=false;failedBinding=true;changed();}
    }
    private static OmsReadOnlyProbe.Result invoke(IFoundryShell remote,String command,byte[] bytes,int seconds)throws Exception{
        if(shell!=remote||Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED)throw new IOException("Shizuku connection or permission lost");
        ParcelFileDescriptor input=null;Thread writer=null;
        if(bytes!=null){
            ParcelFileDescriptor[] pipe=ParcelFileDescriptor.createPipe();input=pipe[0];
            writer=new Thread(()->{try(OutputStream out=new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])){out.write(bytes);}catch(Exception ignored){}});writer.setDaemon(true);writer.start();
        }
        try{
            // Service independently validates commands and exact caller user.
            Bundle reply=remote.execute(command,input,seconds);
            return new OmsReadOnlyProbe.Result(reply.getInt("code",-1),reply.getString("out",""),reply.getString("err",""));
        }finally{if(input!=null)input.close();if(writer!=null)writer.join(2000);}
    }
}
