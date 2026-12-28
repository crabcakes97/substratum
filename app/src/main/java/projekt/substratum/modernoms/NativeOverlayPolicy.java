/* CRONCH Labs, GPL-3.0-or-later. */
package projekt.substratum.modernoms;
import java.util.*;
import java.util.regex.*;

public final class NativeOverlayPolicy {
    private NativeOverlayPolicy() {}
    private static final String PACKAGE="(?:android|[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+)";
    private static final Pattern ID=Pattern.compile(PACKAGE+"(?::[A-Za-z0-9_.-]+)?");
    public static boolean validId(String value){return value!=null&&ID.matcher(value).matches();}
    public static boolean validPackage(String value){return value!=null&&value.matches(PACKAGE);}
    private static final Pattern FIELD=Pattern.compile("^\\s*(mPackageName|mOverlayName|mUserId|mTargetPackageName|mState|mIsEnabled|mIsMutable|mIsFabricated)[.\\s]*:\\s*(.*?)\\s*$");
    public static String check(String output,OmsInventory.Entry e) {
        if(e==null||e.state==OmsInventory.State.UNKNOWN||!validId(e.identifier())||!validPackage(e.target)||e.user<0||output==null||output.length()>262144)return "Invalid or unmapped overlay";
        Map<String,String> fields=new HashMap<>();
        for(String line:output.split("\\R")){Matcher m=FIELD.matcher(line);if(m.matches()&&fields.put(m.group(1),m.group(2))!=null)return "Multiple native entries";}
        boolean on=e.state==OmsInventory.State.ENABLED;
        String[][] expected={{"mPackageName",e.packageName},{"mOverlayName",e.fabricatedName==null?"null":e.fabricatedName},{"mUserId",String.valueOf(e.user)},{"mTargetPackageName",e.target},{"mState",on?"STATE_ENABLED":"STATE_DISABLED"},{"mIsEnabled",String.valueOf(on)},{"mIsMutable","true"},{"mIsFabricated",String.valueOf(e.fabricatedName!=null)}};
        for(String[] r:expected)if(!r[1].equals(fields.get(r[0])))return "Native "+r[0]+" is not eligible: "+fields.get(r[0]);
        return null;
    }
    /** Allow only exact OMS commands and Foundry's existing package installer. No arbitrary shell. */
    public static String[] command(String command,int user,boolean input) {
        if(command==null||command.length()>512||user<0)throw new IllegalArgumentException("Invalid command");
        String[] a=command.split(" ", -1);
        if(!input&&(command.equals("/system/bin/id -u")||command.equals("/system/bin/service check overlay")||command.equals("/system/bin/cmd overlay help")))return a;
        if(a.length>=5&&a[0].equals("/system/bin/cmd")&&a[1].equals("overlay")&&a[3].equals("--user")&&a[4].equals(String.valueOf(user))&&!input){
            if(a[2].equals("list")&&(a.length==5||a.length==6&&validPackage(a[5])))return a;
            if(a.length==6&&Arrays.asList("dump","enable","disable").contains(a[2])&&validId(a[5]))return a;
            if(a.length==7&&a[2].equals("dump")&&a[5].equals("category")&&validId(a[6]))return a;
        }
        if(a.length==9&&a[0].equals("/system/bin/pm")&&a[1].equals("install")&&input){
            try{if(FoundryInstallPlan.install(user,a[6],Integer.parseInt(a[8])).equals(command))return a;}catch(Exception ignored){}
        }
        if(a.length==5&&!input&&FoundryInstallPlan.generated(a[4])&&FoundryInstallPlan.uninstallNew(user,a[4]).equals(command))return a;
        throw new IllegalArgumentException("Command not in native overlay plan");
    }
}
