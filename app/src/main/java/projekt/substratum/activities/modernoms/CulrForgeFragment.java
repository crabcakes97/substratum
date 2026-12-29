/* CRONCH Labs, GPL-3.0-or-later. Native Material You and app-local palette workspace. */
package projekt.substratum.activities.modernoms;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import projekt.substratum.R;
import projekt.substratum.modernoms.*;

public final class CulrForgeFragment extends Fragment {
    private static final String[] STYLES={"TONAL_SPOT","VIBRANT","EXPRESSIVE","SPRITZ","RAINBOW","FRUIT_SALAD","MONOCHROMATIC"};
    private static final java.util.concurrent.ExecutorService WORK=java.util.concurrent.Executors.newSingleThreadExecutor();
    private TextView status,draftColor,localStatus;
    private LinearLayout swatches;
    private EditText seed;
    private Spinner style;
    private MaterialButton inspect,apply,restore,connect;
    private String attemptedBackend;
    private TextView backendStatus;
    private boolean backendVerified;
    private CulrSystemPalette palette;
    private SystemPaletteTransaction.Snapshot verified;
    private boolean busy;
    private int generation;
    private int dp(int d){return Math.round(d*getResources().getDisplayMetrics().density);}
    private TextView text(String label,int size){
        TextView t=new TextView(requireContext());t.setText(label);t.setTextSize(size);t.setTextColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_surface));return t;
    }
    private MaterialButton button(LinearLayout panel,String title,Runnable action){
        MaterialButton b=new MaterialButton(requireContext());b.setText(title);b.setMinHeight(dp(48));FoundryLocalAppearance.button(b);
        b.setOnClickListener(v->action.run());panel.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;
    }
    private LinearLayout section(LinearLayout body,String title,String description){
        androidx.cardview.widget.CardView card=new androidx.cardview.widget.CardView(requireContext());card.setCardElevation(0);card.setRadius(dp(20));
        card.setCardBackgroundColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_surface_container));
        LinearLayout.LayoutParams outer=new LinearLayout.LayoutParams(-1,-2);outer.bottomMargin=dp(14);body.addView(card,outer);
        LinearLayout group=new LinearLayout(requireContext());group.setOrientation(LinearLayout.VERTICAL);group.setPadding(dp(16),dp(16),dp(16),dp(16));card.addView(group);
        TextView head=text(title,20);head.setTypeface(null,android.graphics.Typeface.BOLD);group.addView(head);group.addView(text(description,14));return group;
    }
    @Override public View onCreateView(@NonNull LayoutInflater inflater,ViewGroup container,Bundle state){
        palette=new CulrSystemPalette(requireContext());verified=null;busy=false;attemptedBackend=null;backendVerified=false;
        ScrollView scroll=new ScrollView(requireContext());scroll.setFillViewport(true);scroll.setBackgroundColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_surface));
        LinearLayout body=new LinearLayout(requireContext());body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(16),dp(16),dp(16),dp(16));scroll.addView(body);
        LinearLayout nativePanel=section(body,"CULR FORGE · System palette","Material You customization, built into Overlay Foundry. Android generates Material You colors from a seed and supported style. This experimental direct path uses Android's color preference; no overlay-policy edits. Some OEMs do not expose the AOSP path.");
        status=text("Checking system compatibility…",14);status.setPadding(0,dp(8),0,dp(8));
        nativePanel.addView(text("Observed Android tones (app resources) • refresh reads, Apply changes",12));
        swatches=new LinearLayout(requireContext());swatches.setOrientation(LinearLayout.VERTICAL);nativePanel.addView(swatches);
        seed=new EditText(requireContext());seed.setSingleLine(true);seed.setHint("System seed #RRGGBB");seed.setContentDescription("System color seed");
        seed.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);seed.setTextColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_surface));
        Integer actual=CulrSystemPalette.color(requireContext(),0,500);String fallback=actual==null?"#7148A4":CronchTonalPalette.hex(actual);
        String draft=requireContext().getSharedPreferences("culr_system_draft",0).getString("seed",fallback);seed.setText(state==null?draft:state.getString("culr_seed",draft));nativePanel.addView(seed);
        draftColor=text("Draft seed • not applied",14);draftColor.setPadding(dp(8),dp(10),dp(8),dp(10));nativePanel.addView(draftColor);
        seed.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){paintDraft();}
            public void afterTextChanged(android.text.Editable e){try{String hex=CronchTonalPalette.hex(CronchTonalPalette.parse(e.toString()));requireContext().getSharedPreferences("culr_system_draft",0).edit().putString("seed",hex).apply();}catch(Exception ignored){}}
        });
        paintDraft();
        LinearLayout choices=new LinearLayout(requireContext());nativePanel.addView(choices);
        for(String hex:new String[]{"#FF77B7","#7148A4","#4C9DFF","#42C878","#FFC04C"}){
            MaterialButton chip=new MaterialButton(requireContext());chip.setMinWidth(0);chip.setMinimumWidth(0);chip.setText(" ");chip.setContentDescription("Choose system seed "+hex);
            int rgb=CronchTonalPalette.parse(hex);chip.setBackgroundTintList(ColorStateList.valueOf(rgb));chip.setOnClickListener(v->seed.setText(hex));
            choices.addView(chip,new LinearLayout.LayoutParams(0,dp(48),1f));
        }
        int count=Build.VERSION.SDK_INT==31?1:Build.VERSION.SDK_INT<34?6:7;
        String[] options=java.util.Arrays.copyOf(STYLES,count);style=new Spinner(requireContext());style.setContentDescription("Android palette style");
        ArrayAdapter<String> adapter=new ArrayAdapter<>(requireContext(),android.R.layout.simple_spinner_item,options);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);style.setAdapter(adapter);
        int remembered=requireContext().getSharedPreferences("culr_system_draft",0).getInt("style",0);
        style.setSelection(Math.max(0,Math.min(count-1,state==null?remembered:state.getInt("culr_style",remembered))));nativePanel.addView(style);
        style.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> parent,View v,int position,long id){if(isAdded())requireContext().getSharedPreferences("culr_system_draft",0).edit().putInt("style",position).apply();}
            public void onNothingSelected(AdapterView<?> parent){}
        });
        backendStatus=text("Checking backend…",14);nativePanel.addView(backendStatus);
        inspect=button(nativePanel,"Inspect / refresh system palette",this::requestRefresh);
        nativePanel.addView(status);
        apply=button(nativePanel,"Apply Android Material You",this::confirmApply);
        restore=button(nativePanel,"Restore original system palette",this::confirmRestore);
        connect=button(nativePanel,"Connect Shizuku",()->{
            ShizukuBridge.request(requireContext());
            backendStatus.setText(ShizukuBridge.status());
        });
        button(nativePanel,"Open Android wallpaper settings",()->{
            try{startActivity(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER),"Open Android wallpaper settings"));}catch(ActivityNotFoundException e){Toast.makeText(requireContext(),"No wallpaper chooser available",Toast.LENGTH_LONG).show();}
        });
        LinearLayout localPanel=section(body,"Foundry appearance","Edit all app-local tones and surfaces, or use the signed Color Preview fixture. System and Foundry appearance have independent state.");
        localStatus=text(FoundryLocalAppearance.status(requireContext()),14);localPanel.addView(localStatus);
        button(localPanel,"Follow system Material You in Foundry",()->{
            requireContext().getSharedPreferences("cronch_local_palette",0).edit().putBoolean("use_local_appearance",false).apply();
            ((projekt.substratum.MainActivity)requireActivity()).applyModernAppearance();
        });
        button(localPanel,"Customize Foundry only",()->FoundryPaletteEditor.show(requireActivity()));
        paintColors();updateButtons();return scroll;
    }
    @Override public void onSaveInstanceState(@NonNull Bundle out){super.onSaveInstanceState(out);if(seed!=null){out.putString("culr_seed",seed.getText().toString());out.putInt("culr_style",style.getSelectedItemPosition());}}
    private void paintDraft(){
        if(seed==null||draftColor==null)return;
        try{int color=CronchTonalPalette.parse(seed.getText().toString());draftColor.setText("Draft "+CronchTonalPalette.hex(color)+" • press Apply to change");draftColor.setBackgroundColor(color);draftColor.setTextColor(CronchTonalPalette.contrastInk(color));}
        catch(Exception e){draftColor.setText("Enter a valid seed #RRGGBB");draftColor.setBackgroundColor(android.graphics.Color.TRANSPARENT);draftColor.setTextColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_surface));}
    }
    private void paintColors(){
        if(swatches==null)return;swatches.removeAllViews();
        for(int g=0;g<CulrSystemPalette.FAMILIES.length;g++){
            LinearLayout row=new LinearLayout(requireContext());row.setGravity(Gravity.CENTER_VERTICAL);swatches.addView(row,new LinearLayout.LayoutParams(-1,-2));
            TextView name=text(new String[]{"Accent 1","Accent 2","Accent 3","Neutral 1","Neutral 2"}[g],12);row.addView(name,new LinearLayout.LayoutParams(dp(70),-2));
            for(int tone:new int[]{100,300,500,700,900}){
                Integer color=CulrSystemPalette.color(requireContext(),g,tone);TextView tile=text(color==null?"?":CronchTonalPalette.hex(color).substring(1),9);
                tile.setGravity(Gravity.CENTER);tile.setContentDescription(name.getText()+" tone "+tone+(color==null?" unavailable":" "+CronchTonalPalette.hex(color)));
                if(color!=null){GradientDrawable fill=new GradientDrawable();fill.setCornerRadius(dp(6));fill.setColor(color);tile.setBackground(fill);tile.setTextColor(CronchTonalPalette.contrastInk(color));}
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(38),1f);lp.setMargins(dp(2),dp(3),dp(2),dp(3));row.addView(tile,lp);
            }
        }
    }
    @Override public void onResume(){
        super.onResume();
        if(status==null)return;
        attemptedBackend=null;verified=null;
        ModernOmsFragment.ensureRoot((projekt.substratum.MainActivity)requireActivity());
        onBackendChanged();
    }
    /** Reuse Manager's authorized identity scan instead of a second root or
     * Shizuku permission path. A transport change invalidates the preview. */
    public void onBackendChanged(){
        if(!isAdded()||status==null||backendStatus==null)return;
        boolean now=ModernOmsFragment.hasVerifiedBackend();
        String backend=OmsReadOnlyProbe.backend();
        backendStatus.setText(ModernOmsFragment.backendStatus());
        if(connect!=null){
            connect.setText(ShizukuBridge.connected()?"Shizuku connected":"Connect Shizuku");
            connect.setEnabled(!busy&&!ShizukuBridge.connected()&&!ShizukuBridge.pending());
        }
        if(!now){
            if(backendVerified){verified=null;attemptedBackend=null;}
            backendVerified=false;
            if(!busy)status.setText("Waiting for verified root or Shizuku. Inspect retries the backend check.");
            updateButtons();return;
        }
        backendVerified=true;
        if(verified!=null&&!backend.equals(verified.backend))verified=null;
        if(!busy&&!backend.equals(attemptedBackend)){
            attemptedBackend=backend;refresh();
        }
        updateButtons();
    }
    private void requestRefresh(){
        if(busy)return;
        verified=null;attemptedBackend=null;
        if(ModernOmsFragment.hasVerifiedBackend())onBackendChanged();
        else{
            status.setText("Checking root or Shizuku…");
            ModernOmsFragment.refreshBackend((projekt.substratum.MainActivity)requireActivity());
        }
    }
    private void updateButtons(){
        if(apply==null)return;
        boolean ready=backendVerified&&verified!=null&&verified.ready()&&OmsReadOnlyProbe.backend().equals(verified.backend);
        inspect.setEnabled(!busy);
        apply.setEnabled(!busy&&ready&&!palette.hasRecord());
        restore.setEnabled(!busy&&ready&&palette.hasRecord());
        if(connect!=null)connect.setEnabled(!busy&&!ShizukuBridge.connected()&&!ShizukuBridge.pending());
    }
    private void refresh(){operate("Inspecting Android palette…",()->null);}
    private void confirmApply(){
        if(busy||!backendVerified||verified==null||!verified.ready()||!OmsReadOnlyProbe.backend().equals(verified.backend))return;
        final String hex;
        try{hex=CronchTonalPalette.hex(CronchTonalPalette.parse(seed.getText().toString()));}catch(IllegalArgumentException e){seed.setError(e.getMessage());return;}
        String variant=(String)style.getSelectedItem();SystemPaletteTransaction.Snapshot expected=verified;
        new MaterialAlertDialogBuilder(requireContext()).setTitle("Apply Android system palette?")
            .setMessage("Seed "+hex+" • "+variant+"\n\nAndroid will derive a device-wide Material You palette for the current primary user. The original setting and current colors will be saved first. Foundry themes and unrelated overlays are not changed. If the OEM ignores this setting, restore it here.")
            .setNegativeButton(android.R.string.cancel,null).setPositiveButton("Apply",(d,w)->{
                requireContext().getSharedPreferences("culr_system_draft",0).edit().putString("seed",hex).apply();
                operate("Applying system seed…",()->palette.apply(expected,hex,variant));
            }).show();
    }
    private void confirmRestore(){
        if(busy||!backendVerified||verified==null||!verified.ready()||!OmsReadOnlyProbe.backend().equals(verified.backend)||!palette.hasRecord())return;
        new MaterialAlertDialogBuilder(requireContext()).setTitle("Restore original system palette?")
            .setMessage("Uses only CULR's saved color preference. If the setting changed elsewhere, restore will refuse rather than overwrite it.")
            .setNegativeButton(android.R.string.cancel,null).setPositiveButton("Restore",(d,w)->operate("Restoring original color preference…",palette::restore)).show();
    }
    private void operate(String message,java.util.function.Supplier<String> operation){
        if(busy||status==null)return;busy=true;status.setText(message);updateButtons();final int token=++generation;
        final CulrSystemPalette context=palette;
        final Handler main=new Handler(Looper.getMainLooper());
        WORK.execute(()->{
            String outcome=null;SystemPaletteTransaction.Snapshot snapshot;
            try{outcome=operation.get();snapshot=outcome==null?context.inspect():context.latest();}catch(Exception x){snapshot=new SystemPaletteTransaction.Snapshot(null,null,"unknown","Palette operation unavailable");}
            final String result=outcome;final SystemPaletteTransaction.Snapshot post=snapshot;
            main.post(()->{if(!isAdded()||status==null||token!=generation)return;busy=false;verified=post;status.setText((result==null?"":result+"\n")+context.status(post)+"\nBackend: "+post.backend+(post.palette==null?"":"\nFramework 500-tone readback: "+post.palette));paintColors();updateButtons();if(localStatus!=null)localStatus.setText(FoundryLocalAppearance.status(requireContext()));((projekt.substratum.MainActivity)requireActivity()).refreshModernChrome();onBackendChanged();});
        });
    }
    @Override public void onDestroyView(){generation++;backendStatus=null;connect=null;attemptedBackend=null;backendVerified=false;status=null;draftColor=null;localStatus=null;swatches=null;apply=null;inspect=null;restore=null;seed=null;style=null;super.onDestroyView();}
}
