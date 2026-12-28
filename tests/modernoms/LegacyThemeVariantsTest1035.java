/* SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.modernoms;
import java.io.IOException;
import java.util.*;

public final class LegacyThemeVariantsTest1035 {
    private static int count;
    static void check(boolean ok,String message){count++;if(!ok)throw new AssertionError(message);}
    static final String TARGET="org.cronch.legacyfixture";
    static final String ROOT="overlays/"+TARGET;
    static final class Fixture implements LegacyThemeVariants.Assets {
        final Map<String,String> files=new TreeMap<>();
        Fixture add(String path,String contents){files.put(path,contents);return this;}
        @Override public String read(String path)throws IOException{
            if(!files.containsKey(path))throw new IOException("missing file");
            return files.get(path);
        }
        @Override public String[] list(String path){
            SortedSet<String> children=new TreeSet<>();
            for(String file:files.keySet())if(file.startsWith(path+"/")){
                String entry=file.substring(path.length()+1);int slash=entry.indexOf('/');
                children.add(slash<0?entry:entry.substring(0,slash));
            }
            return children.toArray(new String[0]);
        }
    }
    static String color(String name,String hex){return "<resources><color name=\""+name+"\">"+hex+"</color></resources>";}
    static Fixture fixture(){return new Fixture()
        .add("overlays/android/type3","Android edition\nignored")
        .add("overlays/android/type3_Android17/values/base.xml",color("accent","#111111"))
        .add("overlays/android/type3_Android16/values/base.xml",color("accent","#222222"))
        .add(ROOT+"/res/values/base.xml",color("accent","#333333"))
        .add(ROOT+"/res/values/type1a.xml",color("tint","#aaaaaa"))
        .add(ROOT+"/type3-common/values/base.xml",color("accent","#555555"))
        .add(ROOT+"/type3-common/values/neutral.xml",color("neutral","#999999"))
        .add(ROOT+"/type3_Android17/values/base.xml",color("accent","#666666"))
        .add(ROOT+"/type3_Android17/values/type1a.xml",color("tint","#777777"))
        .add(ROOT+"/type1a","Icon accent")
        .add(ROOT+"/type1a_Sunset.xml",color("tint","#888888"))
        .add(ROOT+"/type1b","Spacing")
        .add(ROOT+"/type1b_Big.xml","<resources><dimen name=\"spacing\">12dp</dimen></resources>")
        .add(ROOT+"/type1c_Locked.xml.enc","do not open")
        .add(ROOT+"/type2_Color/values/high.xml",color("accent","#abcdef"))
        .add(ROOT+"/type2_Icons/drawable/icon.xml","<vector/>")
        .add(ROOT+"/type4_Pack/icon.png","not a literal value");}
    interface Operation {void run()throws Exception;}
    static void fails(Operation op,String msg)throws Exception{
        boolean failed=false;try{op.run();}catch(Exception e){failed=true;}
        check(failed,msg);
    }
    public static void main(String[] args)throws Exception{
        Fixture f=fixture();LegacyThemeVariants.Selection d=LegacyThemeVariants.Selection.defaults();
        LegacyThemeVariants.Dimension global=LegacyThemeVariants.baseOptions(f);
        check(global.label.equals("Android edition")&&global.options.size()==3,"real first-line label and two declared choices");
        check(global.has("type3_Android17")&&!global.has("type3_Android18"),"no invented OS version");
        List<LegacyThemeVariants.Dimension> dims=LegacyThemeVariants.targetOptions(f,TARGET);
        check(dims.size()==5,"independent actual choices");
        check(dims.get(0).label.equals("Icon accent")&&dims.get(0).options.size()==2,"type1 label");
        check(!dims.get(2).options.get(1).limitation.isEmpty(),"encrypted explicitly unsupported");
        check(!dims.get(3).options.get(2).limitation.isEmpty(),"drawable explicitly unsupported");
        check(!dims.get(4).options.get(1).limitation.isEmpty(),"asset payload unsupported");
        Map<String,String> base=LegacyThemeVariants.assemble(f,TARGET,d);
        check(base.get("color/accent").equals("#333333")&&base.get("color/tint").equals("#aaaaaa"),"default res only");
        check(!base.containsKey("color/neutral"),"common not applied to default");
        LegacyThemeVariants.Selection s=d.with("type3","type3_Android17").with("type1a","type1a_Sunset.xml").with("type1b","type1b_Big.xml").with("type2","type2_Color");
        Map<String,String> chosen=LegacyThemeVariants.assemble(f,TARGET,s);
        check(chosen.get("color/accent").equals("#abcdef"),"type2 high priority literal");
        check(chosen.get("color/tint").equals("#888888"),"type1a replaces corresponding file");
        check(chosen.get("color/neutral").equals("#999999"),"common overlays selected base");
        check(chosen.get("dimen/spacing").equals("12dp"),"independent type1b selected");
        check(d.snapshot().isEmpty(),"default and chosen immutable");
        check(s.with("type1a","").get("type1a").isEmpty()&&!s.get("type1a").isEmpty(),"independent immutable edit");
        check(s.summary().contains("type3_Android17")&&s.summary().contains("type2_Color"),"confirmation labels exact choice");
        fails(()->s.snapshot().put("type4","type4_Pack"),"selection map unmodifiable");
        fails(()->chosen.put("color/tint","#ff0000"),"compiled values immutable");
        fails(()->d.with("type3","../etc"),"path traversal refused");
        fails(()->d.with("random","abc"),"unknown dimension refused");
        check(!LegacyThemeVariants.limitation(f,TARGET,d.with("type3","type3_Android16")).isEmpty(),"declared globally but target absent");
        fails(()->LegacyThemeVariants.assemble(f,TARGET,d.with("type3","type3_Android16")),"never silently fallback");
        fails(()->LegacyThemeVariants.assemble(f,TARGET,d.with("type3","type3_Android18")),"undeclared global option");
        fails(()->LegacyThemeVariants.assemble(f,TARGET,d.with("type1a","type1a_Gone.xml")),"missing target option");
        fails(()->LegacyThemeVariants.assemble(f,TARGET,d.with("type1c","type1c_Locked.xml.enc")),"encrypted refused");
        fails(()->LegacyThemeVariants.assemble(f,TARGET,d.with("type2","type2_Icons")),"drawables refused");
        fails(()->LegacyThemeVariants.assemble(f,TARGET,d.with("type4","type4_Pack")),"assets refused");
        fails(()->LegacyThemeVariants.assemble(f,"android",d),"framework target fails assembler");
        Fixture bad=fixture().add(ROOT+"/res/values/duplicate.xml",color("accent","#112233"));
        fails(()->LegacyThemeVariants.assemble(bad,TARGET,d),"same-layer duplicates refused");
        Fixture qualified=fixture().add(ROOT+"/res/values-v31/extra.xml",color("accent","#123456"));
        fails(()->LegacyThemeVariants.assemble(qualified,TARGET,d),"qualified values unsupported");
        Fixture invalid=fixture().add(ROOT+"/type1a_Bad.xml","<resources><color name=\"tint\">@color/other</color></resources>");
        fails(()->LegacyThemeVariants.assemble(invalid,TARGET,d.with("type1a","type1a_Bad.xml")),"complex references not reinterpreted");
        Map<String,String> allowed=new LinkedHashMap<>();
        for(String n:chosen.keySet())allowed.put(n,"CronchPublic");
        check(PublicScalarCompiler.render(allowed,chosen).map.contains("dimen/spacing"),"actual scalar compiler consumes exact assembled map");
        allowed.remove("color/accent");
        fails(()->PublicScalarCompiler.render(allowed,chosen),"same target resource policy gate");
        System.out.println("PASS "+count+" legacy declared-variant and exact scalar assembly assertions");
    }
}
