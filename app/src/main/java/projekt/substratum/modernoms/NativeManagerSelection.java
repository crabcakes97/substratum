/* CRONCH Labs, GPL-3.0-or-later. */
package projekt.substratum.modernoms;
import java.util.HashMap;
import java.util.Map;

/** Snapshot-local UI cache. A list row alone cannot authorize a selection.
 * A successful exact inspectNative result is the sole positive evidence.
 * Execution still performs a new native inspection; this is not write authorization.
 */
public final class NativeManagerSelection {
    private final Map<String,String> results=new HashMap<>();
    private static String key(OmsInventory.Entry e){
        return e.user+"|"+e.target+"|"+e.identifier()+"|"+e.state;
    }
    public void clear(){results.clear();}
    public void record(OmsInventory.Entry e,String failure){if(e!=null)results.put(key(e),failure);}
    public boolean known(OmsInventory.Entry e){return e!=null&&results.containsKey(key(e));}
    public String failure(OmsInventory.Entry e){return known(e)?results.get(key(e)):"Not yet inspected";}
    public boolean eligible(OmsInventory.Entry e){return known(e)&&e.state!=OmsInventory.State.UNKNOWN&&failure(e)==null;}
}
