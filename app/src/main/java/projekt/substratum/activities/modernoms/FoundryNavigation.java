/* CRONCH Labs, GPL-3.0-or-later. Six independent modern destinations. */
package projekt.substratum.activities.modernoms;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import projekt.substratum.R;

/** A responsive six-destination bar, not a sixth item in BottomNavigationView. */
public final class FoundryNavigation extends LinearLayout {
    private final int[] ids={R.id.tab_themes,R.id.tab_overlay_manager,R.id.tab_priorities,R.id.tab_profiles,R.id.tab_settings,R.id.tab_culr_forge};
    private final int[] icons={R.drawable.foundry_nav_themes,R.drawable.foundry_nav_manager,R.drawable.foundry_nav_priorities,R.drawable.foundry_nav_profiles,R.drawable.foundry_nav_settings,R.drawable.foundry_crucible};
    private final String[] labels={"Themes","Manager","Priorities","Profiles","Settings","CULR FORGE"};
    private final ImageView[] pictures=new ImageView[6];
    private final TextView[] titles=new TextView[6];
    private final LinearLayout[] cells=new LinearLayout[6];
    private int current=R.id.tab_themes, columns=0;
    private java.util.function.IntConsumer listener;
    public FoundryNavigation(Context context,AttributeSet attrs){super(context,attrs);setOrientation(VERTICAL);setSaveEnabled(false);buildCells();layoutCells(6);}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    public void setListener(java.util.function.IntConsumer value){listener=value;}
    public int selected(){return current;}
    public void select(int id,boolean notify){
        boolean valid=false;for(int key:ids)if(key==id)valid=true;
        if(!valid)id=R.id.tab_themes;
        boolean changed=current!=id;current=id;paint();
        if(notify&&changed&&listener!=null)listener.accept(current);
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        int width=View.MeasureSpec.getSize(widthSpec);
        int desired=projekt.substratum.modernoms.FoundryNavigationPlan.columns(width,getResources().getDisplayMetrics().density,getResources().getConfiguration().fontScale);
        if(columns!=desired)layoutCells(desired);
        super.onMeasure(widthSpec,heightSpec);
    }
    private void layoutCells(int count){
        columns=count;
        for(LinearLayout cell:cells)if(cell.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)cell.getParent()).removeView(cell);
        removeAllViews();LinearLayout row=null;
        for(int i=0;i<ids.length;i++){
            if(i%columns==0){row=new LinearLayout(getContext());row.setOrientation(HORIZONTAL);addView(row,new LayoutParams(-1,-2));}
            titles[i].setTextSize(columns==6?10:12);
            row.addView(cells[i],new LayoutParams(0,-2,1f));
        }
    }
    private void buildCells(){
        for(int i=0;i<ids.length;i++){
            final int key=ids[i];
            LinearLayout cell=new LinearLayout(getContext());cell.setId(key);cell.setOrientation(VERTICAL);cell.setGravity(Gravity.CENTER);cell.setMinimumHeight(dp(64));cell.setPadding(dp(1),dp(5),dp(1),dp(5));
            cell.setFocusable(true);cell.setClickable(true);cell.setContentDescription(labels[i]);
            android.util.TypedValue attr=new android.util.TypedValue();getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground,attr,true);
            if(attr.resourceId!=0)cell.setBackgroundResource(attr.resourceId);
            cell.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(v,info);info.setClassName("android.widget.RadioButton");info.setCheckable(true);info.setChecked(current==key);}});
            ImageView image=new ImageView(getContext());image.setImageResource(icons[i]);image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);image.setPadding(dp(12),dp(4),dp(12),dp(4));image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            cell.addView(image,new LayoutParams(dp(52),dp(32)));
            TextView label=new TextView(getContext());label.setGravity(Gravity.CENTER);label.setText(labels[i]);label.setTextSize(10);label.setMaxLines(2);label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            cell.addView(label,new LayoutParams(-1,-2));
            cell.setOnClickListener(v->select(key,true));
            cells[i]=cell;pictures[i]=image;titles[i]=label;
        }
        paint();
    }
    public void paint(){
        Context c=getContext();boolean local=FoundryLocalAppearance.requested(c);
        int primary=FoundryLocalAppearance.color(c,local?R.color.foundry_primary:R.color.foundry_primary_container);
        int selectedInk=projekt.substratum.modernoms.CronchTonalPalette.contrastInk(primary);
        int ink=FoundryLocalAppearance.color(c,R.color.foundry_on_surface),dim=FoundryLocalAppearance.color(c,R.color.foundry_on_variant);
        setBackgroundColor(FoundryLocalAppearance.color(c,R.color.foundry_surface_container));
        for(int i=0;i<ids.length;i++){
            if(cells[i]==null)continue;
            boolean selected=current==ids[i];cells[i].setSelected(selected);
            GradientDrawable active=new GradientDrawable();active.setCornerRadius(dp(18));active.setColor(selected?primary:android.graphics.Color.TRANSPARENT);
            pictures[i].setBackground(active);pictures[i].setImageTintList(ColorStateList.valueOf(selected?selectedInk:dim));
            titles[i].setTextColor(selected?ink:dim);titles[i].setTypeface(null,selected?android.graphics.Typeface.BOLD:android.graphics.Typeface.NORMAL);
        }
    }
}
