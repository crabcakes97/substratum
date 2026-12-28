package projekt.substratum.modernoms;
import java.util.Arrays;
public final class CronchTonalPaletteTest1033 {
    static int n;
    static void check(boolean result,String label){n++;if(!result)throw new AssertionError(label);}
    static double lin(int x){double v=x/255.;return v<=0.04045?v/12.92:Math.pow((v+0.055)/1.055,2.4);}
    static double luminance(int x){return .2126*lin((x>>>16)&255)+.7152*lin((x>>>8)&255)+.0722*lin(x&255);}
    public static void main(String[] a){
        check(CronchTonalPalette.parse("FF77B7")==0xffff77b7,"seed parser");
        check(CronchTonalPalette.hex(CronchTonalPalette.parse("#42c878")).equals("#42C878"),"hex normalization");
        for(String bad:new String[]{"","#123","#GG0000","##FF00FF","#12345678","1 23456"}){
            boolean failed=false;try{CronchTonalPalette.parse(bad);}catch(IllegalArgumentException e){failed=true;}check(failed,"invalid seed");
        }
        for(int seed:new int[]{0xff7148a4,0xff4c9dff,0xffff77b7,0xff42c878,0xffffc04c,0xff000000,0xffffffff,0xff112233})
            for(CronchTonalPalette.Style style:CronchTonalPalette.Style.values())
                for(int saturation:new int[]{0,100,150})
                    for(int light:new int[]{-20,0,20}){
                        int[][] p=CronchTonalPalette.derive(seed,style,saturation,100,light);
                        check(p.length==5&&Arrays.deepEquals(p,CronchTonalPalette.derive(seed,style,saturation,100,light)),"five deterministic tone families");
                        for(int[] row:p){
                            check(row.length==13&&row[0]==0xffffffff&&row[12]==0xff000000,"13 tones with fixed endpoints");
                            for(int color:row){
                                int ink=CronchTonalPalette.contrastInk(color);double l=luminance(color),i=luminance(ink);
                                check((color>>>24)==255&&(ink==0xff000000||ink==0xffffffff)&&(Math.max(l,i)+.05)/(Math.min(l,i)+.05)>=4.5,"opaque gamut and accessible contrast");
                                if(style==CronchTonalPalette.Style.MONOCHROME)check((color&255)==((color>>8)&255)&&(color&255)==((color>>16)&255),"monochrome grayscale");
                            }
                        }
                    }
        int seed=0xff7148a4;
        check(!Arrays.deepEquals(CronchTonalPalette.derive(seed,CronchTonalPalette.Style.TONAL,100,100,0),CronchTonalPalette.derive(seed,CronchTonalPalette.Style.EXPRESSIVE,100,100,0)),"style changes tones");
        check(!Arrays.equals(CronchTonalPalette.derive(seed,CronchTonalPalette.Style.TONAL,100,0,0)[4],CronchTonalPalette.derive(seed,CronchTonalPalette.Style.TONAL,100,150,0)[4]),"background chroma affects neutral");
        check(luminance(CronchTonalPalette.derive(seed,CronchTonalPalette.Style.TONAL,100,100,20)[0][7])>luminance(CronchTonalPalette.derive(seed,CronchTonalPalette.Style.TONAL,100,100,-20)[0][7]),"lightness moves selected tone");
        System.out.println("PASS "+n+" independent local tone/gamut/style/contrast assertions");
    }
}
