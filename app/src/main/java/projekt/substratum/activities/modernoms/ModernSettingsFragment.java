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
        if(platform!=null)platform.setSummary("Android "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT+"\n"+Build.MANUFACTURER+" "+Build.MODEL);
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
            shizuku.setTitle("Shizuku • Wireless OMS");shizuku.setSummary(ShizukuBridge.status());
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
        PreferenceCategory cronch=new PreferenceCategory(requireContext());cronch.setTitle("CRONCH Labs");
        getPreferenceScreen().addPreference(cronch);
        PreferenceCategory automation=findPreference("foundry_automation");
        if(automation!=null){
            SwitchPreferenceCompat refresh=new SwitchPreferenceCompat(requireContext());
            refresh.setKey("cronch_cert_auto_refresh");refresh.setTitle("Refresh certification on return");
            refresh.setSummary("Run another read-only inventory scan when returning to certification. Never applies overlays or requests privilege in the background.");
            refresh.setDefaultValue(false);automation.addPreference(refresh);
        }
        PreferenceCategory user=findPreference("foundry_user_prefs");
        if(user!=null){
            SwitchPreferenceCompat inventory=new SwitchPreferenceCompat(requireContext());
            inventory.setKey("cronch_all_overlays");inventory.setTitle("Show system overlay inventory");
            inventory.setSummary("Include OEM, Material You and carrier overlay entries in Manager. Android still decides which individual changes are permitted.");
            inventory.setDefaultValue(false);user.addPreference(inventory);
            SwitchPreferenceCompat details=new SwitchPreferenceCompat(requireContext());
            details.setKey("cronch_cert_show_details");details.setTitle("Detailed certification inventory");
            details.setSummary("Include individual overlay identifiers and targets on the certification page.");
            details.setDefaultValue(true);user.addPreference(details);
        }
        Preference diagnostics=new Preference(requireContext());diagnostics.setTitle("System certification & engine");
        diagnostics.setSummary("Verified identity, native OMS, compiler and overlay inventory");
        cronch.addPreference(diagnostics);diagnostics.setOnPreferenceClickListener(p->{
            startActivity(new Intent(requireContext(),OmsDiagnosticsActivity.class));return true;});
        Preference showcase=new Preference(requireContext());showcase.setTitle("🐔 CRONCH Labs Showcase");
        showcase.setSummary("Interactive on-device Material You gallery and the real signed preview kit");
        cronch.addPreference(showcase);showcase.setOnPreferenceClickListener(p->{FoundryShowcase.show(requireActivity());return true;});
        Preference fixture=new Preference(requireContext());fixture.setTitle("CRONCH Color Preview kit");fixture.setSummary("Manage the signed preview target and five built-in presets");
        cronch.addPreference(fixture);fixture.setOnPreferenceClickListener(p->{ThemeCompilerActions.show(requireActivity(),FixtureActions.THEME,FixtureActions.TARGET);return true;});
        Preference install=new Preference(requireContext());install.setTitle("Install theme / overlay APK");
        install.setSummary("Choose a local APK; Android confirms installation.");
        cronch.addPreference(install);install.setOnPreferenceClickListener(p->{((projekt.substratum.MainActivity)requireActivity()).chooseApk();return true;});
        Preference notes=new Preference(requireContext());notes.setTitle("Change notes & contributors");
        notes.setSummary("Modern OMS compatibility; original assets and credits retained.");
        cronch.addPreference(notes);notes.setOnPreferenceClickListener(p->{showNotes();return true;});
    }
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener rootListener=(shared,key)->{
        if("root_access".equals(key)||"oms_state".equals(key))updateRootStatus();
        if("app_theme".equals(key))updateThemeSummary();
        if("grid_style_cards_count".equals(key))updateGridSummary();
    };
    private void updateThemeSummary(){
        Preference p=findPreference("app_theme");if(p==null)return;
        String selected=getPreferenceManager().getSharedPreferences().getString("app_theme","auto");
        int label="dark".equals(selected)?R.string.app_theme_dark:"light".equals(selected)?R.string.app_theme_disabled:R.string.app_theme_auto;
        p.setSummary(getString(R.string.app_theme_text,getString(label))+" • Material You app colors");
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
        Preference shizuku=findPreference("about_andromeda");if(shizuku!=null)shizuku.setSummary(ShizukuBridge.status());
        Preference status=findPreference("system_status");
        if(status!=null)status.setSummary(ModernOmsFragment.hasVerifiedRoot()?
            (OmsReadOnlyProbe.backend()+(ModernOmsFragment.hasVerifiedOms()?" • OMS available":" • checking OMS")):
            (ShizukuBridge.connected()?"Shizuku connected • verify OMS":"Backend not verified • open certification"));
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
    private void showNotes(){
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle("CRONCH Labs 🐔")
            .setMessage("Material You app-side dynamic colors, rounded theme cards and compact artwork, original navigation and circular theme menu, and one-confirmation native install/apply for locally compiled overlays. Five presets use the same controlled preview target. Build 1030 physically compiled, signed, installed, applied and restored the tested colors on Moto Android 16. Shizuku and this build’s expanded controls require device validation.\n\n"
              +"Original Projekt Substratum developers, Layers contributors and translators retained. Modernization by CRONCH Labs / crabcakes97. GPL-3.0-or-later.\n\n"
              +"System theme policy remains enforced. Legacy Andromeda, Sungstratum and Interfacer automation is not used. General legacy formats remain in development; modern public scalar values can use the on-device compiler.")
            .setPositiveButton(android.R.string.ok,null).show();
    }
    private void showAbout(){
        View v=getLayoutInflater().inflate(R.layout.about_substratum_sheet_dialog,null);
        v.findViewById(R.id.contributors).setOnClickListener(w->new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle("Contributors")
            .setItems(getResources().getStringArray(R.array.substratum_contributors),null).setPositiveButton(android.R.string.ok,null).show());
        v.findViewById(R.id.layers_contributors).setOnClickListener(w->new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle("Layers contributors")
            .setItems(getResources().getStringArray(R.array.layers_contributors),null).setPositiveButton(android.R.string.ok,null).show());
        v.findViewById(R.id.github_source).setOnClickListener(w->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/crabcakes97/substratum"))));
        v.findViewById(R.id.team).setOnClickListener(w->showNotes());
        v.findViewById(R.id.translators).setOnClickListener(w->showNotes());
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle("Overlay Foundry by CRONCH Labs").setView(v)
            .setPositiveButton(android.R.string.ok,null).show();
    }
}
