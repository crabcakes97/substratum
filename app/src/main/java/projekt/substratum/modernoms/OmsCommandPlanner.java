/*
 * CRONCH Labs — independent modern OMS compatibility scaffold.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package projekt.substratum.modernoms;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Builds token lists only. Never executes commands or accepts raw shell text.
 * The future integration must independently verify ownership, package signer,
 * user identity and declared policies; an untrusted theme cannot set those.
 * First milestone purposely excludes Android/SystemUI and system-owned colors. */
public final class OmsCommandPlanner {
    private OmsCommandPlanner() {}
    private static final String PACKAGE = "[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+";

    private static void user(int userId) {
        if (userId < 0) throw new IllegalArgumentException("Explicit nonnegative user required");
    }
    private static List<String> args(String... tokens) {
        return Collections.unmodifiableList(Arrays.asList(tokens));
    }
    private static void require(boolean cond, String why) {
        if (!cond) throw new IllegalStateException(why);
    }
    private static boolean packageId(String value) {
        return value != null && value.matches(PACKAGE);
    }
    public static boolean protectedCategory(String category) {
        return category != null && category.startsWith("android.theme.customization.");
    }
    public static List<String> list(OmsCapabilities caps, int userId) {
        require(caps.canInventory(),"OMS inventory unavailable"); user(userId);
        return args("cmd","overlay","list","--user",String.valueOf(userId));
    }
    public static List<String> lookup(OmsCapabilities caps, int userId, String target,
                                      String resourceType, String resourceName) {
        require(caps.canInspectResource(),"OMS lookup unavailable"); user(userId);
        if (!("android".equals(target) || packageId(target)) ||
                resourceType == null || !resourceType.matches("[a-z][a-z0-9_]*") ||
                resourceName == null || !resourceName.matches("[A-Za-z][A-Za-z0-9_.]*"))
            throw new IllegalArgumentException("Invalid resource identity");
        return args("cmd","overlay","lookup","--user",String.valueOf(userId),
                target,target+":"+resourceType+"/"+resourceName);
    }
    /** Private QA boundary: only app-owned, independently verified launcher/test
     * overlay records on ordinary targets. No arbitrary package/global toggle. */
    public static List<String> changeOwned(OmsCapabilities caps, int currentUser,
                                           VerifiedOverlay overlay, boolean enabled) {
        require(caps.canManageOwned(),"Root or overlay management unavailable"); user(currentUser);
        require(overlay != null && overlay.independentlyVerifiedOwned,"Ownership not verified");
        require(overlay.mutable && overlay.userId == currentUser,"Immutable or different user");
        require(!protectedCategory(overlay.category),"Preserve platform theme categories");
        require(packageId(overlay.packageName) && packageId(overlay.targetPackage),
                "Invalid ordinary package identity");
        require(!"com.android.systemui".equals(overlay.targetPackage)
                && !"com.android.settings".equals(overlay.targetPackage),
                "Platform overlays excluded from first-stage apply");
        require(overlay.fabricatedName == null,"Fabrication apply requires later validation stage");
        return args("cmd","overlay",enabled?"enable":"disable","--user",
                String.valueOf(currentUser),overlay.packageName);
    }
    /** Real app integration must construct records only from verified registry
     * and package signature checks. This model is not itself authorization. */
    public static final class VerifiedOverlay {
        public final String packageName, fabricatedName, targetPackage, category;
        public final int userId;
        public final boolean independentlyVerifiedOwned, mutable;
        public VerifiedOverlay(String packageName, String fabricatedName, String targetPackage,
                               String category, int userId, boolean owned, boolean mutable) {
            this.packageName=packageName; this.fabricatedName=fabricatedName;
            this.targetPackage=targetPackage; this.category=category; this.userId=userId;
            this.independentlyVerifiedOwned=owned; this.mutable=mutable;
        }
    }
}
