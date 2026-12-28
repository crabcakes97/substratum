package projekt.substratum.modernoms;
public final class FoundryTransactionPolicy1028Test {
    private static final String ID="org.cronch.foundry1028.o94a9f9db0bc54ec4294aa2c8",TARGET="org.cronch.fixtures.colorpreview",GROUP="CronchPublic",CATEGORY="org.cronch.generated.public_resources";
    private static int n;
    static void check(boolean v){n++;if(!v)throw new AssertionError("check "+n);}
    static void reject(Runnable f){try{f.run();throw new AssertionError("Expected refusal");}catch(IllegalArgumentException expected){n++;}}
    public static void main(String[] args)throws Exception{
        String tree="N: android=http://schemas.android.com/apk/res/android (line=1)\n  E: manifest (line=1)\n    A: package=\""+ID+"\" (Raw: \""+ID+"\")\n      E: uses-sdk (line=1)\n      E: overlay (line=1)\n"
            +"        A: http://schemas.android.com/apk/res/android:targetPackage(0x01010021)=\""+TARGET+"\" (Raw: \""+TARGET+"\")\n        A: http://schemas.android.com/apk/res/android:category(0x010103e8)=\""+CATEGORY+"\" (Raw: \""+CATEGORY+"\")\n        A: http://schemas.android.com/apk/res/android:targetName(0x0101044d)=\""+GROUP+"\" (Raw: \""+GROUP+"\")\n        A: http://schemas.android.com/apk/res/android:isStatic(0x0101055a)=false\n        A: http://schemas.android.com/apk/res/android:resourcesMap(0x01010609)=@0x7f020000\n"
            +"      E: application (line=1)\n        A: http://schemas.android.com/apk/res/android:hasCode(0x0101000c)=false\n        A: http://schemas.android.com/apk/res/android:allowBackup(0x01010280)=false\n          E: meta-data (line=1)\n";
        check(FoundryManifestPolicy.verify(tree,ID,TARGET,GROUP,CATEGORY));
        for(String bad:new String[]{tree.replace(TARGET,"com.android.systemui"),tree.replace(ID,"org.cronch.bad"),tree.replace(GROUP,"Other"),tree.replace(CATEGORY,"android.theme.customization"),tree.replace("isStatic(0x0101055a)=false","isStatic(0x0101055a)=true"),tree.replace("hasCode(0x0101000c)=false","hasCode(0x0101000c)=true"),tree.replace("@0x7f020000","@null"),tree+"      E: uses-permission (line=1)\n",tree+"        E: activity (line=1)\n",tree+"    A: package=\""+ID+"\"\n",""})
            check(!FoundryManifestPolicy.verify(bad,ID,TARGET,GROUP,CATEGORY));
        if(args.length>0){String d=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(args[0])),java.nio.charset.StandardCharsets.UTF_8);check(FoundryManifestPolicy.verify(d,ID,TARGET,GROUP,CATEGORY));}
        String install=FoundryInstallPlan.install(0,ID,4096);
        // Regression: Android 16 rejects the bare '-' as an unknown option.
        // Empty positional args (with -S) are the supported stdin install path.
        check(install.equals("/system/bin/pm install -r --user 0 --pkg "+ID+" -S 4096"));
        check(!install.endsWith(" -"));
        check(FoundryInstallPlan.install(10,ID,16777216).equals("/system/bin/pm install -r --user 10 --pkg "+ID+" -S 16777216"));
        check(FoundryInstallPlan.install(10,ID,1024).contains("--user 10"));
        check(!install.contains(" -d ")&&!install.contains(" -g ")&&!install.contains(" -t ")&&!install.contains("--force"));
        check(FoundryInstallPlan.uninstallNew(0,ID).equals("/system/bin/pm uninstall --user 0 "+ID));
        reject(()->FoundryInstallPlan.install(-1,ID,10));reject(()->FoundryInstallPlan.install(0,ID,0));reject(()->FoundryInstallPlan.install(0,ID,16777217));
        reject(()->FoundryInstallPlan.install(0,"org.cronch.generated.o94a9f9db0bc54ec4294aa2c8",1));reject(()->FoundryInstallPlan.install(0,"com.android.systemui",1));reject(()->FoundryInstallPlan.install(0,"org.cronch.foundry.o94a9f9db0bc54ec4294aa2c8",1));
        reject(()->FoundryInstallPlan.install(0,ID+";echo 1",1));reject(()->FoundryInstallPlan.uninstallNew(0,"com.android.systemui"));
        check(FoundryInstallPlan.success(0,"Success\n"));check(!FoundryInstallPlan.success(1,"Success"));check(!FoundryInstallPlan.success(0,"Not Success"));check(!FoundryInstallPlan.success(0,"Failure [INSTALL_FAILED]"));
        System.out.println("PASS "+n+" exact manifest/package-manager eligibility assertions");
    }
}
