package projekt.substratum.modernoms;
public final class GeneratedOverlayPolicyTest {
    private static String p="org.cronch.generated.o94a9f9db0bc54ec4294aa2c8",t="org.cronch.fixtures.colorpreview";
    private static String dump=p+":0 {\n  mPackageName...........: "+p+"\n  mOverlayName...........: null\n  mUserId................: 0\n  mTargetPackageName.....: "+t+"\n  mTargetOverlayableName.: CronchPublic\n  mBaseCodePath..........: /data/app/fixture/base.apk\n  mState.................: STATE_DISABLED\n  mIsEnabled.............: false\n  mIsMutable.............: true\n  mPriority..............: 2147483647\n  mCategory..............: org.cronch.generated.public_resources\n  mIsFabricated..........: false\n}\n";
    private static int n;
    private static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
    public static void main(String[] args){
        check(GeneratedOverlayPolicy.check(dump,p,t,0,false)==null);
        check(GeneratedOverlayPolicy.check(dump.replace("STATE_DISABLED","STATE_ENABLED").replace("mIsEnabled.............: false","mIsEnabled.............: true"),p,t,0,true)==null);
        for(String bad:new String[]{
            dump.replace("mIsMutable.............: true","mIsMutable.............: false"),
            dump.replace("mUserId................: 0","mUserId................: 10"),
            dump.replace(t,"com.android.systemui"),
            dump.replace(p,"org.cronch.generated.someother"),
            dump.replace("CronchPublic","null"),
            dump.replace("org.cronch.generated.public_resources","android.theme.customization.accent_color"),
            dump.replace("mIsFabricated..........: false","mIsFabricated..........: true"),
            dump.replace("mOverlayName...........: null","mOverlayName...........: someName"),
            dump.replace("STATE_DISABLED","STATE_NO_IDMAP"),
            dump.replace("mIsEnabled.............: false","mIsEnabled.............: true"),
            dump+dump,
            ""})check(GeneratedOverlayPolicy.check(bad,p,t,0,false)!=null);
        System.out.println("PASS "+n+" exact Android 16 generated-overlay dump eligibility assertions");
    }
}
