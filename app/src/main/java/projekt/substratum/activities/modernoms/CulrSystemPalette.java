/* CRONCH Labs, GPL-3.0-or-later. Android system palette adapter. */
package projekt.substratum.activities.modernoms;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Process;
import java.util.*;
import projekt.substratum.modernoms.*;

/** Uses the framework/theme-picker's seed/style setting through the platform
 * settings command and the owner's already-authorized transport. It never
 * fabricates framework resources, changes native overlays or modifies policy. */
final class CulrSystemPalette {
    static final String[] FAMILIES={"system_accent1","system_accent2","system_accent3","system_neutral1","system_neutral2"};
    private static final int[] TONES={10,50,100,200,300,400,500,600,700,800,900,1000};
    private static final Object TRANSACTION_LOCK=new Object();
    private final Context context;
    private final SystemPaletteTransaction engine;
    private volatile SystemPaletteTransaction.Snapshot last;
    CulrSystemPalette(Context c){
        context=c.getApplicationContext();
        SharedPreferences p=context.getSharedPreferences("culr_system_palette_journal_v1",Context.MODE_PRIVATE);
        engine=new SystemPaletteTransaction(new SystemPaletteTransaction.Backend(){
            public SystemPaletteTransaction.Snapshot inspect(){return last=inspectNative();}
            public boolean compareAndWrite(String before,String desired){
                if(!SystemPalettePolicy.transition(before,desired,Build.VERSION.SDK_INT))return false;
                OmsReadOnlyProbe.Result r=OmsReadOnlyProbe.paletteCommand("culr put 0 "+SystemPalettePolicy.encode(before)+" "+SystemPalettePolicy.encode(desired),0);
                return r.code==0;
            }
            @Override public SystemPaletteTransaction.Snapshot await(String expected,String previous){
                long deadline=android.os.SystemClock.elapsedRealtime()+10000;
                String previousSample=null;
                for(int attempt=0;attempt<10&&android.os.SystemClock.elapsedRealtime()<deadline;attempt++){
                    OmsReadOnlyProbe.Result setting=OmsReadOnlyProbe.paletteCommand("culr get 0",0);
                    if(setting.code!=0||!expected.equals(SystemPalettePolicy.outputValue(setting.out)))break;
                    String sample=systemFingerprint();
                    if(sample!=null&&!sample.equals(previous)&&sample.equals(previousSample))break;
                    previousSample=sample;
                    try{Thread.sleep(600);}catch(InterruptedException interrupted){Thread.currentThread().interrupt();break;}
                }
                return last=inspectNative();
            }
        },new SystemPaletteTransaction.Journal(){
            public SystemPaletteTransaction.Record get(){
                if(!p.contains("original"))return null;
                return new SystemPaletteTransaction.Record(p.getString("original",""),p.getString("applied",""),p.getString("original_colors",""));
            }
            public boolean save(SystemPaletteTransaction.Record r){return p.edit().putString("original",r.original).putString("applied",r.applied).putString("original_colors",r.originalPalette).commit();}
            public boolean clear(){return p.edit().clear().commit();}
        });
    }
    static Integer color(Context c,int group,int tone){
        try{int id=c.getResources().getIdentifier(FAMILIES[group]+"_"+tone,"color","android");return id==0?null:c.getResources().getColor(id,null);}
        catch(Exception e){return null;}
    }
    private String systemFingerprint(){
        StringBuilder result=new StringBuilder();
        for(int group=0;group<FAMILIES.length;group++){
            OmsReadOnlyProbe.Result sample=OmsReadOnlyProbe.paletteCommand("culr lookup 0 "+group,0);
            String color=sample.code==0?SystemPalettePolicy.observedColor(sample.out):null;
            if(color==null)return null;result.append(color);
        }
        return result.toString();
    }
    private String fingerprint(){
        StringBuilder b=new StringBuilder();
        for(int group=0;group<FAMILIES.length;group++)for(int tone:TONES){
            Integer actual=color(context,group,tone);
            if(actual==null)return null; b.append(String.format(Locale.ROOT,"%08X",actual));
        }
        return b.toString();
    }
    private SystemPaletteTransaction.Snapshot unavailable(String why){return new SystemPaletteTransaction.Snapshot(null,null,OmsReadOnlyProbe.backend(),why);}
    private SystemPaletteTransaction.Snapshot inspectNative(){
        if(Process.myUid()/100000!=0)return unavailable("Only primary Android user 0 is supported");
        if(Build.VERSION.SDK_INT<31||Build.VERSION.SDK_INT>37)return unavailable("Android version outside QA matrix");
        OmsReadOnlyProbe.Result identity=OmsReadOnlyProbe.paletteIdentity();
        if(!OmsReadOnlyProbe.uidAccepted(identity.code,identity.out))return unavailable("Root or Shizuku UID not verified (exit "+identity.code+")");
        OmsReadOnlyProbe.Result user=OmsReadOnlyProbe.paletteCommand("culr current 0",0);
        if(user.code!=0||!"0".equals(user.out.trim()))return unavailable("Current Android user not verified as 0");
        OmsReadOnlyProbe.Result profiles=OmsReadOnlyProbe.paletteCommand("culr users 0",0);
        if(profiles.code!=0||!SystemPalettePolicy.singlePrimaryUser(profiles.out))return unavailable("Multiple users or managed profiles; no device-wide palette write");
        OmsReadOnlyProbe.Result inventory=OmsReadOnlyProbe.paletteInventory(0);
        List<OmsInventory.Entry> entries=OmsInventory.parse(0,inventory.code,inventory.out);
        if(inventory.code!=0||!SystemPalettePolicy.compatibleInventory(entries))
            return unavailable("AOSP palette inventory unavailable or conflicting custom framework overlays active");
        OmsReadOnlyProbe.Result setting=OmsReadOnlyProbe.paletteCommand("culr get 0",0);
        if(setting.code!=0)return unavailable("Android color preference not readable through this transport");
        String raw=SystemPalettePolicy.outputValue(setting.out),why=SystemPalettePolicy.unsupported(raw,Build.VERSION.SDK_INT);
        String colors=systemFingerprint();
        if(why!=null)return unavailable(why);
        // AOSP ThemeOverlayApplier can also reconcile font, icon and shape
        // categories. Refuse an inconsistent unrelated overlay rather than
        // indirectly turning it off (or a declared-but-disabled one on).
        Map<String,String> activeCategories=new HashMap<>();
        long deadline=android.os.SystemClock.elapsedRealtime()+30000;int inspected=0;
        for(OmsInventory.Entry e:entries){
            if(e.state!=OmsInventory.State.ENABLED)continue;
            if("android".equals(e.target)&&"com.android.systemui".equals(e.packageName)&&Arrays.asList("neutral","accent","dynamic").contains(e.fabricatedName))continue;
            if(++inspected>120||android.os.SystemClock.elapsedRealtime()>deadline)return unavailable("Overlay-category inspection exceeded safe bound");
            OmsReadOnlyProbe.Result result=OmsReadOnlyProbe.paletteCategory(e.identifier());
            String category=result.out.trim();
            if(result.code!=0||!SystemPalettePolicy.categoryPreserved(raw,e.identifier(),category))
                return unavailable("An active overlay category could conflict with Android color selection: "+e.identifier());
            if(SystemPalettePolicy.managedCategory(category)&&activeCategories.put(category,e.identifier())!=null)
                return unavailable("Multiple active overlays share a managed theme category");
        }
        if(!SystemPalettePolicy.declaredCategoriesPresent(raw,activeCategories))
            return unavailable("Existing non-color theme preference and active overlays differ");
        if(colors==null)return unavailable("Independent Android tonal resource lookup unavailable on this ROM");
        return new SystemPaletteTransaction.Snapshot(raw,colors,OmsReadOnlyProbe.backend(),null);
    }
    SystemPaletteTransaction.Snapshot inspect(){synchronized(TRANSACTION_LOCK){try(OmsReadOnlyProbe.Session ignored=OmsReadOnlyProbe.pin()){return engine.backend.inspect();}}}
    SystemPaletteTransaction.Snapshot latest(){return last==null?inspect():last;}
    String status(SystemPaletteTransaction.Snapshot s){return engine.status(s);}
    boolean hasRecord(){return engine.journal.get()!=null;}
    String apply(SystemPaletteTransaction.Snapshot preview,String seed,String style){
        synchronized(TRANSACTION_LOCK){try(OmsReadOnlyProbe.Session ignored=OmsReadOnlyProbe.pin()){return engine.apply(Build.VERSION.SDK_INT,preview,seed,style);}}
    }
    String restore(){synchronized(TRANSACTION_LOCK){try(OmsReadOnlyProbe.Session ignored=OmsReadOnlyProbe.pin()){return engine.restore();}}}
}
