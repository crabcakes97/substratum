/* CRONCH Labs / crabcakes97; SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.modernoms;

/**
 * Recognizes only the single earlier controlled test overlay. The old manager
 * package cert is a trust anchor for launching that manager, NOT a trust
 * anchor for the independently device-signed generated overlay.
 */
public final class LegacyMigrationPolicy {
    public static final String PREVIEW="org.cronch.fixtures.colorpreview";
    public static final String GENERATED_1026="org.cronch.generated.o94a9f9db0bc54ec4294aa2c8";
    public static final String OLD_1026_APP="projekt.substratum.cronchqa.stage9";
    public static final String OLD_1026_CERT="1b0528a7361605e1698f180b700abde2a7410fe2b329a091b69bf35aa48936d7";
    public static final String ORIGINAL_FIXTURE="org.cronch.fixtures.purpletheme.overlay";
    private LegacyMigrationPolicy(){}
    public static boolean exactPrior(OmsInventory.Entry e,int currentUser){
        return e!=null&&currentUser>=0&&e.user==currentUser
            &&GENERATED_1026.equals(e.packageName)&&PREVIEW.equals(e.target)&&e.fabricatedName==null;
    }
    public static boolean directPriorDisableAllowed(OmsInventory.Entry e,int currentUser){
        // A matching package/target is not a signer pin. No trusted digest or
        // signed prior ownership receipt is available for the device-generated
        // APK. Never issue a direct disable based on its name or current cert.
        return false;
    }
    public static boolean canOpenOldManager(String packageName,long version,String signer,int signerCount,boolean system){
        return OLD_1026_APP.equals(packageName)&&version==1026L&&signerCount==1&&!system&&OLD_1026_CERT.equals(signer);
    }
    public static boolean exactEnabledFixture(OmsInventory.Entry e,int currentUser,boolean fixturePinsVerified){
        return e!=null&&currentUser>=0&&e.user==currentUser&&fixturePinsVerified
            &&ORIGINAL_FIXTURE.equals(e.packageName)&&PREVIEW.equals(e.target)
            &&e.fabricatedName==null&&e.state==OmsInventory.State.ENABLED;
    }
}
