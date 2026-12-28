/* CRONCH Labs, GPL-3.0-or-later. Independent app-local role palette. */
package projekt.substratum.modernoms;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Resolves explicit UI color roles from one persisted profile. Primary is the
 * exact tone the user selected; container/secondary/surface roles are derived.
 * Pure Java: no Android resource loader, OMS, system settings or privileged code. */
public final class FoundryAppearanceRoles {
    private FoundryAppearanceRoles(){}
    public static Map<String,Integer> derive(int seed,Integer primaryOverride,CronchTonalPalette.Style style,int accent,int neutral,int light,boolean dark){
        int[][] palette=CronchTonalPalette.derive(seed,style,accent,neutral,light);
        int a=dark?4:8,ac=dark?10:3;
        int primary=primaryOverride==null?palette[0][a]:primaryOverride;
        int[][] chosen=CronchTonalPalette.derive(primary,CronchTonalPalette.Style.TONAL,100,neutral,light);
        int container=chosen[0][ac],secondary=palette[1][a],tertiary=palette[2][a];
        int surface=palette[3][dark?11:1],card=palette[4][dark?10:2],outline=palette[4][dark?6:8];
        LinkedHashMap<String,Integer> out=new LinkedHashMap<>();
        put(out,primary,"foundry_primary","colorPrimary","colorAccent","fab_background_color");
        put(out,CronchTonalPalette.contrastInk(primary),"foundry_on_primary");
        put(out,container,"foundry_primary_container");
        put(out,CronchTonalPalette.contrastInk(container),"foundry_on_container");
        put(out,secondary,"foundry_secondary");
        put(out,CronchTonalPalette.contrastInk(secondary),"foundry_on_secondary");
        put(out,palette[1][ac],"foundry_secondary_container");
        put(out,CronchTonalPalette.contrastInk(palette[1][ac]),"foundry_on_secondary_container");
        put(out,tertiary,"foundry_tertiary");
        put(out,CronchTonalPalette.contrastInk(tertiary),"foundry_on_tertiary");
        put(out,palette[2][ac],"foundry_tertiary_container");
        put(out,CronchTonalPalette.contrastInk(palette[2][ac]),"foundry_on_tertiary_container");
        put(out,surface,"foundry_surface","window_bg","colorPrimaryDark","statusBarColor","navigationBarColor");
        put(out,CronchTonalPalette.contrastInk(surface),"foundry_on_surface");
        put(out,card,"foundry_surface_container","theme_card_background","main_screen_card_background","fab_menu_background_card","bottom_sheet_dialog_background");
        put(out,CronchTonalPalette.contrastInk(card),"foundry_on_variant","main_screen_card_theme_title","main_screen_card_theme_title_special","main_screen_card_theme_author_special");
        put(out,outline,"foundry_outline");
        return Collections.unmodifiableMap(out);
    }
    private static void put(Map<String,Integer> map,int color,String... keys){for(String key:keys)map.put(key,color);}
}
