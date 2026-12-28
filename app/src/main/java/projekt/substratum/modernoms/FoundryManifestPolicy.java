/* CRONCH Labs / crabcakes97; SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.modernoms;
import java.util.*;
import java.util.regex.*;
/** Checks actual AAPT2 xmltree output for our resource-only generated APK. */
public final class FoundryManifestPolicy {
    private FoundryManifestPolicy(){}
    private static final Pattern ELEMENT=Pattern.compile("^\\s*E: ([A-Za-z0-9_-]+) \\(line=[^)]*\\).*$");
    private static final Pattern ATTRIBUTE=Pattern.compile("^\\s*A: (?:(?:http://schemas.android.com/apk/res/android:)?)([A-Za-z][A-Za-z0-9_]*)(?:\\(0x[0-9a-fA-F]+\\))?=(.*)$");
    private static final Set<String> REQUIRED=new HashSet<>(Arrays.asList("package","targetPackage","targetName","category","isStatic","resourcesMap","hasCode","allowBackup"));
    public static boolean verify(String tree,String pkg,String target,String group,String category){
        if(tree==null||tree.length()>262144)return false;
        Map<String,String> a=new HashMap<>();List<String> e=new ArrayList<>();
        for(String line:tree.split("\\R")){
            Matcher m=ELEMENT.matcher(line);if(m.matches()){e.add(m.group(1));continue;}
            Matcher attr=ATTRIBUTE.matcher(line);
            if(attr.matches()&&REQUIRED.contains(attr.group(1))&&a.put(attr.group(1),attr.group(2))!=null)return false;
        }
        if(!e.equals(Arrays.asList("manifest","uses-sdk","overlay","application","meta-data")))return false;
        return quoted(a.get("package"),pkg)&&quoted(a.get("targetPackage"),target)&&quoted(a.get("targetName"),group)&&quoted(a.get("category"),category)
            &&"false".equals(a.get("isStatic"))&&"false".equals(a.get("hasCode"))&&"false".equals(a.get("allowBackup"))
            &&a.getOrDefault("resourcesMap","").matches("@0x[0-9a-fA-F]{8}");
    }
    private static boolean quoted(String raw,String expected){
        return expected!=null&&raw!=null&&(raw.equals("\""+expected+"\"")||raw.equals("\""+expected+"\" (Raw: \""+expected+"\")"));
    }
}
