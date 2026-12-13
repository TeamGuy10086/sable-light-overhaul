package dev.sablelightoverhaul.client;

/** 75% cubes in three scales, 15% bricks, 10% silhouette accents. */
final class DebrisShapeMix {
    static int model(int roll) {
        check(roll);
        if (roll<75) return 0;
        if (roll<90) return 1;
        if (roll<92) return 2;
        if (roll<94) return 3;
        if (roll<96) return 4;
        if (roll<97) return 5;
        if (roll<98) return 6;
        return 7;
    }
    static float scale(int roll) {
        check(roll);
        if(roll<25) return .55f;
        if(roll<50) return .80f;
        return 1f;
    }
    private static void check(int roll) {
        if(roll<0 || roll>=100)throw new IllegalArgumentException("Fragment roll outside [0,100)");
    }
}
