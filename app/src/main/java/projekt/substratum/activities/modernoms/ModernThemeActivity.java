/* SPDX-License-Identifier: GPL-3.0-or-later. CRONCH Labs / crabcakes97. */
package projekt.substratum.activities.modernoms;
import android.os.Bundle;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import androidx.core.graphics.ColorUtils;
import androidx.core.widget.CompoundButtonCompat;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.appbar.CollapsingToolbarLayout;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.viewpager.widget.*;
import androidx.recyclerview.widget.*;
import com.google.android.material.tabs.TabLayout;
import com.gordonwong.materialsheetfab.MaterialSheetFab;
import com.gordonwong.materialsheetfab.MaterialSheetFabEventListener;
import projekt.substratum.R;
import projekt.substratum.common.Packages;
import projekt.substratum.modernoms.OmsReadOnlyProbe;
import projekt.substratum.modernoms.LegacyThemeVariants;
import projekt.substratum.util.views.FloatingActionMenu;
import java.util.*;

/** Original Substratum theme information cards, selectors and circular FAB sheet. */
public final class ModernThemeActivity extends AppCompatActivity {
    private String theme,selected;
    private final LinkedHashSet<String> selectedTargets=new LinkedHashSet<>();
    private final List<String> targets=new ArrayList<>(),extras=new ArrayList<>();
    private final Map<String,Integer> choices=new HashMap<>();
    private final List<String> eligibleTargets=new ArrayList<>();
    private final Map<String,String> targetRestrictions=new HashMap<>();
    private final Map<String,LegacyThemeVariants.Selection> legacyChoices=new HashMap<>();
    private final Map<String,List<LegacyThemeVariants.Dimension>> legacyOptions=new HashMap<>();
    private final Set<String> expandedVariants=new HashSet<>();
    private boolean protectedCatalog;
    private static final int LEGACY_AUTH_REQUEST=4107;
    private TextView publisherNotice;
    private int requestedPublisherSignature;
    private long requestedPublisherUpdate;
    private boolean publisherRequestPending;
    private String publisherStatus="Check whether the installed theme authorizes Foundry.";
    private LegacyThemeVariants.Assets legacyAssets;
    private final Map<String,Boolean> selectionEligibility=new HashMap<>();
    private LegacyThemeVariants.Dimension legacyBaseOptions;
    private String legacyBase="", legacyDiscoveryError="";
    private final Map<String,String> status=new HashMap<>();
    private final Map<String,projekt.substratum.modernoms.OmsInventory.Entry> knownConflicts=new HashMap<>();
    private MaterialSheetFab<FloatingActionMenu> actionSheet;
    private RecyclerView recycler;private FloatingActionMenu fab;private boolean loading,refreshAgain;
    private TextView selectionText,heroKicker;
    private Button selectAllButton;
    private ImageView heroImage,heroPreview;
    private CollapsingToolbarLayout collapsing;
    private Palette palette;
    private String themeName;
    private static final String[] PRESETS={"CRONCH Purple","CRONCH Blue","CRONCH Rose","CRONCH Green","CRONCH Amber"};
    private static final int[] SWATCHES={0xFFC59BFF,0xFF4C9DFF,0xFFFF77B7,0xFF42C878,0xFFFFC04C};
    private static final int[] PRESET_ART={R.drawable.foundry_palette_purple,R.drawable.foundry_palette_blue,R.drawable.foundry_palette_rose,R.drawable.foundry_palette_green,R.drawable.foundry_palette_amber};
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        theme=getIntent().getStringExtra("theme_package");String name=getIntent().getStringExtra("theme_name");
        boolean valid=false;
        if(theme!=null)for(ResolveInfo info:Packages.getThemes(this))if(theme.equals(info.activityInfo.packageName))valid=true;
        if(!valid){finish();return;}
        themeName=name!=null&&!name.trim().isEmpty()?name:Packages.getPackageName(this,theme);
        palette=new Palette(this);
        setContentView(R.layout.foundry_theme_detail);
        View root=findViewById(R.id.coordinator_layout);
        root.setBackgroundColor(palette.surface);
        // Android 15/16 edge-to-edge: neither the top title nor bottom FAB may
        // sit underneath status, navigation or display cutout insets.
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        WindowInsetsController controller=getWindow().getInsetsController();
        if(controller!=null){
            int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            controller.setSystemBarsAppearance(palette.dark?0:mask,mask);
        }
        root.setOnApplyWindowInsetsListener((v,insets)->{
            Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(safe.left,safe.top,safe.right,safe.bottom);
            return WindowInsets.CONSUMED;
        });
        root.requestApplyInsets();
        Toolbar toolbar=findViewById(R.id.toolbar);setSupportActionBar(toolbar);
        if(getSupportActionBar()!=null)getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        toolbar.setNavigationOnClickListener(v->onBackPressed());
        if(toolbar.getNavigationIcon()!=null)toolbar.getNavigationIcon().mutate().setTint(Color.WHITE);
        toolbar.setTitleTextColor(Color.WHITE);
        collapsing=findViewById(R.id.collapsing_toolbar_tabbed_layout);
        collapsing.setExpandedTitleColor(Color.WHITE);
        collapsing.setCollapsedTitleTextColor(Color.WHITE);
        collapsing.setContentScrimColor(0xff201b35);
        heroImage=findViewById(R.id.heroImage);heroPreview=findViewById(R.id.foundry_hero_preview);heroKicker=findViewById(R.id.foundry_hero_kicker);
        heroImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        com.gordonwong.materialsheetfab.DimOverlayFrameLayout dim=findViewById(R.id.overlay);androidx.cardview.widget.CardView sheet=findViewById(R.id.fab_sheet);
        sheet.setCardBackgroundColor(palette.card);
        ((TextView)findViewById(R.id.foundry_sheet_title)).setTextColor(palette.foreground);
        fab=findViewById(R.id.apply_fab);fab.useStableVisibility();
        fab.setBackgroundTintList(ColorStateList.valueOf(palette.accent));
        fab.setImageTintList(ColorStateList.valueOf(contrastOn(palette.accent)));
        ViewPager pager=findViewById(R.id.viewpager);TabLayout tabs=findViewById(R.id.tabs);
        tabs.setBackgroundColor(palette.surface);
        tabs.setTabTextColors(palette.secondary,ColorUtils.calculateContrast(palette.accent,palette.surface)>=4.5?palette.accent:palette.foreground);
        tabs.setSelectedTabIndicatorColor(ColorUtils.calculateContrast(palette.accent,palette.surface)>=3?palette.accent:palette.foreground);
        try{android.content.res.AssetManager assets=getPackageManager().getResourcesForApplication(theme).getAssets();
            String[] found=assets.list("overlays");
            try{targets.addAll(LegacyThemeVariants.catalog(found));}catch(Exception e){legacyDiscoveryError=e.getMessage();}
            for(String dir:new String[]{"fonts","audio","bootanimation","wallpapers"}){String[] files=assets.list(dir);if(files!=null&&files.length>0)extras.add(dir+" ("+files.length+")");}
        }catch(Exception ignored){}
        try{
            legacyAssets=DeviceThemeCompiler.themeAssets(this,theme);
            protectedCatalog=legacyAssets.encrypted();
            legacyBaseOptions=LegacyThemeVariants.baseOptions(legacyAssets);
            legacyBase=state==null?"":state.getString("legacy_base","");
        }catch(Exception e){legacyDiscoveryError="Legacy option catalog unavailable";}
        for(String target:targets){
            boolean fixture=ThemeCompilerActions.isFixture(theme,target);
            String restriction=fixture?"":DeviceThemeCompiler.targetLimitation(this,target);
            if(restriction.isEmpty())eligibleTargets.add(target);else targetRestrictions.put(target,restriction);
            if(!fixture&&legacyAssets!=null)try{
                if(legacyAssets.encrypted()){targetRestrictions.put(target,LegacyThemeVariants.LOCKED);eligibleTargets.remove(target);}
                else if(LegacyThemeVariants.pseudoTarget(target)){targetRestrictions.put(target,"Historical logical target • read-only");eligibleTargets.remove(target);}
                Bundle saved=state==null?null:state.getBundle("legacy_choice_"+target);
                LegacyThemeVariants.Selection choice=LegacyThemeVariants.Selection.defaults();
                if(saved!=null)for(String dimensionId:LegacyThemeVariants.DIMENSIONS)
                    choice=choice.with(dimensionId,saved.getString(dimensionId,""));
                legacyChoices.put(target,choice);
            }catch(Exception e){
                // Never construct an actionable default when catalog restoration fails.
                legacyOptions.put(target,Collections.emptyList());
                if(!targetRestrictions.containsKey(target))targetRestrictions.put(target,"Variant catalog unavailable");
                eligibleTargets.remove(target);
            }
        }
        if(state!=null){
            publisherRequestPending=state.getBoolean("publisher_request_pending");
            requestedPublisherSignature=state.getInt("publisher_signature");
            requestedPublisherUpdate=state.getLong("publisher_updated");
            publisherStatus=state.getString("publisher_status",publisherStatus);
        }
        if(state!=null){ArrayList<String> expanded=state.getStringArrayList("foundry_expanded_variants");
            if(expanded!=null)for(String target:targets)if(expanded.contains(target))expandedVariants.add(target);}
        if(!targets.isEmpty()){
            ArrayList<String> restored=state==null?null:state.getStringArrayList("foundry_targets");
            if(restored==null&&!eligibleTargets.isEmpty()){
                String initial=state==null?eligibleTargets.get(0):state.getString("foundry_target",eligibleTargets.get(0));
                selectedTargets.add(eligibleTargets.contains(initial)?initial:eligibleTargets.get(0));
            }else if(restored!=null)for(String target:eligibleTargets)if(restored.contains(target))selectedTargets.add(target);
            pruneSelection();
            selected=state==null?null:state.getString("foundry_target");
            if(!selectedTargets.contains(selected))selected=selectedTargets.isEmpty()?null:selectedTargets.iterator().next();
            Bundle variants=state==null?null:state.getBundle("foundry_variants");
            for(String target:targets)if(ThemeCompilerActions.isFixture(theme,target)){
                int preset=variants!=null?variants.getInt(target,0):
                    state==null?getIntent().getIntExtra("fixture_color_index",0):state.getInt("foundry_color",0);
                choices.put(target,clampChoice(preset));
            }
            fab.setStableActionAvailable(!eligibleTargets.isEmpty());
            if(!eligibleTargets.isEmpty())fab.show();else fab.hide();
            actionSheet=new MaterialSheetFab<>(fab,sheet,dim,palette.card,palette.accent);
            fab.setOnClickListener(v->{
                if(!selectedTargets.isEmpty())actionSheet.showSheet();
                else Toast.makeText(this,"Select at least one theme target",Toast.LENGTH_SHORT).show();
            });
            // Reuse original circular menu rows/icons. Legacy swap/exclusive operations
            // are intentionally not exposed: they would change unrelated overlays.
            findViewById(R.id.enable_swap).setVisibility(View.GONE);
            findViewById(R.id.fab_menu_divider).setVisibility(View.GONE);
            bindAction(R.id.compile_enable_selected,"Compile & apply",()->compileSelected(true));
            bindAction(R.id.compile_update_selected,"Compile & install",()->compileSelected(false));
            bindAction(R.id.enable_selected,"Enable selected",()->ThemeCompilerActions.applyBatch(this,theme,selectedSnapshot(),true,this::refreshStatus));
            bindAction(R.id.disable_selected,"Disable selected",()->ThemeCompilerActions.applyBatch(this,theme,selectedSnapshot(),false,this::refreshStatus));
            bindAction(R.id.enable_disable_selected,"Open selected app",this::openSelected);
        }else{
            fab.hide();dim.setVisibility(View.GONE);
            if(sheet.getParent() instanceof View)((View)sheet.getParent()).setVisibility(View.GONE);
        }
        updateHero();
        pager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener(){
            @Override public void onPageSelected(int n){boolean present=n==0&&!eligibleTargets.isEmpty();fab.setStableActionAvailable(present);if(present){if(actionSheet==null||!actionSheet.isSheetVisible())fab.show();}else if(actionSheet!=null){actionSheet.hideSheet();fab.hide();}}
        });
        pager.setAdapter(new PagerAdapter(){
            public int getCount(){return 2;}
            public CharSequence getPageTitle(int pos){return pos==0?"Overlays":"Theme information";}
            public boolean isViewFromObject(View v,Object obj){return v==obj;}
            @Override public Object instantiateItem(ViewGroup group,int pos){
                if(pos!=0||targets.isEmpty()){
                    View info=infoPage(pos==0);
                    group.addView(info);return info;
                }
                View page=getLayoutInflater().inflate(R.layout.foundry_target_page,group,false);
                page.setBackgroundColor(palette.surface);
                selectionText=page.findViewById(R.id.toggle_all_overlays_text);
                selectionText.setTextColor(palette.secondary);
                selectAllButton=page.findViewById(R.id.foundry_select_all);
                selectAllButton.setOnClickListener(v->toggleSelectAll());
                updateSelectionText();
                publisherNotice=page.findViewById(R.id.foundry_protected_notice);
                publisherNotice.setTextColor(palette.secondary);
                publisherNotice.setVisibility(protectedCatalog?View.VISIBLE:View.GONE);
                updatePublisherNotice();
                Button authorize=page.findViewById(R.id.foundry_authorize_theme);
                authorize.setVisibility(protectedCatalog?View.VISIBLE:View.GONE);
                authorize.setEnabled(!publisherRequestPending);
                authorize.setOnClickListener(v->requestPublisherAuthorization());
                Button original=page.findViewById(R.id.foundry_open_legacy_engine);
                original.setVisibility(protectedCatalog&&originalEngineIntent()!=null?View.VISIBLE:View.GONE);
                original.setOnClickListener(v->openOriginalEngine());
                bindGlobalBase(page.findViewById(R.id.foundry_base_options));
                recycler=page.findViewById(R.id.overlayRecyclerView);
                recycler.setLayoutManager(new LinearLayoutManager(ModernThemeActivity.this));
                androidx.swiperefreshlayout.widget.SwipeRefreshLayout refresh=page.findViewById(R.id.swipeRefreshLayout);
                recycler.setAdapter(new RecyclerView.Adapter<TargetRow>(){
                    @androidx.annotation.NonNull @Override public TargetRow onCreateViewHolder(@androidx.annotation.NonNull ViewGroup parent,int type){
                        return new TargetRow(getLayoutInflater().inflate(R.layout.foundry_target_card,parent,false));
                    }
                    @Override public int getItemCount(){return targets.size();}
                    @Override public void onBindViewHolder(@androidx.annotation.NonNull TargetRow row,int index){
                        bindTarget(row,targets.get(index));
                    }
                });
                refresh.setOnRefreshListener(()->{refreshStatus();refresh.setRefreshing(false);});
                group.addView(page);return page;
            }
            @Override public void destroyItem(ViewGroup group,int pos,Object obj){group.removeView((View)obj);}
        });tabs.setupWithViewPager(pager);
        refreshStatus();
    }
    private void bindAction(int id,String title,Runnable action){
        TextView row=findViewById(id);row.setText(title);row.setTextColor(palette.foreground);
        row.setCompoundDrawableTintList(ColorStateList.valueOf(palette.accent));
        row.setOnClickListener(v->{
            if(actionSheet==null||selectedTargets.isEmpty())return;
            actionSheet.setEventListener(new MaterialSheetFabEventListener(){
                @Override public void onSheetHidden(){super.onSheetHidden();actionSheet.setEventListener(null);action.run();}
            });
            actionSheet.hideSheet();
        });
    }
    private boolean compatibleSelection(String target){
        if(!eligibleTargets.contains(target))return false;
        if(ThemeCompilerActions.isFixture(theme,target))return true;
        String key=target+"|"+selectedLegacy(target).summary();
        Boolean known=selectionEligibility.get(key);if(known!=null)return known;
        boolean verified=legacyAssets!=null&&legacyDiscoveryError.isEmpty()&&LegacyThemeVariants.limitation(legacyAssets,target,selectedLegacy(target)).isEmpty();
        if(selectionEligibility.size()>=1024)selectionEligibility.clear();
        selectionEligibility.put(key,verified);return verified;
    }
    private void pruneSelection(){selectedTargets.removeIf(t->!compatibleSelection(t));if(!selectedTargets.contains(selected))selected=selectedTargets.isEmpty()?null:selectedTargets.iterator().next();}
    private List<String> selectedSnapshot(){
        ArrayList<String> snapshot=new ArrayList<>();
        for(String target:eligibleTargets)if(selectedTargets.contains(target)&&compatibleSelection(target))snapshot.add(target);
        return snapshot;
    }
    private LegacyThemeVariants.Selection selectedLegacy(String target){
        return legacyChoices.getOrDefault(target,LegacyThemeVariants.Selection.defaults()).with(LegacyThemeVariants.BASE,legacyBase);
    }
    private void compileSelected(boolean apply){
        LinkedHashMap<String,ThemeCompilerActions.Request> requested=new LinkedHashMap<>();
        for(String target:selectedSnapshot()){
            boolean fixture=ThemeCompilerActions.isFixture(theme,target);
            String color=fixture?ThemeCompilerActions.COLOR_VALUES[choices.getOrDefault(target,0)]:null;
            try{
                LegacyThemeVariants.Selection exact=fixture?LegacyThemeVariants.Selection.defaults():selectedLegacy(target);
                if(!fixture&&(!legacyDiscoveryError.isEmpty()||legacyAssets==null||!LegacyThemeVariants.limitation(legacyAssets,target,exact).isEmpty()))throw new IllegalStateException("Selection no longer available");
                requested.put(target,new ThemeCompilerActions.Request(color,exact));
            }catch(Exception e){
                ThemeCompilerActions.message(this,"Variant unavailable","Selection could not be verified. Reopen this theme.",null);return;
            }
        }
        ThemeCompilerActions.compileVariantBatch(this,theme,requested,apply,this::refreshStatus);
    }
    private void openSelected(){
        List<String> snapshot=selectedSnapshot();
        if(snapshot.size()==1)ThemeCompilerActions.openPreview(this,snapshot.get(0));
        else if(!snapshot.isEmpty())new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Open selected app")
            .setItems(snapshot.toArray(new String[0]),(d,n)->ThemeCompilerActions.openPreview(this,snapshot.get(n)))
            .setNegativeButton(android.R.string.cancel,null).show();
    }
    private void toggleSelectAll(){
        LinkedHashSet<String> verified=new LinkedHashSet<>();
        for(String target:eligibleTargets)if(compatibleSelection(target))verified.add(target);
        if(!verified.isEmpty()&&selectedTargets.equals(verified))selectedTargets.clear();
        else {selectedTargets.clear();selectedTargets.addAll(verified);}
        if(!selectedTargets.contains(selected))selected=selectedTargets.isEmpty()?null:selectedTargets.iterator().next();
        selectionChanged();
    }
    private void select(String target,boolean checked){
        if(!eligibleTargets.contains(target)||checked&&!compatibleSelection(target))return;
        if(checked){selectedTargets.add(target);selected=target;}
        else{
            selectedTargets.remove(target);
            if(target.equals(selected))selected=selectedTargets.isEmpty()?null:selectedTargets.iterator().next();
        }
        selectionChanged();
    }
    private void selectionChanged(){
        updateSelectionText();updateHero();
        if(recycler!=null&&recycler.getAdapter()!=null)recycler.getAdapter().notifyDataSetChanged();
    }
    private void updateSelectionText(){
        if(selectionText!=null)selectionText.setText(protectedCatalog?targets.size()+" targets":selectedTargets.size()+" of "+targets.size()+" targets selected"
            +(selectedTargets.isEmpty()?"":"  •  Tap the action circle"));
        if(selectAllButton!=null){
            boolean all=!eligibleTargets.isEmpty()&&selectedTargets.size()==eligibleTargets.size();
            selectAllButton.setVisibility(protectedCatalog?View.GONE:View.VISIBLE);
            selectAllButton.setEnabled(!eligibleTargets.isEmpty());
            selectAllButton.setText(all?"Clear all":"Select all eligible");
            selectAllButton.setContentDescription(all?"Clear all selected theme targets":"Select all theme targets");
        }
    }
    /** Refresh actual selected-target state after each apply or return, from native OMS. */
    private void refreshStatus(){
        if(protectedCatalog||targets.isEmpty()||isFinishing()||isDestroyed())return;
        if(loading){refreshAgain=true;return;}loading=true;
        new Thread(()->{
            Map<String,String> actual=new HashMap<>();
            Map<String,projekt.substratum.modernoms.OmsInventory.Entry> recognized=new HashMap<>();int user=android.os.Process.myUid()/100000;
            OmsReadOnlyProbe.Snapshot scan=OmsReadOnlyProbe.scan(android.os.Build.VERSION.SDK_INT,user,true);
            for(String target:targets){
                if(targetRestrictions.containsKey(target)){actual.put(target,targetRestrictions.get(target));continue;}
                if(!scan.caps.rootGranted||!scan.listSucceeded){actual.put(target,"Native inventory unavailable");continue;}
                try{
                    String id=DeviceThemeCompiler.packageFor(theme,target);projekt.substratum.modernoms.OmsInventory.Entry mine=null;boolean older=false;
                    for(projekt.substratum.modernoms.OmsInventory.Entry row:scan.inventory){
                        if(!row.target.equals(target))continue;
                        if(row.packageName.equals(id)&&row.fabricatedName==null)mine=row;
                        if(row.state==projekt.substratum.modernoms.OmsInventory.State.ENABLED&&(row.packageName.startsWith("org.cronch.generated.o")||row.packageName.startsWith("org.cronch.foundry.o")||row.packageName.equals(FixtureActions.OVERLAY)))older=true;
                        if(row.state==projekt.substratum.modernoms.OmsInventory.State.ENABLED&&(LegacyFixtureMigration.isKnownPrior(row)||LegacyFixtureMigration.canDisablePinnedFixture(this,row)))recognized.put(target,row);
                    }
                    if(older)actual.put(target,recognized.containsKey(target)?"Older test overlay enabled • tap for safe migration":"Older test overlay enabled • disable in its original app");
                    else if(mine==null)actual.put(target,"Not installed • compile & apply");
                    else if(!DeviceThemeCompiler.verifiedInstalled(this,id,target))actual.put(target,"Installed but ownership not verified");
                    else actual.put(target,"Foundry overlay "+mine.state);
                }catch(Exception e){actual.put(target,"Native status unavailable: "+e.getMessage());}
            }
            runOnUiThread(()->{loading=false;if(isFinishing()||isDestroyed())return;status.clear();status.putAll(actual);knownConflicts.clear();knownConflicts.putAll(recognized);if(recycler!=null)recycler.getAdapter().notifyDataSetChanged();if(refreshAgain){refreshAgain=false;refreshStatus();}});
        },"Foundry theme native status").start();
    }
    @Override protected void onResume(){super.onResume();if(theme!=null)refreshStatus();}
    @Override protected void onSaveInstanceState(Bundle state){
        state.putString("foundry_target",selected);
        state.putStringArrayList("foundry_targets",new ArrayList<>(selectedTargets));
        Bundle variants=new Bundle();
        for(Map.Entry<String,Integer> choice:choices.entrySet())variants.putInt(choice.getKey(),choice.getValue());
        state.putBundle("foundry_variants",variants);
        state.putString("legacy_base",legacyBase);
        state.putBoolean("publisher_request_pending",publisherRequestPending);
        state.putInt("publisher_signature",requestedPublisherSignature);
        state.putLong("publisher_updated",requestedPublisherUpdate);
        state.putString("publisher_status",publisherStatus);
        state.putStringArrayList("foundry_expanded_variants",new ArrayList<>(expandedVariants));
        for(Map.Entry<String,LegacyThemeVariants.Selection> entry:legacyChoices.entrySet()){
            Bundle choice=new Bundle();
            for(Map.Entry<String,String> item:entry.getValue().snapshot().entrySet())choice.putString(item.getKey(),item.getValue());
            state.putBundle("legacy_choice_"+entry.getKey(),choice);
        }
        super.onSaveInstanceState(state);
    }
    @Override public void onBackPressed(){if(actionSheet!=null&&actionSheet.isSheetVisible()){actionSheet.hideSheet();return;}super.onBackPressed();}
    private static int clampChoice(int n){return Math.max(0,Math.min(SWATCHES.length-1,n));}
    private int px(float dp){return Math.round(dp*getResources().getDisplayMetrics().density);}
    private static int contrastOn(int bg){
        return ColorUtils.calculateContrast(Color.BLACK,bg)>=ColorUtils.calculateContrast(Color.WHITE,bg)?Color.BLACK:Color.WHITE;
    }
    private void updateHero(){
        if(heroImage==null||collapsing==null)return;
        boolean fixture=selected!=null&&ThemeCompilerActions.isFixture(theme,selected);
        int n=clampChoice(choices.getOrDefault(selected,0));
        int accent=fixture?SWATCHES[n]:palette.accent;
        String display=fixture?PRESETS[n]:themeName;
        collapsing.setTitle(display);
        if(getSupportActionBar()!=null)getSupportActionBar().setTitle(display);
        heroKicker.setText(fixture?"CRONCH LABS • PREVIEW THEME":"THEME • OVERLAY FOUNDRY");
        HeroArtwork art=new HeroArtwork(accent);
        heroPreview.setVisibility(fixture?View.VISIBLE:View.GONE);
        if(fixture)heroPreview.setImageResource(PRESET_ART[n]);
        Drawable packaged=fixture?null:Packages.getPackageHeroImage(this,theme,false);
        if(packaged!=null&&!(packaged instanceof ColorDrawable&&((ColorDrawable)packaged).getColor()==Color.TRANSPARENT)){
            GradientDrawable shade=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x80201930,0xc8201930});
            heroImage.setImageDrawable(new LayerDrawable(new Drawable[]{art,packaged,shade}));
        }else heroImage.setImageDrawable(art);
    }
    private GradientDrawable rounded(int color,int stroke,int widthDp,int radiusDp){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(px(radiusDp));
        if(widthDp>0)d.setStroke(px(widthDp),stroke);return d;
    }
    private View infoPage(boolean noTargets){
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(palette.surface);
        LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(16),px(16),px(16),px(28));
        scroll.addView(col,new ScrollView.LayoutParams(-1,-2));
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(px(18),px(18),px(18),px(18));card.setBackground(rounded(palette.card,palette.outline,1,22));
        col.addView(card,new LinearLayout.LayoutParams(-1,-2));
        TextView heading=new TextView(this);heading.setTextSize(19);heading.setTypeface(null,Typeface.BOLD);heading.setTextColor(palette.foreground);
        heading.setText(noTargets?"No overlay targets found":themeName);card.addView(heading);
        TextView body=new TextView(this);body.setTextColor(palette.secondary);body.setTextSize(14);
        StringBuilder text=new StringBuilder(noTargets?"This installed theme contains no detected overlay assets.":("Installed theme: "+theme+"\n\n"+targets.size()+" target(s) found. Compatibility depends on the target resources and Android's native policy."));
        if(!noTargets){
            if(FixtureActions.THEME.equals(theme))text.append("\n\nCRONCH Labs controlled preview theme. Choose a color and compile it for the Color Preview app only.");
            if(extras.isEmpty())text.append("\n\nNo extra theme assets found.");
            else for(String entry:extras)text.append("\n\n").append(entry).append(" • assets detected");
        }
        if(protectedCatalog)text.append("\n\nProtected theme. Check theme authorization directly from the installed publisher using Foundry's real identity. The original Substratum engine remains an option if installed. This check does not install an overlay.");
        if(!legacyDiscoveryError.isEmpty())text.append("\n\n").append(legacyDiscoveryError);
        body.setText(text);body.setPadding(0,px(10),0,0);card.addView(body);return scroll;
    }
    private void bindTarget(TargetRow row,String target){
        row.boundTarget=target;
        boolean fixture=ThemeCompilerActions.isFixture(theme,target);
        boolean active=selectedTargets.contains(target);
        row.name.setText(fixture?"CRONCH Color Preview":target);row.desc.setText(target);
        if(!fixture)try{
            android.content.pm.ApplicationInfo info=getPackageManager().getApplicationInfo(target,0);
            row.name.setText(getPackageManager().getApplicationLabel(info));row.icon.setImageDrawable(getPackageManager().getApplicationIcon(info));
        }catch(Exception e){row.desc.setText("Target unavailable: "+target);row.icon.setImageResource(R.drawable.default_overlay_icon);}
        else row.icon.setImageResource(R.mipmap.foundry_launcher);
        row.name.setTextColor(palette.foreground);row.desc.setTextColor(palette.secondary);
        row.card.setCardBackgroundColor(palette.card);
        row.card.setStrokeColor(active?palette.accent:palette.outline);row.card.setStrokeWidth(px(active?2:1));
        row.card.setRippleColor(ColorStateList.valueOf(ColorUtils.setAlphaComponent(palette.accent,26)));
        String value=status.getOrDefault(target,"Checking native overlay state…");
        row.state.setText(value);
        row.state.setVisibility(protectedCatalog?View.GONE:View.VISIBLE);
        projekt.substratum.modernoms.OmsInventory.Entry previous=knownConflicts.get(target);
        row.state.setOnClickListener(previous==null?null:v->{
            if(LegacyFixtureMigration.isKnownPrior(previous))LegacyFixtureMigration.showPriorHelp(this,previous);
            else if(LegacyFixtureMigration.canDisablePinnedFixture(this,previous))LegacyFixtureMigration.disablePinnedFixture(this,previous,this::refreshStatus);
        });
        row.state.setClickable(previous!=null);row.state.setFocusable(previous!=null);
        boolean warning=value.contains("Older test")||value.contains("not verified")||value.contains("unavailable");
        boolean enabled=value.equals("Foundry overlay ENABLED");
        int badgeBg=warning?(palette.dark?0xff4a3218:0xfffce6c4):enabled?(palette.dark?0xff244a32:0xffd7f3df):palette.badge;
        int badgeFg=warning?(palette.dark?0xffffe1ad:0xff674000):enabled?(palette.dark?0xffbbf6cc:0xff155631):palette.foreground;
        row.state.setTextColor(badgeFg);row.state.setBackground(rounded(badgeBg,0,0,18));
        row.checkbox.setOnCheckedChangeListener(null);row.checkbox.setChecked(active);
        CompoundButtonCompat.setButtonTintList(row.checkbox,ColorStateList.valueOf(active?palette.accent:palette.secondary));
        row.checkbox.setContentDescription("Select "+row.name.getText());
        row.checkbox.setVisibility(protectedCatalog?View.GONE:View.VISIBLE);
        row.checkbox.setEnabled(compatibleSelection(target));
        row.checkbox.setOnCheckedChangeListener((button,isChecked)->select(target,isChecked));
        row.itemView.setClickable(true);
        row.itemView.setOnClickListener(v->{if(protectedCatalog){toggleVariantDetails(row,target);}else select(target,!selectedTargets.contains(target));});
        row.variantControls.setVisibility(fixture?View.VISIBLE:View.GONE);
        row.legacyControls.removeAllViews();
        row.legacyControls.setVisibility(fixture?View.GONE:View.VISIBLE);
        if(!fixture){row.color.setOnItemSelectedListener(null);bindLegacyControls(row,target);return;}
        row.variantTitle.setTextColor(palette.foreground);
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,ThemeCompilerActions.COLOR_NAMES){
            @androidx.annotation.NonNull @Override public View getView(int pos,View old,@androidx.annotation.NonNull ViewGroup parent){
                View v=super.getView(pos,old,parent);if(v instanceof TextView){((TextView)v).setTextColor(palette.foreground);v.setPadding(px(12),0,px(12),0);}
                return v;
            }
            @Override public View getDropDownView(int pos,View old,ViewGroup parent){
                View v=super.getDropDownView(pos,old,parent);if(v instanceof TextView)((TextView)v).setTextColor(palette.foreground);
                v.setBackgroundColor(palette.card);return v;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        row.color.setOnItemSelectedListener(null);row.color.setAdapter(adapter);
        row.color.setBackgroundTintList(ColorStateList.valueOf(palette.secondary));
        row.color.setPopupBackgroundDrawable(rounded(palette.card,palette.outline,1,14));
        int color=clampChoice(choices.getOrDefault(target,0));
        row.color.setSelection(color,false);renderSwatches(row,target,color);
        row.color.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            @Override public void onItemSelected(AdapterView<?> parent,View v,int pos,long id){
                if(!target.equals(row.boundTarget))return;
                choices.put(target,clampChoice(pos));renderSwatches(row,target,pos);
                if(target.equals(selected))updateHero();
            }
            @Override public void onNothingSelected(AdapterView<?> parent){}
        });
    }
    private void bindGlobalBase(LinearLayout holder){
        holder.removeAllViews();
        if(legacyBaseOptions==null||legacyBaseOptions.options.size()<=1){holder.setVisibility(View.GONE);return;}
        holder.setVisibility(View.VISIBLE);
        addLegacyOption(holder,legacyBaseOptions,legacyBase,id->{
            legacyBase=id;pruneSelection();updateSelectionText();updateHero();
            if(recycler!=null&&recycler.getAdapter()!=null)recycler.getAdapter().notifyDataSetChanged();
        });
    }
    private void addLegacyOption(LinearLayout holder,LegacyThemeVariants.Dimension dimension,String current,
                                 java.util.function.Consumer<String> changed){
        LinearLayout line=new LinearLayout(this);line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView label=new TextView(this);label.setText(dimension.label);label.setTextSize(13);
        label.setTextColor(palette.secondary);
        line.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        com.google.android.material.button.MaterialButton select=new com.google.android.material.button.MaterialButton(this);
        select.setMinHeight(px(48));select.setAllCaps(false);select.setTextSize(13);
        select.setTextColor(palette.foreground);select.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
        String chosen=dimension.has(current)?dimension.options.get(0).label:"Unavailable choice";
        for(LegacyThemeVariants.Option option:dimension.options)if(option.id.equals(current))chosen=displayOption(option);
        select.setText(chosen+"  ▾");select.setMaxLines(2);select.setContentDescription(dimension.label+": "+chosen);
        line.addView(select,new LinearLayout.LayoutParams(0,-2,1.35f));
        holder.addView(line,new LinearLayout.LayoutParams(-1,-2));
        select.setOnClickListener(v->{
            String[] names=new String[dimension.options.size()];int checked=-1;
            for(int i=0;i<names.length;i++){
                LegacyThemeVariants.Option option=dimension.options.get(i);
                names[i]=displayOption(option);if(option.id.equals(current))checked=i;
            }
            new androidx.appcompat.app.AlertDialog.Builder(this).setTitle(dimension.label)
                .setSingleChoiceItems(names,checked,(d,n)->{
                    d.dismiss();changed.accept(dimension.options.get(n).id);
                    // Global row is stable; update label after the base selection.
                    if(LegacyThemeVariants.BASE.equals(dimension.id))bindGlobalBase(holder);
                }).setNegativeButton(android.R.string.cancel,null).show();
        });
    }
    private void updatePublisherNotice(){
        if(publisherNotice!=null)publisherNotice.setText(publisherStatus);
        View button=findViewById(R.id.foundry_authorize_theme);
        if(button!=null)button.setEnabled(!publisherRequestPending);
    }
    @SuppressWarnings("deprecation")
    private android.content.pm.PackageInfo packageIdentity(String pkg)throws android.content.pm.PackageManager.NameNotFoundException{
        // The official theme template reports its real package signature hash in the Activity result.
        return getPackageManager().getPackageInfo(pkg,android.content.pm.PackageManager.GET_SIGNATURES);
    }
    @SuppressWarnings("deprecation")
    private static int firstSignatureHash(android.content.pm.PackageInfo info){
        if(info.signatures==null||info.signatures.length!=1||info.signatures[0]==null)
            throw new IllegalArgumentException("Unrecognized signing identity");
        return info.signatures[0].hashCode();
    }
    private void requestPublisherAuthorization(){
        if(!protectedCatalog||publisherRequestPending)return;
        try{
            android.content.Intent request=new android.content.Intent(projekt.substratum.common.References.SUBSTRATUM_THEME)
                    .setPackage(theme).addCategory(android.content.Intent.CATEGORY_DEFAULT);
            // Resolve only the selected installed theme's exported, declared activity.
            android.content.pm.ResolveInfo handler=getPackageManager().resolveActivity(request,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if(handler==null||handler.activityInfo==null||!handler.activityInfo.exported||!theme.equals(handler.activityInfo.packageName))
                throw new IllegalArgumentException("Theme has no available launcher");
            request.setComponent(new android.content.ComponentName(theme,handler.activityInfo.name));
            android.content.pm.PackageInfo publisher=packageIdentity(theme);
            requestedPublisherSignature=firstSignatureHash(publisher);
            requestedPublisherUpdate=publisher.lastUpdateTime;
            // Honest fork identity. No impersonation, key requests, certificate claims or broadcasts.
            request.putExtra(projekt.substratum.common.Internal.THEME_CALLER,getPackageName());
            request.putExtra(projekt.substratum.common.Internal.THEME_HASHPASSTHROUGH,firstSignatureHash(packageIdentity(getPackageName())));
            request.putExtra(projekt.substratum.common.Internal.THEME_CERTIFIED,false);
            publisherRequestPending=true;publisherStatus="Waiting for the installed theme to respond…";updatePublisherNotice();
            startActivityForResult(request,LEGACY_AUTH_REQUEST);
        }catch(Exception e){
            publisherRequestPending=false;publisherStatus="Theme launcher unavailable for Foundry.";updatePublisherNotice();
        }
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,android.content.Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode!=LEGACY_AUTH_REQUEST||!publisherRequestPending)return;
        publisherRequestPending=false;
        boolean accepted=false;
        try{
            android.content.pm.PackageInfo current=packageIdentity(theme);
            accepted=data!=null&&requestedPublisherSignature!=0&&resultCode==requestedPublisherSignature
                &&firstSignatureHash(current)==requestedPublisherSignature&&current.lastUpdateTime==requestedPublisherUpdate
                &&theme.equals(data.getStringExtra(projekt.substratum.common.Internal.THEME_PID))
                &&data.hasExtra(projekt.substratum.common.Internal.THEME_PIRACY_CHECK)
                &&!data.getBooleanExtra(projekt.substratum.common.Internal.THEME_PIRACY_CHECK,true);
        }catch(Exception ignored){accepted=false;}
        // Never read, log, store or forward encryption secrets. The authorization evidence is
        // distinct from resource compilation and does not grant new resource access itself.
        publisherStatus=accepted?"Theme accepted Foundry. Encrypted resource compilation is not yet supported."
                :"Theme did not return a verified authorization. Use its supported original engine if available.";
        requestedPublisherSignature=0;requestedPublisherUpdate=0;updatePublisherNotice();
    }
    private android.content.Intent originalEngineIntent(){
        for(String pkg:new String[]{"projekt.substratum","projekt.substratum.lite"}){
            android.content.Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
            if(launch!=null&&launch.getComponent()!=null&&pkg.equals(launch.getComponent().getPackageName()))return launch;
        }
        return null;
    }
    private void openOriginalEngine(){
        android.content.Intent launch=originalEngineIntent();
        if(launch!=null)try{startActivity(launch);return;}catch(Exception ignored){}
        Toast.makeText(this,"Original Substratum is not available",Toast.LENGTH_SHORT).show();
    }
    private String displayOption(LegacyThemeVariants.Option option){
        // A protected theme is explained once at the top, never on every variant.
        return protectedCatalog?option.label:option.toString();
    }
    private void toggleVariantDetails(TargetRow row,String target){
        if(!target.equals(row.boundTarget))return;
        if(!expandedVariants.add(target))expandedVariants.remove(target);
        row.legacyControls.removeAllViews();
        bindLegacyControls(row,target);
    }
    private void bindLegacyControls(TargetRow row,String target){
        if(!legacyOptions.containsKey(target)&&legacyAssets!=null)try{
            legacyOptions.put(target,LegacyThemeVariants.targetOptions(legacyAssets,target));
        }catch(Exception e){legacyOptions.put(target,Collections.emptyList());}
        List<LegacyThemeVariants.Dimension> dims=legacyOptions.getOrDefault(target,Collections.emptyList());
        LegacyThemeVariants.Selection choice=legacyChoices.getOrDefault(target,LegacyThemeVariants.Selection.defaults());
        if(!dims.isEmpty()){
            boolean expanded=expandedVariants.contains(target);
            TextView details=new TextView(this);details.setText((expanded?"▾  ":"▸  ")+"Variants ("+dims.size()+")");
            details.setTextColor(palette.foreground);details.setTypeface(null,Typeface.BOLD);
            details.setGravity(Gravity.CENTER_VERTICAL);details.setMinHeight(px(48));
            details.setClickable(true);details.setFocusable(true);
            details.setContentDescription((expanded?"Collapse ":"Expand ")+"variants for "+row.name.getText());
            details.setOnClickListener(v->toggleVariantDetails(row,target));
            row.legacyControls.addView(details,new LinearLayout.LayoutParams(-1,-2));
            if(!expanded)return;
        }
        if(protectedCatalog&&dims.isEmpty()){row.legacyControls.setVisibility(View.GONE);row.itemView.setOnClickListener(null);row.itemView.setClickable(false);return;}
        for(LegacyThemeVariants.Dimension dim:dims)addLegacyOption(row.legacyControls,dim,choice.get(dim.id),id->{
            legacyChoices.put(target,legacyChoices.getOrDefault(target,LegacyThemeVariants.Selection.defaults()).with(dim.id,id));pruneSelection();updateSelectionText();updateHero();
            if(recycler!=null&&recycler.getAdapter()!=null)recycler.getAdapter().notifyDataSetChanged();
        });
        if(protectedCatalog)return;
        String reason=targetRestrictions.get(target);
        if(reason==null)try{
            reason=legacyAssets==null?"Variant catalog unavailable":LegacyThemeVariants.limitation(legacyAssets,target,selectedLegacy(target));
        }catch(Exception e){reason="Invalid selected variant";}
        if(reason!=null&&!reason.isEmpty()){
            TextView warning=new TextView(this);warning.setText("Cannot compile selection: "+reason);
            warning.setTextColor(palette.secondary);warning.setTextSize(13);row.legacyControls.addView(warning);
        }else if(!dims.isEmpty()){
            TextView note=new TextView(this);note.setText("Public scalar compiler; target policy checked before install.");
            note.setTextColor(palette.secondary);note.setTextSize(12);row.legacyControls.addView(note);
        }
    }
    private void renderSwatches(TargetRow row,String target,int active){
        row.swatches.removeAllViews();
        String[] labels={"P","B","R","G","A"};
        for(int i=0;i<SWATCHES.length;i++){
            int selection=i;
            TextView button=new TextView(this);button.setGravity(Gravity.CENTER);button.setText(labels[i]);
            button.setTextColor(contrastOn(SWATCHES[i]));button.setTextSize(16);button.setTypeface(null,Typeface.BOLD);
            button.setContentDescription(ThemeCompilerActions.COLOR_NAMES[i]+(i==active?", selected":""));
            button.setSelected(i==active);button.setFocusable(true);button.setClickable(true);
            button.setBackground(rounded(SWATCHES[i],i==active?palette.foreground:palette.outline,i==active?3:1,16));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(px(48),px(48));lp.setMarginEnd(px(7));row.swatches.addView(button,lp);
            button.setOnClickListener(v->{
                if(!target.equals(row.boundTarget))return;
                choices.put(target,selection);select(target,true);
                row.color.setSelection(selection);
                renderSwatches(row,target,selection);updateHero();
            });
        }
    }
    /** Platform-owned Material You colors are read only; no global palette state is changed. */
    private static final class Palette{
        final boolean dark;final int surface,card,foreground,secondary,accent,outline,badge;
        Palette(android.content.Context c){
            dark=FoundryLocalAppearance.dark(c);
            if(FoundryLocalAppearance.requested(c)){
                surface=FoundryLocalAppearance.color(c,R.color.foundry_surface);
                card=FoundryLocalAppearance.color(c,R.color.foundry_surface_container);
                foreground=FoundryLocalAppearance.color(c,R.color.foundry_on_surface);
                secondary=FoundryLocalAppearance.color(c,R.color.foundry_on_variant);
                accent=FoundryLocalAppearance.color(c,R.color.foundry_primary);
                outline=FoundryLocalAppearance.color(c,R.color.foundry_outline);
                badge=FoundryLocalAppearance.color(c,R.color.foundry_primary_container);
                return;
            }
            surface=dynamic(c,dark?android.R.color.system_neutral1_900:android.R.color.system_neutral1_10,dark?0xff1b1920:0xfffaf7fd);
            card=dynamic(c,dark?android.R.color.system_neutral1_800:android.R.color.system_neutral2_100,dark?0xff2a2831:0xfff2ebf9);
            foreground=dynamic(c,dark?android.R.color.system_neutral1_50:android.R.color.system_neutral1_900,dark?0xfff5eefb:0xff211c28);
            secondary=dynamic(c,dark?android.R.color.system_neutral2_200:android.R.color.system_neutral2_700,dark?0xffd4cddc:0xff51485d);
            accent=dynamic(c,dark?android.R.color.system_accent1_200:android.R.color.system_accent1_700,dark?0xffc59bff:0xff67469d);
            outline=dynamic(c,dark?android.R.color.system_neutral2_600:android.R.color.system_neutral2_300,dark?0xff645c70:0xffcec3d8);
            badge=dynamic(c,dark?android.R.color.system_neutral2_700:android.R.color.system_neutral2_200,dark?0xff413a4a:0xffe7dff0);
        }
        private static int dynamic(android.content.Context c,int id,int fallback){try{return c.getColor(id);}catch(Exception ignored){return fallback;}}
    }
    /** Original artwork: layered colorful plates in a compact, always dark hero for readable titles. */
    private static final class HeroArtwork extends Drawable{
        private final int color;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        HeroArtwork(int color){this.color=color;}
        @Override public int getIntrinsicWidth(){return 1000;}
        @Override public int getIntrinsicHeight(){return 430;}
        @Override public void draw(@androidx.annotation.NonNull Canvas canvas){
            Rect b=getBounds();if(b.width()<=0||b.height()<=0)return;
            float l=b.left,t=b.top,w=b.width(),h=b.height();
            int dark=0xff20192e,blend=ColorUtils.blendARGB(dark,color,.32f);
            paint.setShader(new LinearGradient(l,t,l+w,t+h,new int[]{dark,blend,0xff28213b},null,Shader.TileMode.CLAMP));
            canvas.drawRect(b,paint);paint.setShader(null);
            float cx=l+w*.83f,cy=t+h*.51f;
            canvas.save();canvas.rotate(-22,cx,cy);
            float sw=Math.min(w*.28f,h*.86f),sh=h*.34f,rad=h*.055f;
            for(int i=2;i>=0;i--){
                float off=i*h*.13f;
                paint.setColor(ColorUtils.blendARGB(color,dark,.15f+i*.18f));
                RectF plate=new RectF(cx-sw/2+off,cy-sh/2+off,cx+sw/2+off,cy+sh/2+off);
                canvas.drawRoundRect(plate,rad,rad,paint);
                paint.setColor(ColorUtils.setAlphaComponent(Color.WHITE,85));paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,h*.008f));
                canvas.drawRoundRect(plate,rad,rad,paint);paint.setStyle(Paint.Style.FILL);
            }
            canvas.restore();
            paint.setColor(ColorUtils.setAlphaComponent(color,180));canvas.drawCircle(l+w*.66f,t+h*.2f,h*.024f,paint);
            paint.setColor(ColorUtils.setAlphaComponent(Color.WHITE,75));canvas.drawCircle(l+w*.93f,t+h*.17f,h*.016f,paint);
        }
        @Override public void setAlpha(int alpha){paint.setAlpha(alpha);}
        @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);}
        @Override public int getOpacity(){return PixelFormat.OPAQUE;}
    }
    private static final class TargetRow extends RecyclerView.ViewHolder{
        final MaterialCardView card;
        final TextView name,desc,state,variantTitle;final ImageView icon;final CheckBox checkbox;final Spinner color;
        final View variantControls;final LinearLayout swatches,legacyControls;String boundTarget;
        TargetRow(View v){super(v);
            card=(MaterialCardView)v;
            name=v.findViewById(R.id.overlayTargetPackageName);desc=v.findViewById(R.id.overlayTargetPackage);state=v.findViewById(R.id.overlay_state);icon=v.findViewById(R.id.app_icon);
            checkbox=v.findViewById(R.id.checkBox);color=v.findViewById(R.id.optionsSpinner);
            variantControls=v.findViewById(R.id.foundry_variant_controls);variantTitle=v.findViewById(R.id.foundry_variant_title);
            swatches=v.findViewById(R.id.foundry_swatch_row);legacyControls=v.findViewById(R.id.foundry_legacy_controls);
        }
    }
}
