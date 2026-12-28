/*
 * CRONCH Labs — original Substratum modern OMS compatibility work.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package projekt.substratum.activities.modernoms;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import projekt.substratum.modernoms.OmsReadOnlyProbe;
import projekt.substratum.modernoms.OmsInventory;

/** Private QA entry point: capability and inventory only, no overlay changes. */
public final class OmsDiagnosticsActivity extends Activity {
    private TextView output;
    private Button scan, rootScan;
    private int generation;
    public static boolean modernDevice() { return Build.VERSION.SDK_INT >= 31; }
    public static boolean redirect(Activity from) {
        if (!modernDevice()) return false;
        from.startActivity(new Intent(from,OmsDiagnosticsActivity.class));
        from.finish();
        return true;
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(16*getResources().getDisplayMetrics().density);
        layout.setPadding(pad,pad,pad,pad);
        layout.setFitsSystemWindows(true);
        TextView title=new TextView(this);
        title.setText("Overlay Foundry  🐔  |  CRONCH Labs");
        title.setTextColor(0xffce83db);
        title.setTextSize(24); layout.addView(title);
        TextView note=new TextView(this);
        note.setText("Modern OMS • Stage 10 diagnostics\n"
            +"Android 12–17 capability inspection; root optional and read-only.\n"
            +"Native AAPT2 public scalar compiler and signed generated overlays. This screen is diagnostic only.\n"
            +"Use the Themes and Manager screens to compile/install or manage eligible app-owned overlays. Android and Material You policy remain intact.\n"
            +"Credits: original Projekt Substratum developers and contributors; modernization by CRONCH Labs / crabcakes97. GPL-3.0-or-later.");
        layout.addView(note);
        scan=new Button(this);scan.setText("Inspect without root");layout.addView(scan);
        rootScan=new Button(this);rootScan.setText("Request root for read-only scan");layout.addView(rootScan);
        output=new TextView(this);output.setTextIsSelectable(true);
        ScrollView scroll=new ScrollView(this);scroll.addView(output);
        layout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(layout);
        scan.setOnClickListener(v->inspect(false));
        rootScan.setOnClickListener(v->inspect(true));
        inspect(true);
    }
    private void inspect(boolean root) {
        scan.setEnabled(false);rootScan.setEnabled(false);
        output.setText("Reading native OMS…");
        final int ticket=++generation;
        // AOSP UID namespace (PER_USER_RANGE=100000); inventory uses this app's
        // user only, not arbitrary user input or a global all-users query.
        final int user=Process.myUid()/100000;
        new Thread(()->{
            OmsReadOnlyProbe.Snapshot snapshot=OmsReadOnlyProbe.scan(Build.VERSION.SDK_INT,user,root);
            String aapt;try{aapt=DeviceThemeCompiler.version(this);}catch(Exception e){aapt="Unavailable: "+e.getMessage();}
            StringBuilder text=new StringBuilder("Device: ").append(snapshot.caps.profile())
                .append(" / API ").append(snapshot.caps.sdk).append("\nCurrent app user: ").append(user)
                .append("\nRoot verified: ").append(snapshot.caps.rootGranted)
                .append("\nNative list/dump: ").append(snapshot.caps.canInventory())
                .append("\nNative lookup: ").append(snapshot.caps.canInspectResource())
                .append("\nFabrication interface detected: ").append(snapshot.caps.has("fabricate"))
                .append("\n").append(snapshot.status)
                .append("\nNative compiler: ").append(aapt).append("\nGenerated local records: ").append(getSharedPreferences("foundry_generated",0).getAll().size()).append("\n\nRead-only inventory.\n\n");
            for(OmsInventory.Entry entry:snapshot.inventory){
                text.append(entry.state).append(" · ").append(entry.identifier()).append("\n  Target: ")
                    .append(entry.target).append(" · "+ModernOmsFragment.inspectionLabel(this,entry))
                    .append("\n");
            }
            runOnUiThread(()->{
                if(ticket!=generation||isFinishing()||isDestroyed()) return;
                output.setText(text);scan.setEnabled(true);rootScan.setEnabled(true);
            });
        },"OMS diagnostics").start();
    }
    @Override protected void onDestroy(){generation++;super.onDestroy();}
}
