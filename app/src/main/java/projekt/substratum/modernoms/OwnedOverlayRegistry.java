/*
 * CRONCH Labs — independent modern OMS compatibility scaffold.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package projekt.substratum.modernoms;

import java.util.Collections;
import java.util.List;

/**
 * Read-only preview. Registry entries must originate from this app's own
 * successful installation journal, not external theme metadata. Until that
 * journal and independent platform verification exist no preview is eligible.
 * No command is executed here.
 */
public final class OwnedOverlayRegistry {
    private OwnedOverlayRegistry() {}
    public static final class Record {
        public final String packageName, target, certificateSha256, category;
        public final int user;
        public Record(String pkg,String target,String sha,String category,int user) {
            this.packageName=pkg; this.target=target; this.certificateSha256=sha;
            this.category=category; this.user=user;
        }
    }
    public static final class Preview {
        public final boolean eligible;
        public final String reason;
        public final List<String> apply, rollback;
        private Preview(boolean eligible,String reason,List<String> apply,List<String> rollback) {
            this.eligible=eligible; this.reason=reason; this.apply=apply; this.rollback=rollback;
        }
    }
    private static Preview refuse(String reason) {
        return new Preview(false,reason,Collections.emptyList(),Collections.emptyList());
    }
    public static Preview preview(OmsCapabilities caps, OmsInventory.Entry entry, Record record,
                                  int actualUser, String verifiedCertificate, String verifiedCategory,
                                  boolean independentlyVerifiedMutable, boolean desired) {
        if (entry==null || record==null) return refuse("No local installation record");
        if (actualUser<0 || actualUser!=entry.user || actualUser!=record.user) return refuse("User mismatch");
        if (entry.protectedTarget() || entry.fabricatedName!=null || entry.state==OmsInventory.State.UNKNOWN)
            return refuse("Protected, fabricated or unavailable overlay");
        if (record.packageName==null || record.target==null || !record.packageName.equals(entry.packageName)
                || !record.target.equals(entry.target)) return refuse("Registry identity mismatch");
        if (record.certificateSha256==null || !record.certificateSha256.matches("[0-9a-f]{64}")
                || !record.certificateSha256.equals(verifiedCertificate)) return refuse("Signer mismatch");
        if (!java.util.Objects.equals(record.category,verifiedCategory)
                || OmsCommandPlanner.protectedCategory(verifiedCategory)) return refuse("Protected or mismatched category");
        if (!independentlyVerifiedMutable) return refuse("Mutability not independently established");
        if (!caps.canManageOwned()) return refuse("Root or native command unavailable");
        boolean old = entry.state==OmsInventory.State.ENABLED;
        if (old==desired) return refuse("Already in requested state");
        try {
            OmsCommandPlanner.VerifiedOverlay verified = new OmsCommandPlanner.VerifiedOverlay(
                    record.packageName,null,record.target,verifiedCategory,actualUser,true,true);
            return new Preview(true,"Preview only; no changes made",
                    OmsCommandPlanner.changeOwned(caps,actualUser,verified,desired),
                    OmsCommandPlanner.changeOwned(caps,actualUser,verified,old));
        } catch (RuntimeException failure) { return refuse("Native planner refused"); }
    }
}
