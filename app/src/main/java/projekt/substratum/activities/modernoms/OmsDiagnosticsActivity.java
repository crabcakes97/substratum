/*
 * CRONCH Labs — original Substratum modern OMS compatibility work.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package projekt.substratum.activities.modernoms;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.preference.PreferenceManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import projekt.substratum.R;
import projekt.substratum.modernoms.OmsReadOnlyProbe;
import projekt.substratum.modernoms.OmsInventory;

/** Real backend and compiler checks; certifies only current read-only observations. */
public final class OmsDiagnosticsActivity extends Activity {
    private TextView state,transport,counts,engine,capabilities,output;
    private MaterialButton scan, backendScan, shizukuScan, copy;
    private int generation;
    private boolean initial=true,checking;
    private String report="";
    public static boolean modernDevice() { return Build.VERSION.SDK_INT >= 31; }
    public static boolean redirect(Activity from) {
        if (!modernDevice()) return false;
        from.startActivity(new Intent(from,OmsDiagnosticsActivity.class));
        from.finish();
        return true;
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int size,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);
        t.setTextColor(FoundryLocalAppearance.color(this,R.color.foundry_on_surface));if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private LinearLayout card(LinearLayout parent,String title){
        MaterialCardView c=new MaterialCardView(this);c.setRadius(dp(18));c.setCardBackgroundColor(FoundryLocalAppearance.color(this,R.color.foundry_surface_container));
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(16),dp(14),dp(16),dp(14));
        content.addView(text(title,16,true));c.addView(content);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(10);parent.addView(c,lp);return content;
    }
    private MaterialButton button(LinearLayout layout,String label){
        MaterialButton b=new MaterialButton(this);b.setText(label);FoundryLocalAppearance.button(b);layout.addView(b);return b;
    }
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
        final int pad=dp(16);layout.setPadding(pad,pad,pad,pad);
        layout.setBackgroundColor(FoundryLocalAppearance.color(this,R.color.foundry_surface));scroll.addView(layout);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets safe=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());layout.setPadding(pad+safe.left,pad+safe.top,pad+safe.right,pad+safe.bottom);return insets;});
        TextView title=text("System certification",27,true);layout.addView(title);TextView brand=text("Poultry Overlay Engine",18,true);brand.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.foundry_chicken_badge,0,0,0);brand.setCompoundDrawablePadding(dp(8));layout.addView(brand);layout.addView(text("CRONCH Labs • Android Overlay Manager Service (OMS)",13,false));
        TextView note=text("CRONCH LABS   /   FOUNDRY ENGINE",13,true);note.setTextColor(FoundryLocalAppearance.visibleAccent(this,FoundryLocalAppearance.color(this,R.color.foundry_surface)));layout.addView(note);
        LinearLayout overview=card(layout,"Session / device");
        state=text("Awaiting read-only checks",22,true);overview.addView(state);
        transport=text("Android "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT+" • build "+Build.ID,14,false);overview.addView(transport);
        scan=button(overview,"Inspect without privilege");
        backendScan=button(overview,"Verify active backend (Root / Shizuku)");
        shizukuScan=button(overview,"Connect Shizuku");shizukuScan.setOnClickListener(v->{
            ShizukuBridge.request(this);new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("Shizuku connection").setMessage(ShizukuBridge.status()+"\n\nAfter granting permission, use Verify active backend to confirm live OMS access.")
                .setPositiveButton(android.R.string.ok,null).show();
        });
        LinearLayout inventory=card(layout,"Overlay inventory");
        counts=text("Not scanned",20,true);inventory.addView(counts);
        LinearLayout nativeStack=card(layout,"Native engine");
        engine=text("Compiler check pending",16,false);nativeStack.addView(engine);
        LinearLayout probes=card(layout,"Native capability probes");
        capabilities=text("No probe results yet",14,false);probes.addView(capabilities);
        copy=button(probes,"Copy current report");copy.setEnabled(false);copy.setOnClickListener(v->{
            ClipboardManager clipboard=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            if(clipboard!=null){clipboard.setPrimaryClip(ClipData.newPlainText("CRONCH local OMS report",report));Toast.makeText(this,"Report copied locally",Toast.LENGTH_SHORT).show();}
        });
        LinearLayout detail=card(layout,"Overlay details");
        output=text("Detailed inventory follows your preference.",13,false);output.setTextIsSelectable(true);detail.addView(output);
        layout.addView(text("Read-only certification for this Android user. This is not OEM or Play Integrity certification; the presence of native commands alone does not authorize protected resources.",12,false));
        setContentView(scroll);scroll.requestApplyInsets();
        scan.setOnClickListener(v->inspect(false));backendScan.setOnClickListener(v->inspect(true));
        inspect(false);
    }
    @Override protected void onResume(){
        super.onResume();
        if(initial){initial=false;return;}
        SharedPreferences p=PreferenceManager.getDefaultSharedPreferences(this);
        if(p.getBoolean("cronch_cert_auto_refresh",false)&&!checking)inspect(false);
    }
    private void inspect(boolean authorize){
        if(checking)return;
        checking=true;scan.setEnabled(false);backendScan.setEnabled(false);shizukuScan.setEnabled(false);copy.setEnabled(false);
        state.setText("Checking native OMS…");output.setText("Reading current state…");
        final int ticket=++generation;
        final int user=Process.myUid()/100000;
        final boolean showDetails=PreferenceManager.getDefaultSharedPreferences(this).getBoolean("cronch_cert_show_details",true);
        new Thread(()->{
            String before=OmsReadOnlyProbe.backend();
            OmsReadOnlyProbe.Snapshot snapshot=OmsReadOnlyProbe.scan(Build.VERSION.SDK_INT,user,authorize);
            String after=OmsReadOnlyProbe.backend();
            boolean backendStable=before.equals(after);
            boolean privileged=snapshot.caps.rootGranted&&backendStable;

            String aapt;try{aapt=DeviceThemeCompiler.version(this);}catch(Exception e){aapt="Unavailable: "+String.valueOf(e.getMessage());}
            int enabled=0,disabled=0,other=0;
            java.util.HashSet<String> targets=new java.util.HashSet<>();
            StringBuilder rows=new StringBuilder();
            for(OmsInventory.Entry entry:snapshot.inventory){
                targets.add(entry.target);
                if(entry.state==OmsInventory.State.ENABLED)enabled++;else if(entry.state==OmsInventory.State.DISABLED)disabled++;else other++;
                if(showDetails)rows.append(entry.state==OmsInventory.State.UNKNOWN?"UNAVAILABLE (---; inspect Manager)":entry.state.name()).append(" · ").append(entry.identifier()).append("\n    ").append(entry.target).append("\n");
            }
            String inv=snapshot.listSucceeded?(snapshot.inventory.isEmpty()?"No parsed entries • empty or unrecognized output":enabled+" enabled / "+disabled+" disabled / "+other+" unavailable / ---\n"+targets.size()+" targets • "+snapshot.inventory.size()+" total"):"Inventory unavailable";
            // rootGranted is the engine's historical field name: it now records verified root OR authorized shell identity.
            String identity=privileged?before+" • privileged identity checked":backendStable?"No privileged identity verified for this scan":"Backend changed during scan; verify again";
            String device="Android "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT+" • "+Build.MANUFACTURER+" "+Build.MODEL+"\nPlatform build: "+Build.ID+"\nApp UID "+Process.myUid()+" • Android user "+user+"\n"+identity+"\n"+ShizukuBridge.status();
            String compiler="Overlay Foundry QA "+projekt.substratum.BuildConfig.VERSION_CODE+" ("+projekt.substratum.BuildConfig.VERSION_NAME+")\nNative compiler: "+aapt+"\nOMS: Android framework API "+Build.VERSION.SDK_INT+" (no independent service version exposed)\n"+FoundryLocalAppearance.status(this)+"\nGenerated local records: "+getSharedPreferences("foundry_generated",0).getAll().size();
            String probes="Service help: "+(snapshot.caps.probeSucceeded?"reported":"unavailable")+
                "\nList / dump commands: "+snapshot.caps.canInventory()+"\nEnable / disable commands: "+(snapshot.caps.has("enable")&&snapshot.caps.has("disable"))+
                "\nLookup command: "+snapshot.caps.canInspectResource()+"\nFabrication interface reported: "+snapshot.caps.has("fabricate")+"\n"+snapshot.status;
            String status=!backendStable?"Backend changed • check again":
                privileged&&snapshot.listSucceeded&&!snapshot.inventory.isEmpty()?"Backend + OMS verified":
                privileged&&snapshot.listSucceeded?"Backend verified • no parsed entries":
                snapshot.listSucceeded&&!snapshot.inventory.isEmpty()?"Read-only inventory obtained":
                snapshot.listSucceeded?"List completed • no parsed entries":"OMS not verified";
            String detailed=!showDetails?"Detailed inventory hidden by user preference.":rows.length()==0?"No parsed overlay entries.":rows.toString();
            final String complete=status+"\n"+device+"\n"+inv+"\n"+compiler+"\n"+probes+"\n"+detailed;
            runOnUiThread(()->{
                if(ticket!=generation||isFinishing()||isDestroyed())return;
                checking=false;state.setText(status);transport.setText(device);counts.setText(inv);
                engine.setText(compiler);capabilities.setText(probes);output.setText(detailed);report=complete;
                scan.setEnabled(true);backendScan.setEnabled(true);shizukuScan.setEnabled(true);copy.setEnabled(true);
            });
        },"Foundry certification read-only probe").start();
    }
    @Override protected void onDestroy(){generation++;super.onDestroy();}
}
