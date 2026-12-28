/*
 * CRONCH Labs — independent modern OMS compatibility scaffold.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package projekt.substratum.modernoms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses the documented cmd overlay list format, never executes its contents. */
public final class OmsInventory {
    private OmsInventory() {}
    private static final String PACKAGE = "(?:android|[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+)";
    private static final Pattern TARGET = Pattern.compile("^" + PACKAGE + "$");
    private static final Pattern ROW = Pattern.compile("^(\\[x\\]|\\[ \\]|---) (" + PACKAGE +
            ")(?::([A-Za-z0-9_.-]+))?$");
    public enum State { ENABLED, DISABLED, UNKNOWN }
    public static final class Entry {
        public final String target, packageName, fabricatedName;
        public final State state;
        public final int user;
        private Entry(String target, String packageName, String fabricatedName, State state, int user) {
            this.target=target; this.packageName=packageName; this.fabricatedName=fabricatedName;
            this.state=state; this.user=user;
        }
        public boolean protectedTarget() {
            return "android".equals(target) || "com.android.systemui".equals(target)
                    || "com.android.settings".equals(target);
        }
        public String identifier() { return packageName + (fabricatedName==null?"":":"+fabricatedName); }
    }
    public static List<Entry> parse(int user, int exitCode, String text) {
        if (user < 0 || exitCode != 0 || text == null || text.length() > 262144)
            return Collections.emptyList();
        List<Entry> result = new ArrayList<>();
        String target = null;
        for (String line : text.split("\\R")) {
            if (line.isEmpty()) continue;
            if (TARGET.matcher(line).matches()) { target = line; continue; }
            Matcher row = ROW.matcher(line);
            if (!row.matches() || target == null) {
                // Unknown vendor output must not turn into an invented inventory.
                return Collections.emptyList();
            }
            String state = row.group(1);
            result.add(new Entry(target,row.group(2),row.group(3),
                    "[x]".equals(state)?State.ENABLED:"[ ]".equals(state)?State.DISABLED:State.UNKNOWN,user));
        }
        return Collections.unmodifiableList(result);
    }
}
