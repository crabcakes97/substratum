/* SPDX-License-Identifier: GPL-3.0-or-later. CRONCH Labs / crabcakes97. */
package projekt.substratum.activities.modernoms;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Build;
import android.os.Process;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import java.util.*;
import projekt.substratum.MainActivity;
import projekt.substratum.R;
import projekt.substratum.modernoms.*;
/** Native OMS inventory in the original manager, priority and profile layouts. */
public final class ModernOmsFragment extends Fragment {
    private static OmsReadOnlyProbe.Snapshot latest;
    private static boolean scanning;
    // Root identity is independent of potentially slow OMS service/list queries.
    private static boolean rootVerifiedNow,rootIdentityKnown;
    private static long lastCheckStart;
    private static boolean queuedRetry;
    private static int automaticRetryBudget=1;
    private static final long ROOT_RECHECK_MS=2000;
    private static final android.os.Handler mainHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private static java.lang.ref.WeakReference<MainActivity> foregroundHost=new java.lang.ref.WeakReference<>(null);
    private static void refreshVisible(MainActivity host){
        MainActivity visible=foregroundHost.get();if(visible!=null)host=visible;
        if(host.isFinishing()||host.isDestroyed())return;
        Fragment f=host.getSupportFragmentManager().findFragmentById(R.id.main);
        if(f instanceof ModernOmsFragment)((ModernOmsFragment)f).render();
        else if(f instanceof CulrForgeFragment)((CulrForgeFragment)f).onBackendChanged();
    }
    /**
     * Called from actual foreground/fragment resume, not pre-window onCreate.
     * Retry an initially unavailable session on navigation/resume; one bounded
     * follow-up if the root grant dialog overlapped the first probe.
     */
    public static void ensureRoot(MainActivity host){requestScan(host,false);}
    public static void refreshBackend(MainActivity host){requestScan(host,true);}
    private static void requestScan(MainActivity host,boolean explicit){
        if(host.isFinishing()||host.isDestroyed())return;
        foregroundHost=new java.lang.ref.WeakReference<>(host);
        ShizukuBridge.initialize(host,()->{
            MainActivity h=foregroundHost.get();
            rootIdentityKnown=false;rootVerifiedNow=false;latest=null;
            if(h!=null&&!h.isFinishing()&&!h.isDestroyed())requestScan(h,true);
        });
        if(ShizukuBridge.pending()&&!ShizukuBridge.connected()){refreshVisible(host);return;}
        long now=android.os.SystemClock.elapsedRealtime();
        if(scanning){
            if(explicit||(!rootIdentityKnown&&automaticRetryBudget>0))queuedRetry=true;
            return;
        }
        if(!explicit&&lastCheckStart!=0&&now-lastCheckStart<ROOT_RECHECK_MS){
            if(!rootVerifiedNow&&automaticRetryBudget>0&&!queuedRetry){
                queuedRetry=true;automaticRetryBudget--;
                mainHandler.postDelayed(()->{queuedRetry=false;MainActivity visible=foregroundHost.get();if(visible!=null&&!rootVerifiedNow)requestScan(visible,true);},ROOT_RECHECK_MS-(now-lastCheckStart));
            }
            return;
        }
        lastCheckStart=now;scanning=true;rootIdentityKnown=false;rootVerifiedNow=false;
        refreshVisible(host);
        final String startBackend=OmsReadOnlyProbe.backend();
        new Thread(()->{
            OmsReadOnlyProbe.Snapshot result=OmsReadOnlyProbe.scan(Build.VERSION.SDK_INT,Process.myUid()/100000,true,
                (granted,status)->mainHandler.post(()->{
                    rootIdentityKnown=true;rootVerifiedNow=granted;
                    PreferenceManager.getDefaultSharedPreferences(host.getApplicationContext()).edit().putBoolean("root_access",granted).apply();
                    refreshVisible(host);
                }));
            mainHandler.post(()->{
                scanning=false;
                if(!startBackend.equals(OmsReadOnlyProbe.backend())){
                    rootIdentityKnown=false;rootVerifiedNow=false;latest=null;queuedRetry=false;
                    MainActivity visible=foregroundHost.get();if(visible!=null)requestScan(visible,true);return;
                }
                latest=result;rootIdentityKnown=true;rootVerifiedNow=result.caps.rootGranted;
                PreferenceManager.getDefaultSharedPreferences(host.getApplicationContext()).edit().putBoolean("root_access",rootVerifiedNow)
                    .putBoolean("oms_state",result.listSucceeded).apply();
                refreshVisible(host);
                boolean follow=queuedRetry&&!rootVerifiedNow&&automaticRetryBudget>0
                    &&!result.status.toLowerCase(java.util.Locale.ROOT).contains("permission denied");
                queuedRetry=false;
                if(follow){automaticRetryBudget--;mainHandler.postDelayed(()->{MainActivity visible=foregroundHost.get();if(visible!=null&&!rootVerifiedNow)requestScan(visible,true);},ROOT_RECHECK_MS);}
                // No polling loop or bypass. Explicit denial remains denied;
                // later legitimate foreground navigation may recheck once again.
            });
        },"CRONCH native root and OMS").start();
    }
    /** Historical alias retained for the original app path; shell authorization
     * is not a claim that Shizuku granted UID 0. */
    public static boolean hasVerifiedRoot(){return hasVerifiedBackend();}
    public static boolean hasVerifiedBackend(){return rootIdentityKnown&&rootVerifiedNow;}
    public static String backendStatus(){return hasVerifiedBackend()?OmsReadOnlyProbe.backend()+" • verified":ShizukuBridge.status()+" • backend not verified";}
    public static boolean hasVerifiedOms(){return latest!=null&&latest.listSucceeded&&hasVerifiedRoot();}
    private volatile int generation;
    private OmsReadOnlyProbe.Snapshot eligibilitySnapshot;
    private String eligibilityBackend;
    private final NativeManagerSelection eligibility=new NativeManagerSelection();
    private java.util.concurrent.ThreadPoolExecutor eligibilityWorker;
    private List<OmsInventory.Entry> managerRows=Collections.emptyList();
    private boolean bulkPending;
    private static final int MAX_SELECTION=24;
    private String mode;
    private View root;
    private final LinkedHashMap<String,OmsInventory.Entry> selections=new LinkedHashMap<>();
    private final Set<String> checking=new HashSet<>();
    private static volatile boolean managerOperation;
    private static String key(OmsInventory.Entry e){return e.user+"|"+e.target+"|"+e.identifier();}
    private static android.content.SharedPreferences journal(android.content.Context c){return c.getSharedPreferences("foundry_native_restore",0);}
    private com.gordonwong.materialsheetfab.MaterialSheetFab<projekt.substratum.util.views.FloatingActionMenu> managerSheet;
    private projekt.substratum.util.views.FloatingActionMenu managerFab;
    private RecyclerView managerList;private MenuItem selectAllMenu,clearMenu;
    public static ModernOmsFragment create(String mode){ModernOmsFragment f=new ModernOmsFragment();Bundle b=new Bundle();b.putString("mode",mode);f.setArguments(b);return f;}
    @Override public View onCreateView(@NonNull LayoutInflater inflater,ViewGroup parent,Bundle state){
        mode=requireArguments().getString("mode","manager");
        setHasOptionsMenu(true);
        root=inflater.inflate(mode.equals("profiles")?R.layout.foundry_profile_library:mode.equals("priorities")?R.layout.priority_loader_fragment:R.layout.manager_fragment,parent,false);
        root.setBackgroundColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_surface));
        if(mode.equals("manager")){
            root.findViewById(R.id.toggle_zone).setVisibility(View.VISIBLE);
            root.findViewById(R.id.select_all).setVisibility(View.GONE);
            // Bulk controls live in the overflow; keep the header to an overlay count.
            root.findViewById(R.id.foundry_manager_bulk).setVisibility(View.GONE);
            ((TextView)root.findViewById(R.id.toggle_all_overlays_text)).setTextColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_surface));
            eligibilityWorker=new java.util.concurrent.ThreadPoolExecutor(2,2,0L,java.util.concurrent.TimeUnit.MILLISECONDS,new java.util.concurrent.LinkedBlockingQueue<>());
            managerFab=root.findViewById(R.id.apply_fab);
            managerFab.useStableVisibility();managerFab.setStableActionAvailable(false);
            androidx.cardview.widget.CardView sheet=root.findViewById(R.id.fab_sheet);
            sheet.setRadius(24*getResources().getDisplayMetrics().density);
            managerFab.setImageTintList(android.content.res.ColorStateList.valueOf(FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_primary)));
            managerFab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(FoundryLocalAppearance.color(requireContext(),R.color.foundry_primary)));
            sheet.setCardBackgroundColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_surface_container));
            com.gordonwong.materialsheetfab.DimOverlayFrameLayout dim=root.findViewById(R.id.overlay);
            managerSheet=new com.gordonwong.materialsheetfab.MaterialSheetFab<>(managerFab,sheet,dim,
                FoundryLocalAppearance.color(requireContext(),R.color.fab_menu_background_card),FoundryLocalAppearance.color(requireContext(),R.color.fab_background_color));
            managerFab.setOnClickListener(v->{if(!selections.isEmpty()&&!scanning&&!managerOperation)managerSheet.showSheet();else Toast.makeText(requireContext(),"Select a verified mutable overlay",Toast.LENGTH_SHORT).show();});
            sheetAction(R.id.enable_selected,"Enable selected",()->manageSelected(Boolean.TRUE,false));
            sheetAction(R.id.disable_selected,"Disable selected",()->manageSelected(Boolean.FALSE,false));
            sheetAction(R.id.enable_disable_selected,"Restore selected prior state",()->restoreSelected());
            sheetAction(R.id.uninstall,"Uninstall Foundry overlay",()->manageSelected(null,true));
            ((TextView)root.findViewById(R.id.toggle_all_overlays_text)).setText("Connect to native OMS");
            root.findViewById(R.id.toggle_zone).setOnClickListener(v->scan(true));
            root.findViewById(R.id.toggle_zone).setVisibility(View.GONE);
            root.findViewById(R.id.toggle_all_overlays_text).setOnClickListener(v->scan(true));
            root.findViewById(R.id.no_overlays_enabled).setOnClickListener(v->scan(true));
            ((SwipeRefreshLayout)root.findViewById(R.id.swipeRefreshLayout)).setOnRefreshListener(()->scan(true));
            managerFab.hide();
        } else if(mode.equals("profiles")){
            root.findViewById(R.id.scheduled_profiles_card).setVisibility(View.GONE);
            int ink=FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_surface);
            for(int id:new int[]{R.id.foundry_profile_title,R.id.foundry_profile_scope,R.id.backup_card_header_label,R.id.backup_card_summary_label,R.id.restore_card_header_label,R.id.restore_card_summary_label,R.id.backup_card_profile_name_entry})
                ((TextView)root.findViewById(id)).setTextColor(ink);
            for(int id:new int[]{R.id.backup_card,R.id.restore_card})((androidx.cardview.widget.CardView)root.findViewById(id)).setCardBackgroundColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_surface_container));
            for(int id:new int[]{R.id.backup_card_action_button,R.id.restore_card_action_button})FoundryLocalAppearance.button(root.findViewById(id));
            root.findViewById(R.id.restore_card_action_button).setOnClickListener(v->review());
            ((TextView)root.findViewById(R.id.restore_card_action_button)).setText("Review / restore");
            root.findViewById(R.id.restore_card_delete_button).setVisibility(View.VISIBLE);
            root.findViewById(R.id.restore_card_delete_button).setOnClickListener(v->{
                Spinner sp=root.findViewById(R.id.restore_card_profile_select_spinner);
                Object selected=sp.getSelectedItem();if(selected==null)return;
                new AlertDialog.Builder(requireContext()).setTitle("Delete saved inventory?").setMessage(selected.toString())
                    .setPositiveButton("Delete",(d,w)->{requireContext().getSharedPreferences("cronch_profiles",0).edit().remove(selected.toString()).apply();populateProfiles(null);})
                    .setNegativeButton(android.R.string.cancel,null).show();});
            populateProfiles(null);
            root.findViewById(R.id.backup_card_action_button).setOnClickListener(v->backup());
            ((TextView)root.findViewById(R.id.backup_card_summary_label)).setText("Save a local snapshot of the current verified inventory.");
            ((TextView)root.findViewById(R.id.restore_card_summary_label)).setText("Review a snapshot and restore verified owned overlays one at a time. System overlays remain untouched.");
        }
        render();
        // Manager, priorities, and profiles participate in the foreground root lifecycle.
        return root;
    }
    @Override public void onCreateOptionsMenu(Menu menu,MenuInflater inflater){
        menu.clear();
        if(mode.equals("manager")){
            selectAllMenu=menu.add("Select all eligible themes");selectAllMenu.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
            selectAllMenu.setOnMenuItemClickListener(i->{selectEligibleThemes();return true;});
            clearMenu=menu.add("Clear selection");clearMenu.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
            clearMenu.setOnMenuItemClickListener(i->{bulkPending=false;selections.clear();refreshSelection();return true;});
            updateSelectionMenu();
        }
        menu.add("Refresh OMS / retry backend").setOnMenuItemClickListener(i->{scan(true);return true;});
        menu.add("Connect Shizuku").setOnMenuItemClickListener(i->{ShizukuBridge.request(requireContext());Toast.makeText(requireContext(),ShizukuBridge.status(),Toast.LENGTH_LONG).show();return true;});
        menu.add("Original CRONCH fixture").setOnMenuItemClickListener(i->{FixtureActions.themeDialog(requireActivity());return true;});
        menu.add("OMS status").setOnMenuItemClickListener(i->{new AlertDialog.Builder(requireContext()).setTitle("Native OMS")
            .setMessage(latest==null?"Not connected":latest.status).setPositiveButton(android.R.string.ok,null).show();return true;});
        menu.add("Install APK").setOnMenuItemClickListener(i->{((MainActivity)requireActivity()).chooseApk();return true;});
        if(!mode.equals("profiles"))menu.add("Toggle system overlays").setOnMenuItemClickListener(i->{
            android.content.SharedPreferences p=PreferenceManager.getDefaultSharedPreferences(requireContext());
            p.edit().putBoolean("cronch_all_overlays",!p.getBoolean("cronch_all_overlays",false)).apply();render();return true;});
    }
    @Override public void onResume(){super.onResume();if(isAdded())ensureRoot((MainActivity)requireActivity());}
    private void scan(boolean useRoot){if(isAdded())requestScan((MainActivity)requireActivity(),true);}
    /** Inventory labels describe source, never confer write eligibility. */
    public static String inspectionLabel(android.content.Context context,OmsInventory.Entry e){
        if(e.fabricatedName!=null)return "Fabricated / dynamic • native eligibility check";
        if(e.protectedTarget())return "Platform / Material You • explicit selection";
        if(FixtureActions.OVERLAY.equals(e.packageName)&&FixtureActions.TARGET.equals(e.target)&&FixtureActions.ready(context))return "Original signed test fixture";
        if(DeviceThemeCompiler.verifiedInstalled(context,e.packageName,e.target))return "Foundry verified";
        if(LegacyFixtureMigration.isKnownPrior(e))return "Tap to open original verified 1026 Manager";
        if(e.packageName.startsWith("org.cronch.generated.o")||e.packageName.startsWith("org.cronch.foundry.o"))return "Earlier QA overlay • native eligibility check";
        try{
            ApplicationInfo a=context.getPackageManager().getApplicationInfo(e.packageName,0);
            if((a.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0)return "System / OEM • explicit selection";
        }catch(Exception ignored){}
        return e.state==OmsInventory.State.UNKNOWN?"Native list --- • read-only":"Native overlay";
    }
    private boolean installedThemeOverlay(OmsInventory.Entry e){
        // Filter based on actual theme metadata, never package-name heuristics alone.
        if(e.fabricatedName!=null)return false;
        if(LegacyFixtureMigration.isKnownPrior(e))return true;
        if(FixtureActions.OVERLAY.equals(e.packageName)&&FixtureActions.TARGET.equals(e.target)&&FixtureActions.ready(requireContext()))return true;
        if(DeviceThemeCompiler.verifiedInstalled(requireContext(),e.packageName,e.target))return true;
        try{ApplicationInfo info=requireContext().getPackageManager().getApplicationInfo(e.packageName,PackageManager.GET_META_DATA);
            return (info.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))==0;
        }catch(Exception ex){return false;}
    }
    private void render(){
        if(root==null||!isAdded())return;
        if(mode.equals("profiles")){
            root.findViewById(R.id.header_loading_bar).setVisibility(View.GONE);return;
        }
        boolean manager=mode.equals("manager");
        RecyclerView list=root.findViewById(manager?R.id.overlays_recycler_view:R.id.recycler_view);
        View empty=root.findViewById(manager?R.id.no_overlays_enabled:R.id.no_priorities_found);
        View spinner=root.findViewById(manager?R.id.header_loading_bar:R.id.loading_priorities);
        spinner.setVisibility(scanning?View.VISIBLE:View.GONE);
        if(manager)((SwipeRefreshLayout)root.findViewById(R.id.swipeRefreshLayout)).setRefreshing(scanning);
        boolean all=PreferenceManager.getDefaultSharedPreferences(requireContext()).getBoolean("cronch_all_overlays",false);
        List<OmsInventory.Entry> rows=new ArrayList<>();
        if(latest!=null&&latest.listSucceeded)for(OmsInventory.Entry e:latest.inventory)if(all||installedThemeOverlay(e))rows.add(e);
        empty.setVisibility(rows.isEmpty()&&!scanning?View.VISIBLE:View.GONE);
        list.setVisibility(rows.isEmpty()?View.GONE:View.VISIBLE);
        if(rows.isEmpty()){
            TextView title=empty.findViewById(R.id.no_themes_title),desc=empty.findViewById(R.id.no_themes_description);
            title.setText(latest==null||!latest.listSucceeded?"Native OMS":"No installed theme overlays");
            desc.setText(latest==null?"Checking native OMS automatically. Use the menu to retry if root was denied.":!latest.listSucceeded?latest.status:"Native inventory: "+latest.inventory.size()+" overlays. Use the menu to view system overlays or install a theme APK.");
        }
        if(manager){root.findViewById(R.id.toggle_zone).setVisibility(View.VISIBLE);((TextView)root.findViewById(R.id.toggle_all_overlays_text)).setText(scanning?"Checking backend…":rows.size()+" overlays");}
        if(manager){
            managerList=list;
            if(bulkPending&&!sameVisibleRows(managerRows,rows))bulkPending=false;
            managerRows=rows;
            syncEligibility();
            // A changed inventory, state, visibility or backend invalidates selection.
            Map<String,OmsInventory.Entry> visible=new HashMap<>();for(OmsInventory.Entry e:rows)visible.put(key(e),e);
            selections.entrySet().removeIf(item->{OmsInventory.Entry current=visible.get(item.getKey());return current==null||current.state!=item.getValue().state||!eligible(current);});
            updateFab();
        }
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(new RecyclerView.Adapter<Row>(){
            @NonNull @Override public Row onCreateViewHolder(@NonNull ViewGroup vg,int t){return new Row(LayoutInflater.from(vg.getContext()).inflate(R.layout.foundry_manager_item,vg,false));}
            @Override public int getItemCount(){return rows.size();}
            @Override public void onBindViewHolder(@NonNull Row holder,int n){
                OmsInventory.Entry e=rows.get(n);
                String title,targetLabel=OverlayDisplayLabel.target(null,e.target),variant="",overlayLabel=null;
                try{
                    ApplicationInfo info=requireContext().getPackageManager().getApplicationInfo(e.target,0);
                    targetLabel=OverlayDisplayLabel.target(requireContext().getPackageManager().getApplicationLabel(info).toString(),e.target);
                    holder.icon.setImageDrawable(requireContext().getPackageManager().getApplicationIcon(info));
                }catch(Exception ignored){holder.icon.setImageResource(R.drawable.default_overlay_icon);}
                try{overlayLabel=requireContext().getPackageManager().getApplicationLabel(requireContext().getPackageManager().getApplicationInfo(e.packageName,0)).toString();}catch(Exception ignored){}
                title=OverlayDisplayLabel.title(overlayLabel,e.identifier(),targetLabel);
                if(FixtureActions.OVERLAY.equals(e.packageName)&&FixtureActions.TARGET.equals(e.target)){title="CRONCH Purple";variant="Original signed fixture";}
                else if(FixtureActions.TARGET.equals(e.target)&&DeviceThemeCompiler.verifiedInstalled(requireContext(),e.packageName,e.target)){
                    try{DeviceThemeCompiler.InstalledRecord rec=DeviceThemeCompiler.installedRecord(requireContext(),e.packageName);
                        String hex=rec==null?null:rec.values.get("color/preview_accent");title="CRONCH Color Preview";variant=hex==null?"":hex;}catch(Exception ignored){}
                }else if(FixtureActions.TARGET.equals(e.target)&&(e.packageName.startsWith("org.cronch.generated.o")||e.packageName.startsWith("org.cronch.foundry.o")))title="Earlier CRONCH preview overlay";
                holder.name.setText(title);
                ((androidx.cardview.widget.CardView)holder.itemView).setCardBackgroundColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_surface_container));
                holder.name.setTextColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_variant));holder.variant.setTextColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_variant));holder.desc.setTextColor(FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_variant));
                if(manager)queueEligibility(e);
                boolean can=manager&&eligible(e);
                String stateLabel=OverlayDisplayLabel.state(e.state,eligibility.known(e)?eligibility.failure(e):null);
                boolean night=(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
                int statusColor=android.graphics.Color.parseColor(e.state==OmsInventory.State.ENABLED?(night?"#8FE3A1":"#176F34"):e.state==OmsInventory.State.DISABLED?(night?"#FFA6A2":"#A33131"):(night?"#FFD17A":"#805716"));
                holder.statusIcon.setImageTintList(android.content.res.ColorStateList.valueOf(statusColor));
                holder.state.setText(stateLabel);holder.state.setTextColor(androidx.core.graphics.ColorUtils.calculateContrast(statusColor,FoundryLocalAppearance.color(requireContext(),R.color.foundry_surface_container))>=4.5?statusColor:FoundryLocalAppearance.color(requireContext(),R.color.foundry_on_variant));
                StringBuilder shortDetail=new StringBuilder();
                if(!title.startsWith(targetLabel))shortDetail.append(targetLabel);
                if(manager&&e.state!=OmsInventory.State.UNKNOWN){
                    String tag=can?"Mutable":eligibility.known(e)&&"Native mIsMutable is not eligible: false".equals(eligibility.failure(e))?"Immutable":eligibility.known(e)?"Read-only":"Checking";
                    if(shortDetail.length()>0)shortDetail.append(" • ");shortDetail.append(tag);
                }
                if(journal(requireContext()).contains(key(e))){if(shortDetail.length()>0)shortDetail.append(" • ");shortDetail.append("Restore saved");}
                holder.variant.setText(variant);holder.variant.setVisibility(variant.isEmpty()?View.GONE:View.VISIBLE);
                holder.desc.setText(shortDetail);holder.desc.setVisibility(shortDetail.length()==0?View.GONE:View.VISIBLE);
                holder.checkbox.setContentDescription("Select "+title+"; "+stateLabel);
                holder.checkbox.setOnCheckedChangeListener(null);
                holder.checkbox.setVisibility(can?View.VISIBLE:View.GONE);
                holder.checkbox.setEnabled(can&&!bulkPending&&!managerOperation&&!scanning&&hasVerifiedBackend());
                holder.checkbox.setChecked(can&&selections.containsKey(key(e)));
                holder.checkbox.setOnCheckedChangeListener((button,checked)->{if(can){if(checked)selectManager(e);else{selections.remove(key(e));refreshSelection();}}});
                holder.itemView.setOnClickListener(v->{
                    if(eligible(e)&&manager){if(bulkPending||managerOperation)return;if(selections.containsKey(key(e))){selections.remove(key(e));refreshSelection();}else selectManager(e);return;}
                    showExactDetails(e,manager);
                });
                holder.itemView.setOnLongClickListener(v->{showExactDetails(e,manager);return true;});
            }
        });
    }
    private void showExactDetails(OmsInventory.Entry e,boolean manager){
        String exact="Overlay: "+e.identifier()+"\nTarget: "+e.target+"\nState: "+e.state+"\nAndroid user: "+e.user+"\n"+inspectionLabel(requireContext(),e)+(manager?"\n"+eligibilityLabel(e):"\nRead-only Priorities inventory")+(journal(requireContext()).contains(key(e))?"\nSaved restore state: "+journal(requireContext()).getString(key(e),""):"");
        new AlertDialog.Builder(requireContext()).setTitle("Exact overlay details").setMessage(exact)
            .setNeutralButton("Copy details",(d,w)->{android.content.ClipboardManager clipboard=(android.content.ClipboardManager)requireContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE);if(clipboard!=null){clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Overlay details",exact));Toast.makeText(requireContext(),"Details copied locally",Toast.LENGTH_SHORT).show();}})
            .setPositiveButton(android.R.string.ok,null).show();
    }
    private boolean mapped(OmsInventory.Entry e){return e!=null&&e.user==Process.myUid()/100000&&NativeOverlayPolicy.validId(e.identifier())&&NativeOverlayPolicy.validPackage(e.target);}
    private boolean candidate(OmsInventory.Entry e){return mapped(e)&&e.state!=OmsInventory.State.UNKNOWN;}
    /** Stock, fabricated and unknown-origin rows require explicit manual selection; never bulk-selected. */
    private boolean stock(OmsInventory.Entry e){
        if(e.protectedTarget()||e.fabricatedName!=null)return true;
        try{return (requireContext().getPackageManager().getApplicationInfo(e.packageName,0).flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;}
        catch(Exception ex){return true;}
    }
    private static boolean sameVisibleRows(List<OmsInventory.Entry> old,List<OmsInventory.Entry> rows){
        if(old.size()!=rows.size())return false;
        for(int i=0;i<rows.size();i++)if(!key(old.get(i)).equals(key(rows.get(i)))||old.get(i).state!=rows.get(i).state)return false;
        return true;
    }
    private void syncEligibility(){
        String backend=OmsReadOnlyProbe.backend();
        OmsReadOnlyProbe.Snapshot snapshot=!scanning&&hasVerifiedBackend()&&latest!=null&&latest.listSucceeded?latest:null;
        if(snapshot!=eligibilitySnapshot||!Objects.equals(backend,eligibilityBackend)){
            generation++;
            eligibilitySnapshot=snapshot;eligibilityBackend=backend;
            eligibility.clear();checking.clear();selections.clear();bulkPending=false;
            if(eligibilityWorker!=null)eligibilityWorker.getQueue().clear();
        }
    }
    private boolean eligible(OmsInventory.Entry e){
        return candidate(e)&&!scanning&&hasVerifiedBackend()&&eligibilitySnapshot!=null&&eligibilitySnapshot==latest&&Objects.equals(eligibilityBackend,OmsReadOnlyProbe.backend())&&eligibility.eligible(e);
    }
    private String eligibilityLabel(OmsInventory.Entry e){
        if(!mapped(e))return "Unavailable • unmapped identity";
        if(e.state==OmsInventory.State.UNKNOWN){
            if(scanning||!hasVerifiedBackend()||eligibilitySnapshot==null)return "Unavailable • list ---; awaiting verified backend";
            return eligibility.known(e)?"Unavailable • "+eligibility.failure(e):"Unavailable • list ---; checking native status…";
        }
        if(eligible(e))return "Verified mutable";
        if(scanning||!hasVerifiedBackend()||eligibilitySnapshot==null)return "Awaiting verified OMS backend";
        if(!eligibility.known(e))return "Checking native eligibility…";
        String rejection=eligibility.failure(e);
        if("Native mIsMutable is not eligible: false".equals(rejection))return "Immutable • runtime toggle unavailable";
        return "Unavailable • "+rejection;
    }
    private void queueEligibility(OmsInventory.Entry e){
        if(!mapped(e)||scanning||managerOperation||!hasVerifiedBackend()||eligibilitySnapshot==null||eligibilitySnapshot!=latest||
                eligibility.known(e)||checking.contains(key(e))||eligibilityWorker==null||eligibilityWorker.isShutdown())return;
        final int ticket=generation;
        final String expectedBackend=eligibilityBackend;
        checking.add(key(e));
        eligibilityWorker.execute(()->{
            if(ticket!=generation)return;
            final String failure;
            // Commit to the verified transport for the whole preflight, even if
            // Shizuku disconnects between scheduling and worker start.
            try(OmsReadOnlyProbe.Session ignored=OmsReadOnlyProbe.pin()){
                if(!expectedBackend.equals(OmsReadOnlyProbe.backend()))failure="Backend changed; refresh Manager";
                // UNKNOWN never becomes eligible; this is diagnostic-only and
                // receives one exact bounded dump per unchanged snapshot.
                else failure=e.state==OmsInventory.State.UNKNOWN?OmsReadOnlyProbe.inspectUnknownNative(Build.VERSION.SDK_INT,e):OmsReadOnlyProbe.inspectNative(Build.VERSION.SDK_INT,e);
            }
            mainHandler.post(()->{
                if(ticket!=generation||root==null||!isAdded()||eligibilitySnapshot!=latest||
                        !Objects.equals(eligibilityBackend,OmsReadOnlyProbe.backend())||scanning)return;
                checking.remove(key(e));eligibility.record(e,failure);
                completeBulkSelection();
                refreshSelection();
            });
        });
    }
    private void updateFab(){
        if(managerFab==null)return;
        boolean ready=!scanning&&!managerOperation&&hasVerifiedBackend()&&eligibilitySnapshot!=null;
        boolean present=!selections.isEmpty()&&ready;
        managerFab.setStableActionAvailable(present);
        // Eligibility callbacks must not show the FAB on top of an open sheet.
        if(managerSheet!=null&&managerSheet.isSheetVisible()){
            if(!present)managerSheet.hideSheet();
        }else if(present)managerFab.show();else managerFab.hide();
        updateSelectionMenu();
    }
    private void updateSelectionMenu(){
        boolean ready=!scanning&&!managerOperation&&hasVerifiedBackend()&&eligibilitySnapshot!=null;
        if(selectAllMenu!=null)selectAllMenu.setEnabled(ready&&!bulkPending&&managerRows.stream().anyMatch(e->candidate(e)&&!stock(e)));
        if(clearMenu!=null)clearMenu.setEnabled(!managerOperation&&(bulkPending||!selections.isEmpty()));
    }
    private void refreshSelection(){
        if(managerList!=null&&managerList.getAdapter()!=null)managerList.getAdapter().notifyDataSetChanged();
        if(root!=null&&mode.equals("manager"))((TextView)root.findViewById(R.id.toggle_all_overlays_text)).setText(bulkPending?"Checking eligible theme overlays…":
            !selections.isEmpty()?selections.size()+" selected":managerRows.size()+" overlays");
        updateFab();
    }
    private void selectManager(OmsInventory.Entry entry){
        if(!eligible(entry)||managerOperation||bulkPending){refreshSelection();return;}
        if(selections.containsKey(key(entry)))return;
        if(selections.size()>=MAX_SELECTION){Toast.makeText(requireContext(),"Select at most "+MAX_SELECTION+" overlays per batch",Toast.LENGTH_LONG).show();refreshSelection();return;}
        selections.put(key(entry),entry);
        refreshSelection();
    }
    private void selectEligibleThemes(){
        if(scanning||managerOperation||!hasVerifiedBackend()||eligibilitySnapshot==null)return;
        selections.clear();bulkPending=true;
        // Scope is deliberately all visible eligible non-system theme overlays, not all Android system overlays.
        for(OmsInventory.Entry e:managerRows)if(candidate(e)&&!stock(e))queueEligibility(e);
        completeBulkSelection();refreshSelection();
    }
    private void completeBulkSelection(){
        if(!bulkPending)return;
        for(OmsInventory.Entry e:managerRows)if(candidate(e)&&!stock(e)&&!eligibility.known(e)){queueEligibility(e);return;}
        bulkPending=false;int eligibleCount=0;
        for(OmsInventory.Entry e:managerRows)if(!stock(e)&&eligible(e)){
            eligibleCount++;if(selections.size()<MAX_SELECTION)selections.put(key(e),e);
        }
        if(eligibleCount==0)Toast.makeText(requireContext(),"No eligible theme overlays",Toast.LENGTH_SHORT).show();
        else if(eligibleCount>MAX_SELECTION)Toast.makeText(requireContext(),"Selected first "+MAX_SELECTION+" of "+eligibleCount+" eligible theme overlays; use another batch for the rest",Toast.LENGTH_LONG).show();
    }
    private void sheetAction(int id,String title,Runnable action){
        TextView row=root.findViewById(id);row.setText(title);row.setOnClickListener(v->{
            if(managerSheet==null||selections.isEmpty()||managerOperation)return;
            final com.gordonwong.materialsheetfab.MaterialSheetFab<projekt.substratum.util.views.FloatingActionMenu> opened=managerSheet;
            opened.setEventListener(new com.gordonwong.materialsheetfab.MaterialSheetFabEventListener(){
                @Override public void onSheetHidden(){super.onSheetHidden();opened.setEventListener(null);if(managerSheet==opened&&root!=null&&isAdded())action.run();}
            });opened.hideSheet();
        });
    }
    private void manageSelected(Boolean enabled,boolean uninstall){
        if(selections.isEmpty()||scanning||managerOperation||!hasVerifiedBackend())return;
        if(uninstall){
            OmsInventory.Entry e=selections.values().iterator().next();
            if(selections.size()!=1||!DeviceThemeCompiler.verifiedInstalled(requireContext(),e.packageName,e.target)||e.fabricatedName!=null){
                Toast.makeText(requireContext(),"Uninstall is only for one local signer-verified generated overlay",Toast.LENGTH_LONG).show();return;
            }
            ThemeCompilerActions.uninstall(requireActivity(),e.packageName,e.target,()->{if(isAdded())scan(true);});return;
        }
        if(enabled!=null)confirmNative(enabled,false);
    }
    private void restoreSelected(){confirmNative(null,true);}
    private void confirmNative(Boolean enabled,boolean restore){
        if(selections.isEmpty()||scanning||managerOperation||!hasVerifiedBackend())return;
        List<OmsInventory.Entry> entries=new ArrayList<>(selections.values());
        if(entries.stream().anyMatch(e->!eligible(e))){Toast.makeText(requireContext(),"Eligibility changed; refresh and select again",Toast.LENGTH_LONG).show();return;}
        final android.content.SharedPreferences saved=journal(requireContext());
        Map<String,Boolean> desired=new LinkedHashMap<>();
        StringBuilder review=new StringBuilder("Android user "+(Process.myUid()/100000)+"\n\n");
        for(OmsInventory.Entry e:entries){
            Boolean target=enabled;
            if(restore){String state=saved.getString(key(e),null);if(state==null)continue;target="ENABLED".equals(state)?Boolean.TRUE:"DISABLED".equals(state)?Boolean.FALSE:null;}
            if(target==null)continue;
            desired.put(key(e),target);review.append(e.identifier()).append("\nTarget: ").append(e.target).append(" • ").append(e.state).append(" → ").append(target?"ENABLED":"DISABLED").append("\n\n");
        }
        if(desired.isEmpty()){Toast.makeText(requireContext(),"No saved prior state for selection",Toast.LENGTH_LONG).show();return;}
        if(entries.stream().anyMatch(this::stock))review.append("Platform changes can affect device appearance. Android must confirm mutability and policy; only the listed exact overlays are changed. Reopen Manager to restore the saved state.");
        else review.append("Only selected exact overlays will be changed, with their original states saved locally. No exclusive toggle.");
        String title=restore?"Restore selected states?":Boolean.TRUE.equals(enabled)?"Enable selected overlays?":"Disable selected overlays?";
        new AlertDialog.Builder(requireContext()).setTitle(title).setMessage(review.toString()).setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(restore?"Restore":"Apply",(d,w)->executeNative(entries,desired,restore,saved)).show();
    }
    private void executeNative(List<OmsInventory.Entry> entries,Map<String,Boolean> desired,boolean restore,android.content.SharedPreferences saved){
        if(managerOperation||scanning||!hasVerifiedBackend())return;
        managerOperation=true;refreshSelection();
        final android.app.Activity host=requireActivity();
        android.app.ProgressDialog progress=new android.app.ProgressDialog(host);progress.setCancelable(false);progress.setMessage("Checking native overlay state…");progress.show();
        new Thread(()->{
            StringBuilder report=new StringBuilder();
            try(OmsReadOnlyProbe.Session ignored=OmsReadOnlyProbe.pin()){
                for(OmsInventory.Entry e:entries){
                    Boolean target=desired.get(key(e));if(target==null)continue;
                    String result=OmsReadOnlyProbe.inspectNative(Build.VERSION.SDK_INT,e);
                    if(result==null){
                        // First successful journal write is durable, before any mutation;
                        // do not overwrite an earlier saved baseline.
                        if(!saved.contains(key(e))&&!saved.edit().putString(key(e),e.state.name()).commit())result="Could not save prior state; unchanged";
                        else{
                            result=OmsReadOnlyProbe.setNative(Build.VERSION.SDK_INT,e,target);
                            if(restore&&result.equals("Verified OMS state: "+(target?"ENABLED":"DISABLED")))saved.edit().remove(key(e)).commit();
                        }
                    }
                    report.append(e.identifier()).append("\n").append(result==null?"Not verified":result).append("\n\n");
                }
            }catch(Exception e){report.append("Operation stopped: ").append(e.getMessage());}
            host.runOnUiThread(()->{
                managerOperation=false;progress.dismiss();selections.clear();
                if(isAdded()&&root!=null)scan(true);
                if(!host.isFinishing()&&!host.isDestroyed())new AlertDialog.Builder(host).setTitle("Native overlay results").setMessage(report.toString()).setPositiveButton(android.R.string.ok,null).show();
            });
        },"Foundry selected native OMS operation").start();
    }
    private boolean fixtureVerified(OmsInventory.Entry e){
        return FixtureActions.TARGET.equals(e.target)&&FixtureActions.OVERLAY.equals(e.packageName)&&e.fabricatedName==null
            &&e.user==Process.myUid()/100000&&FixtureActions.ready(requireContext());
    }
    private void changeFixture(OmsInventory.Entry e,boolean enable){
        if(scanning||!fixtureVerified(e))return;
        FixtureActions.changeDialog(requireActivity(),enable,()->{if(isAdded())scan(true);});
    }
    private static final class Row extends RecyclerView.ViewHolder{
        final TextView name,desc,state,variant;final CheckBox checkbox;final ImageView icon,statusIcon;
        Row(View v){super(v);name=v.findViewById(R.id.tvName);desc=v.findViewById(R.id.desc);checkbox=v.findViewById(R.id.chkSelected);icon=v.findViewById(R.id.app_icon);state=v.findViewById(R.id.foundry_row_state);variant=v.findViewById(R.id.foundry_row_variant);statusIcon=v.findViewById(R.id.foundry_status_chicken);
            View sub=v.findViewById(R.id.app_icon_sub);if(sub!=null)sub.setVisibility(View.GONE);
            for(int id:new int[]{R.id.type1a,R.id.type1b,R.id.type1c,R.id.type2,R.id.type3,R.id.type4}){View item=v.findViewById(id);if(item!=null)item.setVisibility(View.GONE);}
        }
    }
    private void backup(){
        if(latest==null||!latest.listSucceeded){
            new AlertDialog.Builder(requireContext()).setTitle("Connect to native OMS")
              .setMessage("Root connection is needed to capture a real profile. Connect now, then tap Backup again.")
              .setPositiveButton("Connect root",(d,w)->scan(true)).setNegativeButton(android.R.string.cancel,null).show();return;
        }
        String name=((EditText)root.findViewById(R.id.backup_card_profile_name_entry)).getText().toString().trim();
        if(name.isEmpty())name="Overlay snapshot";
        StringBuilder b=new StringBuilder(name+"\nAndroid user: "+Process.myUid()/100000+"\n");
        for(OmsInventory.Entry e:latest.inventory)b.append(e.target).append(" | ").append(e.identifier()).append(" | ").append(e.state).append('\n');
        android.content.SharedPreferences profiles=requireContext().getSharedPreferences("cronch_profiles",0);
        if(!profiles.edit().putString(name,b.toString()).commit()){Toast.makeText(requireContext(),"Backup save failed",Toast.LENGTH_LONG).show();return;}
        populateProfiles(name);
        Toast.makeText(requireContext(),"Inventory backup saved: "+name,Toast.LENGTH_SHORT).show();
    }
    private void populateProfiles(String preferred){
        Spinner spinner=root.findViewById(R.id.restore_card_profile_select_spinner);
        List<String> names=new ArrayList<>(requireContext().getSharedPreferences("cronch_profiles",0).getAll().keySet());
        Collections.sort(names);
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(requireContext(),android.R.layout.simple_spinner_item,names){
            @Override public View getView(int position,View convert,android.view.ViewGroup parent){View v=super.getView(position,convert,parent);if(v instanceof TextView)((TextView)v).setTextColor(FoundryLocalAppearance.color(getContext(),R.color.foundry_on_surface));return v;}
            @Override public View getDropDownView(int position,View convert,android.view.ViewGroup parent){View v=super.getDropDownView(position,convert,parent);if(v instanceof TextView)((TextView)v).setTextColor(FoundryLocalAppearance.color(getContext(),R.color.foundry_on_surface));v.setBackgroundColor(FoundryLocalAppearance.color(getContext(),R.color.foundry_surface));return v;}
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);spinner.setAdapter(adapter);
        if(preferred!=null&&names.contains(preferred))spinner.setSelection(names.indexOf(preferred));
    }
    private void review(){
        Spinner spinner=root.findViewById(R.id.restore_card_profile_select_spinner);
        Object selected=spinner.getSelectedItem();
        String text=selected==null?"No inventory backup yet.":requireContext().getSharedPreferences("cronch_profiles",0).getString(selected.toString(),"No inventory backup yet.");
        AlertDialog.Builder dialog=new AlertDialog.Builder(requireContext()).setTitle("Saved inventory").setMessage(text).setNegativeButton(android.R.string.cancel,null);
        String prefix=FixtureActions.TARGET+" | "+FixtureActions.OVERLAY+" | ";
        Boolean saved=null;
        for(String line:text.split("\n")){
            if(line.equals(prefix+"ENABLED"))saved=true;
            if(line.equals(prefix+"DISABLED"))saved=false;
        }
        final List<String> labels=new ArrayList<>(),ids=new ArrayList<>(),targets=new ArrayList<>();final List<Boolean> states=new ArrayList<>();
        if(saved!=null&&FixtureActions.ready(requireContext())){
            labels.add("CRONCH Purple fixture → "+(saved?"enabled":"disabled"));ids.add(FixtureActions.OVERLAY);targets.add(FixtureActions.TARGET);states.add(saved);
        }
        for(String line:text.split("\\n")){
            String[] cells=line.split(" \\| ",-1);
            if(cells.length!=3||(!cells[2].equals("ENABLED")&&!cells[2].equals("DISABLED")))continue;
            if(DeviceThemeCompiler.verifiedInstalled(requireContext(),cells[1],cells[0])){
                labels.add(cells[0]+" → "+cells[2]);ids.add(cells[1]);targets.add(cells[0]);states.add(cells[2].equals("ENABLED"));
            }
        }
        if(!labels.isEmpty())dialog.setPositiveButton("Restore verified overlay",(d,w)->new AlertDialog.Builder(requireContext())
            .setTitle("Restore one saved overlay state").setItems(labels.toArray(new String[0]),(dd,index)->{
                if(FixtureActions.OVERLAY.equals(ids.get(index)))FixtureActions.changeDialog(requireActivity(),states.get(index),()->{if(isAdded())scan(true);});
                else ThemeCompilerActions.apply(requireActivity(),ids.get(index),targets.get(index),states.get(index),()->{if(isAdded())scan(true);});
            }).setNegativeButton(android.R.string.cancel,null).show());
        else dialog.setPositiveButton(android.R.string.ok,null);
        dialog.show();
    }
    @Override public void onDestroyView(){if(managerFab!=null)managerFab.setStableActionAvailable(false);if(managerSheet!=null)managerSheet.setEventListener(null);generation++;if(eligibilityWorker!=null){eligibilityWorker.shutdownNow();eligibilityWorker=null;}eligibility.clear();eligibilitySnapshot=null;eligibilityBackend=null;managerRows=Collections.emptyList();bulkPending=false;root=null;managerFab=null;managerSheet=null;managerList=null;selectAllMenu=null;clearMenu=null;selections.clear();checking.clear();super.onDestroyView();}
}
