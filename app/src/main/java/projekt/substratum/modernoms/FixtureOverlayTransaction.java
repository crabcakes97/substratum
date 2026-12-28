/*
 * CRONCH Labs — independent modern OMS compatibility work, crabcakes97.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package projekt.substratum.modernoms;
import java.util.List;
import java.util.Objects;

/** Transaction logic for one app-owned QA fixture. Host test doubles only; real UI read-only.
 * No priority changes, unrelated overlays, root policy, system palette or signature bypass. */
public final class FixtureOverlayTransaction {
    private FixtureOverlayTransaction() {}
    public enum Outcome { REFUSED, NO_CHANGE, APPLIED_VERIFIED, FAILED_NO_CHANGE,
        FAILED_ROLLED_BACK, MANUAL_REVIEW_REQUIRED }
    public enum Mapping { VALID, UNKNOWN, NO_IDMAP, MISSING_TARGET }

    /** Native backend contract: exact user state, independent installed identity, validated tokens only. */
    public interface Backend {
        Snapshot read(int user, String overlayPackage);
        boolean execute(List<String> validatedTokens);
    }
    /** From a trusted installation record, not theme data. */
    public static final class Record {
        public final OwnedOverlayRegistry.Record registry;
        public final String targetCertificate, group, resource, buildFingerprint;
        public final long targetVersion;
        public Record(OwnedOverlayRegistry.Record registry, String targetCertificate,
                      String group, String resource, long targetVersion, String buildFingerprint) {
            this.registry=registry; this.targetCertificate=targetCertificate;
            this.group=group; this.resource=resource; this.targetVersion=targetVersion;
            this.buildFingerprint=buildFingerprint;
        }
    }
    /** Independent observations of actual native mapping and package identity. */
    public static final class Snapshot {
        public final OmsInventory.Entry entry;
        public final Mapping mapping;
        public final boolean mutable;
        public final String certificate, targetCertificate, category, buildFingerprint;
        public final long targetVersion;
        public Snapshot(OmsInventory.Entry entry, Mapping mapping, boolean mutable,
                        String certificate, String targetCertificate, String category,
                        long targetVersion, String buildFingerprint) {
            this.entry=entry; this.mapping=mapping; this.mutable=mutable;
            this.certificate=certificate; this.targetCertificate=targetCertificate;
            this.category=category; this.targetVersion=targetVersion;
            this.buildFingerprint=buildFingerprint;
        }
    }
    private static boolean identityMatches(Record record, Snapshot s, int user) {
        if (record==null || record.registry==null || s==null || s.entry==null
                || s.mapping!=Mapping.VALID || !s.mutable
                || record.buildFingerprint==null || record.buildFingerprint.isEmpty()
                || record.targetVersion!=FixtureOverlayContract.TARGET_VERSION
                || record.targetVersion!=s.targetVersion
                || !record.buildFingerprint.equals(s.buildFingerprint)
                || record.registry.user!=user || s.entry.user!=user
                || s.entry.protectedTarget() || s.entry.fabricatedName!=null
                || s.entry.state==OmsInventory.State.UNKNOWN
                || !FixtureOverlayContract.TARGET.equals(record.registry.target)
                || !FixtureOverlayContract.TARGET.equals(s.entry.target)
                || !Objects.equals(record.registry.packageName,s.entry.packageName)
                || !FixtureOverlayContract.CATEGORY.equals(record.registry.category)
                || !FixtureOverlayContract.CATEGORY.equals(s.category)
                || !Objects.equals(record.registry.certificateSha256,s.certificate)
                || !Objects.equals(record.targetCertificate,s.targetCertificate)) return false;
        try {
            FixtureOverlayContract.validate(record.registry.target,record.registry.packageName,
                record.group,record.resource,s.targetCertificate,s.certificate);
            return true;
        } catch (IllegalArgumentException denied) { return false; }
    }
    private static Snapshot safeRead(Backend backend, int user, String pkg) {
        try { return backend.read(user,pkg); } catch (RuntimeException failure) { return null; }
    }
    private static boolean safeExecute(Backend backend, List<String> command) {
        try { return backend.execute(command); } catch (RuntimeException failure) { return false; }
    }
    /** Re-read at each stage. Unknown or changed identity: no blind rollback. */
    public static synchronized Outcome change(OmsCapabilities caps, Record record,
        int user, boolean enabled, boolean explicitlyApproved, Backend backend) {
        if (caps==null || !caps.canManageOwned() || record==null || record.registry==null
                || user<0 || !explicitlyApproved || backend==null) return Outcome.REFUSED;
        if (!FixtureOverlayContract.PUBLIC_OVERLAY.equals(record.registry.packageName)
                && !FixtureOverlayContract.SIGNATURE_OVERLAY.equals(record.registry.packageName))
            return Outcome.REFUSED;
        Snapshot initial=safeRead(backend,user,record.registry.packageName);
        if (!identityMatches(record,initial,user)) return Outcome.REFUSED;
        boolean before=initial.entry.state==OmsInventory.State.ENABLED;
        if (enabled==before) return Outcome.NO_CHANGE;
        OwnedOverlayRegistry.Preview preview=OwnedOverlayRegistry.preview(caps,initial.entry,
                record.registry,user,initial.certificate,initial.category,initial.mutable,enabled);
        if (!preview.eligible) return Outcome.REFUSED;
        Snapshot preflight=safeRead(backend,user,record.registry.packageName);
        if (!identityMatches(record,preflight,user) || preflight.entry.state!=initial.entry.state)
            return Outcome.REFUSED;
        boolean commandSucceeded=safeExecute(backend,preview.apply);
        Snapshot after=safeRead(backend,user,record.registry.packageName);
        if (!identityMatches(record,after,user)) return Outcome.MANUAL_REVIEW_REQUIRED;
        boolean afterEnabled=after.entry.state==OmsInventory.State.ENABLED;
        if (commandSucceeded && afterEnabled==enabled) return Outcome.APPLIED_VERIFIED;
        if (afterEnabled==before) return Outcome.FAILED_NO_CHANGE;
        safeExecute(backend,preview.rollback);
        Snapshot rolledBack=safeRead(backend,user,record.registry.packageName);
        return identityMatches(record,rolledBack,user)
                && (rolledBack.entry.state==OmsInventory.State.ENABLED)==before
                ?Outcome.FAILED_ROLLED_BACK:Outcome.MANUAL_REVIEW_REQUIRED;
    }
}
