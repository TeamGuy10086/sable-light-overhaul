package dev.sablelightoverhaul.client;

/** Preserve white-hot cores and legacy brightness while changing the outer hue. */
final class PlasmaPalette {
    static final int DEFAULT=0xff2810;
    private PlasmaPalette(){}
    static int tint(int color,int outer){
        if(outer==DEFAULT)return color;
        double r=(color>>16)&255,g=(color>>8)&255,b=color&255;
        double value=Math.max(r,Math.max(g,b)),white=Math.min(r,Math.min(g,b))/Math.max(1,value);
        int result=0;
        for(int shift:new int[]{16,8,0}){
            double hue=((outer>>shift)&255)/255.;
            result|=((int)Math.round(value*(white+(1-white)*hue)))<<shift;
        }
        return result;
    }
}
