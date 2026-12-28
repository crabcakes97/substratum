package projekt.substratum.modernoms;
import java.nio.file.*;
import java.util.*;
public final class PublicScalarCompilerTest {
    private static int n;
    static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
    static void rejects(Runnable r){try{r.run();throw new AssertionError("Expected refusal");}catch(IllegalArgumentException e){n++;}}
    public static void main(String[] args)throws Exception{
        String dump="name=\"CronchPublic\" actor=\"\"\n  policies=\"public\"\n    color/preview_accent\n    dimen/size\nname=\"Private\" actor=\"\"\n  policies=\"signature\"\n    color/protected_accent\n";
        Map<String,String> policy=PublicScalarCompiler.publicResources(dump);
        check(policy.size()==2&&"CronchPublic".equals(policy.get("color/preview_accent")));
        for(String color:new String[]{"#C59BFF","#4C9DFF","#FF77B7","#42C878","#FFC04C"}){
            Map<String,String> in=PublicScalarCompiler.parseValues("<resources><color name=\"preview_accent\">"+color+"</color></resources>");
            PublicScalarCompiler.Rendered r=PublicScalarCompiler.render(policy,in);
            check(r.values.contains(color));check(r.map.contains("target=\"color/preview_accent\""));check(r.group.equals("CronchPublic"));
            if(args.length>0){Path dir=Paths.get(args[0],color.substring(1));Files.createDirectories(dir.resolve("res/values"));Files.createDirectories(dir.resolve("res/xml"));Files.write(dir.resolve("res/values/colors.xml"),r.values.getBytes(java.nio.charset.StandardCharsets.UTF_8));Files.write(dir.resolve("res/xml/overlays.xml"),r.map.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
        }
        rejects(()->PublicScalarCompiler.render(policy,Collections.singletonMap("color/protected_accent","#FF0000")));
        rejects(()->PublicScalarCompiler.render(policy,Collections.singletonMap("color/preview_accent","@android:color/black")));
        boolean reject=false;try{PublicScalarCompiler.parseValues("<!DOCTYPE resources SYSTEM 'file:///etc/passwd'><resources/>");}catch(Exception ex){reject=true;}check(reject);
        System.out.println("PASS "+n+" modern scalar compiler checks");
    }
}
