/* CRONCH Labs, GPL-3.0-or-later. Responsive navigation sizing model. */
package projekt.substratum.modernoms;
public final class FoundryNavigationPlan{
    private FoundryNavigationPlan(){}
    /** Every destination has at least 60dp width in the six-wide row;
     * narrow or scaled text uses two equal three-wide rows. */
    public static int columns(int pixels,float density,float fontScale){
        if(pixels<=0||!Float.isFinite(density)||density<=0||!Float.isFinite(fontScale)||fontScale<=0)return 3;
        return pixels/density<360f||fontScale>1.2f?3:6;
    }
}
