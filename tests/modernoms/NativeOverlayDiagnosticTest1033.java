package projekt.substratum.modernoms;
public final class NativeOverlayDiagnosticTest1033 {
    static int checks;
    static final String TARGET="com.example.target",PKG="com.example.overlay";
    static final String LIST=TARGET+"\n--- "+PKG+"\n";
    static void ok(boolean pass,String label){checks++;if(!pass)throw new AssertionError(label);}
    static class Mock implements OmsReadOnlyProbe.Transport {
        String state="STATE_NO_IDMAP",target=TARGET,overlay=PKG;
        boolean failure,denied,stale,duplicate,missing;int dumps,lists,ids;
        public int uid(){return 2000;}
        public OmsReadOnlyProbe.Result execute(String command,byte[] input,int timeout){
            if(command.equals("/system/bin/id -u")){ids++;return new OmsReadOnlyProbe.Result(0,denied?"10000":"2000","");}
            if(command.equals("/system/bin/cmd overlay list --user 0 "+TARGET)){lists++;return new OmsReadOnlyProbe.Result(0,stale?LIST.replace("---","[ ]"):LIST,"");}
            if(command.equals("/system/bin/cmd overlay dump --user 0 "+PKG)){
                dumps++;
                if(failure)return new OmsReadOnlyProbe.Result(255,"","cmd: Failure calling service overlay: Failed transaction (2147483646)");
                String d="mPackageName: "+overlay+"\nmOverlayName: null\nmUserId: 0\nmTargetPackageName: "+target+"\nmState: "+state+"\n";
                if(duplicate)d+="mState: STATE_DISABLED\n";if(missing)d="";
                return new OmsReadOnlyProbe.Result(0,d,"");
            }
            throw new AssertionError("Unexpected command (read-only diagnostic must never mutate): "+command);
        }
    }
    public static void main(String[] args){
        Mock mock=new Mock();OmsReadOnlyProbe.setTransport(mock);
        OmsInventory.Entry e=OmsInventory.parse(0,0,LIST).get(0);
        NativeManagerSelection selection=new NativeManagerSelection();
        try{
            String noMap=OmsReadOnlyProbe.inspectUnknownNative(37,e);
            ok(noMap.contains("STATE_NO_IDMAP")&&noMap.contains("cause not established"),"actual no idmap distinct, no signature inference");
            selection.record(e,noMap);ok(!selection.eligible(e),"successful diagnostic cannot confer mutation eligibility");
            mock.state="STATE_MISSING_TARGET";ok(OmsReadOnlyProbe.inspectUnknownNative(37,e).contains("STATE_MISSING_TARGET"),"missing target distinct");
            mock.state="STATE_UNKNOWN";ok(OmsReadOnlyProbe.inspectUnknownNative(37,e).contains("STATE_UNKNOWN"),"native unknown distinct");
            mock.state="STATE_ENABLED";ok(OmsReadOnlyProbe.inspectUnknownNative(37,e).contains("disagree"),"contradiction not selectable");
            mock.state="STATE_OVERLAY_IS_BEING_REPLACED";ok(OmsReadOnlyProbe.inspectUnknownNative(37,e).contains("transient"),"transient state");
            mock.failure=true;int attempts=mock.dumps;String failed=OmsReadOnlyProbe.inspectUnknownNative(37,e);
            ok(failed.contains("Binder transaction failed")&&!failed.contains("NO_IDMAP")&&mock.dumps==attempts+1,"real Xiaomi-style failure is unresolved, exactly one dump");
            selection.record(e,failed);ok(!selection.eligible(e),"failed dump not selectable");
            mock.failure=false;mock.target="com.example.other";ok(OmsReadOnlyProbe.inspectUnknownNative(37,e).contains("exact overlay identity"),"target mismatch refused");
            mock.target=TARGET;mock.overlay="com.example.other";ok(OmsReadOnlyProbe.inspectUnknownNative(37,e).contains("identity"),"overlay mismatch refused");
            mock.overlay=PKG;mock.duplicate=true;ok(OmsReadOnlyProbe.inspectUnknownNative(37,e).contains("ambiguous"),"duplicate state refused");
            mock.duplicate=false;mock.missing=true;ok(OmsReadOnlyProbe.inspectUnknownNative(37,e).contains("identity"),"empty dump not inferred");
            mock.missing=false;mock.stale=true;attempts=mock.dumps;ok(OmsReadOnlyProbe.inspectUnknownNative(37,e).contains("refresh")&&mock.dumps==attempts,"stale list no dump");
            mock.stale=false;mock.denied=true;attempts=mock.dumps;ok(OmsReadOnlyProbe.inspectUnknownNative(37,e).contains("Backend unavailable")&&mock.dumps==attempts,"backend denied before dump");
            mock.denied=false;attempts=mock.ids;
            ok(OmsReadOnlyProbe.setNative(37,e,true).equals("Overlay not eligible")&&mock.ids==attempts,"native action refuses UNKNOWN before invoking backend");
        }finally{OmsReadOnlyProbe.setTransport(null);}
        System.out.println("PASS "+checks+" read-only UNKNOWN state, exact identity, failed transaction and mutation refusal checks");
    }
}
