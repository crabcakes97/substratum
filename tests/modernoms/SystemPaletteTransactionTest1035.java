/* Independent host test of CULR's exact policy and transaction. GPL-3.0-or-later. */
package projekt.substratum.modernoms;
import java.util.*;
public final class SystemPaletteTransactionTest1035{
    private static int count;
    private static void check(boolean ok){count++;if(!ok)throw new AssertionError("case "+count);}
    private static void rejected(Runnable test){count++;try{test.run();throw new AssertionError("accepted case "+count);}catch(IllegalArgumentException expected){}}
    static final String ORIGINAL="{ \"android.theme.customization.color_source\":\"home_wallpaper\",\"android.theme.customization.system_palette\":\"123456\",\"android.theme.customization.icon_pack.android\":\"com.example.icons\",\"_applied_timestamp\":1234 }";
    static String candidate(){return SystemPalettePolicy.propose(ORIGINAL,35,"#FF77B7","VIBRANT");}
    static class Journal implements SystemPaletteTransaction.Journal{
        boolean writable=true;SystemPaletteTransaction.Record record;
        public SystemPaletteTransaction.Record get(){return record;}
        public boolean save(SystemPaletteTransaction.Record r){if(!writable)return false;record=r;return true;}
        public boolean clear(){if(!writable)return false;record=null;return true;}
    }
    static class Backend implements SystemPaletteTransaction.Backend{
        String value=ORIGINAL,colors="old-palette",backend="Shizuku:2000",error=null;
        int writes;boolean deny=false,unverified=false,drift=false;
        public SystemPaletteTransaction.Snapshot inspect(){return new SystemPaletteTransaction.Snapshot(value,colors,backend,error);}
        public boolean compareAndWrite(String old,String desired){
            writes++;
            if(drift){value="{\"other\":1}";return false;}
            if(deny||!old.equals(value))return false;
            value=desired;if(!unverified)colors=ORIGINAL.equals(desired)?"old-palette":"new-palette";
            return true;
        }
    }
    public static void main(String[] args){
        String proposal=candidate();Map<String,String> before=SystemPalettePolicy.parse(ORIGINAL),after=SystemPalettePolicy.parse(proposal);
        check(SystemPalettePolicy.unsupported(ORIGINAL,35)==null);
        check("\"FF77B7\"".equals(after.get(SystemPalettePolicy.PALETTE)));check("\"VIBRANT\"".equals(after.get(SystemPalettePolicy.STYLE)));check("\"preset\"".equals(after.get(SystemPalettePolicy.SOURCE)));
        check(after.get("android.theme.customization.icon_pack.android").equals(before.get("android.theme.customization.icon_pack.android")));
        check(after.get("_applied_timestamp").equals(before.get("_applied_timestamp")));
        check(SystemPalettePolicy.transition(ORIGINAL,proposal,35));check(SystemPalettePolicy.transition(proposal,ORIGINAL,35));
        check(!SystemPalettePolicy.transition(ORIGINAL,proposal.replace("com.example.icons","com.other.icons"),35));
        check(SystemPalettePolicy.unsupported("{}",35)!=null);check(SystemPalettePolicy.unsupported("null",35)!=null);check(SystemPalettePolicy.unsupported(ORIGINAL,30)!=null);
        check(SystemPalettePolicy.unsupported(ORIGINAL.replace("123456","com.foreign.overlay"),35)!=null);
        check(SystemPalettePolicy.unsupported(ORIGINAL.replace("home_wallpaper","unknown"),35)!=null);
        check(SystemPalettePolicy.unsupported(ORIGINAL.substring(0,ORIGINAL.length()-1)+",\"android.theme.customization.dynamic_color\":\"com.foreign.dynamic\"}",35)!=null);
        rejected(()->SystemPalettePolicy.parse("{\"x\":1,\"x\":2}"));rejected(()->SystemPalettePolicy.parse("{\"x\":{}}"));rejected(()->SystemPalettePolicy.parse("{\"x\":1,}"));rejected(()->SystemPalettePolicy.parse("{\"x\":\"a;b\"}"));rejected(()->SystemPalettePolicy.parse("{\"x\":\"a'c\"}"));
        rejected(()->SystemPalettePolicy.propose(ORIGINAL,31,"#ABCDEF","VIBRANT"));rejected(()->SystemPalettePolicy.propose(ORIGINAL,33,"#ABCDEF","MONOCHROMATIC"));rejected(()->SystemPalettePolicy.propose(ORIGINAL,35,"#abc","TONAL_SPOT"));
        for(int api=31;api<=37;api++)check(SystemPalettePolicy.propose(ORIGINAL,api,"#FF123456","TONAL_SPOT").contains("\"123456\""));
        String x=SystemPalettePolicy.encode(ORIGINAL);check(SystemPalettePolicy.decode(x).equals(ORIGINAL));
        String req="culr put 0 "+x+" "+SystemPalettePolicy.encode(proposal);
        check(SystemPalettePolicy.command(req,0)[6].equals(proposal));check(SystemPalettePolicy.expected(req).equals(ORIGINAL));
        check(SystemPalettePolicy.command("culr get 0",0)[5].equals(SystemPalettePolicy.SETTING));
        rejected(()->SystemPalettePolicy.command(req,10));rejected(()->SystemPalettePolicy.command("culr put 0 00 00",0));rejected(()->SystemPalettePolicy.command("culr get 1",0));
        rejected(()->SystemPalettePolicy.command("culr put 0 "+x+" "+SystemPalettePolicy.encode(proposal.replace("com.example.icons","com.foreign.icons")),0));
        check(SystemPalettePolicy.singlePrimaryUser("Users:\n\tUserInfo{0:Owner:13} running\n"));check(!SystemPalettePolicy.singlePrimaryUser("Users:\n UserInfo{0:Owner:13}\n UserInfo{10:Work:30}"));check(!SystemPalettePolicy.singlePrimaryUser(""));check(!SystemPalettePolicy.singlePrimaryUser("Users:\n UserInfo{0:Owner:13} running\n unknown user"));
        check(SystemPalettePolicy.compatibleInventory(OmsInventory.parse(0,0,"android\n[x] com.android.systemui:neutral\n[x] com.android.systemui:accent\n[x] com.android.systemui:dynamic\n")));
        check(!SystemPalettePolicy.compatibleInventory(OmsInventory.parse(0,0,"android\n[x] com.android.systemui:neutral\n[x] com.android.systemui:accent\n[x] com.android.shell:custom\n")));
        check(!SystemPalettePolicy.compatibleInventory(OmsInventory.parse(0,0,"android\n[x] com.android.systemui:neutral\n--- com.android.systemui:accent\n")));
        check(SystemPalettePolicy.categoryPreserved(ORIGINAL,"com.example.icons","android.theme.customization.icon_pack.android"));
        check(!SystemPalettePolicy.categoryPreserved(ORIGINAL,"com.foreign.icons","android.theme.customization.icon_pack.android"));
        check(!SystemPalettePolicy.categoryPreserved(ORIGINAL,"com.example.font","android.theme.customization.font"));
        check(!SystemPalettePolicy.categoryPreserved(ORIGINAL,"com.foreign.palette",SystemPalettePolicy.PALETTE));
        check(SystemPalettePolicy.categoryPreserved(ORIGINAL,"com.motorola.overlay","com.motorola.customization"));
        check(SystemPalettePolicy.categoryPreserved(ORIGINAL,"com.android.vendor","null"));
        check(!SystemPalettePolicy.categoryPreserved(ORIGINAL,"com.android.vendor",""));
        check(SystemPalettePolicy.declaredCategoriesPresent(ORIGINAL,Collections.singletonMap("android.theme.customization.icon_pack.android","com.example.icons")));
        check(!SystemPalettePolicy.declaredCategoriesPresent(ORIGINAL,Collections.emptyMap()));
        check(NativeOverlayPolicy.command("/system/bin/cmd overlay dump --user 0 category com.example.icons",0,false).length==7);
        rejected(()->NativeOverlayPolicy.command("/system/bin/cmd overlay dump --user 0 category com.example.icons",1,false));
        Backend b=new Backend();Journal j=new Journal();SystemPaletteTransaction t=new SystemPaletteTransaction(b,j);
        SystemPaletteTransaction.Snapshot snap=b.inspect();check(t.apply(35,snap,"#FF77B7","VIBRANT").startsWith("Verified"));check(j.record.original.equals(ORIGINAL));check(j.record.applied.equals(candidate()));check(b.writes==1);
        check(t.apply(35,b.inspect(),"#123456","TONAL_SPOT").startsWith("Restore"));check(b.writes==1);
        check(t.restore().startsWith("Original setting and Android colors verified"));check(b.value.equals(ORIGINAL));check(j.record==null);check(b.writes==2);
        b=new Backend();j=new Journal();t=new SystemPaletteTransaction(b,j);snap=b.inspect();b.backend="Root";check(t.apply(35,snap,"#FF77B7","VIBRANT").startsWith("System palette changed"));check(b.writes==0);
        b=new Backend();j=new Journal();t=new SystemPaletteTransaction(b,j);j.writable=false;check(t.apply(35,b.inspect(),"#FF77B7","VIBRANT").startsWith("Cannot save"));check(b.writes==0);
        b=new Backend();j=new Journal();t=new SystemPaletteTransaction(b,j);b.deny=true;check(t.apply(35,b.inspect(),"#FF77B7","VIBRANT").startsWith("System setting unchanged"));check(j.record==null);check(b.writes==1);
        b=new Backend();j=new Journal();t=new SystemPaletteTransaction(b,j);b.unverified=true;check(t.apply(35,b.inspect(),"#FF77B7","VIBRANT").contains("not yet verified"));check(j.record!=null);check(t.status(b.inspect()).contains("unchanged/unverified"));check(t.restore().startsWith("Original setting and Android colors verified"));check(j.record==null);
        b=new Backend();j=new Journal();t=new SystemPaletteTransaction(b,j);b.drift=true;check(t.apply(35,b.inspect(),"#FF77B7","VIBRANT").startsWith("System result uncertain"));check(j.record!=null);check(t.restore().contains("outside CULR"));check(b.writes==1);
        b=new Backend();j=new Journal();t=new SystemPaletteTransaction(b,j);check(t.apply(35,b.inspect(),"#FF77B7","VIBRANT").startsWith("Verified"));b.error="foreign overlay";check(t.restore().startsWith("Unavailable"));check(j.record!=null);check(b.writes==1);
        System.out.println("PASS "+count+" CULR system palette strict policy, current-user, foreign-overlay, journal, compare-before-write, readback and restore assertions (host simulation)");
    }
}
