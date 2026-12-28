/*
 * CRONCH Labs — independent modern OMS compatibility scaffold.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package projekt.substratum.modernoms;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure feature model. SDK hints alone never imply an operation is available. */
public final class OmsCapabilities {
    private static final Pattern COMMAND = Pattern.compile(
            "^ {2}(list|dump|enable-exclusive|enable|disable|set-priority|lookup|fabricate|partition-order)(?:\\s|$)(.*)$");
    public final int sdk;
    public final boolean rootGranted;
    public final boolean probeSucceeded;
    private final Set<String> commands;
    public final boolean fabricateUserArgument;
    public final boolean fabricateFileArgument;
    public final boolean fabricateConfigArgument;

    private OmsCapabilities(int sdk, boolean rootGranted, boolean probeSucceeded,
                            Set<String> commands, boolean user, boolean file, boolean config) {
        this.sdk = sdk; this.rootGranted = rootGranted;
        this.probeSucceeded = probeSucceeded;
        this.commands = Collections.unmodifiableSet(new HashSet<>(commands));
        this.fabricateUserArgument = user; this.fabricateFileArgument = file;
        this.fabricateConfigArgument = config;
    }
    /** help was obtained from the built-in service; success must be a checked
     * process result. rootGranted must be established via explicit user grant. */
    public static OmsCapabilities fromHelp(int sdk, boolean rootGranted,
                                           int exitCode, String help) {
        Set<String> found = new HashSet<>();
        boolean user = false, file = false, config = false, inFabricate = false;
        if (exitCode == 0 && help != null) {
            for (String line : help.split("\\R")) {
                Matcher m = COMMAND.matcher(line);
                if (m.matches()) {
                    String name = m.group(1);
                    found.add(name);
                    inFabricate = "fabricate".equals(name);
                }
                if (inFabricate && !line.toLowerCase(java.util.Locale.ROOT).contains("example")) {
                    if (line.contains("--user")) user = true;
                    if (line.contains("--file")) file = true;
                    if (line.contains("--config")) config = true;
                }
            }
        }
        return new OmsCapabilities(sdk, rootGranted, exitCode == 0 && help != null,
                found, user, file, config);
    }

    public boolean supportedSdk() { return sdk >= 31 && sdk <= 37; }
    public boolean has(String command) { return probeSucceeded && commands.contains(command); }
    public boolean canInventory() { return supportedSdk() && has("list") && has("dump"); }
    public boolean canManageOwned() {
        return supportedSdk() && rootGranted && canInventory() && has("enable") && has("disable");
    }
    public boolean canInspectResource() { return supportedSdk() && has("lookup"); }
    public boolean hasFabricationInterface() { return supportedSdk() && rootGranted && has("fabricate"); }
    public String profile() {
        if (!supportedSdk()) return "unsupported";
        if (sdk <= 32) return "Android 12 family";
        return "Android " + (sdk - 20);
    }
}
