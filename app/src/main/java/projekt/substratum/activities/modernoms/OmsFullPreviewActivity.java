/*
 * CRONCH Labs / crabcakes97 — modern read-only QA integration.
 * Original Projekt Substratum layout and navigation assets retained.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package projekt.substratum.activities.modernoms;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.Settings;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.preference.PreferenceManager;
import androidx.fragment.app.Fragment;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import projekt.substratum.R;
import projekt.substratum.modernoms.OmsReadOnlyProbe;
import projekt.substratum.modernoms.OmsInventory;

/** Original full Substratum chrome, with only modern, bounded read-only actions wired. */
public final class OmsFullPreviewActivity extends AppCompatActivity {
    private FrameLayout body;
    private TextView subtitle;
    private OmsReadOnlyProbe.Snapshot snapshot;
    private int selected = R.id.tab_themes, generation;
    private boolean scanning;
    private int user;
    private BottomNavigationView nav;
    private static final int PICK_APK=701;
    @Override protected void onCreate(Bundle state) {
        AppCompatDelegate.setDefaultNightMode(PreferenceManager.getDefaultSharedPreferences(this)
            .getInt("cronch_night",AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));
        super.onCreate(state);
        setContentView(R.layout.main_activity);
        body=findViewById(R.id.main);
        subtitle=findViewById(R.id.theme_count);
        ((TextView)findViewById(R.id.activity_title)).setText("Substratum • CRONCH Labs");
        nav=findViewById(R.id.bottomBar);
        nav.setLabelVisibilityMode(1);
        nav.setOnNavigationItemSelectedListener(item -> {
            selected=item.getItemId();
            render();
            return true;
        });
        user=Process.myUid()/100000;
        if(state!=null)selected=state.getInt("selected",R.id.tab_themes);
        nav.setSelectedItemId(selected);
        render();
    }
    public void openManager(){nav.setSelectedItemId(R.id.tab_overlay_manager);}
    public void chooseApk(){
        if(!getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(this).setTitle("Allow Android package installation")
              .setMessage("Android must allow this app to request installations. You will still choose each APK and confirm installation in the system package installer.")
              .setPositiveButton("Open Android settings",(d,w)->startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                  Uri.parse("package:"+getPackageName())))).setNegativeButton(android.R.string.cancel,null).show();
            return;
        }
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/vnd.android.package-archive");
        try{startActivityForResult(i,PICK_APK);}
        catch(ActivityNotFoundException e){Toast.makeText(this,"No Android document picker available",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=PICK_APK||result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(!"content".equals(uri.getScheme()))return;
        Intent install=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
          .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{startActivity(install);}
        catch(ActivityNotFoundException e){Toast.makeText(this,"No compatible Android package installer",Toast.LENGTH_LONG).show();}
        catch(SecurityException e){Toast.makeText(this,"Android denied the selected APK URI",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onSaveInstanceState(Bundle state){state.putInt("selected",selected);super.onSaveInstanceState(state);}
    private void inspect(boolean root) {
        if(scanning) return;
        scanning=true;
        final int ticket=++generation;
        render();
        new Thread(()->{
            OmsReadOnlyProbe.Snapshot s=OmsReadOnlyProbe.scan(Build.VERSION.SDK_INT,user,root);
            runOnUiThread(()->{
                if(ticket!=generation||isFinishing()||isDestroyed())return;
                snapshot=s; scanning=false; render();
            });
        },"CRONCH OMS preview").start();
    }
    private void line(LinearLayout panel,String value,boolean header) {
        TextView text=new TextView(this);
        text.setText(value); text.setTextSize(header?19:14);
        int pad=dp(header?12:5);
        text.setPadding(0,pad,0,pad);
        text.setTextIsSelectable(!header);
        panel.addView(text);
    }
    private void button(LinearLayout panel,String title,boolean root) {
        Button b=new Button(this);b.setText(title);b.setEnabled(!scanning);
        b.setOnClickListener(v->inspect(root));panel.addView(b);
    }
    private int dp(int d) { return (int)(d*getResources().getDisplayMetrics().density+0.5f); }
    private void render() {
        Fragment current=getSupportFragmentManager().findFragmentById(R.id.main);
        if(selected==R.id.tab_settings){
            if(current instanceof ModernSettingsFragment)return;
            body.removeAllViews();
            getSupportFragmentManager().beginTransaction().replace(R.id.main,new ModernSettingsFragment()).commitNowAllowingStateLoss();
            subtitle.setText("Settings • CRONCH Labs");
            return;
        }
        if(current!=null)getSupportFragmentManager().beginTransaction().remove(current).commitNowAllowingStateLoss();
        body.removeAllViews();
        ScrollView scroll=new ScrollView(this);
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16),dp(8),dp(16),dp(24));
        scroll.addView(panel); body.addView(scroll);
        subtitle.setText(scanning?"Inspecting OMS…":"Modern OMS • read-only QA");
        if(selected==R.id.tab_themes) {
            line(panel,"Themes",true);
            Button install=new Button(this);install.setText("Install theme / overlay APK");install.setOnClickListener(v->chooseApk());panel.addView(install);
            renderThemes(panel);
        } else if(selected==R.id.tab_overlay_manager) {
            line(panel,"Overlay Manager",true);
            button(panel,"Inspect without root",false);
            button(panel,"Request root for read-only scan",true);
            if(snapshot==null){line(panel,scanning?"Reading native OMS…":"No scan yet.",false);return;}
            line(panel,"Android API "+snapshot.caps.sdk+" • User "+user+
                  "\nRoot verified: "+snapshot.caps.rootGranted+
                  "\nNative list command succeeded: "+snapshot.listSucceeded+
                  "\nNative lookup: "+snapshot.caps.canInspectResource()+
                  "\nFabrication interface detected: "+snapshot.caps.has("fabricate")+
                  "\n"+snapshot.status,false);
            line(panel,"Installed overlay inventory ("+snapshot.inventory.size()+")",true);
            String previous="";
            for(OmsInventory.Entry entry:snapshot.inventory){
                if(!previous.equals(entry.target)){line(panel,entry.target,true);previous=entry.target;}
                line(panel,entry.state+" · "+entry.identifier()+(entry.protectedTarget()?" · protected":""),false);
            }
        } else if(selected==R.id.tab_priorities) {
            line(panel,"Priorities",true);
            line(panel,"Read-only ordering from the native overlay inventory. Priority changes are disabled.",false);
            if(snapshot==null){line(panel,"Scan first in Manager.",false);return;}
            String previous="";
            for(OmsInventory.Entry entry:snapshot.inventory){
                if(!previous.equals(entry.target)){line(panel,entry.target,true);previous=entry.target;}
                line(panel,entry.state+" · "+entry.identifier(),false);
            }
        } else if(selected==R.id.tab_profiles) {
            line(panel,"Backup & restore",true);
            line(panel,"No profiles can be applied or restored in this preview. Existing device overlays and Material You remain untouched.",false);
        }
    }
    private void renderThemes(LinearLayout panel){
        java.util.List<ResolveInfo> resolved=getPackageManager().queryIntentActivities(new Intent("projekt.substratum.THEME"),0);
        java.util.LinkedHashMap<String,ResolveInfo> unique=new java.util.LinkedHashMap<>();
        for(ResolveInfo info:resolved)if(info.activityInfo!=null)unique.put(info.activityInfo.packageName,info);
        subtitle.setText(unique.size()+" installed theme packs • Stage 6");
        if(unique.isEmpty()){
            line(panel,getString(R.string.no_themes_title),true);
            line(panel,getString(R.string.no_themes_description),false);
            return;
        }
        int cols=PreferenceManager.getDefaultSharedPreferences(this).getInt("cronch_grid",2);
        cols=Math.max(1,Math.min(3,cols));
        GridLayout grid=new GridLayout(this);grid.setColumnCount(cols);
        panel.addView(grid,new LinearLayout.LayoutParams(-1,-2));
        for(ResolveInfo info:unique.values()){
            String name=String.valueOf(info.loadLabel(getPackageManager())),pkg=info.activityInfo.packageName;
            View card=getLayoutInflater().inflate(R.layout.theme_entry_card,grid,false);
            ((TextView)card.findViewById(R.id.theme_name)).setText(name);
            ((TextView)card.findViewById(R.id.theme_author)).setText(pkg);
            ImageView image=card.findViewById(R.id.theme_preview_image);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImageDrawable(info.loadIcon(getPackageManager()));
            GridLayout.LayoutParams lp=new GridLayout.LayoutParams();
            lp.width=0;lp.height=-2;lp.columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f);lp.setMargins(dp(3),dp(3),dp(3),dp(3));
            card.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(name)
                .setMessage(pkg+"\nInstalled Substratum theme pack. A theme compiler/apply backend is still being validated.")
                .setPositiveButton("App information",(d,w)->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+pkg))))
                .setNegativeButton(android.R.string.cancel,null).show());
            grid.addView(card,lp);
        }
    }
    @Override protected void onResume(){super.onResume();if(body!=null&&selected==R.id.tab_themes)render();}
    @Override protected void onDestroy(){generation++;super.onDestroy();}
}
