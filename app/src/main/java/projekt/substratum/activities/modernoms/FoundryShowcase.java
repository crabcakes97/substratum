/* CRONCH Labs, GPL-3.0-or-later. Interactive showcase and owned fixture operations. */
package projekt.substratum.activities.modernoms;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;
import com.google.android.material.switchmaterial.SwitchMaterial;
import projekt.substratum.R;
import projekt.substratum.modernoms.OmsReadOnlyProbe;

/** Interactive widgets and the real, existing signed Color Preview target. No system settings changes. */
public final class FoundryShowcase {
    private FoundryShowcase(){}
    private static int dp(Activity a,int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
    private static TextView text(Activity a,String label,int size,boolean bold){TextView v=new TextView(a);v.setText(label);v.setTextSize(size);v.setTextColor(FoundryLocalAppearance.color(a,R.color.foundry_on_surface));if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    private static MaterialButton button(Activity a,String text){MaterialButton b=new MaterialButton(a);b.setText(text);FoundryLocalAppearance.button(b);return b;}
    /** Tap-responsive demo tiles; no radio, torch or system setting is accessed. */
    private static MaterialButton tile(Activity host,LinearLayout parent,String name,boolean initial,Runnable changed){
        MaterialButton tile=button(host,name);tile.setCheckable(true);tile.setChecked(initial);
        styleTile(host,tile,name);
        tile.addOnCheckedChangeListener((v,checked)->{styleTile(host,tile,name);if(changed!=null)changed.run();});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(host,64),1);lp.setMargins(dp(host,3),0,dp(host,3),0);parent.addView(tile,lp);
        return tile;
    }
    private static void styleTile(Activity host,MaterialButton tile,String name){
        boolean on=tile.isChecked();
        tile.setText(name+"\n"+(on?"On":"Off"));
        tile.setTextColor(FoundryLocalAppearance.color(host,on?R.color.foundry_on_primary:R.color.foundry_on_variant));
        tile.setBackgroundTintList(ColorStateList.valueOf(FoundryLocalAppearance.color(host,on?R.color.foundry_primary:R.color.foundry_surface_container)));
        tile.setContentDescription(name+" simulated "+(on?"on":"off"));
    }
    public static void show(Activity host){
        if(host.isFinishing()||host.isDestroyed())return;
        android.app.Dialog[] dialog={null};
        ScrollView scroll=new ScrollView(host);scroll.setFillViewport(true);
        LinearLayout content=new LinearLayout(host);content.setOrientation(LinearLayout.VERTICAL);int pad=dp(host,16);content.setPadding(pad,pad,pad,pad);content.setBackgroundColor(FoundryLocalAppearance.color(host,R.color.foundry_surface));scroll.addView(content);
        MaterialCardView card=new MaterialCardView(host);card.setRadius(dp(host,22));card.setCardBackgroundColor(FoundryLocalAppearance.color(host,R.color.foundry_primary_container));
        LinearLayout hero=new LinearLayout(host);hero.setOrientation(LinearLayout.VERTICAL);hero.setGravity(Gravity.CENTER);hero.setPadding(pad,pad,pad,pad);card.addView(hero);
        TextView chicken=text(host,"🐔",64,false);hero.addView(chicken);
        TextView heading=text(host,"CRONCH LABS",24,true);heading.setTextColor(FoundryLocalAppearance.color(host,R.color.foundry_on_container));hero.addView(heading);
        TextView title=text(host,"Material You • interactive showcase",14,false);title.setTextColor(FoundryLocalAppearance.color(host,R.color.foundry_on_container));hero.addView(title);
        content.addView(card,new LinearLayout.LayoutParams(-1,-2));
        TextView info=text(host, "Apply a real overlay to the CRONCH Color Preview target below. The interactive controls farther down demonstrate your Material You palette; simulated system bars remain previews.",14,false);info.setPadding(0,pad,0,dp(host,8));content.addView(info);
        // Real installation path: the existing exact signed public-resource fixture.
        // The host app itself is not a compiler target and no system resources are changed.
        MaterialCardView live=new MaterialCardView(host);live.setRadius(dp(host,18));
        live.setCardBackgroundColor(FoundryLocalAppearance.color(host,R.color.foundry_surface_container));
        LinearLayout realPanel=new LinearLayout(host);realPanel.setOrientation(LinearLayout.VERTICAL);realPanel.setPadding(pad,dp(host,8),pad,dp(host,8));live.addView(realPanel);
        realPanel.addView(text(host,"Real overlay • CRONCH Color Preview",18,true));
        TextView actual=text(host,"Checking installed preview…",14,true);actual.setPadding(0,dp(host,8),0,dp(host,8));realPanel.addView(actual);
        android.widget.Spinner palette=new android.widget.Spinner(host);
        android.widget.ArrayAdapter<String> options=new android.widget.ArrayAdapter<>(host,android.R.layout.simple_spinner_item,ThemeCompilerActions.COLOR_NAMES);options.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);palette.setAdapter(options);realPanel.addView(palette);
        MaterialButton setup=button(host,"Install signed preview target");realPanel.addView(setup);
        MaterialButton compile=button(host,"Compile & apply selected color");realPanel.addView(compile);
        LinearLayout actionRow=new LinearLayout(host);realPanel.addView(actionRow);
        MaterialButton enable=button(host,"Enable");MaterialButton disable=button(host,"Disable");
        actionRow.addView(enable,new LinearLayout.LayoutParams(0,-2,1));actionRow.addView(disable,new LinearLayout.LayoutParams(0,-2,1));
        MaterialButton open=button(host,"Open actual Color Preview");realPanel.addView(open);
        Runnable refreshActual=()->{
            boolean ready=FixtureActions.previewReady(host);
            setup.setVisibility(ready?View.GONE:View.VISIBLE);palette.setEnabled(ready);compile.setEnabled(ready);
            enable.setEnabled(ready);disable.setEnabled(ready);open.setEnabled(ready);
            if(!ready){actual.setText("Install the signed CRONCH Color Preview once to test actual OMS overlays.");return;}
            try{
                android.content.res.Resources res=host.getPackageManager().getResourcesForApplication(FixtureActions.TARGET);
                int id=res.getIdentifier("preview_accent","color",FixtureActions.TARGET);
                if(id==0)throw new IllegalStateException("Missing preview resource");
                int fill=res.getColor(id,null);
                actual.setBackgroundColor(fill);actual.setTextColor(projekt.substratum.modernoms.CronchTonalPalette.contrastInk(fill));
                actual.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.foundry_chicken_badge,0,0,0);actual.setText("Target resource readback • "+String.format(java.util.Locale.ROOT,"#%06X",fill&0xffffff));
            }catch(Exception e){actual.setText("Readback unavailable here. Open Color Preview to see the actual target.");}
        };
        setup.setOnClickListener(v->FixtureActions.installDialog(host));
        compile.setOnClickListener(v->ThemeCompilerActions.compile(host,FixtureActions.THEME,FixtureActions.TARGET,ThemeCompilerActions.COLOR_VALUES[palette.getSelectedItemPosition()],true,refreshActual));
        enable.setOnClickListener(v->ThemeCompilerActions.applyFor(host,FixtureActions.THEME,FixtureActions.TARGET,true,refreshActual));
        disable.setOnClickListener(v->ThemeCompilerActions.applyFor(host,FixtureActions.THEME,FixtureActions.TARGET,false,refreshActual));
        open.setOnClickListener(v->ThemeCompilerActions.openPreview(host,FixtureActions.TARGET));
        MaterialButton refresh=button(host,"Refresh target status / readback");refresh.setOnClickListener(v->refreshActual.run());realPanel.addView(refresh);
        refreshActual.run();content.addView(live,new LinearLayout.LayoutParams(-1,-2));
        MaterialButton palettes=button(host,"CULR FORGE");palettes.setIcon(host.getDrawable(R.drawable.foundry_crucible));palettes.setIconTint(null);palettes.setOnClickListener(v->{if(dialog[0]!=null)dialog[0].dismiss();if(host instanceof projekt.substratum.MainActivity)((projekt.substratum.MainActivity)host).openCulrForge();else FoundryPaletteEditor.show(host);});content.addView(palettes);
        LinearLayout swatches=new LinearLayout(host);String[] names={"Primary","Secondary","Tertiary"};
        int[] colors={R.color.foundry_primary,R.color.foundry_secondary,R.color.foundry_tertiary};
        for(int i=0;i<colors.length;i++){int fill=FoundryLocalAppearance.color(host,colors[i]);TextView swatch=text(host,names[i]+"\n"+String.format(java.util.Locale.ROOT,"#%06X",fill&0xffffff),12,true);swatch.setGravity(Gravity.CENTER);int ink=projekt.substratum.modernoms.CronchTonalPalette.contrastInk(fill);swatch.setTextColor(ink);GradientDrawable bg=new GradientDrawable();bg.setColor(fill);bg.setCornerRadius(dp(host,12));swatch.setBackground(bg);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(host,64),1);lp.setMargins(dp(host,3),0,dp(host,3),0);swatches.addView(swatch,lp);}
        content.addView(swatches);
        SwitchMaterial toggle=new SwitchMaterial(host);FoundryLocalAppearance.toggle(toggle);toggle.setText("Show secondary accent");content.addView(toggle);
        MaterialCheckBox contrast=new MaterialCheckBox(host);contrast.setText("Bold showcase title");contrast.setChecked(true);content.addView(contrast);
        Slider slider=new Slider(host);FoundryLocalAppearance.slider(slider);slider.setValueFrom(24);slider.setValueTo(72);slider.setValue(64);content.addView(slider);
        slider.addOnChangeListener((v,value,fromUser)->chicken.setTextSize(value));
        toggle.setOnCheckedChangeListener((v,checked)->{card.setCardBackgroundColor(FoundryLocalAppearance.color(host,checked?R.color.foundry_secondary_container:R.color.foundry_primary_container));int ink=FoundryLocalAppearance.color(host,checked?R.color.foundry_on_secondary_container:R.color.foundry_on_container);heading.setTextColor(ink);title.setTextColor(ink);});
        contrast.setOnCheckedChangeListener((v,checked)->heading.setTypeface(Typeface.DEFAULT,checked?Typeface.BOLD:Typeface.NORMAL));
        TextView sample=text(host,"Quick settings + navigation  •  simulated",16,true);sample.setPadding(0,pad,0,dp(host,6));content.addView(sample);
        TextView localNote=text(host,"Tap switches, quick-setting buttons, and navigation controls. These are in-app previews; no system radios, display or navigation settings are changed.",13,false);content.addView(localNote);
        MaterialCardView systemPreview=new MaterialCardView(host);systemPreview.setRadius(dp(host,18));systemPreview.setCardBackgroundColor(FoundryLocalAppearance.color(host,R.color.foundry_surface_container));
        LinearLayout panel=new LinearLayout(host);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(host,8),dp(host,12),dp(host,8),dp(host,12));systemPreview.addView(panel);
        TextView status=text(host,"12:34   DEMO   ◔  ▰  87%",13,true);status.setGravity(Gravity.CENTER);panel.addView(status,new LinearLayout.LayoutParams(-1,dp(host,28)));
        LinearLayout firstTiles=new LinearLayout(host);panel.addView(firstTiles);
        MaterialButton[] wifiRef={null};
        Runnable statusChanged=()->status.setText("12:34   DEMO   "+(wifiRef[0]!=null&&wifiRef[0].isChecked()?"◔  ":"")+"▰  87%");
        MaterialButton wifi=tile(host,firstTiles,"Wi-Fi",true,statusChanged);wifiRef[0]=wifi;
        MaterialButton bluetooth=tile(host,firstTiles,"Bluetooth",false,null);
        LinearLayout secondTiles=new LinearLayout(host);panel.addView(secondTiles);
        MaterialButton torch=tile(host,secondTiles,"Torch",false,null);
        MaterialButton darkTile=tile(host,secondTiles,"Dark mode",false,null);
        darkTile.addOnCheckedChangeListener((v,checked)->systemPreview.setCardBackgroundColor(FoundryLocalAppearance.color(host,checked?R.color.foundry_secondary_container:R.color.foundry_surface_container)));
        TextView brightness=text(host,"Preview brightness",12,false);brightness.setPadding(dp(host,8),dp(host,6),0,0);panel.addView(brightness);
        Slider light=new Slider(host);FoundryLocalAppearance.slider(light);light.setValueFrom(0);light.setValueTo(100);light.setValue(65);light.addOnChangeListener((v,value,fromUser)->brightness.setText("Preview brightness: "+Math.round(value)+"%"));panel.addView(light);
        SwitchMaterial navigationMode=new SwitchMaterial(host);FoundryLocalAppearance.toggle(navigationMode);navigationMode.setText("Gesture navigation preview");panel.addView(navigationMode);
        LinearLayout nav=new LinearLayout(host);nav.setGravity(Gravity.CENTER);panel.addView(nav,new LinearLayout.LayoutParams(-1,dp(host,58)));
        TextView navStatus=text(host,"Simulated 3-button navigation",12,false);navStatus.setGravity(Gravity.CENTER);panel.addView(navStatus);
        Runnable navRender=()->{
            nav.removeAllViews();
            if(navigationMode.isChecked()){
                TextView gesture=text(host,"",14,true);GradientDrawable pill=new GradientDrawable();pill.setColor(FoundryLocalAppearance.color(host,R.color.foundry_on_surface));pill.setCornerRadius(dp(host,16));gesture.setBackground(pill);gesture.setContentDescription("Simulated gesture navigation pill");nav.addView(gesture,new LinearLayout.LayoutParams(dp(host,98),dp(host,5)));
                navStatus.setText("Simulated gesture navigation");
            }else{
                String[] icons={"‹","○","▢"}, navNames={"Back","Home","Recents"};
                for(int i=0;i<icons.length;i++){final String name=navNames[i];MaterialButton key=button(host,icons[i]);key.setTextSize(22);key.setMinWidth(0);key.setContentDescription("Preview "+name);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(host,50),1);lp.setMargins(dp(host,3),0,dp(host,3),0);nav.addView(key,lp);key.setOnClickListener(v->navStatus.setText("Simulated "+name+" pressed"));}
                navStatus.setText("Simulated 3-button navigation");
            }
        };
        navigationMode.setOnCheckedChangeListener((v,checked)->navRender.run());navRender.run();
        content.addView(systemPreview,new LinearLayout.LayoutParams(-1,-2));
        MaterialButton reset=button(host,"Reset showcase controls");reset.setOnClickListener(v->{toggle.setChecked(false);contrast.setChecked(true);slider.setValue(64);wifi.setChecked(true);bluetooth.setChecked(false);torch.setChecked(false);darkTile.setChecked(false);light.setValue(65);navigationMode.setChecked(false);statusChanged.run();navRender.run();});content.addView(reset);
        TextView backend=text(host,"Engine: "+(ModernOmsFragment.hasVerifiedOms()?OmsReadOnlyProbe.backend()+" • OMS verified":"Open certification to verify OMS")+
            "\nThe real actions above use the existing signed CRONCH preview target; simulated widgets do not change Android system settings.",13,false);backend.setPadding(0,dp(host,12),0,dp(host,12));content.addView(backend);
        MaterialButton inspect=button(host,"Inspect live OMS engine");inspect.setOnClickListener(v->{if(dialog[0]!=null)dialog[0].dismiss();host.startActivity(new android.content.Intent(host,OmsDiagnosticsActivity.class));});content.addView(inspect);
        dialog[0]=new MaterialAlertDialogBuilder(host).setTitle("CRONCH Labs Showcase").setIcon(R.drawable.foundry_chicken_badge).setView(scroll).setPositiveButton(android.R.string.ok,null).show();
    }
}
