/* CRONCH Labs — independent modern OMS compatibility scaffold.
 * SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.modernoms;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Executes only fixed, read-only probes. Root is granted explicitly by the device owner. */
public final class OmsReadOnlyProbe {
    private OmsReadOnlyProbe() {}
    private static final int MAX_OUTPUT=262144;
    public static final class Result {
        public final int code; public final String out, err;
        public Result(int code,String out,String err){this.code=code;this.out=out;this.err=err;}
        String diagnosis(){
            if(code==0)return "exit 0";
            if(code==-1)return "execution timed out, unavailable, or output limit";
            if(err.contains("Failed transaction")||out.contains("Failed transaction"))return "exit "+code+" — Binder transaction failed";
            if(err.toLowerCase(java.util.Locale.ROOT).contains("permission denied"))return "exit "+code+" — permission denied";
            return "exit "+code;
        }
    }
    public static final class Snapshot {
        public final OmsCapabilities caps;
        public final List<OmsInventory.Entry> inventory;
        public final String status;
        public final boolean listSucceeded;
        Snapshot(OmsCapabilities caps,List<OmsInventory.Entry> inventory,String status,boolean listSucceeded){
            this.caps=caps;this.inventory=inventory;this.status=status;this.listSucceeded=listSucceeded;
        }
    }
    private static final class Capture extends Thread {
        private final InputStream in;
        final ByteArrayOutputStream out=new ByteArrayOutputStream();
        boolean failed;
        Capture(InputStream in){super("OMS bounded capture");this.in=in;setDaemon(true);}
        @Override public void run(){
            try(InputStream stream=in){
                byte[] b=new byte[4096];int n;
                while((n=stream.read(b))!=-1){
                    if(out.size()+n>MAX_OUTPUT){failed=true;return;}
                    out.write(b,0,n);
                }
            }catch(Exception e){failed=true;}
        }
        String value(){return new String(out.toByteArray(),StandardCharsets.UTF_8);}
    }
    public interface Transport { Result execute(String command,byte[] input,int seconds) throws Exception; int uid(); }
    private static volatile Transport transport;
    public static void setTransport(Transport value){transport=value;}
    private static final ThreadLocal<Session> session=new ThreadLocal<>();
    /** Capture the selected transport for a complete request; loss is a failure,
     * not an implicit retry under a stronger or different identity. */
    public static final class Session implements AutoCloseable {
        private final Session outer;
        private final Transport captured;
        private Session(){outer=session.get();captured=outer==null?transport:outer.captured;session.set(this);}
        @Override public void close(){if(outer==null)session.remove();else session.set(outer);}
    }
    public static Session pin(){return new Session();}
    private static Transport selected(){Session active=session.get();return active==null?transport:active.captured;}
    public static boolean shellTransport(){Transport t=selected();return t!=null&&t.uid()==2000;}
    public static String backend(){Transport t=selected();return t==null?"Root (su)":t.uid()==2000?"Shizuku (shell 2000)":"Shizuku (root 0)";}
    public static Result transportCommand(String command,byte[] input,int seconds) throws Exception {
        Transport t=selected();if(t!=transport)throw new java.io.IOException("Backend changed; start a new verified operation");if(t==null)return null;return t.execute(command,input,seconds);
    }
    public static boolean uidAccepted(int exit,String value){Transport t=selected();int expected=t==null?0:t.uid();return (expected==0||expected==2000)&&exit==0&&value!=null&&value.trim().equals(String.valueOf(expected));}
    private static Result run(int seconds,String... args) {
        Process process=null;
        try {
            if(args.length==3&&args[0].equals("su")&&args[1].equals("-c")){Result bridged=transportCommand(args[2],null,seconds);if(bridged!=null)return bridged;}
            process=new ProcessBuilder(args).start();
            Capture stdout=new Capture(process.getInputStream()),stderr=new Capture(process.getErrorStream());
            stdout.start();stderr.start();
            process.getOutputStream().close();
            if(!process.waitFor(seconds,TimeUnit.SECONDS)){process.destroyForcibly();return new Result(-1,"","");}
            stdout.join(1500);stderr.join(1500);
            if(stdout.isAlive()||stderr.isAlive()||stdout.failed||stderr.failed)return new Result(-1,"","");
            return new Result(process.exitValue(),stdout.value(),stderr.value());
        } catch(Exception failure){return new Result(-1,"","");}
        finally{if(process!=null)process.destroy();}
    }
    /** CULR's bounded command uses Android's settings service, not the OMS
     * toggle planner. Both transports retain exact current-user and setting checks. */
    public static Result paletteIdentity(){
        try(Session ignored=pin()){return run(30,"su","-c","/system/bin/id -u");}
    }
    public static Result paletteCommand(String request,int user){
        try(Session ignored=pin()){
            String[] argv=SystemPalettePolicy.command(request,user);
            Result identity=run(request.startsWith("culr lookup ")?3:30,"su","-c","/system/bin/id -u");
            if(!uidAccepted(identity.code,identity.out))return new Result(-1,"","Palette transport UID not verified");
            Result bridged=transportCommand(request,null,request.startsWith("culr lookup ")?3:15);if(bridged!=null)return bridged;
            String before=SystemPalettePolicy.expected(request);
            if(before!=null){
                Result current=run(15,"su","-c","/system/bin/am get-current-user");
                Result users=run(15,"su","-c","/system/bin/pm list users");
                Result old=run(15,"su","-c","/system/bin/settings --user 0 get secure "+SystemPalettePolicy.SETTING);
                if(current.code!=0||!"0".equals(current.out.trim())||users.code!=0||!SystemPalettePolicy.singlePrimaryUser(users.out)||
                    old.code!=0||!before.equals(SystemPalettePolicy.outputValue(old.out)))return new Result(-1,"","Palette state or user changed");
            }
            StringBuilder command=new StringBuilder();
            for(String arg:argv){if(command.length()>0)command.append(' ');command.append("'").append(arg).append("'");}
            return run(request.startsWith("culr lookup ")?3:15,"su","-c",command.toString());
        }catch(Exception failure){return new Result(-1,"","Palette command unavailable");}
    }
    public static Result paletteInventory(int user){
        try(Session ignored=pin()){if(user!=0)return new Result(-1,"","Unsupported user");return run(15,"su","-c","/system/bin/cmd overlay list --user 0");}
    }
    public static Result paletteCategory(String identifier){
        try(Session ignored=pin()){if(!NativeOverlayPolicy.validId(identifier))return new Result(-1,"","Invalid overlay ID");return run(3,"su","-c","/system/bin/cmd overlay dump --user 0 category "+identifier);}
    }
    static boolean uidWasRoot(int exit,String stdout){
        return exit==0 && stdout!=null && stdout.trim().equals("0");
    }
    public interface RootObserver { void checked(boolean granted,String status); }
    public static Snapshot scan(int sdk,int user,boolean explicitlyRequestRoot){
        return scan(sdk,user,explicitlyRequestRoot,null);
    }
    public static Snapshot scan(int sdk,int user,boolean explicitlyRequestRoot,RootObserver observer){try(Session ignored=pin()){return scanPinned(sdk,user,explicitlyRequestRoot,observer);}}
    private static Snapshot scanPinned(int sdk,int user,boolean explicitlyRequestRoot,RootObserver observer){
        if(user<0||sdk<31||sdk>37)return new Snapshot(
            OmsCapabilities.fromHelp(sdk,false,-1,null),Collections.emptyList(),"Version not in QA matrix",false);
        boolean root=false;
        String rootStatus="Root: not requested";
        if(explicitlyRequestRoot){
            Result id=run(45,"su","-c","/system/bin/id -u");
            root=uidAccepted(id.code,id.out);
            rootStatus="Backend UID: "+(root?"verified "+id.out.trim():("not verified ("+id.diagnosis()+")"));
            if(observer!=null)observer.checked(root,rootStatus);
            if(!root)return new Snapshot(OmsCapabilities.fromHelp(sdk,false,-1,null),Collections.emptyList(),rootStatus,false);
        }
        Result service=root?run(15,"su","-c","/system/bin/service check overlay"):run(15,"/system/bin/service","check","overlay");
        Result help=root?run(15,"su","-c","/system/bin/cmd overlay help"):run(15,"/system/bin/cmd","overlay","help");
        OmsCapabilities caps=OmsCapabilities.fromHelp(sdk,root,help.code,help.out);
        // The user proved help can succeed yet an app's context can differ; list
        // is a separate read-only command, not conditional on a parser heuristic.
        Result listed=root?run(15,"su","-c","/system/bin/cmd overlay list --user "+user):
            run(15,"/system/bin/cmd","overlay","list","--user",String.valueOf(user));
        List<OmsInventory.Entry> entries=OmsInventory.parse(user,listed.code,listed.out);
        String serviceStatus=service.code==0&&service.out.contains("Service overlay: found")?"present":service.diagnosis();
        String helpStatus=help.diagnosis()+(help.code==0&&!caps.canInventory()?" (unrecognized help format)":"");
        return new Snapshot(caps,entries,rootStatus+"\nService: "+serviceStatus+"\nHelp: "+helpStatus+
            "\nList: "+listed.diagnosis()+(listed.code==0&&entries.isEmpty()?" (empty or unrecognized inventory)":""),listed.code==0);
    }
    /** Only CRONCH's fixture, after the caller checks all three pinned package certificates. The platform retains its overlayable policy. */
    public static String setColorFixture(int sdk,int user,boolean enable){
        if(user<0||sdk<31||sdk>37)return "Unsupported user or OS";
        Snapshot before=scan(sdk,user,true);
        if(!before.caps.rootGranted||!before.listSucceeded)return before.status;
        final String pkg="org.cronch.fixtures.purpletheme.overlay",target="org.cronch.fixtures.colorpreview";
        OmsInventory.Entry exact=null;
        for(OmsInventory.Entry entry:before.inventory)if(entry.packageName.equals(pkg)&&entry.target.equals(target)&&entry.fabricatedName==null)exact=entry;
        if(exact==null||exact.state==OmsInventory.State.UNKNOWN)return "Fixture is not installed or OMS cannot map it";
        Result r=run(15,"su","-c","/system/bin/cmd overlay "+(enable?"enable":"disable")+" --user "+user+" "+pkg);
        if(r.code!=0)return "OMS rejected fixture: "+r.diagnosis();
        Snapshot after=scan(sdk,user,true);
        for(OmsInventory.Entry entry:after.inventory)
            if(entry.packageName.equals(pkg)&&entry.target.equals(target)&&entry.fabricatedName==null
                &&entry.state==(enable?OmsInventory.State.ENABLED:OmsInventory.State.DISABLED))return "Verified OMS state: "+entry.state;
        return "OMS did not verify the requested state. Open Manager and refresh.";
    }
    /** Only local compiler-generated ordinary RROs. Caller must verify installed
     * signature and private journal before entry. Android still enforces idmap policy. */
    public static String setGenerated(int sdk,int user,String pkg,String target,boolean enabled){try(Session ignored=pin()){return setGeneratedPinned(sdk,user,pkg,target,enabled);}}
    private static String setGeneratedPinned(int sdk,int user,String pkg,String target,boolean enabled){
        if(user<0||sdk<31||sdk>37||pkg==null||!FoundryInstallPlan.generated(pkg)
                ||target==null||!target.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
                ||target.equals("com.android.systemui")||target.equals("com.android.settings"))return "Ineligible overlay";
        // Help text is diagnostic, not authorization. Verify UID and only
        // the target's real native inventory rather than unrelated OEM rows.
        Result identity=run(45,"su","-c","/system/bin/id -u");
        if(!uidAccepted(identity.code,identity.out))return "Root UID not verified: "+identity.diagnosis();
        Result listed=targetedList(user,target);
        if(listed.code!=0)return "Native overlay list did not succeed: "+listed.diagnosis()+" "+brief(listed.err);
        OmsInventory.Entry entry=findTargeted(listed,pkg,target,user);
        if(entry==null)return "Exact generated package/target/user not in fresh native inventory";
        if(entry.state==OmsInventory.State.UNKNOWN)return "Native state UNKNOWN; idmap/overlay policy has not accepted this overlay";
        if(entry.protectedTarget())return "Protected target is not eligible";
        boolean old=entry.state==OmsInventory.State.ENABLED;
        Result dump=run(15,"su","-c","/system/bin/cmd overlay dump --user "+user+" "+pkg);
        if(dump.code!=0)return "Native dump failed: "+dump.diagnosis()+" "+brief(dump.err);
        String dumpError=GeneratedOverlayPolicy.check(dump.out,pkg,target,user,old);
        if(dumpError!=null)return dumpError;
        if(old==enabled)return "Verified OMS state: "+entry.state;
        Result cmd=run(15,"su","-c","/system/bin/cmd overlay "+(enabled?"enable":"disable")+" --user "+user+" "+pkg);
        OmsInventory.Entry verified=findTargeted(targetedList(user,target),pkg,target,user);
        if(cmd.code==0&&verified!=null&&verified.state==(enabled?OmsInventory.State.ENABLED:OmsInventory.State.DISABLED))return "Verified OMS state: "+verified.state;
        // Only roll back this exact compiler-owned package, never system or unrelated overlays.
        if(verified!=null&&verified.state!=OmsInventory.State.UNKNOWN&&verified.state!=(old?OmsInventory.State.ENABLED:OmsInventory.State.DISABLED)){
            run(15,"su","-c","/system/bin/cmd overlay "+(old?"enable":"disable")+" --user "+user+" "+pkg);
            verified=findTargeted(targetedList(user,target),pkg,target,user);
        }
        String detail=(cmd.code==0?"requested state did not verify":cmd.diagnosis()+" "+brief(cmd.err));
        return verified!=null&&verified.state==(old?OmsInventory.State.ENABLED:OmsInventory.State.DISABLED)?"Native OMS: "+detail+"; prior state confirmed":"Native state not verified: "+detail+"; inspect Manager";
    }
    private static OmsInventory.Entry nativeExact(Result result,OmsInventory.Entry requested){
        if(result==null||result.code!=0)return null;
        OmsInventory.Entry found=null;
        for(OmsInventory.Entry e:OmsInventory.parse(requested.user,result.code,result.out))
            if(e.user==requested.user&&e.target.equals(requested.target)&&e.identifier().equals(requested.identifier())){if(found!=null)return null;found=e;}
        return found;
    }
    /** Individual user-confirmed native mutation; no policy modification, no exclusive toggles. */
    public static String inspectNative(int sdk,OmsInventory.Entry selected){
        try(Session ignored=pin()){
            if(sdk<31||sdk>37||selected==null||!NativeOverlayPolicy.validId(selected.identifier())||!NativeOverlayPolicy.validPackage(selected.target)||selected.user<0||selected.state==OmsInventory.State.UNKNOWN)return "Overlay is not mapped";
            Result id=run(45,"su","-c","/system/bin/id -u");if(!uidAccepted(id.code,id.out))return "Backend unavailable";
            OmsInventory.Entry found=nativeExact(targetedList(selected.user,selected.target),selected);
            if(found==null||found.state!=selected.state)return "Overlay state changed; refresh before trying again";
            Result dump=run(15,"su","-c","/system/bin/cmd overlay dump --user "+found.user+" "+found.identifier());
            return dump.code==0?NativeOverlayPolicy.check(dump.out,found):"Native dump failed: "+dump.diagnosis();
        }
    }
    /** Explain an UNKNOWN list row with one read-only exact dump. Even a
     * successful diagnostic cannot authorize enabling or disabling an UNKNOWN row. */
    public static String inspectUnknownNative(int sdk,OmsInventory.Entry selected){
        try(Session ignored=pin()){
            if(sdk<31||sdk>37||selected==null||selected.state!=OmsInventory.State.UNKNOWN||!NativeOverlayPolicy.validId(selected.identifier())||!NativeOverlayPolicy.validPackage(selected.target)||selected.user<0)return "Native state unverified";
            Result id=run(45,"su","-c","/system/bin/id -u");if(!uidAccepted(id.code,id.out))return "Backend unavailable; exact state unknown";
            OmsInventory.Entry found=nativeExact(targetedList(selected.user,selected.target),selected);
            if(found==null||found.state!=OmsInventory.State.UNKNOWN)return "Overlay inventory changed or unavailable; refresh Manager";
            Result dump=run(15,"su","-c","/system/bin/cmd overlay dump --user "+found.user+" "+found.identifier());
            return NativeOverlayDiagnostic.classify(found,dump);
        }
    }
    public static String setNative(int sdk,OmsInventory.Entry selected,boolean enabled){try(Session ignored=pin()){return setNativePinned(sdk,selected,enabled);}}
    private static String setNativePinned(int sdk,OmsInventory.Entry selected,boolean enabled){
        if(sdk<31||sdk>37||selected==null||!NativeOverlayPolicy.validId(selected.identifier())||!NativeOverlayPolicy.validPackage(selected.target)||selected.user<0||selected.state==OmsInventory.State.UNKNOWN)return "Overlay not eligible";
        Result id=run(45,"su","-c","/system/bin/id -u");if(!uidAccepted(id.code,id.out))return "Backend unavailable: "+id.diagnosis();
        OmsInventory.Entry old=nativeExact(targetedList(selected.user,selected.target),selected);
        if(old==null||old.state!=selected.state)return "Overlay state changed; refresh before trying again";
        String prefix="/system/bin/cmd overlay ";
        Result dump=run(15,"su","-c",prefix+"dump --user "+old.user+" "+old.identifier());
        String failure=dump.code==0?NativeOverlayPolicy.check(dump.out,old):dump.diagnosis();
        if(failure!=null)return failure;
        if((old.state==OmsInventory.State.ENABLED)==enabled)return "Verified OMS state: "+old.state;
        Result r=run(15,"su","-c",prefix+(enabled?"enable":"disable")+" --user "+old.user+" "+old.identifier());
        OmsInventory.Entry after=nativeExact(targetedList(old.user,old.target),old);
        if(r.code==0&&after!=null&&after.state==(enabled?OmsInventory.State.ENABLED:OmsInventory.State.DISABLED)){
            Result verifiedDump=run(15,"su","-c",prefix+"dump --user "+after.user+" "+after.identifier());
            if(verifiedDump.code==0&&NativeOverlayPolicy.check(verifiedDump.out,after)==null)return "Verified OMS state: "+after.state;
        }
        if(after!=null&&after.state!=OmsInventory.State.UNKNOWN&&after.state!=old.state){
            Result currentDump=run(15,"su","-c",prefix+"dump --user "+after.user+" "+after.identifier());
            if(currentDump.code!=0||NativeOverlayPolicy.check(currentDump.out,after)!=null)return "Native state uncertain; saved prior state retained; refresh Manager";
            run(15,"su","-c",prefix+(old.state==OmsInventory.State.ENABLED?"enable":"disable")+" --user "+old.user+" "+old.identifier());
            after=nativeExact(targetedList(old.user,old.target),old);
        }
        return "Native OMS did not verify request: "+r.diagnosis()+" "+brief(r.err)+(after!=null&&after.state==old.state?"; previous state retained":"; refresh Manager");
    }
    public static final class FoundryStatus {
        public final boolean exists,enabled;public final String conflict;
        FoundryStatus(boolean exists,boolean enabled,String conflict){this.exists=exists;this.enabled=enabled;this.conflict=conflict;}
    }
    /** Inspect exact generated target before a transaction; do not alter older
     * fixtures or overlays installed by another app identity. */
    public static FoundryStatus foundryStatus(int user,String pkg,String target)throws java.io.IOException{try(Session ignored=pin()){return foundryStatusPinned(user,pkg,target);}}
    private static FoundryStatus foundryStatusPinned(int user,String pkg,String target)throws java.io.IOException{
        if(user<0||!FoundryInstallPlan.generated(pkg)||target==null||!target.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
            ||target.equals("com.android.systemui")||target.equals("com.android.settings"))throw new java.io.IOException("Ineligible compiler target");
        Result root=run(45,"su","-c","/system/bin/id -u");
        if(!uidAccepted(root.code,root.out))throw new java.io.IOException("Root UID not verified: "+root.diagnosis());
        Result listed=targetedList(user,target);
        if(listed.code!=0)throw new java.io.IOException("Target OMS inventory failed: "+listed.diagnosis());
        java.util.List<OmsInventory.Entry> entries=OmsInventory.parse(user,listed.code,listed.out);
        if(!listed.out.trim().isEmpty()&&entries.isEmpty())throw new java.io.IOException("Target OMS inventory format unrecognized");
        String conflict=null;
        for(OmsInventory.Entry e:entries){
            if(e.target.equals(target)&&e.state==OmsInventory.State.ENABLED&&!e.packageName.equals(pkg)&&
                (e.packageName.startsWith("org.cronch.generated.o")||e.packageName.startsWith("org.cronch.foundry.o")||e.packageName.equals("org.cronch.fixtures.purpletheme.overlay")))
                conflict="Disable the earlier verified test overlay in its original app first: "+e.packageName;
        }
        OmsInventory.Entry entry=findTargeted(listed,pkg,target,user);
        if(entry==null)return new FoundryStatus(false,false,conflict);
        if(entry.state==OmsInventory.State.UNKNOWN||entry.protectedTarget())throw new java.io.IOException("Compiler overlay has unknown or protected native state");
        boolean enabled=entry.state==OmsInventory.State.ENABLED;
        Result dump=run(15,"su","-c","/system/bin/cmd overlay dump --user "+user+" "+pkg);
        if(dump.code!=0)throw new java.io.IOException("Native dump failed: "+dump.diagnosis());
        String error=GeneratedOverlayPolicy.check(dump.out,pkg,target,user,enabled);
        if(error!=null)throw new java.io.IOException(error);
        return new FoundryStatus(true,enabled,conflict);
    }
    private static Result targetedList(int user,String target){
        return run(15,"su","-c","/system/bin/cmd overlay list --user "+user+" "+target);
    }
    private static OmsInventory.Entry findTargeted(Result result,String pkg,String target,int user){
        if(result==null||result.code!=0)return null;
        for(OmsInventory.Entry e:OmsInventory.parse(user,result.code,result.out))if(e.user==user&&e.fabricatedName==null&&pkg.equals(e.packageName)&&target.equals(e.target))return e;
        return null;
    }

    private static String brief(String value){
        if(value==null)return "";
        String clean=value.replaceAll("[\\p{Cntrl}&&[^\\n\\t]]","").trim();
        return clean.substring(0,Math.min(400,clean.length()));
    }

}
