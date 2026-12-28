/* CRONCH Labs, GPL-3.0-or-later. Independent local tonal palette. */
package projekt.substratum.modernoms;
import java.util.Locale;

/** Independent Oklab/Oklch tonal derivation, not Android Monet's proprietary
 * device-selected palette. Uses standard OKLab formulas and gamut reduction. */
public final class CronchTonalPalette {
    private CronchTonalPalette() {}
    public static final int[] SLOTS={0,10,50,100,200,300,400,500,600,700,800,900,1000};
    public static final String[] GROUPS={"Accent 1","Accent 2","Accent 3","Neutral 1","Neutral 2"};
    public enum Style { TONAL, VIBRANT, EXPRESSIVE, MONOCHROME }
    public static int parse(String hex){
        if(hex==null||!hex.matches("#?[0-9A-Fa-f]{6}"))throw new IllegalArgumentException("Use six hexadecimal digits (#RRGGBB)");
        return 0xff000000|Integer.parseInt(hex.charAt(0)=='#'?hex.substring(1):hex,16);
    }
    public static String hex(int rgb){return String.format(Locale.ROOT,"#%06X",rgb&0xffffff);}
    private static double bound(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}
    private static double linear(int x){double c=x/255.0;return c<=0.04045?c/12.92:Math.pow((c+0.055)/1.055,2.4);}
    private static int srgb(double v){v=bound(v,0,1);return (int)Math.round(255*(v<=0.0031308?12.92*v:1.055*Math.pow(v,1.0/2.4)-0.055));}
    private static double[] toLab(int rgb){
        double r=linear((rgb>>16)&255),g=linear((rgb>>8)&255),b=linear(rgb&255);
        double l=Math.cbrt(0.4122214708*r+0.5363325363*g+0.0514459929*b);
        double m=Math.cbrt(0.2119034982*r+0.6806995451*g+0.1073969566*b);
        double s=Math.cbrt(0.0883024619*r+0.2817188376*g+0.6299787005*b);
        return new double[]{0.2104542553*l+0.7936177850*m-0.0040720468*s,
            1.9779984951*l-2.4285922050*m+0.4505937099*s,
            0.0259040371*l+0.7827717662*m-0.8086757660*s};
    }
    private static double[] linearRgb(double light,double chroma,double hue){
        double a=chroma*Math.cos(hue),b=chroma*Math.sin(hue);
        double l=light+0.3963377774*a+0.2158037573*b;
        double m=light-0.1055613458*a-0.0638541728*b;
        double s=light-0.0894841775*a-1.2914855480*b;
        l*=l*l;m*=m*m;s*=s*s;
        return new double[]{4.0767416621*l-3.3077115913*m+0.2309699292*s,
            -1.2684380046*l+2.6097574011*m-0.3413193965*s,
            -0.0041960863*l-0.7034186147*m+1.7076147010*s};
    }
    private static boolean inGamut(double[] rgb){for(double channel:rgb)if(channel< -0.000001||channel>1.000001)return false;return true;}
    private static int color(double light,double chroma,double hue){
        if(light<=0)return 0xff000000;if(light>=1)return 0xffffffff;
        double lo=0,hi=chroma;
        if(!inGamut(linearRgb(light,chroma,hue)))for(int j=0;j<20;j++){
            double mid=(lo+hi)/2;if(inGamut(linearRgb(light,mid,hue)))lo=mid;else hi=mid;
        }else lo=chroma;
        double[] rgb=linearRgb(light,lo,hue);
        return 0xff000000|srgb(rgb[0])<<16|srgb(rgb[1])<<8|srgb(rgb[2]);
    }
    /** 5 families x 13 tonal shades. Chroma and background chroma are percentage
     * controls (0..150), light offset -20..20 applies only to intermediate tones. */
    public static int[][] derive(int seed,Style style,int accent,int neutral,int light){
        if(style==null)style=Style.TONAL;
        double[] lab=toLab(seed);
        double h=Math.atan2(lab[2],lab[1]),base=bound(Math.hypot(lab[1],lab[2]),0.035,0.25);
        double a=bound(accent,0,150)/100.0,n=bound(neutral,0,150)/100.0;
        double[] c={base*0.85*a,base*0.43*a,base*0.65*a,0.018*n,0.035*n};
        double[] hue={h,h,h+Math.PI/3,h,h};
        if(style==Style.VIBRANT){c[0]*=1.4;c[1]*=1.2;c[2]*=1.25;hue[2]=h+Math.PI/2;}
        else if(style==Style.EXPRESSIVE){hue[0]=h+Math.PI/3;hue[1]=h+Math.PI*2/3;hue[2]=h-Math.PI/2;c[0]*=1.1;}
        else if(style==Style.MONOCHROME){for(int i=0;i<c.length;i++)c[i]=0;}
        int[][] out=new int[GROUPS.length][SLOTS.length];
        double bias=bound(light,-20,20)/100.0;
        for(int g=0;g<out.length;g++)for(int t=0;t<SLOTS.length;t++){
            double l=1.0-SLOTS[t]/1000.0;
            // Lightness bias is smoothly damped at both endpoints.
            l=bound(l+bias*4*l*(1-l),0,1);
            out[g][t]=color(l,bound(c[g],0,0.4),hue[g]);
        }
        return out;
    }
    public static int contrastInk(int rgb){
        double luminance=0.2126*linear((rgb>>16)&255)+0.7152*linear((rgb>>8)&255)+0.0722*linear(rgb&255);
        return ((luminance+0.05)/0.05)>=(1.05/(luminance+0.05))?0xff000000:0xffffffff;
    }
}
