/* CRONCH Labs, GPL-3.0-or-later. Independent AOSP color-setting policy.
 * Platform contract: Settings.Secure THEME_CUSTOMIZATION_OVERLAY_PACKAGES
 * (Android 35 Settings source) and the AOSP ThemeOverlayController.
 */
package projekt.substratum.modernoms;
import java.util.*;
import java.util.regex.*;
import java.nio.charset.StandardCharsets;

/** Conservative flat JSON subset. Unknown/non-color entries are retained
 * exactly as values; ambiguity, duplicate keys and foreign color overlay
 * references make direct system-palette editing unavailable. */
public final class SystemPalettePolicy {
    private SystemPalettePolicy(){}
    public static final String PREFIX="android.theme.customization.", PALETTE=PREFIX+"system_palette", STYLE=PREFIX+"theme_style", SOURCE=PREFIX+"color_source", ACCENT=PREFIX+"accent_color", INDEX=PREFIX+"color_index", BOTH=PREFIX+"color_both", DYNAMIC=PREFIX+"dynamic_color", TIMESTAMP="_applied_timestamp";
    public static final String SETTING="theme_customization_overlay_packages";
    private static final Set<String> STYLES=new HashSet<>(Arrays.asList("TONAL_SPOT","VIBRANT","EXPRESSIVE","SPRITZ","RAINBOW","FRUIT_SALAD","MONOCHROMATIC"));
    private static final Set<String> OWNED=new HashSet<>(Arrays.asList(PALETTE,STYLE,SOURCE,ACCENT,INDEX,BOTH,TIMESTAMP));
    private static final Pattern MEMBER=Pattern.compile("\\s*\"([A-Za-z0-9_.-]+)\"\\s*:\\s*(\"[A-Za-z0-9_.:#-]*\"|-?(?:0|[1-9][0-9]*)|true|false|null)\\s*");
    private static String unquote(String value){return value==null?null:value.startsWith("\"")?value.substring(1,value.length()-1):value;}
    private static boolean rgb(String value){return value!=null&&value.matches("#?(?:[A-Fa-f0-9]{6}|[Ff][Ff][A-Fa-f0-9]{6})");}
    private static String quoted(String value){return "\""+value+"\"";}
    public static Map<String,String> parse(String raw){
        if(raw==null||raw.length()>2048||raw.indexOf('\n')>=0||raw.indexOf('\r')>=0||raw.indexOf('\'')>=0)throw new IllegalArgumentException("Theme setting missing or outside reviewed format");
        String value=raw.trim();if(!value.startsWith("{")||!value.endsWith("}"))throw new IllegalArgumentException("Theme setting is not a flat object");
        String body=value.substring(1,value.length()-1).trim();Map<String,String> result=new LinkedHashMap<>();
        if(body.isEmpty())return result;
        int offset=0;
        while(offset<body.length()){
            Matcher m=MEMBER.matcher(body);m.region(offset,body.length());if(!m.lookingAt()||result.put(m.group(1),m.group(2))!=null)throw new IllegalArgumentException("Unknown or duplicate theme field");
            offset=m.end();if(offset==body.length())break;
            if(body.charAt(offset++)!=','||offset==body.length())throw new IllegalArgumentException("Malformed theme setting");
        }
        return result;
    }
    public static String unsupported(String raw,int sdk){
        if(sdk<31||sdk>37)return "Outside the Android 12–17 compatibility matrix";
        try{
            Map<String,String> data=parse(raw);
            String source=unquote(data.get(SOURCE)),seed=unquote(data.get(PALETTE)),style=unquote(data.get(STYLE)),accent=unquote(data.get(ACCENT));
            // A known AOSP wallpaper/preset preference is evidence the ROM
            // uses this setting. Empty/default or foreign theme format is not.
            if(!Arrays.asList("preset","home_wallpaper","lock_wallpaper").contains(source))return "No recognized AOSP color source";
            if(seed!=null&&!rgb(seed))return "Existing system palette references a foreign overlay";
            if(accent!=null&&(!rgb(accent)||seed==null||!normalize(seed).equals(normalize(accent))))return "Existing accent references another color or overlay";
            if(data.containsKey(DYNAMIC))return "Existing explicit dynamic overlay; not modifying it";
            if(style!=null&&!STYLES.contains(style))return "Unknown system theme style";
            if("preset".equals(source)&&seed==null)return "Preset without a known seed";
            return null;
        }catch(IllegalArgumentException e){return e.getMessage();}
    }
    private static String normalize(String v){String c=v.replace("#","").toUpperCase(Locale.ROOT);return c.length()==8?c.substring(2):c;}
    public static String propose(String raw,int sdk,String seed,String style){
        String why=unsupported(raw,sdk);if(why!=null)throw new IllegalArgumentException(why);
        if(!rgb(seed)||!STYLES.contains(style)||(sdk==31&&!"TONAL_SPOT".equals(style))||(sdk<34&&"MONOCHROMATIC".equals(style)))throw new IllegalArgumentException("Seed or style unsupported on this Android version");
        Map<String,String> data=parse(raw);data.put(PALETTE,quoted(normalize(seed)));data.put(STYLE,quoted(style));data.put(SOURCE,quoted("preset"));data.remove(ACCENT);data.remove(INDEX);data.remove(BOTH);
        // No timestamp is needed for the AOSP parser. Keep its original value,
        // and every other field, instead of inventing unrelated changes.
        StringBuilder out=new StringBuilder("{");for(Map.Entry<String,String> e:data.entrySet()){if(out.length()>1)out.append(',');out.append(quoted(e.getKey())).append(':').append(e.getValue());}return out.append('}').toString();
    }
    public static boolean transition(String old,String desired,int sdk){
        if(unsupported(old,sdk)!=null||unsupported(desired,sdk)!=null)return false;
        Map<String,String> a=parse(old),b=parse(desired);for(String k:OWNED){a.remove(k);b.remove(k);}return a.equals(b)&&Objects.equals(parse(old).get(TIMESTAMP),parse(desired).get(TIMESTAMP));
    }
    public static boolean compatibleInventory(List<OmsInventory.Entry> entries){
        if(entries==null)return false;boolean neutral=false,accent=false;
        for(OmsInventory.Entry e:entries){
            if(!"android".equals(e.target))continue;
            if(e.fabricatedName!=null&&e.state!=OmsInventory.State.DISABLED){
                if(!"com.android.systemui".equals(e.packageName)||e.state!=OmsInventory.State.ENABLED)return false;
                if("neutral".equals(e.fabricatedName))neutral=true;else if("accent".equals(e.fabricatedName))accent=true;else if(!"dynamic".equals(e.fabricatedName))return false;
            }
        }
        return neutral&&accent;
    }
    /** The AOSP controller also reconciles unrelated font/icon categories.
     * Verify each enabled category is already represented by the same exact
     * setting value and no requested non-color entry is absent from inventory. */
    public static boolean managedCategory(String category){
        return category!=null&&category.startsWith(PREFIX)&&!Arrays.asList(PALETTE,ACCENT,DYNAMIC,STYLE,SOURCE,INDEX,BOTH).contains(category);
    }
    public static boolean categoryPreserved(String raw,String identifier,String category){
        if(category==null||!category.matches("[A-Za-z0-9_.-]+"))return false;
        if(PALETTE.equals(category)||ACCENT.equals(category)||DYNAMIC.equals(category))return false;
        return !managedCategory(category)||Objects.equals(identifier,unquote(parse(raw).get(category)));
    }
    public static boolean declaredCategoriesPresent(String raw,Map<String,String> actual){
        for(Map.Entry<String,String> f:parse(raw).entrySet())
            if(managedCategory(f.getKey())&&!Objects.equals(unquote(f.getValue()),actual.get(f.getKey())))return false;
        return true;
    }
    public static boolean singlePrimaryUser(String output){
        if(output==null)return false;
        int count=0;boolean header=false;
        for(String raw:output.split("\\R")){
            String line=raw.trim();if(line.isEmpty())continue;
            if(!header){if(!"Users:".equals(line))return false;header=true;continue;}
            Matcher matcher=Pattern.compile("UserInfo\\{([0-9]+):[^}]*\\}(?: running)?").matcher(line);
            if(!matcher.matches()||!"0".equals(matcher.group(1)))return false;
            count++;
        }
        return header&&count==1;
    }
    /** Encoded value never becomes shell syntax. Only the reviewed fixed key
     * for user zero is permitted; command strings are never executed as scripts. */
    public static String encode(String value){
        StringBuilder s=new StringBuilder();for(byte b:value.getBytes(StandardCharsets.UTF_8))s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();
    }
    public static String decode(String token){
        if(token==null||token.length()>4096||token.length()%2!=0||!token.matches("[0-9a-f]+"))throw new IllegalArgumentException("Invalid palette encoding");
        byte[] b=new byte[token.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(token.substring(i*2,i*2+2),16);
        String v=new String(b,StandardCharsets.UTF_8);parse(v);return v;
    }
    public static String[] command(String command,int user){
        if(user!=0||command==null)throw new IllegalArgumentException("Only the verified primary user is supported");
        if(command.equals("culr current 0"))return new String[]{"/system/bin/am","get-current-user"};
        if(command.equals("culr users 0"))return new String[]{"/system/bin/pm","list","users"};
        if(command.matches("culr lookup 0 [0-4]")){
            String[] families={"system_accent1","system_accent2","system_accent3","system_neutral1","system_neutral2"};
            int which=command.charAt(command.length()-1)-'0';
            return new String[]{"/system/bin/cmd","overlay","lookup","--user","0","android","android:color/"+families[which]+"_500"};
        }
        if(command.equals("culr get 0"))return new String[]{"/system/bin/settings","--user","0","get","secure",SETTING};
        String[] parts=command.split(" ",-1);
        if(parts.length==5&&"culr".equals(parts[0])&&"put".equals(parts[1])&&"0".equals(parts[2])){
            String before=decode(parts[3]),after=decode(parts[4]);
            if(!transition(before,after,37))throw new IllegalArgumentException("Outside color-only settings scope");
            return new String[]{"/system/bin/settings","--user","0","put","secure",SETTING,after};
        }
        throw new IllegalArgumentException("Not a CULR palette command");
    }
    public static String expected(String command){String[] p=command.split(" ",-1);return p.length==5&&"put".equals(p[1])?decode(p[3]):null;}
    public static String observedColor(String output){
        if(output==null)return null;
        String value=output.trim();
        return value.matches("#[0-9A-Fa-f]{8}")?value.toUpperCase(Locale.ROOT):null;
    }
    public static String outputValue(String raw){if(raw==null)return null;return raw.endsWith("\n")?raw.substring(0,raw.length()-1):raw;}
}
