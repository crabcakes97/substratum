package projekt.substratum.modernoms;
import java.util.*;
import java.io.IOException;
/** Original synthetic fixtures only; never imports or reads purchased assets. */
public final class Foundry1036Test{
    private static int count;
    static void ok(boolean v){count++;if(!v)throw new AssertionError("case "+count);}
    static void bad(Runnable r){count++;try{r.run();throw new AssertionError("accepted "+count);}catch(IllegalArgumentException expected){}}
    static final class Assets implements LegacyThemeVariants.Assets{
        Map<String,String> files=new LinkedHashMap<>();boolean locked;int reads;
        Assets(boolean lock){locked=lock;}
        Assets file(String p,String v){files.put(p,v);return this;}
        public boolean encrypted(){return locked;}
        public String[] list(String path){Set<String> out=new TreeSet<>();for(String f:files.keySet())if(f.startsWith(path+"/"))out.add(f.substring(path.length()+1).split("/",2)[0]);return out.toArray(new String[0]);}
        public String read(String p)throws IOException{reads++;if(locked||p.endsWith(".enc"))throw new AssertionError("Protected asset opened");String value=files.get(p);if(value==null)throw new IOException("missing");return value;}
    }
    public static void main(String[] args)throws Exception{
        String[] many=new String[203];for(int i=0;i<many.length;i++)many[i]="org.cronch.synthetic"+i;
        ok(LegacyThemeVariants.catalog(many).size()==203);
        try{LegacyThemeVariants.catalog(new String[513]);throw new AssertionError("over-limit");}catch(IOException expected){count++;}
        try{LegacyThemeVariants.catalog(new String[]{"../abs"});throw new AssertionError("invalid");}catch(IOException expected){count++;}
        try{LegacyThemeVariants.catalog(new String[]{"org.cronch.x","org.cronch.x"});throw new AssertionError("duplicate");}catch(IOException expected){count++;}
        String target="org.cronch.synthetic";String root="overlays/"+target+"/";
        Assets enc=new Assets(true).file("overlays/android/type3.enc","never").file("overlays/android/type3_Legacy/values/colors.xml.enc","never").file(root+"type2_Icon/drawable/icon.png.enc","never").file(root+"type1a_X.xml.enc","never").file(root+"type3-common/values/style.xml.enc","never");
        LegacyThemeVariants.Dimension base=LegacyThemeVariants.baseOptions(enc);ok(base.has("type3_Legacy"));ok(base.options.stream().allMatch(o->o.limitation.equals(LegacyThemeVariants.LOCKED)));
        ok(LegacyThemeVariants.targetOptions(enc,target).stream().flatMap(d->d.options.stream()).allMatch(o->o.limitation.equals(LegacyThemeVariants.LOCKED)));ok(enc.reads==0);
        ok(LegacyThemeVariants.limitation(enc,target,LegacyThemeVariants.Selection.defaults()).equals(LegacyThemeVariants.LOCKED));ok(enc.reads==0);
        Assets mixed=new Assets(false).file("overlays/android/type3_Legacy/values/colors.xml.enc","never").file(root+"type2_Icon/drawable/a.xml.enc","never");
        ok(LegacyThemeVariants.baseOptions(mixed).options.get(1).limitation.equals(LegacyThemeVariants.LOCKED));
        ok(LegacyThemeVariants.targetOptions(mixed,target).get(0).options.get(1).limitation.equals(LegacyThemeVariants.LOCKED));ok(mixed.reads==0);
        String xml="<resources><color name=\"test\">#112233</color></resources>";
        Assets plain=new Assets(false).file("overlays/android/type3_Android17/values/c.xml",xml).file(root+"type3-common/values/c.xml",xml);
        LegacyThemeVariants.Selection selected=LegacyThemeVariants.Selection.defaults().with("type3","type3_Android17");
        ok(LegacyThemeVariants.assemble(plain,target,selected).get("color/test").equals("#112233"));
        ok(!LegacyThemeVariants.limitation(plain,"com.android.systemui.navbars",selected).isEmpty());
        plain.file(root+"type3_Android16/values/c.xml",xml);ok(!LegacyThemeVariants.limitation(plain,target,selected).isEmpty());
        for(int i=0;i<5;i++){
            String[] argv=SystemPalettePolicy.command("culr lookup 0 "+i,0);
            ok(argv.length==7&&argv[2].equals("lookup")&&argv[5].equals("android")&&argv[6].matches("android:color/system_(accent[123]|neutral[12])_500"));
        }
        bad(()->SystemPalettePolicy.command("culr lookup 0 5",0));bad(()->SystemPalettePolicy.command("culr lookup 0 0;id",0));bad(()->SystemPalettePolicy.command("culr lookup 0 0",10));bad(()->SystemPalettePolicy.command("culr lookup 0 android",0));
        ok("#FFABCDEF".equals(SystemPalettePolicy.observedColor("#ffabcdef\n")));ok(SystemPalettePolicy.observedColor("permission denied")==null);ok(SystemPalettePolicy.observedColor("#ffffff")==null);
        System.out.println("PASS "+count+" expanded catalog, protected discovery, common-only, pseudo-target, fixed read-only framework lookup cases");
    }
}
