/* CRONCH Labs, GPL-3.0-or-later. Local palette editor and public fixture actions. */
package projekt.substratum.activities.modernoms;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;
import com.google.android.material.switchmaterial.SwitchMaterial;
import projekt.substratum.R;
import projekt.substratum.modernoms.CronchTonalPalette;

/** Independent palette editor. System palette is read-only; the actual on-device
 * compiler only changes the exact CRONCH fixture's declared public color resource. */
public final class FoundryPaletteEditor {
    private FoundryPaletteEditor(){}
    private static final String[] PINNED_SYSTEM_FAMILIES={"system_accent1","system_accent2","system_accent3","system_neutral1","system_neutral2"};
    private static int dp(Activity host,int v){return Math.round(v*host.getResources().getDisplayMetrics().density);}
    private static TextView text(Activity a,String label,int size){TextView t=new TextView(a);t.setText(label);t.setTextSize(size);t.setTextColor(FoundryLocalAppearance.color(a,R.color.foundry_on_surface));return t;}
    private static MaterialButton button(Activity a,LinearLayout p,String label,Runnable action){MaterialButton b=new MaterialButton(a);b.setText(label);b.setMinHeight(dp(a,48));FoundryLocalAppearance.button(b);b.setOnClickListener(v->action.run());p.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;}
    private static Integer deviceColor(Activity host,int group,int tone){
        if(group<0||group>=PINNED_SYSTEM_FAMILIES.length||tone<0||tone>=CronchTonalPalette.SLOTS.length)return null;
        String name=PINNED_SYSTEM_FAMILIES[group]+"_"+CronchTonalPalette.SLOTS[tone];
        try{int id=host.getResources().getIdentifier(name,"color","android");return id==0?null:host.getResources().getColor(id,host.getTheme());}catch(Exception e){return null;}
    }
    private static int defaultSeed(Activity host){Integer seed=deviceColor(host,0,7);return seed!=null?seed:FoundryLocalAppearance.color(host,R.color.foundry_primary);}
    private static Slider slider(Activity host,LinearLayout content,String label,int from,int to,int initial,Runnable changed){
        TextView value=text(host,label+": "+initial,14);content.addView(value);
        Slider s=new Slider(host);s.setValueFrom(from);s.setValueTo(to);s.setStepSize(1f);s.setValue(Math.max(from,Math.min(to,initial)));
        s.setContentDescription(label);FoundryLocalAppearance.slider(s);s.addOnChangeListener((v,x,user)->{value.setText(label+": "+Math.round(x));changed.run();});content.addView(s);return s;
    }
    private static void swatchColor(View view,int color,boolean selected,Activity host){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(host,9));
        bg.setStroke(dp(host,selected?3:1),selected?CronchTonalPalette.contrastInk(color):FoundryLocalAppearance.color(host,R.color.foundry_outline));view.setBackground(bg);
    }
    public static void show(Activity host){
        if(host.isFinishing()||host.isDestroyed())return;
        SharedPreferences saved=host.getSharedPreferences("cronch_local_palette",0);
        ScrollView scroll=new ScrollView(host);scroll.setFillViewport(true);
        LinearLayout content=new LinearLayout(host);content.setOrientation(LinearLayout.VERTICAL);int pad=dp(host,16);content.setPadding(pad,pad,pad,pad);content.setBackgroundColor(FoundryLocalAppearance.color(host,R.color.foundry_surface));scroll.addView(content);
        TextView title=text(host,"CULR FORGE • app appearance",22);title.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.foundry_crucible,0,0,0);title.setCompoundDrawablePadding(dp(host,8));content.addView(title);
        content.addView(text(host,FoundryLocalAppearance.status(host),14));
        content.addView(text(host,"Choose a tone, then Apply to Foundry to use that exact accent and derived app surfaces. The independent local palette never changes Android system colors; read-only device colors can also provide a seed.",14));
        SwitchMaterial device=new SwitchMaterial(host);device.setText("Read actual Android Material You colors");FoundryLocalAppearance.toggle(device);content.addView(device);
        EditText seed=new EditText(host);seed.setSingleLine(true);seed.setHint("Seed #RRGGBB");seed.setContentDescription("Hexadecimal seed color");
        seed.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        seed.setText(saved.getString("seed",CronchTonalPalette.hex(defaultSeed(host))));seed.setTextColor(FoundryLocalAppearance.color(host,R.color.foundry_on_surface));content.addView(seed);
        LinearLayout seedChoices=new LinearLayout(host);content.addView(seedChoices);
        int[] seeds={0xff7148a4,0xff4c9dff,0xffff77b7,0xff42c878,0xffffc04c};
        for(int rgb:seeds){
            MaterialButton pick=new MaterialButton(host);pick.setText(CronchTonalPalette.hex(rgb).substring(1));pick.setTextSize(10);
            pick.setMinWidth(0);pick.setMinimumWidth(0);pick.setContentDescription("Use seed "+CronchTonalPalette.hex(rgb));pick.setTextColor(CronchTonalPalette.contrastInk(rgb));pick.setBackgroundTintList(ColorStateList.valueOf(rgb));pick.setOnClickListener(v->{device.setChecked(false);seed.setText(CronchTonalPalette.hex(rgb));});seedChoices.addView(pick,new LinearLayout.LayoutParams(0,dp(host,48),1));
        }
        Spinner style=new Spinner(host);style.setContentDescription("Local palette style");
        ArrayAdapter<String> styles=new ArrayAdapter<>(host,android.R.layout.simple_spinner_item,new String[]{"Tonal","Vibrant","Expressive","Monochrome"});styles.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);style.setAdapter(styles);style.setSelection(Math.max(0,Math.min(3,saved.getInt("style",0))));content.addView(style);
        Handler handler=new Handler(Looper.getMainLooper());
        final Runnable[] render={null};final Runnable redraw=()->{if(render[0]!=null){handler.removeCallbacks(render[0]);handler.postDelayed(render[0],60);}};
        Slider accent=slider(host,content,"Accent saturation %",0,150,saved.getInt("accent",100),redraw);
        Slider neutral=slider(host,content,"Background saturation %",0,150,saved.getInt("neutral",100),redraw);
        Slider light=slider(host,content,"Tonal lightness adjustment",-20,20,saved.getInt("light",0),redraw);
        button(host,content,"Use device accent as seed",()->{device.setChecked(false);seed.setText(CronchTonalPalette.hex(defaultSeed(host)));});
        TextView selected=text(host,"Selected tone",16);selected.setPadding(pad,pad,pad,pad);selected.setGravity(Gravity.CENTER);content.addView(selected,new LinearLayout.LayoutParams(-1,dp(host,64)));
        int[] group={Math.max(0,Math.min(4,saved.getInt("group",0)))},tone={Math.max(0,Math.min(12,saved.getInt("tone",7)))};
        Integer[] chosen={null};boolean[] validLocal={true};
        final android.app.Dialog[] editor={null};
        // Resolve the current controls directly on the button tap, not a stale
        // debounced preview snapshot. Selected tone is also the actual app accent.
        java.util.function.Supplier<Integer> currentTone=()->{
            if(device.isChecked())return deviceColor(host,group[0],tone[0]);
            int rgb=CronchTonalPalette.parse(seed.getText().toString());
            return CronchTonalPalette.derive(rgb,CronchTonalPalette.Style.values()[Math.max(0,Math.min(3,style.getSelectedItemPosition()))],Math.round(accent.getValue()),Math.round(neutral.getValue()),Math.round(light.getValue()))[group[0]][tone[0]];
        };
        java.util.function.Supplier<Integer> currentSeed=()->device.isChecked()?currentTone.get():Integer.valueOf(CronchTonalPalette.parse(seed.getText().toString()));
        java.util.function.Supplier<SharedPreferences.Editor> editProfile=()->{
            Integer source=currentSeed.get();if(source==null)throw new IllegalArgumentException("Selected tone unavailable");
            return saved.edit().putString("seed",CronchTonalPalette.hex(source)).putInt("style",Math.max(0,Math.min(3,style.getSelectedItemPosition()))).putInt("accent",Math.round(accent.getValue())).putInt("neutral",Math.round(neutral.getValue())).putInt("light",Math.round(light.getValue())).putInt("group",group[0]).putInt("tone",tone[0]);
        };
        Runnable displayAppearance=()->{
            if(editor[0]!=null)editor[0].dismiss();
            if(host instanceof projekt.substratum.MainActivity)((projekt.substratum.MainActivity)host).applyModernAppearance();
            else host.recreate();
        };
        MaterialButton applyAppearance=button(host,content,"Apply selected tone to Foundry",()->{
            try{
                Integer pick=currentTone.get(),source=currentSeed.get();if(pick==null||source==null)throw new IllegalArgumentException("Selected tone unavailable");
                boolean ok=editProfile.get().putString("appearance_seed",CronchTonalPalette.hex(source)).putString("appearance_primary",CronchTonalPalette.hex(pick))
                    .putInt("appearance_style",Math.max(0,Math.min(3,style.getSelectedItemPosition()))).putInt("appearance_accent",Math.round(accent.getValue()))
                    .putInt("appearance_neutral",Math.round(neutral.getValue())).putInt("appearance_light",Math.round(light.getValue())).putBoolean("use_local_appearance",true).commit();
                if(ok){displayAppearance.run();Toast.makeText(host,"Foundry accent: "+CronchTonalPalette.hex(pick)+" • app only",Toast.LENGTH_LONG).show();}
                else Toast.makeText(host,"Could not save appearance",Toast.LENGTH_SHORT).show();
            }catch(IllegalArgumentException e){seed.setError(e.getMessage());}
        });
        button(host,content,"Restore system Material You in Foundry",()->{
            if(saved.edit().putBoolean("use_local_appearance",false).commit())displayAppearance.run();
            else Toast.makeText(host,"Could not restore appearance",Toast.LENGTH_SHORT).show();
        });
        LinearLayout families=new LinearLayout(host);families.setOrientation(LinearLayout.VERTICAL);content.addView(families);
        MaterialButton apply=button(host,content,"Compile & apply tone to signed Color Preview",()->{
            try{Integer pick=currentTone.get();if(pick!=null)ThemeCompilerActions.compile(host,FixtureActions.THEME,FixtureActions.TARGET,CronchTonalPalette.hex(pick),true,redraw);}
            catch(IllegalArgumentException e){seed.setError(e.getMessage());}
        });
        MaterialButton setup=button(host,content,"Install signed Color Preview kit",()->FixtureActions.installDialog(host));
        button(host,content,"Disable Foundry preview overlay",()->ThemeCompilerActions.applyFor(host,FixtureActions.THEME,FixtureActions.TARGET,false,redraw));
        button(host,content,"Open real Color Preview",()->ThemeCompilerActions.openPreview(host,FixtureActions.TARGET));
        button(host,content,"Refresh live palette / fixture status",redraw);
        TextView scope=text(host,"Foundry appearance and the separate signed preview are distinct. No protected or device-wide colors are modified here.",13);content.addView(scope);
        button(host,content,"Save local palette draft",()->{
            try{boolean ok=editProfile.get().commit();Toast.makeText(host,ok?"Local palette saved":"Could not save local palette",Toast.LENGTH_SHORT).show();}
            catch(IllegalArgumentException e){seed.setError(e.getMessage());}
        });
        button(host,content,"Restore saved local palette",()->{device.setChecked(false);seed.setText(saved.getString("seed",CronchTonalPalette.hex(defaultSeed(host))));style.setSelection(Math.max(0,Math.min(3,saved.getInt("style",0))));accent.setValue(Math.max(0,Math.min(150,saved.getInt("accent",100))));neutral.setValue(Math.max(0,Math.min(150,saved.getInt("neutral",100))));light.setValue(Math.max(-20,Math.min(20,saved.getInt("light",0))));group[0]=Math.max(0,Math.min(4,saved.getInt("group",0)));tone[0]=Math.max(0,Math.min(12,saved.getInt("tone",7)));redraw.run();});
        button(host,content,"Reset editor to device accent",()->{device.setChecked(false);seed.setText(CronchTonalPalette.hex(defaultSeed(host)));style.setSelection(0);accent.setValue(100);neutral.setValue(100);light.setValue(0);group[0]=0;tone[0]=7;redraw.run();});
        button(host,content,"Open Android wallpaper settings",()->{try{host.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER),"Choose Android wallpaper"));}catch(android.content.ActivityNotFoundException ex){Toast.makeText(host,"Wallpaper chooser unavailable on this device",Toast.LENGTH_LONG).show();}});
        render[0]=()->{
            if(host.isFinishing()||host.isDestroyed())return;
            boolean readDevice=device.isChecked();
            int rgb=defaultSeed(host);
            try{rgb=CronchTonalPalette.parse(seed.getText().toString());validLocal[0]=true;seed.setError(null);}catch(IllegalArgumentException ex){validLocal[0]=false;if(!readDevice)seed.setError(ex.getMessage());}
            seed.setEnabled(!readDevice);style.setEnabled(!readDevice);accent.setEnabled(!readDevice);neutral.setEnabled(!readDevice);light.setEnabled(!readDevice);
            int[][] generated=CronchTonalPalette.derive(rgb,CronchTonalPalette.Style.values()[Math.max(0,Math.min(3,style.getSelectedItemPosition()))],Math.round(accent.getValue()),Math.round(neutral.getValue()),Math.round(light.getValue()));
            chosen[0]=null;families.removeAllViews();
            for(int g=0;g<CronchTonalPalette.GROUPS.length;g++){
                families.addView(text(host,CronchTonalPalette.GROUPS[g]+(readDevice?" • system readback":" • local OKLCH"),14));
                HorizontalScrollView horizontal=new HorizontalScrollView(host);horizontal.setFillViewport(false);families.addView(horizontal);
                LinearLayout strip=new LinearLayout(host);horizontal.addView(strip);
                for(int n=0;n<CronchTonalPalette.SLOTS.length;n++){
                    final int family=g,index=n;
                    Integer value=readDevice?deviceColor(host,g,n):Integer.valueOf(generated[g][n]);
                    boolean active=g==group[0]&&n==tone[0];if(active)chosen[0]=value;
                    TextView cell=text(host,CronchTonalPalette.SLOTS[n]+"\n"+(value==null?"N/A":CronchTonalPalette.hex(value)),11);
                    cell.setGravity(Gravity.CENTER);cell.setContentDescription(CronchTonalPalette.GROUPS[g]+" tone "+CronchTonalPalette.SLOTS[n]+(value==null?" unavailable":" "+CronchTonalPalette.hex(value))+(active?" selected":""));
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(host,72),dp(host,54));lp.setMargins(dp(host,2),dp(host,3),dp(host,2),dp(host,3));strip.addView(cell,lp);
                    int color=value==null?FoundryLocalAppearance.color(host,R.color.foundry_surface_container):value;
                    cell.setTextColor(CronchTonalPalette.contrastInk(color));swatchColor(cell,color,active,host);
                    if(value!=null){cell.setFocusable(true);cell.setClickable(true);cell.setOnClickListener(v->{group[0]=family;tone[0]=index;redraw.run();});}
                }
                // Keep the selected tone visible when the live preview is regenerated.
                if(g==group[0])horizontal.post(()->horizontal.scrollTo(Math.max(0,tone[0]*dp(host,76)-horizontal.getWidth()/2),0));
            }
            Integer value=chosen[0];selected.setText(value==null?"Selected tone unavailable":CronchTonalPalette.GROUPS[group[0]]+" • "+CronchTonalPalette.SLOTS[tone[0]]+" • "+CronchTonalPalette.hex(value));
            int fill=value==null?FoundryLocalAppearance.color(host,R.color.foundry_surface_container):value;selected.setTextColor(CronchTonalPalette.contrastInk(fill));swatchColor(selected,fill,true,host);
            boolean ready=FixtureActions.previewReady(host);setup.setVisibility(ready?View.GONE:View.VISIBLE);
            applyAppearance.setEnabled(value!=null&&(readDevice||validLocal[0]));
            apply.setEnabled(ready&&value!=null&&(readDevice||validLocal[0]));
        };
        seed.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence x,int s,int c,int a){}public void onTextChanged(CharSequence x,int s,int b,int c){redraw.run();}public void afterTextChanged(Editable e){}});
        style.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int n,long id){redraw.run();}public void onNothingSelected(AdapterView<?> p){}});
        device.setOnCheckedChangeListener((v,checked)->redraw.run());
        render[0].run();
        editor[0]=new MaterialAlertDialogBuilder(host).setTitle("CULR FORGE").setIcon(R.drawable.foundry_crucible).setView(scroll).setPositiveButton(android.R.string.ok,null).show();
        editor[0].setOnDismissListener(d->{handler.removeCallbacksAndMessages(null);render[0]=null;});
    }
}
