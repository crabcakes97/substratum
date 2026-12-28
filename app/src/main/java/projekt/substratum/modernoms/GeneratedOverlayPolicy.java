/* CRONCH Labs / crabcakes97. SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.modernoms;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

/** Direct OMS dump evidence. Based on Android 16 OverlayManagerSettings.dumpSettingsItem;
 * no mutation here. Missing, duplicated or contradictory fields fail closed. */
public final class GeneratedOverlayPolicy {
    private GeneratedOverlayPolicy(){}
    private static final Pattern FIELD=Pattern.compile("^\\s*(mPackageName|mOverlayName|mUserId|mTargetPackageName|mTargetOverlayableName|mState|mIsEnabled|mIsMutable|mCategory|mIsFabricated)[.\\s]*:\\s*(.*?)\\s*$");
    private static String match(Map<String,String> fields,String key,String expected){
        String actual=fields.get(key);if(expected.equals(actual))return null;
        return "Native dump "+key+" expected "+expected+", got "+(actual==null?"missing":actual);
    }
    public static String check(String output,String pkg,String target,int user,boolean state){
        if(output==null||output.length()>262144)return "Native dump unavailable";
        Map<String,String> fields=new HashMap<>();
        for(String line:output.split("\\R")){
            Matcher m=FIELD.matcher(line);
            if(m.matches()&&fields.put(m.group(1),m.group(2))!=null)return "Native dump contains multiple "+m.group(1)+" entries";
        }
        String[][] expected={{"mPackageName",pkg},{"mOverlayName","null"},{"mUserId",String.valueOf(user)},
            {"mTargetPackageName",target},{"mState",state?"STATE_ENABLED":"STATE_DISABLED"},{"mIsEnabled",String.valueOf(state)},
            {"mIsMutable","true"},{"mCategory","org.cronch.generated.public_resources"},{"mIsFabricated","false"}};
        for(String[] row:expected){String error=match(fields,row[0],row[1]);if(error!=null)return error;}
        String group=fields.get("mTargetOverlayableName");
        if(group==null||group.equals("null")||!group.matches("[A-Za-z0-9_.-]+"))return "Native dump did not confirm an explicit target overlayable group";
        return null;
    }
}
