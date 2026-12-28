package projekt.substratum.modernoms;
import java.util.Map;
public final class FoundryAppearanceRolesTest1034 {
    static int checks;
    static void yes(boolean v,String label){checks++;if(!v)throw new AssertionError(label);}
    static double lin(int x){double v=x/255.;return v<=0.04045?v/12.92:Math.pow((v+0.055)/1.055,2.4);}
    static double lum(int x){return .2126*lin((x>>>16)&255)+.7152*lin((x>>>8)&255)+.0722*lin(x&255);}
    static double contrast(int a,int b){double x=lum(a),y=lum(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    public static void main(String[] args){
        String[][] pairs={{"foundry_primary","foundry_on_primary"},{"foundry_surface","foundry_on_surface"},{"foundry_surface_container","foundry_on_variant"},{"foundry_primary_container","foundry_on_container"},{"foundry_secondary","foundry_on_secondary"},{"foundry_secondary_container","foundry_on_secondary_container"},{"foundry_tertiary","foundry_on_tertiary"},{"foundry_tertiary_container","foundry_on_tertiary_container"}};
        for(int seed:new int[]{0xff42c878,0xff4c9dff,0xffff77b7,0xff000000,0xffffffff,0xff7148a4})
            for(int selected:new int[]{0xff000000,0xffffffff,0xffff77b7,0xff4c9dff,0xff42c878})
                for(boolean dark:new boolean[]{false,true})
                    for(CronchTonalPalette.Style style:CronchTonalPalette.Style.values()){
                        Map<String,Integer> p=FoundryAppearanceRoles.derive(seed,selected,style,100,150,0,dark);
                        yes(p.get("foundry_primary")==selected,"selected exact visible primary accent");
                        yes(p.get("colorAccent")==selected&&p.get("fab_background_color")==selected,"same selected accent in UI aliases");
                        yes(p.get("theme_card_background").equals(p.get("foundry_surface_container")),"card role consistent");
                        for(String[] pair:pairs)yes(contrast(p.get(pair[0]),p.get(pair[1]))>=4.5,"contrast "+pair[0]);
                    }
        Map<String,Integer> pink=FoundryAppearanceRoles.derive(0xffff77b7,0xffff77b7,CronchTonalPalette.Style.TONAL,100,150,0,false);
        Map<String,Integer> blue=FoundryAppearanceRoles.derive(0xff4c9dff,0xff4c9dff,CronchTonalPalette.Style.TONAL,100,150,0,false);
        yes(!pink.get("foundry_primary").equals(blue.get("foundry_primary")),"accent changes visibly");
        yes(!pink.get("foundry_primary_container").equals(blue.get("foundry_primary_container")),"primary containers derive from current selection");
        yes(!pink.get("foundry_surface_container").equals(blue.get("foundry_surface_container")),"seed drives local surfaces too");
        yes(!pink.get("foundry_surface").equals(FoundryAppearanceRoles.derive(0xffff77b7,0xffff77b7,CronchTonalPalette.Style.TONAL,100,150,0,true).get("foundry_surface")),"light and dark differ");
        System.out.println("PASS "+checks+" exact selected tone, app role, contrast and appearance persistence-model assertions");
    }
}
