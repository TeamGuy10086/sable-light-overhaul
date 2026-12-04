package dev.sablelightoverhaul.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Snapshot per shot; never aliases the tank/big-cannon effect groups. */
public final class SmoothboreMuzzleConfig {
    private SmoothboreMuzzleConfig(){}
    public static ModConfigSpec.BooleanValue ENABLED;
    public static ModConfigSpec.IntValue PUFFS;
    public static ModConfigSpec.DoubleValue SCALE,HOT_SECONDS,LIFE,SPREAD,TRAVEL,OPACITY,SPIN;
    public static void define(ModConfigSpec.Builder b){
        b.push("particles.muzzle.airPatrolSmoothbore");
        ENABLED=b.comment("空巡专用短厚炮口效果；只控制专用客户端入口，不改变其他炮口组。").define("enabled",true);
        PUFFS=b.comment("每发释放烟团数，独立世界空间，不进行物理碰撞。").defineInRange("puffs",12,0,64);
        SCALE=b.comment("全效果尺寸倍率；调用方另提供炮口口径（全直径，格）。").defineInRange("scale",1.0,.1,8);
        HOT_SECONDS=b.comment("初始热端持续秒数；仅最初0.10秒亮芯跟随逐帧炮口，其余烟团从出生起独立。").defineInRange("hotSeconds",.18,.05,1.5);
        LIFE=b.comment("释放烟团平均寿命，秒；各团随机差分。").defineInRange("smokeSeconds",1.8,.2,10);
        SPREAD=b.comment("烟团径向展开距离，炮口直径的倍数。").defineInRange("spread",1.4,0,8);
        TRAVEL=b.comment("烟气向前的总行程，炮口直径的倍数；快速减速。").defineInRange("travel",1.8,0,12);
        OPACITY=b.comment("烟气透明度；中心先淡出，边缘缓慢消散。").defineInRange("opacity",.58,0,1);
        SPIN=b.comment("翻卷自旋，弧度每秒；随后减速，初始角度随机。").defineInRange("spin",.8,0,8);
        b.pop(3);
    }
    public record Settings(int puffs,double scale,double hot,double life,double spread,double travel,double opacity,double spin){}
    public static Settings snapshot(){return new Settings(PUFFS.get(),SCALE.get(),HOT_SECONDS.get(),LIFE.get(),SPREAD.get(),TRAVEL.get(),OPACITY.get(),SPIN.get());}
}
