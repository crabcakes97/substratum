/* SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.modernoms;
public final class LegacyMigrationPolicyTest {
    static int n;
    static void check(boolean b){n++;if(!b)throw new AssertionError("migration check "+n);}
    static OmsInventory.Entry entry(int user,String target,String marker,String identity){
        java.util.List<OmsInventory.Entry> es=OmsInventory.parse(user,0,target+"\n"+marker+" "+identity+"\n");
        return es.isEmpty()?null:es.get(0);
    }
    public static void main(String[] args){
        String p=LegacyMigrationPolicy.PREVIEW,o=LegacyMigrationPolicy.GENERATED_1026,f=LegacyMigrationPolicy.ORIGINAL_FIXTURE;
        OmsInventory.Entry prior=entry(0,p,"[x]",o);
        check(LegacyMigrationPolicy.exactPrior(prior,0));
        check(!LegacyMigrationPolicy.directPriorDisableAllowed(prior,0));
        check(!LegacyMigrationPolicy.exactPrior(prior,10));
        check(!LegacyMigrationPolicy.exactPrior(entry(0,"com.android.systemui","[x]",o),0));
        check(!LegacyMigrationPolicy.exactPrior(entry(0,p,"[x]",o+"foo"),0));
        check(!LegacyMigrationPolicy.exactPrior(entry(0,p,"[x]",o+":fabricated"),0));
        check(!LegacyMigrationPolicy.exactPrior(null,0));
        check(!LegacyMigrationPolicy.directPriorDisableAllowed(entry(0,p,"[x]",o+":fabricated"),0));
        check(LegacyMigrationPolicy.canOpenOldManager(LegacyMigrationPolicy.OLD_1026_APP,1026L,LegacyMigrationPolicy.OLD_1026_CERT,1,false));
        check(!LegacyMigrationPolicy.canOpenOldManager(LegacyMigrationPolicy.OLD_1026_APP,1026L,"different",1,false));
        check(!LegacyMigrationPolicy.canOpenOldManager(LegacyMigrationPolicy.OLD_1026_APP,1027L,LegacyMigrationPolicy.OLD_1026_CERT,1,false));
        check(!LegacyMigrationPolicy.canOpenOldManager("org.foreign.manager",1026L,LegacyMigrationPolicy.OLD_1026_CERT,1,false));
        check(!LegacyMigrationPolicy.canOpenOldManager(LegacyMigrationPolicy.OLD_1026_APP,1026L,LegacyMigrationPolicy.OLD_1026_CERT,2,false));
        check(!LegacyMigrationPolicy.canOpenOldManager(LegacyMigrationPolicy.OLD_1026_APP,1026L,LegacyMigrationPolicy.OLD_1026_CERT,1,true));
        OmsInventory.Entry fixture=entry(0,p,"[x]",f);
        check(LegacyMigrationPolicy.exactEnabledFixture(fixture,0,true));
        check(!LegacyMigrationPolicy.exactEnabledFixture(fixture,0,false));
        check(!LegacyMigrationPolicy.exactEnabledFixture(fixture,10,true));
        check(!LegacyMigrationPolicy.exactEnabledFixture(entry(0,p,"[ ]",f),0,true));
        check(!LegacyMigrationPolicy.exactEnabledFixture(entry(0,p,"---",f),0,true));
        check(!LegacyMigrationPolicy.exactEnabledFixture(entry(0,p,"[x]",f+":fabricated"),0,true));
        check(!LegacyMigrationPolicy.exactEnabledFixture(entry(0,"android","[x]",f),0,true));
        check(!LegacyMigrationPolicy.exactEnabledFixture(prior,0,true));
        System.out.println("PASS "+n+" exact migration eligibility and verified handoff assertions");
    }
}
