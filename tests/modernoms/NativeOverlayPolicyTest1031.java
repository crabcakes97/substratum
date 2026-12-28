package projekt.substratum.modernoms;
public final class NativeOverlayPolicyTest1031 {
    static int n;
    static void yes(boolean value){n++;if(!value)throw new AssertionError("case "+n);}
    static boolean permits(String c,int user,boolean input){try{NativeOverlayPolicy.command(c,user,input);return true;}catch(Exception e){return false;}}
    public static void main(String[] args){
        yes(permits("/system/bin/id -u",0,false));
        yes(permits("/system/bin/service check overlay",0,false));
        yes(permits("/system/bin/cmd overlay help",0,false));
        yes(permits("/system/bin/cmd overlay list --user 0",0,false));
        yes(permits("/system/bin/cmd overlay dump --user 0 com.example.overlay",0,false));
        yes(permits("/system/bin/cmd overlay enable --user 0 com.example.overlay",0,false));
        yes(permits("/system/bin/cmd overlay disable --user 0 com.example.overlay",0,false));
        yes(!permits("/system/bin/cmd overlay enable-exclusive --user 0 com.example.overlay",0,false));
        yes(!permits("/system/bin/cmd overlay enable --user 10 com.example.overlay",0,false));
        yes(!permits("/system/bin/cmd overlay enable --user 0 com.example.overlay;id",0,false));
        yes(!permits("/system/bin/cmd overlay enable --user 0 com.example.overlay\n",0,false));
        yes(!permits("/system/bin/sh -c id",0,false));
        yes(!permits("/system/bin/pm install -r --user 0 --pkg com.other.app -S 500",0,true));
        String pkg="org.cronch.foundry1028.o94a9f9db0bc54ec4294aa2c8";
        yes(permits(FoundryInstallPlan.install(0,pkg,500),0,true));
        yes(!permits(FoundryInstallPlan.install(0,pkg,500),0,false));
        yes(permits(FoundryInstallPlan.uninstallNew(0,pkg),0,false));
        yes(!permits("/system/bin/pm uninstall --user 0 com.android.settings",0,false));
        String data="com.example.target\n[ ] com.example.overlay\n";
        OmsInventory.Entry e=OmsInventory.parse(0,0,data).get(0);
        String dump="mPackageName: com.example.overlay\nmOverlayName: null\nmUserId: 0\nmTargetPackageName: com.example.target\nmState: STATE_DISABLED\nmIsEnabled: false\nmIsMutable: true\nmIsFabricated: false\n";
        yes(NativeOverlayPolicy.check(dump,e)==null);
        yes(NativeOverlayPolicy.check(dump.replace("mIsMutable: true","mIsMutable: false"),e)!=null);
        yes(NativeOverlayPolicy.check(dump.replace("mUserId: 0","mUserId: 10"),e)!=null);
        yes(NativeOverlayPolicy.check(dump.replace("STATE_DISABLED","STATE_NO_IDMAP"),e)!=null);
        yes(NativeOverlayPolicy.check(dump+"mIsMutable: true\n",e)!=null);
        yes(NativeOverlayPolicy.check(dump.replace("com.example.target","com.example.other"),e)!=null);
        System.out.println("PASS "+n+" bounded native backend and exact mutable overlay checks");
    }
}
