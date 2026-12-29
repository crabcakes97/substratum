/* CRONCH Labs / crabcakes97. SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.modernoms;

import java.io.IOException;
import java.util.*;

/**
 * Interprets declared legacy Substratum asset conventions, not a guessed OS version.
 * Only unqualified literal values reach the current public-scalar compiler. No
 * arbitrary resource paths or encrypted assets are opened.
 */
public final class LegacyThemeVariants {
    private LegacyThemeVariants() {}
    public interface Assets {
        String[] list(String path) throws IOException;
        String read(String path) throws IOException;
        default boolean encrypted(){return false;}
    }
    public static final int MAX_TARGETS=512;
    public static final String LOCKED="Encrypted theme • read-only catalog";
    public static boolean pseudoTarget(String target){
        return Arrays.asList("com.android.systemui.headers","com.android.systemui.navbars","com.android.systemui.statusbars","com.android.systemui.tiles").contains(target);
    }
    public static List<String> catalog(String[] listed)throws IOException{
        need(listed!=null&&listed.length<=MAX_TARGETS,"Theme target catalog exceeds 512-entry bound");
        SortedSet<String> out=new TreeSet<>();
        for(String name:listed)need((validPackage(name)||"android".equals(name))&&out.add(name),"Invalid/duplicate target name");
        return Collections.unmodifiableList(new ArrayList<>(out));
    }
    public static final String BASE="type3";
    public static final String[] DIMENSIONS={"type1a","type1b","type1c","type2","type4"};
    private static void need(boolean value,String message) throws IOException {
        if(!value) throw new IOException(message);
    }
    public static boolean validPackage(String target) {
        return target!=null && target.length()<=200 && target.matches("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+");
    }
    private static boolean validName(String s) {
        return s!=null&&s.matches("[A-Za-z0-9_][A-Za-z0-9_ .()+-]{0,119}")&&!s.contains("..");
    }
    private static boolean xmlName(String s) {return validName(s)&&s.endsWith(".xml");}
    private static SortedSet<String> names(Assets a,String path,int max) throws IOException {
        String[] listed=a.list(path);
        need(listed!=null&&listed.length<=max,"Too many or unavailable theme assets: "+path);
        SortedSet<String> names=new TreeSet<>();
        for(String n:listed) need(validName(n)&&names.add(n),"Invalid/duplicate theme asset name");
        return names;
    }
    /** Immutable exact choices; empty means the explicitly chosen default. */
    public static final class Selection {
        private final Map<String,String> chosen;
        private Selection(Map<String,String> map) {
            chosen=Collections.unmodifiableMap(new LinkedHashMap<>(map));
        }
        public static Selection defaults(){return new Selection(Collections.emptyMap());}
        public static Selection from(Map<String,String> map) {
            if(map==null||map.size()>6)throw new IllegalArgumentException("Invalid theme choices");
            Selection s=defaults();
            for(Map.Entry<String,String> e:map.entrySet())s=s.with(e.getKey(),e.getValue());
            return s;
        }
        public Selection with(String dimension,String name) {
            if(!BASE.equals(dimension)&&!Arrays.asList(DIMENSIONS).contains(dimension))
                throw new IllegalArgumentException("Unknown variant dimension");
            if(name==null||(!name.isEmpty()&&!validName(name)))throw new IllegalArgumentException("Invalid variant name");
            Map<String,String> m=new LinkedHashMap<>(chosen);
            if(name.isEmpty())m.remove(dimension);else m.put(dimension,name);
            return new Selection(m);
        }
        public String get(String dimension){return chosen.getOrDefault(dimension,"");}
        public Map<String,String> snapshot(){return chosen;}
        public String summary(){
            if(chosen.isEmpty())return "Theme default";
            StringBuilder b=new StringBuilder();
            for(Map.Entry<String,String> e:chosen.entrySet()){
                if(b.length()>0)b.append("; ");
                b.append(e.getKey()).append(": ").append(e.getValue());
            }
            return b.toString();
        }
    }
    public static final class Option {
        public final String id,label,limitation;
        Option(String id,String label,String limitation){this.id=id;this.label=label;this.limitation=limitation;}
        @Override public String toString(){return label+(limitation.isEmpty()?"":" • "+limitation);}
    }
    public static final class Dimension {
        public final String id,label;
        public final List<Option> options;
        Dimension(String id,String label,List<Option> options){
            this.id=id;this.label=label;this.options=Collections.unmodifiableList(new ArrayList<>(options));
        }
        public boolean has(String name){for(Option o:options)if(o.id.equals(name))return true;return false;}
    }
    private static String label(Assets a,String path,String fallback) {
        try{
            if(a.encrypted()||path.endsWith(".enc"))return fallback;
            String text=a.read(path);
            if(text==null||text.length()>4096)return fallback;
            String v=text.split("\\R",2)[0].trim();
            if(v.isEmpty()||v.length()>80)return fallback;
            for(int i=0;i<v.length();i++)if(Character.isISOControl(v.charAt(i))||Character.getType(v.charAt(i))==Character.FORMAT)return fallback;
            return v;
        }catch(Exception ignored){return fallback;}
    }
    private static boolean encryptedDescendant(Assets a,String path,int depth,int[] remaining)throws IOException{
        need(depth<=8,"Encrypted filename scan depth exceeded");
        for(String n:names(a,path,1024)){
            need(--remaining[0]>=0,"Encrypted filename scan bound exceeded");
            if(n.endsWith(".enc"))return true;
            if(encryptedDescendant(a,path+"/"+n,depth+1,remaining))return true;
        }
        return false;
    }
    private static String rootLimitation(Assets a,String path) {
        try {
            if(a.encrypted()||encryptedDescendant(a,path,0,new int[]{4096}))return LOCKED;
            SortedSet<String> dirs=names(a,path,100);
            // An empty selected directory is not a supported resource root.
            if(dirs.isEmpty()||!dirs.equals(Collections.singleton("values")))return "Unsupported resources";
            SortedSet<String> files=names(a,path+"/values",100);
            if(files.isEmpty())return "Empty values";
            for(String f:files)if(!xmlName(f))return "Unsupported values file";
            return "";
        }catch(Exception ex){return "Unavailable resources";}
    }
    private static Dimension variants(Assets a,String root,String id,SortedSet<String> entries,String fallback) {
        List<Option> out=new ArrayList<>();out.add(new Option("","Theme default",a.encrypted()?LOCKED:""));
        String prefix=id+"_";
        boolean file=id.startsWith("type1");
        for(String n:entries){
            if(!n.startsWith(prefix)||n.length()<=prefix.length())continue;
            // Keep the exact asset filename/dir (including .enc) in the immutable choice.
            // Encrypted names can be displayed, but never compiled.
            String display=n.substring(prefix.length());
            String limitation="";
            if(a.encrypted()||display.endsWith(".enc"))limitation=LOCKED;
            else if("type4".equals(id))limitation="APK assets; unsupported";
            else if(file&&!xmlName(n))limitation="Unsupported values file";
            else if(!file)limitation=rootLimitation(a,root+"/"+n);
            if(display.endsWith(".enc"))display=display.substring(0,display.length()-4);
            if(display.endsWith(".xml"))display=display.substring(0,display.length()-4);
            out.add(new Option(n,display.replace('_',' '),limitation));
        }
        return new Dimension(id,entries.contains(id)?label(a,root+"/"+id,fallback):fallback,out);
    }
    public static Dimension baseOptions(Assets a) throws IOException {
        String root="overlays/android";
        // Android's directories declare the common theme-wide selector, but the
        // compiler resolves the exact corresponding directory of each selected target.
        Dimension declared=variants(a,root,BASE,names(a,root,160),"Theme base / Android version");
        List<Option> options=new ArrayList<>();
        for(Option option:declared.options)options.add(new Option(option.id,option.label,option.limitation.equals(LOCKED)?LOCKED:""));
        return new Dimension(BASE,declared.label,options);
    }
    public static List<Dimension> targetOptions(Assets a,String target) throws IOException {
        need(validPackage(target)||"android".equals(target),"Invalid target identifier");
        String root="overlays/"+target;
        SortedSet<String> entries=names(a,root,160);
        List<Dimension> out=new ArrayList<>();
        String[] labels={"Style A","Style B","Style C","Resource style","APK assets"};
        for(int i=0;i<DIMENSIONS.length;i++){
            Dimension dim=variants(a,root,DIMENSIONS[i],entries,labels[i]);
            if(dim.options.size()>1)out.add(dim);
        }
        return Collections.unmodifiableList(out);
    }
    private static Dimension byId(List<Dimension> dims,String id) {
        for(Dimension d:dims)if(id.equals(d.id))return d;
        return null;
    }
    private static void validateChoice(Dimension dimension,String value) throws IOException {
        if(value.isEmpty())return;
        need(dimension!=null&&dimension.has(value),"Selected variant is no longer declared");
        for(Option o:dimension.options)if(o.id.equals(value))need(o.limitation.isEmpty(),o.limitation+": "+o.label);
    }
    private static String selectedRoot(Assets a,String root,Selection s) throws IOException {
        String base=s.get(BASE);
        if(base.isEmpty())return root+"/res";
        validateChoice(baseOptions(a),base);
        SortedSet<String> entries=names(a,root,160);
        if(entries.contains(base))return root+"/"+base;
        // Common-only rows have no named base tree; never substitute when any
        // named base exists, and never invent a default root.
        if(entries.contains("type3-common")&&entries.stream().noneMatch(n->n.startsWith("type3_")))return root+"/type3-common";
        throw new IOException("Chosen base is not supplied for this target");
    }
    /** Structural compatibility only. Final literals and target policy still checked at compilation. */
    public static String limitation(Assets a,String target,Selection s) {
        try {
            need(validPackage(target)&&!pseudoTarget(target),"System or logical-only target");
            need(!a.encrypted(),LOCKED);
            String root="overlays/"+target;
            String path=selectedRoot(a,root,s);
            List<Dimension> dims=targetOptions(a,target);
            for(String id:DIMENSIONS)validateChoice(byId(dims,id),s.get(id));
            String reason=rootLimitation(a,path);
            need(reason.isEmpty(),reason+" at "+path.substring(root.length()+1));
            if(!s.get(BASE).isEmpty()&&names(a,root,160).contains("type3-common")){
                reason=rootLimitation(a,root+"/type3-common");
                need(reason.isEmpty(),reason+" in type3-common");
            }
            return "";
        }catch(Exception e){return e.getMessage()==null?"Theme assets unavailable":e.getMessage();}
    }
    private static final class Budget {
        private long bytes;
        String read(Assets a,String path)throws IOException {
            String xml=a.read(path);
            need(xml!=null&&xml.length()<=65536,"Scalar resource file too large");
            bytes+=xml.length();need(bytes<=1024*1024,"Theme scalar input exceeded bound");
            return xml;
        }
    }
    private static void readFiles(Assets a,String root,Map<String,String> files,Budget budget) throws IOException {
        String restriction=rootLimitation(a,root);need(restriction.isEmpty(),restriction);
        for(String n:names(a,root+"/values",100)){
            files.put(n,budget.read(a,root+"/values/"+n));
            need(files.size()<=100,"Too many scalar resource files");
        }
    }
    private static Map<String,String> parseLayer(Map<String,String> files) throws Exception {
        need(files.size()<=100,"Too many scalar resource files");
        Map<String,String> out=new LinkedHashMap<>();
        for(String xml:files.values())for(Map.Entry<String,String> e:PublicScalarCompiler.parseValues(xml).entrySet())
            need(out.put(e.getKey(),e.getValue())==null,"Duplicate resource within the same theme layer");
        need(out.size()<=100,"Too many scalar resources");
        return out;
    }
    public static Map<String,String> assemble(Assets a,String target,Selection s) throws Exception {
        need(s!=null,"No exact theme choices");
        String reason=limitation(a,target,s);need(reason.isEmpty(),reason);
        String root="overlays/"+target;
        Map<String,String> files=new TreeMap<>();Budget budget=new Budget();
        // Upstream uses default res OR the exact selected type3 directory. In
        // the latter case common comes first and selected files replace common.
        String chosenRoot=selectedRoot(a,root,s);
        if(!s.get(BASE).isEmpty()&&!chosenRoot.endsWith("/type3-common")&&names(a,root,160).contains("type3-common"))readFiles(a,root+"/type3-common",files,budget);
        readFiles(a,chosenRoot,files,budget);
        for(String id:new String[]{"type1a","type1b","type1c"}){
            String selected=s.get(id);
            if(!selected.isEmpty())files.put(id+".xml",budget.read(a,root+"/"+selected));
        }
        Map<String,String> out=parseLayer(files);
        // Upstream passes the type2 resource directory as higher-priority -R.
        // Only scalar values are permitted here; same-layer duplicates fail.
        if(!s.get("type2").isEmpty()){
            Map<String,String> extra=new TreeMap<>();readFiles(a,root+"/"+s.get("type2"),extra,budget);
            out.putAll(parseLayer(extra));
        }
        need(!out.isEmpty()&&out.size()<=100,"Expected 1–100 scalar resources");
        return Collections.unmodifiableMap(out);
    }
}
