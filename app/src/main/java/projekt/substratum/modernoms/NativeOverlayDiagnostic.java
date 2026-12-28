/* CRONCH Labs, GPL-3.0-or-later. Read-only native OMS diagnostics. */
package projekt.substratum.modernoms;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A native list "---" is ambiguous. A dump may explain it, but never confers
 * permission or changes what an UNKNOWN list row can do. */
public final class NativeOverlayDiagnostic {
    private NativeOverlayDiagnostic() {}
    private static final Pattern FIELD=Pattern.compile("^\\s*(mPackageName|mOverlayName|mTargetPackageName|mUserId|mState)[.\\s]*:\\s*(.*?)\\s*$");
    public static String classify(OmsInventory.Entry e,OmsReadOnlyProbe.Result dump){
        if(e==null||e.state!=OmsInventory.State.UNKNOWN||dump==null)return "Native state unverified";
        String out=dump.out==null?"":dump.out,err=dump.err==null?"":dump.err;
        if(out.contains("Failed transaction")||err.contains("Failed transaction"))return "Native dump failed • Binder transaction failed; exact state unknown";
        if(dump.code!=0)return "Native dump failed • "+dump.diagnosis()+"; exact state unknown";
        if(out.length()>262144)return "Native dump exceeded diagnostic size; exact state unknown";
        Map<String,String> fields=new HashMap<>();
        for(String line:out.split("\\R")){Matcher m=FIELD.matcher(line);if(m.matches()&&fields.put(m.group(1),m.group(2))!=null)return "Native dump ambiguous; exact state unknown";}
        if(!e.packageName.equals(fields.get("mPackageName"))||!(e.fabricatedName==null?"null":e.fabricatedName).equals(fields.get("mOverlayName"))||
           !e.target.equals(fields.get("mTargetPackageName"))||!String.valueOf(e.user).equals(fields.get("mUserId")))return "Native dump did not confirm exact overlay identity; state unknown";
        String state=fields.get("mState");
        if("STATE_NO_IDMAP".equals(state))return "STATE_NO_IDMAP • resource mapping unavailable (cause not established)";
        if("STATE_MISSING_TARGET".equals(state))return "STATE_MISSING_TARGET • target unavailable";
        if("STATE_TARGET_IS_BEING_REPLACED".equals(state)||"STATE_OVERLAY_IS_BEING_REPLACED".equals(state)||"STATE_SYSTEM_UPDATE_UNINSTALL".equals(state))return state+" • transient native state; refresh when stable";
        if("STATE_ENABLED".equals(state)||"STATE_DISABLED".equals(state)||"STATE_ENABLED_IMMUTABLE".equals(state))return "Native list/dump disagree; refresh Manager (no action)";
        if("STATE_UNKNOWN".equals(state))return "STATE_UNKNOWN • Android did not resolve this overlay";
        return "Native state not recognized; exact state unknown";
    }
}
