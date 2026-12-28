/* CRONCH Labs, GPL-3.0-or-later. App-scoped palette resources. */
package projekt.substratum.activities.modernoms;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import androidx.preference.PreferenceManager;
import com.google.android.material.color.ColorResourcesOverride;
import java.util.LinkedHashMap;
import java.util.Map;
import projekt.substratum.modernoms.CronchTonalPalette;

/** Uses the pinned Material 1.12 ResourcesLoader-backed context wrapper.
 * No framework/android package resources, system settings, OMS or privilege.
 * A disabled preference returns the pristine base context on every recreation.
 */
public final class FoundryLocalAppearance {
    private FoundryLocalAppearance(){}
    public static boolean requested(Context c){return c.getSharedPreferences("cronch_local_palette",0).getBoolean("use_local_appearance",false);}
    private static boolean dark(Context c){
        String mode=PreferenceManager.getDefaultSharedPreferences(c).getString("app_theme","auto");
        if("dark".equals(mode))return true;if("light".equals(mode))return false;
        return (c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
    }
    private static void put(Context c,Map<Integer,Integer> map,int color,String... resources){
        for(String name:resources){
            int id=c.getResources().getIdentifier(name,"color",c.getPackageName());
            if(id!=0&&(id>>>24)==0x7f&&c.getPackageName().equals(c.getResources().getResourcePackageName(id)))map.put(id,color);
        }
    }
    private static Map<Integer,Integer> colors(Context c){
        SharedPreferences p=c.getSharedPreferences("cronch_local_palette",0);
        int seed=CronchTonalPalette.parse(p.getString("appearance_seed","#7148A4"));
        int[][] palette=CronchTonalPalette.derive(seed,CronchTonalPalette.Style.values()[Math.max(0,Math.min(3,p.getInt("appearance_style",0)))],p.getInt("appearance_accent",100),p.getInt("appearance_neutral",100),p.getInt("appearance_light",0));
        boolean night=dark(c);
        int a=night?4:8,ac=night?10:3;
        int primary=palette[0][a],secondary=palette[1][a],tertiary=palette[2][a],container=palette[0][ac];
        int surface=palette[3][night?11:1],surfaceContainer=palette[4][night?10:2],outline=palette[4][night?6:8];
        int onSurface=CronchTonalPalette.contrastInk(surface),onContainer=CronchTonalPalette.contrastInk(surfaceContainer);
        LinkedHashMap<Integer,Integer> out=new LinkedHashMap<>();
        put(c,out,primary,"foundry_primary","colorPrimary","colorAccent","fab_background_color","m3_personalized_color_primary");
        put(c,out,CronchTonalPalette.contrastInk(primary),"foundry_on_primary","m3_personalized_color_on_primary");
        put(c,out,container,"foundry_primary_container","m3_personalized_color_primary_container");
        put(c,out,CronchTonalPalette.contrastInk(container),"foundry_on_container","m3_personalized_color_on_primary_container");
        put(c,out,secondary,"foundry_secondary","m3_personalized_color_secondary");
        put(c,out,CronchTonalPalette.contrastInk(secondary),"foundry_on_secondary","m3_personalized_color_on_secondary");
        put(c,out,palette[1][ac],"foundry_secondary_container","m3_personalized_color_secondary_container");
        put(c,out,CronchTonalPalette.contrastInk(palette[1][ac]),"foundry_on_secondary_container","m3_personalized_color_on_secondary_container");
        put(c,out,tertiary,"foundry_tertiary","m3_personalized_color_tertiary");
        put(c,out,CronchTonalPalette.contrastInk(tertiary),"foundry_on_tertiary","m3_personalized_color_on_tertiary");
        put(c,out,palette[2][ac],"foundry_tertiary_container","m3_personalized_color_tertiary_container");
        put(c,out,CronchTonalPalette.contrastInk(palette[2][ac]),"foundry_on_tertiary_container","m3_personalized_color_on_tertiary_container");
        put(c,out,surface,"foundry_surface","window_bg","colorPrimaryDark","statusBarColor","navigationBarColor","m3_personalized_color_background","m3_personalized_color_surface");
        put(c,out,onSurface,"foundry_on_surface","m3_personalized_color_on_background","m3_personalized_color_on_surface");
        put(c,out,surfaceContainer,"foundry_surface_container","theme_card_background","fab_menu_background_card","bottom_sheet_dialog_background","m3_personalized_color_surface_variant");
        put(c,out,onContainer,"foundry_on_variant","main_screen_card_theme_title","m3_personalized_color_on_surface_variant");
        put(c,out,outline,"foundry_outline","m3_personalized_color_outline");
        return out;
    }
    /** The library is pinned in Gradle; its wrapper creates distinct resources
     * via applyOverrideConfiguration and public Android ResourcesLoader API.
     * Do not use applyIfPossible on shared application resources. */
    @android.annotation.SuppressLint("RestrictedApi")
    public static Context wrap(Context base){
        if(android.os.Build.VERSION.SDK_INT<31||!requested(base))return base;
        try{
            Map<Integer,Integer> replacements=colors(base);
            ColorResourcesOverride loader=ColorResourcesOverride.getInstance();
            if(replacements.isEmpty()||loader==null)return base;
            Context wrapped=loader.wrapContextIfPossible(base,replacements);
            if(wrapped==base)return base;
            // Require actual exact app-local resource readback before returning.
            for(Map.Entry<Integer,Integer> e:replacements.entrySet())
                if(wrapped.getColor(e.getKey())!=e.getValue())return base;
            return wrapped;
        }catch(Exception|LinkageError ex){return base;}
    }
    public static String status(Context c){
        if(!requested(c))return "System Material You • current device palette";
        try{Map<Integer,Integer> expected=colors(c);if(!expected.isEmpty()){
            for(Map.Entry<Integer,Integer> e:expected.entrySet())if(c.getColor(e.getKey())!=e.getValue())return "Custom palette requested • system fallback (local resource loader not verified)";
            return "Local CRONCH palette • app resources verified";
        }}catch(Exception ignored){}
        return "Custom palette requested • system fallback";
    }
}
