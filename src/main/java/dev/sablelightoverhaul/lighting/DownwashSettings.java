package dev.sablelightoverhaul.lighting;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;

/** Per-generator settings. Distances are the near/full and far/minimum strength knots, in blocks. */
public record DownwashSettings(double width,double sizeScale,double countScale,double maxStrength,
        double nearDistance,double minStrength,double farDistance,
        boolean terrainColor,boolean perParticleColor,boolean followGround,boolean hideModel) {
    public static final DownwashSettings DEFAULT=new DownwashSettings(6,1,1,1,1,0,30,true,true,true,false);
    private static final String[] KEYS={"Width","SizeScale","CountScale","MaxStrength","NearDistance","MinStrength","FarDistance"};
    public DownwashSettings {
        range(width,.1,128);range(sizeScale,.05,8);range(countScale,0,16);range(maxStrength,0,8);
        range(nearDistance,0,255);range(minStrength,0,8);range(farDistance,.01,256);
        if(minStrength>maxStrength||farDistance<=nearDistance)throw new IllegalArgumentException("downwash strength/distance order");
    }
    private static void range(double n,double min,double max){if(!Double.isFinite(n)||n<min||n>max)throw new IllegalArgumentException("downwash parameter range");}
    public double[] numbers(){return new double[]{width,sizeScale,countScale,maxStrength,nearDistance,minStrength,farDistance};}
    public double strength(double distance){
        double t=Math.clamp((distance-nearDistance)/(farDistance-nearDistance),0,1);
        return maxStrength+(minStrength-maxStrength)*t*t*(3-2*t);
    }
    public CompoundTag save(){
        var tag=new CompoundTag();var n=numbers();for(int i=0;i<n.length;i++)tag.putDouble(KEYS[i],n[i]);
        tag.putBoolean("TerrainColor",terrainColor);tag.putBoolean("PerParticleColor",perParticleColor);
        tag.putBoolean("FollowGround",followGround);tag.putBoolean("HideModel",hideModel);return tag;
    }
    public static DownwashSettings load(CompoundTag tag){
        if(tag.isEmpty())return DEFAULT;
        var n=DEFAULT.numbers();for(int i=0;i<n.length;i++)if(tag.contains(KEYS[i],99))n[i]=tag.getDouble(KEYS[i]);
        try{return new DownwashSettings(n[0],n[1],n[2],n[3],n[4],n[5],n[6],
            flag(tag,"TerrainColor",true),flag(tag,"PerParticleColor",true),flag(tag,"FollowGround",true),flag(tag,"HideModel",false));
        }catch(IllegalArgumentException invalid){return DEFAULT;}
    }
    private static boolean flag(CompoundTag t,String key,boolean fallback){return t.contains(key)?t.getBoolean(key):fallback;}
    public void write(RegistryFriendlyByteBuf buf){for(double n:numbers())buf.writeDouble(n);buf.writeByte((terrainColor?1:0)|(perParticleColor?2:0)|(followGround?4:0)|(hideModel?8:0));}
    public static DownwashSettings read(RegistryFriendlyByteBuf buf){
        double[] n=new double[7];for(int i=0;i<n.length;i++)n[i]=buf.readDouble();int flags=buf.readUnsignedByte();
        return new DownwashSettings(n[0],n[1],n[2],n[3],n[4],n[5],n[6],(flags&1)!=0,(flags&2)!=0,(flags&4)!=0,(flags&8)!=0);
    }
}
