package projekt.substratum.modernoms;
public final class NativeManagerSelectionTest1032 {
    private static final String TARGET="com.example.target", MUTABLE="com.example.mutable", STATIC="com.example.immutable";
    private static final String LIST=TARGET+"\n[ ] "+MUTABLE+"\n[x] "+STATIC+"\n--- com.example.unknown\n";
    static int assertions;
    static void yes(boolean ok,String label){assertions++;if(!ok)throw new AssertionError(label);}
    static final class Backend implements OmsReadOnlyProbe.Transport {
        boolean enabled=false,mutable=true,contradict=false,denied=false,stale=false;
        int mutations,listCalls,dumpCalls;
        public int uid(){return 2000;}
        public OmsReadOnlyProbe.Result execute(String c,byte[] input,int timeout){
            if(c.equals("/system/bin/id -u"))return new OmsReadOnlyProbe.Result(0,denied?"10000":"2000","");
            if(c.equals("/system/bin/cmd overlay list --user 0 "+TARGET)){
                listCalls++;return new OmsReadOnlyProbe.Result(0,(enabled||stale?LIST.replace("[ ] "+MUTABLE,"[x] "+MUTABLE):LIST),"");
            }
            if(c.startsWith("/system/bin/cmd overlay dump --user 0 ")){
                dumpCalls++;String id=c.substring(c.lastIndexOf(' ')+1);
                boolean on=id.equals(STATIC)||enabled;boolean mut=id.equals(MUTABLE)&&mutable;
                String dump="mPackageName: "+id+"\nmOverlayName: null\nmUserId: 0\nmTargetPackageName: "+TARGET+"\nmState: "+(on?"STATE_ENABLED":"STATE_DISABLED")+"\nmIsEnabled: "+on+"\nmIsMutable: "+mut+"\nmIsFabricated: false\n";
                if(contradict)dump+="mIsMutable: true\n";
                return new OmsReadOnlyProbe.Result(0,dump,"");
            }
            if(c.equals("/system/bin/cmd overlay enable --user 0 "+MUTABLE)){mutations++;enabled=true;return new OmsReadOnlyProbe.Result(0,"","");}
            if(c.equals("/system/bin/cmd overlay disable --user 0 "+MUTABLE)){mutations++;enabled=false;return new OmsReadOnlyProbe.Result(0,"","");}
            throw new AssertionError("Unexpected native command "+c);
        }
    }
    public static void main(String[] args){
        Backend backend=new Backend();OmsReadOnlyProbe.setTransport(backend);
        try{
            OmsInventory.Entry mut=OmsInventory.parse(0,0,LIST).get(0);
            OmsInventory.Entry fixed=OmsInventory.parse(0,0,LIST).get(1);
            OmsInventory.Entry unknown=OmsInventory.parse(0,0,LIST).get(2);
            NativeManagerSelection ui=new NativeManagerSelection();
            yes(!ui.eligible(mut)&&!ui.known(mut),"look-alike list row is not selectable before inspection");
            ui.record(mut,OmsReadOnlyProbe.inspectNative(37,mut));
            yes(ui.known(mut)&&ui.eligible(mut),"actual exact mutable dump authorizes UI selection");
            ui.record(fixed,OmsReadOnlyProbe.inspectNative(37,fixed));
            yes(ui.known(fixed)&&!ui.eligible(fixed)&&ui.failure(fixed).contains("mIsMutable"),"immutable row explicitly ineligible");
            ui.record(unknown,OmsReadOnlyProbe.inspectNative(37,unknown));
            yes(ui.known(unknown)&&!ui.eligible(unknown),"unknown state never selected");
            yes(backend.mutations==0&&backend.listCalls==2&&backend.dumpCalls==2,"inspection read-only");
            backend.mutable=false;
            yes(OmsReadOnlyProbe.setNative(37,mut,true).contains("mIsMutable")&&backend.mutations==0,"Apply still refuses new immutable state even with stale selectable cache");
            backend.mutable=true;backend.contradict=true;
            ui.record(mut,OmsReadOnlyProbe.inspectNative(37,mut));
            yes(!ui.eligible(mut),"contradictory duplicate fields cannot be selected");
            backend.contradict=false;backend.denied=true;
            ui.record(mut,OmsReadOnlyProbe.inspectNative(37,mut));
            yes(!ui.eligible(mut),"denied backend cannot be selected");
            backend.denied=false;backend.stale=true;
            ui.record(mut,OmsReadOnlyProbe.inspectNative(37,mut));
            yes(!ui.eligible(mut),"stale inventory cannot be selected");
            backend.stale=false;
            ui.record(mut,OmsReadOnlyProbe.inspectNative(37,mut));
            yes(ui.eligible(mut),"fresh check recovers selection");
            yes(OmsReadOnlyProbe.setNative(37,mut,true).equals("Verified OMS state: ENABLED")&&backend.mutations==1,"valid exact native enable");
            OmsInventory.Entry after=OmsInventory.parse(0,0,LIST.replace("[ ] "+MUTABLE,"[x] "+MUTABLE)).get(0);
            yes(!ui.known(after)&&!ui.eligible(after),"changed state does not reuse cached result");
            ui.record(after,OmsReadOnlyProbe.inspectNative(37,after));
            yes(OmsReadOnlyProbe.setNative(37,after,false).equals("Verified OMS state: DISABLED")&&backend.mutations==2,"valid exact native disable");
            ui.clear();
            yes(!ui.known(mut)&&!ui.known(after)&&!ui.known(fixed),"new snapshot clears all positive and negative results");
        }finally{OmsReadOnlyProbe.setTransport(null);}
        System.out.println("PASS "+assertions+" native Manager eligibility, stale-state refusal and backend transport checks (host simulation)");
    }
}
