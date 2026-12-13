package dev.sablelightoverhaul.meteor;

import java.util.function.DoubleSupplier;

final class MeteorNight {
    static boolean eligible(long clock, long previous, int players) {
        return players>0 && isNight(clock) && Math.floorDiv(clock,24000L)!=previous;
    }
    static boolean isNight(long clock) {
        long phase=Math.floorMod(clock,24000L);
        return phase>=13000 && phase<23000;
    }
    record Roll(int player,boolean comet) {}
    static Roll select(int players,double chance,double cometChance,DoubleSupplier random) {
        if(players<=0 || random.getAsDouble()*100>=chance)return null;
        boolean comet=random.getAsDouble()*100<cometChance;
        return new Roll((int)(random.getAsDouble()*players),comet);
    }
}
