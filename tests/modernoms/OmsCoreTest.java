package projekt.substratum.modernoms;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
public class OmsCoreTest {
    static int checks;
    static void yes(boolean condition,String label) { if(!condition) throw new AssertionError(label); checks++; }
    static void refuses(Runnable r,String label) {
        boolean failed=false; try {r.run();}catch(IllegalStateException|IllegalArgumentException e){failed=true;}
        yes(failed,label);
    }
    public static void main(String[] a) throws Exception {
        yes(OmsReadOnlyProbe.uidWasRoot(0,"0\n"),"verified numeric root UID");
        yes(!OmsReadOnlyProbe.uidWasRoot(1,"0\n"),"failed command cannot imply root");
        yes(!OmsReadOnlyProbe.uidWasRoot(0,"2000\n"),"shell UID is not root");
        yes(!OmsReadOnlyProbe.uidWasRoot(0,"denied"),"denial text is not root");
        yes(!OmsReadOnlyProbe.uidWasRoot(0,""),"empty output is not root");
        int[] sdk={31,32,33,34,35,36,37};
        String[] ver={"12","12L","13","14","15","16","17"};
        for(int i=0;i<sdk.length;i++) {
            String help=new String(Files.readAllBytes(Paths.get(a[0],ver[i]+".txt")),StandardCharsets.UTF_8);
            OmsCapabilities c=OmsCapabilities.fromHelp(sdk[i],true,0,help);
            yes(c.supportedSdk()&&c.canInventory()&&c.canManageOwned()&&c.canInspectResource(),"core "+ver[i]);
            yes(c.hasFabricationInterface()&&c.fabricateUserArgument==(sdk[i]<36),"FRRO user "+ver[i]);
            yes(c.fabricateFileArgument==(sdk[i]>=34),"FRRO file "+ver[i]);
            yes(c.has("partition-order")== (sdk[i]>=35),"partition order "+ver[i]);
            OmsCapabilities denied=OmsCapabilities.fromHelp(sdk[i],false,0,help);
            yes(!denied.canManageOwned()&&!denied.hasFabricationInterface(),"root gate "+ver[i]);
            OmsCommandPlanner.VerifiedOverlay owned=new OmsCommandPlanner.VerifiedOverlay("org.cronch.overlay",null,"org.cronch.test",null,0,true,true);
            yes(OmsCommandPlanner.changeOwned(c,0,owned,true).equals(Arrays.asList("cmd","overlay","enable","--user","0","org.cronch.overlay")),"ordered tokens");
            refuses(()->OmsCommandPlanner.changeOwned(denied,0,owned,true),"deny root");
            refuses(()->OmsCommandPlanner.changeOwned(c,10,owned,true),"wrong user");
            refuses(()->OmsCommandPlanner.changeOwned(c,0,new OmsCommandPlanner.VerifiedOverlay("org.cronch.overlay",null,"org.cronch.test","android.theme.customization.system_palette",0,true,true),false),"monet protected");
            refuses(()->OmsCommandPlanner.changeOwned(c,0,new OmsCommandPlanner.VerifiedOverlay("org.cronch.overlay",null,"org.cronch.test",null,0,false,true),true),"unknown ownership");
            refuses(()->OmsCommandPlanner.changeOwned(c,0,new OmsCommandPlanner.VerifiedOverlay("org.cronch.overlay;bad",null,"org.cronch.test",null,0,true,true),true),"unsafe token");
            refuses(()->OmsCommandPlanner.changeOwned(c,0,new OmsCommandPlanner.VerifiedOverlay("org.cronch.overlay",null,"com.android.systemui",null,0,true,true),true),"systemui excluded");
            refuses(()->OmsCommandPlanner.list(c,-1),"explicit user");
            yes(OmsCommandPlanner.lookup(c,0,"android","color","system_accent1_500").equals(Arrays.asList("cmd","overlay","lookup","--user","0","android","android:color/system_accent1_500")),"readonly lookup");
            yes(!OmsCapabilities.fromHelp(sdk[i],true,1,help).canManageOwned(),"failed probe denied");
        }
        yes(!OmsCapabilities.fromHelp(38,true,0,"  list [--user USER]\n  dump\n  enable\n  disable").canManageOwned(),"unknown SDK rejected");
        yes(!OmsCapabilities.fromHelp(37,true,0,"service unavailable").canManageOwned(),"no assumed service");
        String fixture="org.cronch.test\n[ ] org.cronch.overlay\n[x] org.cronch.other\n--- org.cronch.missing\n\nandroid\n[x] com.android.systemui:palette\n";
        java.util.List<OmsInventory.Entry> inventory=OmsInventory.parse(10,0,fixture);
        yes(inventory.size()==4,"inventory parses four states");
        yes(inventory.get(0).state==OmsInventory.State.DISABLED&&inventory.get(0).user==10,"explicit user and disabled state");
        yes(inventory.get(1).state==OmsInventory.State.ENABLED,"enabled state");
        yes(inventory.get(2).state==OmsInventory.State.UNKNOWN,"unknown state");
        yes(inventory.get(3).protectedTarget()&&"palette".equals(inventory.get(3).fabricatedName),"fabricated platform palette protected");
        yes(OmsInventory.parse(10,1,fixture).isEmpty(),"failed list ignored");
        yes(OmsInventory.parse(-1,0,fixture).isEmpty(),"negative user ignored");
        yes(OmsInventory.parse(10,0,"[x] org.cronch.overlay").isEmpty(),"orphan row refused");
        yes(OmsInventory.parse(10,0,"org.cronch.test\n[x] org.cronch.overlay;bad").isEmpty(),"malformed overlay identifier refused");
        yes(OmsInventory.parse(10,0,"org.cronch.test\n[x] org.cronch.overlay\nunknown OEM status").isEmpty(),"partial inventory refused");
        String help=new String(Files.readAllBytes(Paths.get(a[0],"16.txt")),StandardCharsets.UTF_8);
        OmsCapabilities root=OmsCapabilities.fromHelp(36,true,0,help);
        String signer=String.join("",java.util.Collections.nCopies(64,"a"));
        OwnedOverlayRegistry.Record record=new OwnedOverlayRegistry.Record("org.cronch.overlay","org.cronch.test",signer,"cronch.test",10);
        OwnedOverlayRegistry.Preview preview=OwnedOverlayRegistry.preview(root,inventory.get(0),record,10,signer,"cronch.test",true,true);
        yes(preview.eligible,"locally registered and independently verified preview");
        yes(preview.apply.get(2).equals("enable")&&preview.rollback.get(2).equals("disable"),"inverse captures old state");
        yes(!OwnedOverlayRegistry.preview(root,inventory.get(0),null,10,signer,"cronch.test",true,true).eligible,"unknown registry refused");
        yes(!OwnedOverlayRegistry.preview(root,inventory.get(0),record,0,signer,"cronch.test",true,true).eligible,"wrong user refused");
        yes(!OwnedOverlayRegistry.preview(root,inventory.get(0),record,10,"bad","cronch.test",true,true).eligible,"wrong signer refused");
        yes(!OwnedOverlayRegistry.preview(root,inventory.get(0),record,10,signer,"other",true,true).eligible,"wrong category refused");
        yes(!OwnedOverlayRegistry.preview(root,inventory.get(0),record,10,signer,"cronch.test",false,true).eligible,"unverified mutability refused");
        yes(!OwnedOverlayRegistry.preview(root,inventory.get(0),record,10,signer,"cronch.test",true,false).eligible,"no-op refused");
        yes(!OwnedOverlayRegistry.preview(root,inventory.get(3),record,10,signer,"cronch.test",true,false).eligible,"system palette refused");
        yes(!OwnedOverlayRegistry.preview(OmsCapabilities.fromHelp(36,false,0,help),inventory.get(0),record,10,signer,"cronch.test",true,true).eligible,"root not granted refused");
        yes(!OmsReadOnlyProbe.scan(38,10,true).caps.probeSucceeded,"unknown SDK no root process");
        yes(!OmsReadOnlyProbe.scan(36,-1,true).caps.probeSucceeded,"invalid user no root process");
        System.out.println("PASS: "+checks+" modern OMS capability, inventory and planner host assertions across API 31–37");
    }
}
