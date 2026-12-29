/* Original Projekt Substratum preference resources, modern integration by CRONCH Labs.
 * SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.activities.modernoms;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import projekt.substratum.modernoms.OmsReadOnlyProbe;
import android.provider.Settings;
import android.view.View;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.preference.SwitchPreferenceCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import projekt.substratum.R;

public class ModernSettingsFragment extends PreferenceFragmentCompat {
    @Override public void onCreatePreferences(Bundle state,String key) {
        setPreferencesFromResource(R.xml.preference_fragment,key);
        Preference about=findPreference("about_substratum");
        if(about!=null){about.setTitle("Overlay Foundry version");about.setSummary("Overlay Foundry "+projekt.substratum.BuildConfig.VERSION_CODE+" • CRONCH Labs / crabcakes97");about.setIcon(R.mipmap.foundry_launcher);
            about.setOnPreferenceClickListener(p->{showAbout();return true;});}
        Preference platform=findPreference("system_platform");
        if(platform!=null){platform.setSummary("Android "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT+"\n"+Build.MANUFACTURER+" "+Build.MODEL);icon(platform,R.drawable.foundry_pref_chip);}
        icon("system_status",R.drawable.foundry_pref_gear);
        icon("manage_notifications",R.drawable.foundry_pref_bell);
        summary("manage_notifications","Choose the app's Android notification settings");
        icon("manage_space",R.drawable.foundry_pref_storage);
        summary("manage_space","Open Android app info to manage local storage");
        icon("app_theme",R.drawable.foundry_pref_palette);
        icon("lite_mode",R.drawable.foundry_pref_bolt);
        icon("grid_style_cards_count",R.drawable.foundry_pref_grid);
        categoryIcon("foundry_system",R.drawable.foundry_pref_gear);
        categoryIcon("foundry_actions",R.drawable.foundry_pref_sliders);
        categoryIcon("foundry_automation",R.drawable.foundry_pref_clock);
        categoryIcon("foundry_user_prefs",R.drawable.foundry_pref_person);
        categoryIcon("foundry_appearance",R.drawable.foundry_pref_palette);
        click("system_status",()->startActivity(new Intent(requireContext(),OmsDiagnosticsActivity.class)));
        click("manage_notifications",()->startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE,requireContext().getPackageName())));
        click("manage_space",()->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:"+requireContext().getPackageName()))));
        click("app_theme",this::showThemeSheet);
        updateThemeSummary();
        click("grid_style_cards_count",()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.grid_size_title)
            .setItems(new String[]{"1 column","2 columns","3 columns"},(d,which)->{
                getPreferenceManager().getSharedPreferences().edit().putInt("grid_style_cards_count",which+1).apply();
                updateGridSummary();
            }).show());
        updateGridSummary();
        Preference shizuku=findPreference("about_andromeda");
        if(shizuku!=null){
            shizuku.setTitle("Shizuku • Wireless OMS");shizuku.setSummary(shizukuSummary());
            // Use the actual installed application's icon, not a downloaded approximation.
            try{shizuku.setIcon(requireContext().getPackageManager().getApplicationIcon("moe.shizuku.privileged.api"));shizuku.setIconSpaceReserved(true);}
            catch(android.content.pm.PackageManager.NameNotFoundException e){icon(shizuku,R.drawable.foundry_pref_connect);}
            shizuku.setVisible(true);shizuku.setEnabled(true);
            shizuku.setOnPreferenceClickListener(item->{
                ShizukuBridge.request(requireContext());
                updateRootStatus();
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Shizuku connection")
                    .setMessage(ShizukuBridge.status()+"\n\nStart Shizuku using its own app and approved wireless debugging or root session first. Foundry requests its permission through the official API; no Android overlay policy is changed.")
                    .setPositiveButton("Request / reconnect",(d,w)->{ShizukuBridge.request(requireContext());updateRootStatus();})
                    .setNeutralButton("System certification",(d,w)->startActivity(new Intent(requireContext(),OmsDiagnosticsActivity.class)))
                    .setNegativeButton(android.R.string.cancel,null).show();
                return true;
            });
        }
        updateRootStatus();
        // Original Lite mode is functional: the original theme adapter consults this setting.
        Preference lite=findPreference("lite_mode");
        if(lite!=null){lite.setEnabled(true);lite.setSummary("Reduce theme card animation and effects");}

        // These original controls remain visible with honest compatibility labels.
        // They require an implementation not present on this Android backend.
        for(String n:new String[]{"about_samsung","about_interfacer","show_dangerous_samsung_overlays",
            "legacy_priority_switcher","sungstromeda_mode","overlay_updater","theme_updater","auto_disable_target_overlays",
            "overlay_alert","crash_receiver","vibrate_on_compiled","hide_app_checkbox","autosave_logchar","theme_debug","force_english_locale"}){
            Preference p=findPreference(n);if(p!=null){
                p.setVisible(false);
            }
        }
        PreferenceCategory cronch=new PreferenceCategory(requireContext());cronch.setTitle("CRONCH Labs");cronch.setKey("foundry_cronch");cronch.setLayoutResource(R.layout.foundry_preference_category);cronch.setIcon(R.drawable.foundry_chicken_badge);cronch.setIconSpaceReserved(true);
        getPreferenceScreen().addPreference(cronch);
        PreferenceCategory automation=findPreference("foundry_automation");
        if(automation!=null){
            SwitchPreferenceCompat refresh=new SwitchPreferenceCompat(requireContext());
            refresh.setKey("cronch_cert_auto_refresh");refresh.setTitle("Refresh certification on return");
            refresh.setSummary("Run another read-only inventory scan when returning to certification. Never applies overlays or requests privilege in the background.");
            refresh.setDefaultValue(false);icon(refresh,R.drawable.foundry_pref_refresh);automation.addPreference(refresh);
        }
        PreferenceCategory user=findPreference("foundry_user_prefs");
        if(user!=null){
            SwitchPreferenceCompat inventory=new SwitchPreferenceCompat(requireContext());
            inventory.setKey("cronch_all_overlays");inventory.setTitle("Show system overlay inventory");
            inventory.setSummary("Include OEM, Material You and carrier overlay entries in Manager. Android still decides which individual changes are permitted.");
            inventory.setDefaultValue(false);icon(inventory,R.drawable.foundry_pref_list);user.addPreference(inventory);
            SwitchPreferenceCompat details=new SwitchPreferenceCompat(requireContext());
            details.setKey("cronch_cert_show_details");details.setTitle("Detailed certification inventory");
            details.setSummary("Include individual overlay identifiers and targets on the certification page.");
            details.setDefaultValue(true);icon(details,R.drawable.foundry_pref_details);user.addPreference(details);
        }
        Preference diagnostics=new Preference(requireContext());diagnostics.setTitle("System certification & engine");
        diagnostics.setSummary("Verified identity, native OMS, compiler and overlay inventory");
        icon(diagnostics,R.drawable.foundry_pref_shield);cronch.addPreference(diagnostics);diagnostics.setOnPreferenceClickListener(p->{
            startActivity(new Intent(requireContext(),OmsDiagnosticsActivity.class));return true;});
        Preference paletteLab=new Preference(requireContext());paletteLab.setTitle("Foundry appearance palette");
        paletteLab.setSummary("App-only accent and surfaces, separate from the CULR FORGE system palette");
        icon(paletteLab,R.drawable.foundry_crucible);PreferenceCategory appearance=findPreference("foundry_appearance");if(appearance!=null)appearance.addPreference(paletteLab);else cronch.addPreference(paletteLab);paletteLab.setOnPreferenceClickListener(p->{FoundryPaletteEditor.show(requireActivity());return true;});
        Preference fixture=new Preference(requireContext());fixture.setTitle("CRONCH Color Preview kit");fixture.setSummary("Manage the signed preview target and five built-in presets");
        fixture.setIcon(R.drawable.foundry_chicken_badge);fixture.setIconSpaceReserved(true);cronch.addPreference(fixture);fixture.setOnPreferenceClickListener(p->{ThemeCompilerActions.show(requireActivity(),FixtureActions.THEME,FixtureActions.TARGET);return true;});
        Preference install=new Preference(requireContext());install.setTitle("Install theme / overlay APK");
        install.setSummary("Choose a local APK; Android confirms installation.");
        icon(install,R.drawable.foundry_pref_download);cronch.addPreference(install);install.setOnPreferenceClickListener(p->{((projekt.substratum.MainActivity)requireActivity()).chooseApk();return true;});
        Preference notes=new Preference(requireContext());notes.setTitle("Change notes & contributors");
        notes.setSummary("Modern OMS compatibility; original assets and credits retained.");
        icon(notes,R.drawable.foundry_pref_notes);cronch.addPreference(notes);notes.setOnPreferenceClickListener(p->{showNotes();return true;});
        Preference lore=new Preference(requireContext());lore.setTitle("Foundry lore • Hot Dog");lore.setSummary("Visit the fictional CRONCH Labs archives");
        icon(lore,R.drawable.foundry_pref_notes);cronch.addPreference(lore);lore.setOnPreferenceClickListener(p->{showLore();return true;});
    }
    @Override public void onViewCreated(android.view.View view,android.os.Bundle state){
        super.onViewCreated(view,state);
        if(android.os.Build.VERSION.SDK_INT<31)return;
        view.setBackgroundColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_surface));
        androidx.recyclerview.widget.RecyclerView list=getListView();
        list.setBackgroundColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_surface));
        list.addOnChildAttachStateChangeListener(new androidx.recyclerview.widget.RecyclerView.OnChildAttachStateChangeListener(){
            @Override public void onChildViewAttachedToWindow(android.view.View child){paintPreferenceRow(child);}
            @Override public void onChildViewDetachedFromWindow(android.view.View child){}
        });
        for(int i=0;i<list.getChildCount();i++)paintPreferenceRow(list.getChildAt(i));
    }
    private void paintPreferenceRow(android.view.View row){
        if(!isAdded()||!FoundryLocalAppearance.requested(requireContext()))return;
        android.widget.TextView title=row.findViewById(android.R.id.title),summary=row.findViewById(android.R.id.summary);
        if(title!=null)title.setTextColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_surface));
        if(summary!=null)summary.setTextColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_surface));
        paintSwitches(row);
    }
    private void paintSwitches(android.view.View v){
        if(v instanceof androidx.appcompat.widget.SwitchCompat)FoundryLocalAppearance.toggle((androidx.appcompat.widget.SwitchCompat)v);
        else if(v instanceof android.widget.CheckBox)((android.widget.CheckBox)v).setButtonTintList(android.content.res.ColorStateList.valueOf(FoundryLocalAppearance.color(requireContext(),R.color.foundry_primary)));
        else if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++)paintSwitches(g.getChildAt(i));}
    }
    private android.graphics.drawable.Drawable paletteIcon(int drawable){
        android.graphics.drawable.Drawable d=requireContext().getDrawable(drawable);
        if(d!=null){d=d.mutate();d.setTint(FoundryLocalAppearance.visibleAccent(requireContext(),FoundryLocalAppearance.color(requireContext(),R.color.foundry_surface)));}
        return d;
    }
    private void icon(Preference p,int drawable){if(p!=null){p.setIcon(paletteIcon(drawable));p.setIconSpaceReserved(true);}}
    private void icon(String key,int drawable){icon(findPreference(key),drawable);}
    private void summary(String key,String text){Preference p=findPreference(key);if(p!=null)p.setSummary(text);}
    private void categoryIcon(String key,int drawable){
        Preference p=findPreference(key);if(p==null||p.getTitle()==null)return;
        p.setLayoutResource(R.layout.foundry_preference_category);p.setIcon(paletteIcon(drawable));p.setIconSpaceReserved(true);
    }
    private String shizukuSummary(){return ShizukuBridge.status();}
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener rootListener=(shared,key)->{
        if("root_access".equals(key)||"oms_state".equals(key))updateRootStatus();
        if("app_theme".equals(key))updateThemeSummary();
        if("grid_style_cards_count".equals(key))updateGridSummary();
    };
    private void updateThemeSummary(){
        Preference p=findPreference("app_theme");if(p==null)return;
        String selected=getPreferenceManager().getSharedPreferences().getString("app_theme","auto");
        int label="dark".equals(selected)?R.string.app_theme_dark:"light".equals(selected)?R.string.app_theme_disabled:R.string.app_theme_auto;
        p.setSummary(getString(R.string.app_theme_text,getString(label))+" • "+FoundryLocalAppearance.status(requireContext()));
    }
    private void updateGridSummary(){
        Preference p=findPreference("grid_style_cards_count");if(p!=null)p.setSummary(getString(R.string.grid_size_text,getPreferenceManager().getSharedPreferences().getInt("grid_style_cards_count",1),1));
    }
    private void showThemeSheet(){
        com.google.android.material.bottomsheet.BottomSheetDialog sheet=new com.google.android.material.bottomsheet.BottomSheetDialog(requireContext());
        View view=getLayoutInflater().inflate(R.layout.app_theme_sheet_dialog,null);
        view.findViewById(R.id.disabled).setOnClickListener(v->selectTheme("light",AppCompatDelegate.MODE_NIGHT_NO,sheet));
        view.findViewById(R.id.automatic).setOnClickListener(v->selectTheme("auto",AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,sheet));
        view.findViewById(R.id.dark).setOnClickListener(v->selectTheme("dark",AppCompatDelegate.MODE_NIGHT_YES,sheet));
        sheet.setContentView(view);sheet.show();
    }
    private void selectTheme(String mode,int delegate,com.google.android.material.bottomsheet.BottomSheetDialog sheet){
        getPreferenceManager().getSharedPreferences().edit().putString("app_theme",mode).apply();
        updateThemeSummary();sheet.dismiss();AppCompatDelegate.setDefaultNightMode(delegate);
    }
    private final Handler statusHandler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){@Override public void run(){if(isAdded()&&isResumed()){updateRootStatus();statusHandler.postDelayed(this,1000);}}};
    private void updateRootStatus(){
        Preference shizuku=findPreference("about_andromeda");if(shizuku!=null)shizuku.setSummary(shizukuSummary());
        Preference status=findPreference("system_status");
        if(status!=null)status.setSummary((ModernOmsFragment.hasVerifiedRoot()?
            (OmsReadOnlyProbe.backend()+(ModernOmsFragment.hasVerifiedOms()?" • OMS available":" • checking OMS")):
            (ShizukuBridge.connected()?"Shizuku connected • verify OMS":"Backend not verified • open certification"))+"\nView system status and native engine certification");
    }
    @Override public void onResume(){
        super.onResume();
        if(getPreferenceManager().getSharedPreferences()!=null)getPreferenceManager().getSharedPreferences().registerOnSharedPreferenceChangeListener(rootListener);
        updateRootStatus();updateThemeSummary();updateGridSummary();
        statusHandler.removeCallbacks(tick);statusHandler.postDelayed(tick,1000);
    }
    @Override public void onPause(){
        statusHandler.removeCallbacks(tick);
        if(getPreferenceManager().getSharedPreferences()!=null)getPreferenceManager().getSharedPreferences().unregisterOnSharedPreferenceChangeListener(rootListener);
        super.onPause();
    }
    private void click(String key,Runnable action){
        Preference p=findPreference(key);if(p!=null)p.setOnPreferenceClickListener(item->{action.run();return true;});
    }
    private void openLink(String url){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(android.content.ActivityNotFoundException e){new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle("Link").setMessage(url).setPositiveButton(android.R.string.ok,null).show();}
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private android.widget.TextView aboutText(String value,int size){android.widget.TextView t=new android.widget.TextView(requireContext());t.setText(value);t.setTextSize(size);t.setTextColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_surface));t.setPadding(0,dp(4),0,dp(4));return t;}
    private com.google.android.material.button.MaterialButton aboutButton(android.widget.LinearLayout group,String label,Runnable task){
        com.google.android.material.button.MaterialButton b=new com.google.android.material.button.MaterialButton(requireContext());b.setText(label);b.setMinHeight(dp(48));FoundryLocalAppearance.button(b);b.setOnClickListener(v->task.run());group.addView(b);return b;
    }
    private void showNotes(){
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle("What's new • QA "+projekt.substratum.BuildConfig.VERSION_CODE)
            .setMessage("• Six-destination Foundry navigation and CULR FORGE system palette workspace with distinct native readback.\n• System seed/style through the Android palette preference only when compatible, with original-setting restore.\n• Blueprint library for scoped inventory backups.\n• App-local appearance and signed preview remain independent.\n\nSystem resource policy still applies. Device-test evidence is in the study; QA changes require physical verification.")
            .setNeutralButton("Read study",(d,w)->openLink("https://github.com/crabcakes97/substratum/blob/overlay-foundry-modern-qa/docs/CRONCH-OMS-Signature-Lab.md"))
            .setPositiveButton(android.R.string.ok,null).show();
    }
    private void showList(String title,String[] values){new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle(title).setItems(values,(d,w)->{}).setPositiveButton(android.R.string.ok,null).show();}
    private void showTranslators(){
        java.util.List<String> names=new java.util.ArrayList<>();
        try(java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(getResources().openRawResource(R.raw.translators),java.nio.charset.StandardCharsets.UTF_8))){
            String line;in.readLine();while((line=in.readLine())!=null)if(!line.trim().isEmpty())names.add(line);
        }catch(Exception e){names.add("Original translation credits retained in the upstream repository.");}
        showList("Original Substratum translators",names.toArray(new String[0]));
    }
    private void showLicenseText(String path,String title){
        StringBuilder body=new StringBuilder();
        try(java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(requireContext().getAssets().open(path),java.nio.charset.StandardCharsets.UTF_8))){
            String row;while((row=in.readLine())!=null)body.append(row).append('\n');
        }catch(Exception e){body.append("License text unavailable on device. Use the linked source repository.");}
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle(title).setMessage(body.toString()).setPositiveButton(android.R.string.ok,null).show();
    }
    private void showLicenses(){
        java.util.List<String> choices=new java.util.ArrayList<>();choices.add("Project GPL-3.0");
        try{String[] files=requireContext().getAssets().list("cronch_aapt2_licenses");if(files!=null)for(String name:files)if(name.endsWith(".txt"))choices.add(name);}catch(Exception ignored){}
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle("License notices")
            .setItems(choices.toArray(new String[0]),(d,n)->{if(n==0)showLicenseText("cronch_foundry_LICENSE.txt","GPL-3.0");else showLicenseText("cronch_aapt2_licenses/"+choices.get(n),choices.get(n));})
            .setNeutralButton("Full source & notices",(d,w)->openLink("https://github.com/crabcakes97/substratum/tree/overlay-foundry-modern-qa/third_party"))
            .setPositiveButton(android.R.string.ok,null).show();
    }
    private void showLore(){
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle("Foundry lore")
            .setMessage("Deep beneath the Coop, the Moai guards the Dorito of Immutable Crunch. The Foundry forges new palettes while the Poultry Overlay Service keeps the realm in order.")
            .setNeutralButton("Open Hot Dog archives",(d,w)->openLink("https://github.com/crabcakes97/CRONCH-Labs/tree/main/hot-dog"))
            .setPositiveButton(android.R.string.ok,null).show();
    }
    private void showAbout(){
        android.widget.ScrollView scroll=new android.widget.ScrollView(requireContext());android.widget.LinearLayout content=new android.widget.LinearLayout(requireContext());
        content.setOrientation(android.widget.LinearLayout.VERTICAL);int pad=dp(16);content.setPadding(pad,pad,pad,pad);content.setBackgroundColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_surface));scroll.addView(content);
        android.widget.ImageView icon=new android.widget.ImageView(requireContext());icon.setImageResource(R.mipmap.foundry_launcher);icon.setContentDescription("Overlay Foundry logo");
        content.addView(icon,new android.widget.LinearLayout.LayoutParams(dp(64),dp(64)));
        content.addView(aboutText("Overlay Foundry • QA "+projekt.substratum.BuildConfig.VERSION_CODE,22));
        content.addView(aboutText("CRONCH Labs / Kyle Hungerford (crabcakes97)\nIndependent modernization of Projekt Substratum.",14));
        aboutButton(content,"Kyle / CRONCH Labs • GitHub",()->openLink("https://github.com/crabcakes97"));
        aboutButton(content,"Overlay Foundry • QA source",()->openLink("https://github.com/crabcakes97/substratum/tree/overlay-foundry-modern-qa"));
        aboutButton(content,"Original Projekt Substratum",()->openLink("https://github.com/substratum/substratum"));
        aboutButton(content,"What's new",this::showNotes);
        aboutButton(content,"Original maintainers and leadership",()->showList("Original Projekt Substratum leadership",new String[]{
            getString(R.string.team_nicholas)+" • "+getString(R.string.team_nicholas_description),
            getString(R.string.team_syko)+" • "+getString(R.string.team_syko_description),
            getString(R.string.team_ivan)+" • "+getString(R.string.team_ivan_description),
            getString(R.string.team_surge)+" • "+getString(R.string.team_surge_description),
            getString(R.string.team_george)+" • "+getString(R.string.team_george_description),
            getString(R.string.team_nathan)+" • "+getString(R.string.team_nathan_description),
            getString(R.string.team_char)+" • "+getString(R.string.team_char_description),
            getString(R.string.team_harsh)+" • "+getString(R.string.team_harsh_description)}));
        aboutButton(content,"Substratum contributors",()->showList("Substratum contributors",getResources().getStringArray(R.array.substratum_contributors)));
        aboutButton(content,"Layers contributors",()->showList("Layers contributors",getResources().getStringArray(R.array.layers_contributors)));
        aboutButton(content,"Translation contributors",this::showTranslators);
        aboutButton(content,"Foundry lore • Hot Dog",this::showLore).setIcon(paletteIcon(R.drawable.foundry_pref_notes));
        aboutButton(content,"Palette editor inspiration • ColorBlendr",()->openLink("https://github.com/Mahmud0808/ColorBlendr"));
        content.addView(aboutText("Palette Lab independently implements local colors. Original code, resources, credits and licenses remain preserved.",13));
        aboutButton(content,"Project & third-party license notices",this::showLicenses);
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle("About CRONCH Labs").setIcon(R.drawable.foundry_chicken_badge).setView(scroll).setPositiveButton(android.R.string.ok,null).show();
    }
}
