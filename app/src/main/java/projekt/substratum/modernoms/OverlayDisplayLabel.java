/* CRONCH Labs, GPL-3.0-or-later. Compact read-only presentation. */
package projekt.substratum.modernoms;

/** Presentation only. Callers keep exact native identifiers for all actions. */
public final class OverlayDisplayLabel {
    private OverlayDisplayLabel(){}
    private static boolean human(String value,String raw){
        return value!=null&&!value.trim().isEmpty()&&!value.equals(raw)&&!value.matches("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+(?::[A-Za-z0-9_.-]+)?");
    }
    private static String tail(String packageName){
        int split=Math.max(packageName.lastIndexOf('.'),packageName.lastIndexOf(':'));
        String value=packageName.substring(split+1).replace('_',' ').replace('-',' ').replaceAll("([a-z])([A-Z])","$1 $2").trim();
        if(value.isEmpty())return "Overlay";
        return value.substring(0,1).toUpperCase(java.util.Locale.ROOT)+value.substring(1);
    }
    public static String target(String actual,String packageName){return human(actual,packageName)?actual.trim():tail(packageName);}
    public static String title(String actual,String overlayId,String targetLabel){
        if(human(actual,overlayId))return actual.trim();
        if("org.cronch.fixtures.signaturelab.sigpositive".equals(overlayId))return "Signature Lab • Matching signer";
        if("org.cronch.fixtures.signaturelab.signegative".equals(overlayId))return "Signature Lab • Different signer";
        if("org.cronch.fixtures.signaturelab.publicpositive".equals(overlayId))return "Signature Lab • Public policy";
        String leaf=tail(overlayId);
        return targetLabel.equalsIgnoreCase(leaf)?targetLabel+" overlay":targetLabel+" • "+leaf;
    }
    public static String state(OmsInventory.State state,String exactDiagnostic){
        if(state==OmsInventory.State.ENABLED)return "Enabled";
        if(state==OmsInventory.State.DISABLED)return "Disabled";
        if(exactDiagnostic!=null&&exactDiagnostic.contains("STATE_NO_IDMAP"))return "Unavailable • no resource mapping";
        if(exactDiagnostic!=null&&exactDiagnostic.contains("STATE_MISSING_TARGET"))return "Unavailable • target missing";
        if(exactDiagnostic!=null&&exactDiagnostic.contains("Binder transaction failed"))return "Unavailable • native query failed";
        return "Unavailable";
    }
}
