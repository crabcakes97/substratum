/*
 * CRONCH Labs — independent modern OMS compatibility work, crabcakes97.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package projekt.substratum.modernoms;
import java.util.Objects;

/** Strictly limited to our controlled fixture: never a generic authorization substitute. */
public final class FixtureOverlayContract {
    public static final String TARGET = "org.cronch.fixtures.target";
    public static final String PUBLIC_OVERLAY = "org.cronch.fixtures.publicoverlay";
    public static final String SIGNATURE_OVERLAY = "org.cronch.fixtures.signatureoverlay";
    public static final String PUBLIC_GROUP = "CronchPublic";
    public static final String SIGNATURE_GROUP = "CronchSignature";
    public static final String CATEGORY = "org.cronch.fixtures.qa";
    public static final long TARGET_VERSION = 1;
    private FixtureOverlayContract() {}
    public enum Kind { PUBLIC, OWN_SIGNATURE }
    public static Kind validate(String target, String overlay, String group, String resource,
                                String targetCert, String overlayCert) {
        if (!TARGET.equals(target) || !validCert(targetCert) || !validCert(overlayCert))
            throw new IllegalArgumentException("Only the controlled fixture identity is supported");
        if (PUBLIC_OVERLAY.equals(overlay) && PUBLIC_GROUP.equals(group)
                && "color/fixture_public".equals(resource)) return Kind.PUBLIC;
        if (SIGNATURE_OVERLAY.equals(overlay) && SIGNATURE_GROUP.equals(group)
                && "color/fixture_same_signer".equals(resource)
                && Objects.equals(targetCert, overlayCert)) return Kind.OWN_SIGNATURE;
        throw new IllegalArgumentException("Resource, group, package or legitimate signer mismatch");
    }
    static boolean validCert(String value) {
        return value != null && value.matches("[a-f0-9]{64}");
    }
}
