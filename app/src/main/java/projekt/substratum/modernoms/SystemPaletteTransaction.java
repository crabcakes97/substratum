/* CRONCH Labs, GPL-3.0-or-later. Journaled system preference transactions. */
package projekt.substratum.modernoms;
import java.util.Objects;

/** Separate storage/ownership from ordinary Poultry Overlay Engine requests.
 * No arbitrary overlay toggle or install action is exposed. */
public final class SystemPaletteTransaction {
    public static final class Snapshot {
        public final String value,palette,backend,error;
        public Snapshot(String value,String palette,String backend,String error){this.value=value;this.palette=palette;this.backend=backend;this.error=error;}
        public boolean ready(){return error==null&&value!=null&&palette!=null&&backend!=null;}
    }
    public static final class Record {
        public final String original,applied,originalPalette;
        public Record(String original,String applied,String originalPalette){this.original=original;this.applied=applied;this.originalPalette=originalPalette;}
    }
    public interface Backend {
        Snapshot inspect();
        boolean compareAndWrite(String before,String desired);
        default Snapshot await(String expected,String previousPalette){return inspect();}
    }
    public interface Journal {
        Record get();
        boolean save(Record record);
        boolean clear();
    }
    public final Backend backend;
    public final Journal journal;
    public SystemPaletteTransaction(Backend backend,Journal journal){this.backend=backend;this.journal=journal;}
    public String apply(int sdk,Snapshot preview,String seed,String style){
        if(journal.get()!=null)return "Restore the previous CULR system palette before applying another";
        Snapshot fresh=backend.inspect();
        if(!fresh.ready())return "Unavailable: "+fresh.error;
        if(preview==null||!preview.ready()||!Objects.equals(preview.value,fresh.value)||!Objects.equals(preview.palette,fresh.palette)||!Objects.equals(preview.backend,fresh.backend))
            return "System palette changed since inspection; refresh and confirm again";
        String desired;
        try{desired=SystemPalettePolicy.propose(fresh.value,sdk,seed,style);}catch(IllegalArgumentException e){return "Unavailable: "+e.getMessage();}
        if(Objects.equals(SystemPalettePolicy.parse(fresh.value),SystemPalettePolicy.parse(desired)))return "That system preset is already selected";
        if(!journal.save(new Record(fresh.value,desired,fresh.palette)))return "Cannot save original palette; nothing changed";
        boolean accepted=backend.compareAndWrite(fresh.value,desired);
        Snapshot after=backend.await(desired,fresh.palette);
        if(Objects.equals(after.value,desired)){
            if(accepted&&after.ready()&&!Objects.equals(after.palette,fresh.palette))return "Verified system setting and changed Android color resources • restore available";
            return "System setting read back; color change not yet verified. Refresh or restore.";
        }
        if(Objects.equals(after.value,fresh.value)&&after.ready()){
            return journal.clear()?"System setting unchanged; no active CULR change":"System setting unchanged; retained recovery record";
        }
        return "System result uncertain or changed externally; recovery record retained, no automatic overwrite";
    }
    public String status(Snapshot fresh){
        Record record=journal.get();
        if(record==null)return fresh.ready()?"AOSP-compatible palette detected • direct apply available":"Unavailable: "+fresh.error;
        if(!fresh.ready())return "Saved restore record • "+fresh.error;
        if(Objects.equals(fresh.value,record.original))return "Original setting present • clear record with Restore";
        if(!Objects.equals(fresh.value,record.applied))return "System setting changed elsewhere • CULR will not overwrite it";
        return Objects.equals(fresh.palette,record.originalPalette)?"Preset read back; Android color resources unchanged/unverified":"System setting matched and Android color resources changed • restore available";
    }
    public String restore(){
        Record record=journal.get();if(record==null)return "No saved CULR system palette";
        Snapshot fresh=backend.inspect();
        if(!fresh.ready())return "Unavailable: "+fresh.error+"; restore retained";
        if(Objects.equals(record.original,fresh.value))return journal.clear()?(Objects.equals(fresh.palette,record.originalPalette)?"Original setting and colors verified":"Original setting verified; colors may be different because wallpaper changed"):"Original setting present; journal clear failed";
        if(!Objects.equals(record.applied,fresh.value))return "System setting has changed outside CULR; restore refused, original retained";
        boolean accepted=backend.compareAndWrite(record.applied,record.original);
        Snapshot after=backend.await(record.original,fresh.palette);
        if(Objects.equals(after.value,record.original)&&after.ready()){
            if(!accepted||!Objects.equals(after.palette,record.originalPalette))return "Original setting verified; color readback pending, restore record retained";
            if(!journal.clear())return "Original system setting verified; journal clear failed";
            return "Original setting and Android colors verified";
        }
        return "Restore not verified; recovery record retained, no second write";
    }
}
