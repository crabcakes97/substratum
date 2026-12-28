/* CRONCH Labs / crabcakes97; SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.modernoms;
/** Bounds the normal PackageManager commands to a compiler-generated namespace,
 * exact user and stream size. No root escalation or installer policy flags here. */
public final class FoundryInstallPlan {
    private FoundryInstallPlan(){}
    public static boolean generated(String id){return id!=null&&id.matches("org\\.cronch\\.foundry1028\\.o[0-9a-f]{24}");}
    public static String install(int user,String pkg,int size){
        require(user,pkg);if(size<=0||size>16*1024*1024)throw new IllegalArgumentException("Unexpected generated APK size");
        // AOSP PackageManagerShellCommand.doRunInstall: no positional APK
        // argument plus -S means read the exact APK size from stdin. A bare
        // trailing '-' can instead reach makeInstallParams as an unknown option.
        return "/system/bin/pm install -r --user "+user+" --pkg "+pkg+" -S "+size;
    }
    public static String uninstallNew(int user,String pkg){
        require(user,pkg);return "/system/bin/pm uninstall --user "+user+" "+pkg;
    }
    private static void require(int user,String pkg){if(user<0||!generated(pkg))throw new IllegalArgumentException("Not a Foundry generated package for an explicit user");}
    public static boolean success(int exit,String output){
        if(exit!=0||output==null)return false;
        for(String line:output.split("\\R"))if("Success".equals(line.trim()))return true;
        return false;
    }
}
