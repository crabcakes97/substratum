/* SPDX-License-Identifier: GPL-3.0-or-later. CRONCH Labs / crabcakes97. */
package projekt.substratum.activities.modernoms;
import android.os.Bundle;
import android.content.pm.ResolveInfo;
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
import projekt.substratum.util.views.FloatingActionMenu;
import java.util.*;

/** Original Substratum theme information cards, selectors and circular FAB sheet. */
public final class ModernThemeActivity extends AppCompatActivity {
    private String theme,selected;
    private final List<String> targets=new ArrayList<>(),extras=new ArrayList<>();
    private final Map<String,Integer> choices=new HashMap<>();
    private final Map<String,String> status=new HashMap<>();
    private MaterialSheetFab<FloatingActionMenu> actionSheet;
    private RecyclerView recycler;private FloatingActionMenu fab;private boolean loading,refreshAgain;
    private TextView selectionText;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        theme=getIntent().getStringExtra("theme_package");String name=getIntent().getStringExtra("theme_name");
        boolean valid=false;
        if(theme!=null)for(ResolveInfo info:Packages.getThemes(this))if(theme.equals(info.activityInfo.packageName))valid=true;
        if(!valid){finish();return;}
        setContentView(R.layout.information_activity);
        Toolbar toolbar=findViewById(R.id.toolbar);toolbar.setTitle(name);setSupportActionBar(toolbar);
        if(getSupportActionBar()!=null)getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        toolbar.setNavigationOnClickListener(v->onBackPressed());
        if(getSupportActionBar()!=null)getSupportActionBar().setTitle(name);
        ((com.google.android.material.appbar.CollapsingToolbarLayout)findViewById(R.id.collapsing_toolbar_tabbed_layout)).setTitle(name);
        ((ImageView)findViewById(R.id.heroImage)).setImageDrawable(Packages.getPackageHeroImage(this,theme,false));
        com.gordonwong.materialsheetfab.DimOverlayFrameLayout dim=findViewById(R.id.overlay);androidx.cardview.widget.CardView sheet=findViewById(R.id.fab_sheet);
        fab=findViewById(R.id.apply_fab);
        ViewPager pager=findViewById(R.id.viewpager);TabLayout tabs=findViewById(R.id.tabs);
        try{android.content.res.AssetManager assets=getPackageManager().getResourcesForApplication(theme).getAssets();
            String[] found=assets.list("overlays");
            if(found!=null)for(String x:found)if(x.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+"))targets.add(x);
            for(String dir:new String[]{"fonts","audio","bootanimation","wallpapers"}){String[] files=assets.list(dir);if(files!=null&&files.length>0)extras.add(dir+" ("+files.length+")");}
        }catch(Exception ignored){}
        if(!targets.isEmpty()){
            selected=state==null?targets.get(0):state.getString("foundry_target",targets.get(0));
            if(!targets.contains(selected))selected=targets.get(0);
            fab.show();
            actionSheet=new MaterialSheetFab<>(fab,sheet,dim,getColor(R.color.fab_menu_background_card),getColor(R.color.fab_background_color));
            fab.setOnClickListener(v->{if(selected!=null)actionSheet.showSheet();});
            // Reuse original circular menu rows/icons. Legacy swap/exclusive operations
            // are intentionally not exposed: they would change unrelated overlays.
            findViewById(R.id.enable_swap).setVisibility(View.GONE);
            findViewById(R.id.fab_menu_divider).setVisibility(View.GONE);
            bindAction(R.id.compile_enable_selected,"Compile & apply",()->compileSelected(true));
            bindAction(R.id.compile_update_selected,"Compile & install",()->compileSelected(false));
            bindAction(R.id.enable_selected,"Enable selected",()->ThemeCompilerActions.applyFor(this,theme,selected,true,this::refreshStatus));
            bindAction(R.id.disable_selected,"Disable selected",()->ThemeCompilerActions.applyFor(this,theme,selected,false,this::refreshStatus));
            bindAction(R.id.enable_disable_selected,"Open selected app",()->ThemeCompilerActions.openPreview(this,selected));
        }else{
            fab.hide();dim.setVisibility(View.GONE);
            if(sheet.getParent() instanceof View)((View)sheet.getParent()).setVisibility(View.GONE);
        }
        pager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener(){
            @Override public void onPageSelected(int n){if(n==0&&!targets.isEmpty())fab.show();else if(actionSheet!=null){actionSheet.hideSheet();fab.hide();}}
        });
        pager.setAdapter(new PagerAdapter(){
            public int getCount(){return 2;}
            public CharSequence getPageTitle(int pos){return pos==0?"Overlays":"Theme information";}
            public boolean isViewFromObject(View v,Object obj){return v==obj;}
            @Override public Object instantiateItem(ViewGroup group,int pos){
                if(pos!=0||targets.isEmpty()){
                    ListView list=new ListView(ModernThemeActivity.this);List<String> rows=pos==0?targets:extras;
                    if(rows.isEmpty())rows=Collections.singletonList(pos==0?"No overlay assets found":"No extra assets found");
                    list.setAdapter(new ArrayAdapter<>(ModernThemeActivity.this,android.R.layout.simple_list_item_1,rows));
                    group.addView(list);return list;
                }
                View page=getLayoutInflater().inflate(R.layout.tab_overlays,group,false);
                page.findViewById(R.id.header_loading_bar).setVisibility(View.GONE);
                page.findViewById(R.id.type3_spinner).setVisibility(View.GONE);
                page.findViewById(R.id.toggle_all_overlays).setVisibility(View.GONE);
                selectionText=page.findViewById(R.id.toggle_all_overlays_text);updateSelectionText();
                recycler=page.findViewById(R.id.overlayRecyclerView);
                recycler.setLayoutManager(new LinearLayoutManager(ModernThemeActivity.this));
                androidx.swiperefreshlayout.widget.SwipeRefreshLayout refresh=page.findViewById(R.id.swipeRefreshLayout);
                recycler.setAdapter(new RecyclerView.Adapter<TargetRow>(){
                    @androidx.annotation.NonNull @Override public TargetRow onCreateViewHolder(@androidx.annotation.NonNull ViewGroup parent,int type){
                        return new TargetRow(getLayoutInflater().inflate(R.layout.tab_overlays_item,parent,false));
                    }
                    @Override public int getItemCount(){return targets.size();}
                    @Override public void onBindViewHolder(@androidx.annotation.NonNull TargetRow row,int index){
                        String target=targets.get(index);row.name.setText(target);row.desc.setText(target);
                        try{android.content.pm.ApplicationInfo info=getPackageManager().getApplicationInfo(target,0);
                            row.name.setText(getPackageManager().getApplicationLabel(info));row.icon.setImageDrawable(getPackageManager().getApplicationIcon(info));}
                        catch(Exception e){row.desc.setText("Target unavailable: "+target);}
                        row.state.setText(status.getOrDefault(target,"Checking native overlay state…"));
                        row.checkbox.setOnCheckedChangeListener(null);row.checkbox.setChecked(target.equals(selected));
                        row.checkbox.setOnCheckedChangeListener((button,isChecked)->{if(isChecked)select(target);else if(target.equals(selected)){row.checkbox.setChecked(true);}});
                        row.itemView.setOnClickListener(v->select(target));
                        if(ThemeCompilerActions.isFixture(theme,target)){
                            row.color.setVisibility(View.VISIBLE);
                            ArrayAdapter<String> adapter=new ArrayAdapter<>(ModernThemeActivity.this,android.R.layout.simple_spinner_item,ThemeCompilerActions.COLOR_NAMES);
                            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                            row.color.setOnItemSelectedListener(null);row.color.setAdapter(adapter);
                            row.color.setSelection(choices.getOrDefault(target,0),false);
                            row.color.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
                                @Override public void onItemSelected(android.widget.AdapterView<?> view,View v,int pos,long id){choices.put(target,pos);}
                                @Override public void onNothingSelected(android.widget.AdapterView<?> view){}
                            });
                        }else row.color.setVisibility(View.GONE);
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
        TextView row=findViewById(id);row.setText(title);row.setOnClickListener(v->{
            if(actionSheet==null||selected==null)return;
            actionSheet.setEventListener(new MaterialSheetFabEventListener(){
                @Override public void onSheetHidden(){super.onSheetHidden();actionSheet.setEventListener(null);action.run();}
            });
            actionSheet.hideSheet();
        });
    }
    private void compileSelected(boolean apply){
        String color=ThemeCompilerActions.isFixture(theme,selected)?ThemeCompilerActions.COLOR_VALUES[choices.getOrDefault(selected,0)]:null;
        ThemeCompilerActions.compile(this,theme,selected,color,apply,this::refreshStatus);
    }
    private void select(String target){if(!target.equals(selected)){selected=target;updateSelectionText();if(recycler!=null)recycler.getAdapter().notifyDataSetChanged();}}
    private void updateSelectionText(){if(selectionText!=null)selectionText.setText(selected==null?"Select an overlay target":"One target selected • tap circle for actions");}
    /** Refresh actual selected-target state after each apply or return, from native OMS. */
    private void refreshStatus(){
        if(targets.isEmpty()||isFinishing()||isDestroyed())return;
        if(loading){refreshAgain=true;return;}loading=true;
        new Thread(()->{
            Map<String,String> actual=new HashMap<>();int user=android.os.Process.myUid()/100000;
            OmsReadOnlyProbe.Snapshot scan=OmsReadOnlyProbe.scan(android.os.Build.VERSION.SDK_INT,user,true);
            for(String target:targets){
                if(!scan.caps.rootGranted||!scan.listSucceeded){actual.put(target,"Native inventory unavailable");continue;}
                try{
                    String id=DeviceThemeCompiler.packageFor(theme,target);projekt.substratum.modernoms.OmsInventory.Entry mine=null;boolean older=false;
                    for(projekt.substratum.modernoms.OmsInventory.Entry row:scan.inventory){
                        if(!row.target.equals(target))continue;
                        if(row.packageName.equals(id)&&row.fabricatedName==null)mine=row;
                        if(row.state==projekt.substratum.modernoms.OmsInventory.State.ENABLED&&(row.packageName.startsWith("org.cronch.generated.o")||row.packageName.equals(FixtureActions.OVERLAY)))older=true;
                    }
                    if(older)actual.put(target,"Older test overlay enabled • disable before applying");
                    else if(mine==null)actual.put(target,"Not installed • compile & apply");
                    else if(!DeviceThemeCompiler.verifiedInstalled(this,id,target))actual.put(target,"Installed but ownership not verified");
                    else actual.put(target,"Foundry overlay "+mine.state);
                }catch(Exception e){actual.put(target,"Native status unavailable: "+e.getMessage());}
            }
            runOnUiThread(()->{loading=false;if(isFinishing()||isDestroyed())return;status.clear();status.putAll(actual);if(recycler!=null)recycler.getAdapter().notifyDataSetChanged();if(refreshAgain){refreshAgain=false;refreshStatus();}});
        },"Foundry theme native status").start();
    }
    @Override protected void onResume(){super.onResume();if(theme!=null)refreshStatus();}
    @Override protected void onSaveInstanceState(Bundle state){state.putString("foundry_target",selected);super.onSaveInstanceState(state);}
    @Override public void onBackPressed(){if(actionSheet!=null&&actionSheet.isSheetVisible()){actionSheet.hideSheet();return;}super.onBackPressed();}
    private static final class TargetRow extends RecyclerView.ViewHolder{
        final TextView name,desc,state;final ImageView icon;final CheckBox checkbox;final Spinner color;
        TargetRow(View v){super(v);androidx.databinding.ViewDataBinding binding=androidx.databinding.DataBindingUtil.bind(v);
            if(binding!=null){binding.executePendingBindings();binding.unbind();}
            name=v.findViewById(R.id.overlayTargetPackageName);desc=v.findViewById(R.id.overlayTargetPackage);state=v.findViewById(R.id.overlay_state);icon=v.findViewById(R.id.app_icon);
            checkbox=v.findViewById(R.id.checkBox);color=v.findViewById(R.id.optionsSpinner);
            checkbox.setVisibility(View.VISIBLE);state.setVisibility(View.VISIBLE);
            for(int id:new int[]{R.id.attention_icon,R.id.optionsSpinner2,R.id.optionsSpinner3,R.id.optionsSpinner4,R.id.optionsSpinner5}){View child=v.findViewById(id);if(child!=null)child.setVisibility(View.GONE);}
        }
    }
}
