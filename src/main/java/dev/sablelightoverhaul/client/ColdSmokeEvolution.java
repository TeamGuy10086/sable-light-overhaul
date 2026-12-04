package dev.sablelightoverhaul.client;
/** Branch-local opt-in material only. Particle motion, count, alpha envelope and ownership stay unchanged. */
public final class ColdSmokeEvolution {
 public static final int VARIANTS=4,FRAMES=16,SUBFRAMES=32;
 private static final boolean ENABLED=Boolean.getBoolean("slo.coldSmokeEvolution");
 private ColdSmokeEvolution(){}
 public static boolean enabled(){return ENABLED;}
 public static int frameUnits(double seconds,int seed){
  if(!Double.isFinite(seconds)||seconds<=0)return 0;
  double rate=.65+.20*((seed&63)/63.0);
  return Math.clamp((int)Math.round((FRAMES-1)*SUBFRAMES*-Math.expm1(-seconds*rate)),0,(FRAMES-1)*SUBFRAMES);
 }
 /** Cold family U seed remains -64..-127; time travels in a separate V band, not a thermal seed. */
 public static float timeBand(double seconds,int seed,boolean thick){return 8+4*frameUnits(seconds,seed)+(thick?2:0);}
}
