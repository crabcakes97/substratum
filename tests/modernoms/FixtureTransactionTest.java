/* CRONCH Labs / crabcakes97 — SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.modernoms;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class FixtureTransactionTest {
    private static final String TARGET=FixtureOverlayContract.TARGET;
    private static final String PUBLIC=FixtureOverlayContract.PUBLIC_OVERLAY;
    private static final String OWN=FixtureOverlayContract.SIGNATURE_OVERLAY;
    private static final String CAT=FixtureOverlayContract.CATEGORY;
    private static final String CERT_A=String.join("",Collections.nCopies(64,"a"));
    private static final String CERT_B=String.join("",Collections.nCopies(64,"b"));
    private static final String FP="cronch.fixture/test/1";
    private static int checks;
    private static void yes(boolean condition,String why){if(!condition)throw new AssertionError(why);checks++;}
    private static FixtureOverlayTransaction.Record record(String pkg,int user) {
        boolean pub=pkg.equals(PUBLIC);
        return new FixtureOverlayTransaction.Record(
                new OwnedOverlayRegistry.Record(pkg,TARGET,pub?CERT_B:CERT_A,CAT,user),
                CERT_A,pub?FixtureOverlayContract.PUBLIC_GROUP:FixtureOverlayContract.SIGNATURE_GROUP,
                pub?"color/fixture_public":"color/fixture_same_signer",1,FP);
    }
    private static final class Fake implements FixtureOverlayTransaction.Backend {
        final String pkg; final int user; boolean enabled,unrelatedEnabled=true,otherUserEnabled=false;
        boolean mutable=true, sideEffectOnFailure, failRollback, wrongSigner, changeIdentityAfter, driftAtPreflight;
        FixtureOverlayTransaction.Mapping mapping=FixtureOverlayTransaction.Mapping.VALID;
        int reads, writes;
        Fake(String pkg,int user){this.pkg=pkg;this.user=user;}
        public FixtureOverlayTransaction.Snapshot read(int u,String p) {
            if(u!=user||!pkg.equals(p)) throw new AssertionError("Other identity requested");
            reads++;
            if(driftAtPreflight&&reads==2) enabled=!enabled;
            String c=wrongSigner||(changeIdentityAfter&&writes>0)?CERT_A:pkg.equals(PUBLIC)?CERT_B:CERT_A;
            OmsInventory.Entry e=OmsInventory.parse(user,0,TARGET+"\n"+(enabled?"[x] ":"[ ] ")+pkg+"\n").get(0);
            return new FixtureOverlayTransaction.Snapshot(e,mapping,mutable,c,CERT_A,CAT,1,FP);
        }
        public boolean execute(List<String> t) {
            yes(t.size()==6&&t.get(0).equals("cmd")&&t.get(1).equals("overlay")
                 &&t.get(3).equals("--user")&&t.get(4).equals(String.valueOf(user))
                 &&t.get(5).equals(pkg),"exact scoped token vector");
            yes(t.get(2).equals("enable")||t.get(2).equals("disable"),"only toggle");
            writes++;
            if (writes==2 && failRollback) return false;
            enabled=t.get(2).equals("enable");
            return !(writes==1&&sideEffectOnFailure);
        }
    }
    private static FixtureOverlayTransaction.Outcome change(OmsCapabilities c,FixtureOverlayTransaction.Record r,
                                                             int user,boolean enable,boolean approved,Fake f) {
        return FixtureOverlayTransaction.change(c,r,user,enable,approved,f);
    }
    public static void main(String[] args) throws Exception {
        int[] apis={31,32,33,34,35,36,37}; String[] fixture={"12","12L","13","14","15","16","17"};
        for(int i=0;i<apis.length;i++) {
            String help=new String(Files.readAllBytes(Paths.get(args[0],fixture[i]+".txt")),StandardCharsets.UTF_8);
            OmsCapabilities root=OmsCapabilities.fromHelp(apis[i],true,0,help);
            OmsCapabilities noRoot=OmsCapabilities.fromHelp(apis[i],false,0,help);
            for(String pkg: Arrays.asList(PUBLIC,OWN)) {
                Fake f=new Fake(pkg,10);
                FixtureOverlayTransaction.Record rec=record(pkg,10);
                yes(change(root,rec,10,true,true,f)==FixtureOverlayTransaction.Outcome.APPLIED_VERIFIED,"enable verified");
                yes(f.enabled&&f.otherUserEnabled==false&&f.unrelatedEnabled,"other state unchanged");
                yes(change(root,rec,10,true,true,f)==FixtureOverlayTransaction.Outcome.NO_CHANGE,"no-op");
                yes(change(root,rec,10,false,true,f)==FixtureOverlayTransaction.Outcome.APPLIED_VERIFIED&&!f.enabled,"disable verified");
                int w=f.writes;
                yes(change(noRoot,rec,10,true,true,f)==FixtureOverlayTransaction.Outcome.REFUSED,"root gate");
                yes(change(root,rec,10,true,false,f)==FixtureOverlayTransaction.Outcome.REFUSED,"explicit opt-in");
                yes(f.writes==w,"no mutating operations after refusal");
                Fake wrong=new Fake(pkg,0);
                yes(change(root,rec,0,true,true,wrong)==FixtureOverlayTransaction.Outcome.REFUSED,"wrong user");
                yes(wrong.writes==0,"no wrong user write");
                Fake fail=new Fake(pkg,10);fail.sideEffectOnFailure=true;
                yes(change(root,rec,10,true,true,fail)==FixtureOverlayTransaction.Outcome.FAILED_ROLLED_BACK,"failure side effect rolled back");
                yes(!fail.enabled&&fail.writes==2,"actual original state restored");
            }
            Fake noMapping=new Fake(PUBLIC,10); noMapping.mapping=FixtureOverlayTransaction.Mapping.NO_IDMAP;
            yes(change(root,record(PUBLIC,10),10,true,true,noMapping)==FixtureOverlayTransaction.Outcome.REFUSED,"native no idmap refused");
            yes(noMapping.writes==0,"no bypass");
            Fake mismatch=new Fake(PUBLIC,10); mismatch.wrongSigner=true;
            yes(change(root,record(PUBLIC,10),10,true,true,mismatch)==FixtureOverlayTransaction.Outcome.REFUSED,"signer mismatch");
            yes(mismatch.writes==0,"signer no-op");
            Fake drift=new Fake(PUBLIC,10);drift.driftAtPreflight=true;
            yes(change(root,record(PUBLIC,10),10,true,true,drift)==FixtureOverlayTransaction.Outcome.REFUSED,"preflight drift");
            yes(drift.writes==0,"drift no-op");
            Fake collision=new Fake(PUBLIC,10);collision.changeIdentityAfter=true;
            yes(change(root,record(PUBLIC,10),10,true,true,collision)==FixtureOverlayTransaction.Outcome.MANUAL_REVIEW_REQUIRED,"post-apply identity drift");
            yes(collision.writes==1,"no blind rollback of changed identity");
            Fake failedRollback=new Fake(PUBLIC,10);failedRollback.sideEffectOnFailure=true;failedRollback.failRollback=true;
            yes(change(root,record(PUBLIC,10),10,true,true,failedRollback)==FixtureOverlayTransaction.Outcome.MANUAL_REVIEW_REQUIRED,"rollback failure visible");
            yes(failedRollback.writes==2,"bounded rollback");
            FixtureOverlayTransaction.Record protectedRecord=new FixtureOverlayTransaction.Record(
                    new OwnedOverlayRegistry.Record("com.android.systemui","android",CERT_A,"android.theme.customization.system_palette",10),
                    CERT_A,"x","color/x",1,FP);
            Fake never=new Fake(PUBLIC,10);
            yes(change(root,protectedRecord,10,true,true,never)==FixtureOverlayTransaction.Outcome.REFUSED&&never.reads==0,"protected no backend calls");
        }
        yes(FixtureOverlayContract.validate(TARGET,PUBLIC,FixtureOverlayContract.PUBLIC_GROUP,"color/fixture_public",CERT_A,CERT_B)==FixtureOverlayContract.Kind.PUBLIC,"public ordinary signer");
        yes(FixtureOverlayContract.validate(TARGET,OWN,FixtureOverlayContract.SIGNATURE_GROUP,"color/fixture_same_signer",CERT_A,CERT_A)==FixtureOverlayContract.Kind.OWN_SIGNATURE,"legitimate fixture signer");
        for(String[] a: new String[][]{
            {TARGET,OWN,FixtureOverlayContract.SIGNATURE_GROUP,"color/fixture_same_signer",CERT_A,CERT_B},
            {TARGET,PUBLIC,FixtureOverlayContract.PUBLIC_GROUP,"color/private_resource",CERT_A,CERT_B},
            {"android",PUBLIC,FixtureOverlayContract.PUBLIC_GROUP,"color/fixture_public",CERT_A,CERT_B},
            {TARGET,PUBLIC,FixtureOverlayContract.SIGNATURE_GROUP,"color/fixture_public",CERT_A,CERT_B},
            {TARGET,PUBLIC+";cmd",FixtureOverlayContract.PUBLIC_GROUP,"color/fixture_public",CERT_A,CERT_B}}) {
            boolean refused=false; try{FixtureOverlayContract.validate(a[0],a[1],a[2],a[3],a[4],a[5]);}catch(IllegalArgumentException denied){refused=true;}
            yes(refused,"unsupported fixture contract refused");
        }
        System.out.println("PASS: "+checks+" Stage 4 host fixture transaction/rollback/policy assertions across API 31–37; simulated backend only");
    }
}
