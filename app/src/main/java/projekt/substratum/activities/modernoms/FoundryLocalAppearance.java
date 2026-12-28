/* CRONCH Labs, GPL-3.0-or-later. Explicit app-local palette color roles. */
package projekt.substratum.activities.modernoms;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import androidx.preference.PreferenceManager;
import java.util.Map;
import projekt.substratum.R;
import projekt.substratum.modernoms.CronchTonalPalette;
import projekt.substratum.modernoms.FoundryAppearanceRoles;

/** Explicit per-view local color resolution rather than requiring an OEM
 * ResourcesLoader to replace linked resources. Only Foundry app views consume
 * these values; nothing writes Android system settings or OMS.
 */
public final class FoundryLocalAppearance {
    private FoundryLocalAppearance(){}
    public static boolean requested(Context c){return c.getSharedPreferences("cronch_local_palette",0).getBoolean("use_local_appearance",false);}
    public static boolean dark(Context c){
        String mode=PreferenceManager.getDefaultSharedPreferences(c).getString("app_theme","auto");
        if("dark".equals(mode))return true;if("light".equals(mode))return false;
        return (c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
    }
    private static final class Cached {
        final String key;final Map<String,Integer> roles;
        Cached(String key,Map<String,Integer> roles){this.key=key;this.roles=roles;}
    }
    private static volatile Cached cached;
    private static Map<String,Integer> colors(Context c){
        SharedPreferences p=c.getSharedPreferences("cronch_local_palette",0);
        String seedHex=p.getString("appearance_seed","#7148A4"),selected=p.getString("appearance_primary",null);
        int style=Math.max(0,Math.min(3,p.getInt("appearance_style",0))),accent=p.getInt("appearance_accent",100),neutral=p.getInt("appearance_neutral",100),light=p.getInt("appearance_light",0);
        boolean night=dark(c);
        String key=seedHex+"|"+selected+"|"+style+"|"+accent+"|"+neutral+"|"+light+"|"+night;
        Cached hit=cached;if(hit!=null&&hit.key.equals(key))return hit.roles;
        Map<String,Integer> roles=FoundryAppearanceRoles.derive(CronchTonalPalette.parse(seedHex),selected==null?null:CronchTonalPalette.parse(selected),CronchTonalPalette.Style.values()[style],accent,neutral,light,night);
        cached=new Cached(key,roles);return roles;
    }
    /** Color lookup for actual UI rendering. The reset path always reads the
     * standard linked Material You app resource; no shared-resource mutation. */
    public static int color(Context c,int resource){
        if(requested(c)&&(resource>>>24)==0x7f){
            try{Integer value=colors(c).get(c.getResources().getResourceEntryName(resource));if(value!=null)return value;}
            catch(Exception ignored){}
        }
        return c.getColor(resource);
    }
    public static int visibleAccent(Context c,int background){
        int accent=color(c,R.color.foundry_primary);
        return androidx.core.graphics.ColorUtils.calculateContrast(accent,background)>=4.5?accent:CronchTonalPalette.contrastInk(background);
    }
    public static void button(com.google.android.material.button.MaterialButton button){
        Context c=button.getContext();if(!requested(c))return;
        button.setBackgroundTintList(new ColorStateList(new int[][]{{-android.R.attr.state_enabled},{}},new int[]{color(c,R.color.foundry_surface_container),color(c,R.color.foundry_primary)}));
        button.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled},{}},new int[]{color(c,R.color.foundry_on_variant),color(c,R.color.foundry_on_primary)}));
    }
    public static void slider(com.google.android.material.slider.Slider slider){
        Context c=slider.getContext();if(!requested(c))return;
        ColorStateList accent=ColorStateList.valueOf(color(c,R.color.foundry_primary));
        slider.setThumbTintList(accent);slider.setTrackActiveTintList(accent);
        slider.setTrackInactiveTintList(ColorStateList.valueOf(color(c,R.color.foundry_primary_container)));
    }
    public static void toggle(androidx.appcompat.widget.SwitchCompat toggle){
        Context c=toggle.getContext();if(!requested(c))return;
        int[] checked={android.R.attr.state_checked};
        toggle.setThumbTintList(new ColorStateList(new int[][]{checked,{}},new int[]{color(c,R.color.foundry_primary),color(c,R.color.foundry_outline)}));
        toggle.setTrackTintList(new ColorStateList(new int[][]{checked,{}},new int[]{color(c,R.color.foundry_primary_container),color(c,R.color.foundry_surface_container)}));
    }
    public static String status(Context c){
        if(!requested(c))return "System Material You • current device palette";
        try{return "Local CRONCH palette • "+CronchTonalPalette.hex(colors(c).get("foundry_primary"))+" • app only";}
        catch(Exception ignored){return "Custom palette unavailable • showing standard appearance";}
    }
}
