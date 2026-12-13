package dev.sablelightoverhaul.client;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;

final class MeteorSettings {
    static DoubleValue speed, brightness, rainSpeed, density, length, width, mainHeight, trail, fragmentTrail;
    static ModConfigSpec.IntValue height;
    static void define(ModConfigSpec.Builder b) {
        b.push("weatherEvents").push("meteorShower");
        speed=b.comment("**整场播放速度**，本机倍速，下次触发生效。1 倍为 120 秒，2 倍为 60 秒。").defineInRange("speed",1.,.25,4.);
        brightness=b.comment("**整体亮度**，同时调整流星群、主碎片和星尘的亮度倍率，0 隐藏。").defineInRange("brightness",1.,0.,3.);
        b.push("rain");
        rainSpeed=b.comment("**小流星速度**，高空流星飞行速度倍率，下次触发生效。").defineInRange("speed",1.,.25,4.);
        height=b.comment("**高空层高度（格）**，相对触发点的平均终点高度，保留原有上下浮动。").defineInRange("height",4096,1024,12288);
        density=b.comment("**小流星密度**，0 关闭高空群，1 保持原密度，最高 2 倍。").defineInRange("density",1.,0.,2.);
        length=b.comment("**小流星尾迹长度**，限制在每颗已经飞过的距离内。").defineInRange("length",1.,.1,3.);
        width=b.comment("**小流星尾迹宽度**，只影响高空层。").defineInRange("width",1.,.25,3.);
        b.pop().push("comet");
        mainHeight=b.comment("**主碎片高度倍率**，以触发点为基准，子碎片与星尘一同升降。").defineInRange("heightScale",1.,.25,2.);
        trail=b.comment("**主彗尾长度**，通过余辉保留时间控制，默认 52 动画秒。").defineInRange("trail",1.,.1,2.);
        fragmentTrail=b.comment("**子碎片尾迹长度**，默认保留 18 动画秒。").defineInRange("fragmentTrail",1.,.1,2.);
        b.pop().pop().pop();
    }
}
