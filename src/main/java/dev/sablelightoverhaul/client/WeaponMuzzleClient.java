package dev.sablelightoverhaul.client;
import dev.sablelightoverhaul.WeaponMuzzleModel;
import dev.sablelightoverhaul.api.ClientWeaponMuzzleApi.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector4f;

@EventBusSubscriber(modid="sablelightoverhaul",value=Dist.CLIENT)
public final class WeaponMuzzleClient {
    public static final int RING_SLOTS=8;
    private static final LinkedHashSet<Object> seen=new LinkedHashSet<>();
    private static final List<WeaponMuzzleParticle> cores=new ArrayList<>();
    private static final List<WeaponMuzzleSmoke> smoke=new ArrayList<>();
    private static int revision,cachedRevision=-1;
    private static double cachedTime=Double.NaN;private static Vec3 cachedEye;
    private static final List<Ring> rings=new ArrayList<>();
    private static SpriteSet sprites;
    private static ClientLevel world;private static int epoch,budget=48,shots;
    private static long budgetTick=Long.MIN_VALUE;
    private static final Vector4f[][] uniforms=new Vector4f[RING_SLOTS][3];
    static {for(int i=0;i<RING_SLOTS;i++)for(int lane=0;lane<3;lane++)uniforms[i][lane]=new Vector4f();}
    private WeaponMuzzleClient(){}
    static void sprites(SpriteSet value){sprites=value;}
    static double now(float partial){return ((double)ProjectileStreaks.visualTick()+partial)/20.;}
    private static void clearVisuals(){cores.forEach(Particle::remove);smoke.forEach(Particle::remove);cores.clear();smoke.clear();rings.clear();revision++;cachedTime=Double.NaN;}
    private static void clear(){clearVisuals();seen.clear();world=null;budgetTick=Long.MIN_VALUE;}
    private static void resetBudget(){if(budgetTick!=ProjectileStreaks.visualTick()){budgetTick=ProjectileStreaks.visualTick();budget=48;shots=0;cores.removeIf(p->!p.isAlive());smoke.removeIf(p->!p.isAlive());}}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();if(world!=mc.level||epoch!=ClientFlashes.visualEpoch() ){clear();return;}
        if(!ClientFlashes.effectsEnabled()){clearVisuals();return;}
        if(world==null||mc.isPaused())return;resetBudget();rings.removeIf(r->r.age(0)>=r.profile.ringLife);
    }
    public static boolean fire(ClientLevel level,Object id,long seed,double diameter,Profile profile,Source source){
        var mc=Minecraft.getInstance();if(level==null||level!=mc.level||!MuzzleClientConfig.SPEC.isLoaded())return false;
        boolean enabled=ClientFlashes.prepareEffects(level);
        if(world!=level||epoch!=ClientFlashes.visualEpoch()){clear();world=level;epoch=ClientFlashes.visualEpoch();}
        if(seen.contains(id))return true;
        if(enabled&&profile==Profile.AA_HEAVY_AUTOCANNON&&(sprites==null||!MuzzleParticleLayer.ribbonReady()))return false;
        seen.add(id);while(seen.size()>2048)seen.removeFirst();if(!enabled)return true;
        resetBudget();if(shots>=64)return true;shots++;
        float partial=mc.getTimer().getGameTimeDeltaPartialTick(false);var pose=source.sample(level,partial);
        if(pose==null||pose.muzzle().distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())>256*256)return true;
        rings.removeIf(r->r.age(0)>=r.profile.ringLife);
        if(rings.size()>=64)rings.removeFirst();rings.add(new Ring(pose.muzzle(),pose.axis(),diameter,profile,now(partial)));revision++;
        if(profile==Profile.AA_HEAVY_AUTOCANNON){
            if(cores.size()<64){var core=new WeaponMuzzleParticle(level,pose,source,diameter,sprites,now(partial),seed);cores.add(core);mc.particleEngine.add(core);}
            int count=Math.min(profile.smokeCount,Math.min(budget,512-smoke.size()));budget-=count;
            var rng=RandomSource.create(seed);
            for(int i=0;i<count;i++){var puff=new WeaponMuzzleSmoke(level,pose,diameter,rng,sprites);smoke.add(puff);mc.particleEngine.add(puff);}
        }
        return true;
    }
    record Ring(Vec3 center,Vec3 normal,double diameter,Profile profile,double born){double age(float partial){return Math.max(0,now(partial)-born);}}
    /** Pure numerical publication to Iris. New slots do not consume existing blast-wave slots. */
    public static Vector4f ringUniform(int slot,int lane){
        var mc=Minecraft.getInstance();
        if(world==null||world!=mc.level||epoch!=ClientFlashes.visualEpoch()||!ClientFlashes.effectsEnabled())return uniforms[slot][lane].zero();
        float partial=mc.getTimer().getGameTimeDeltaPartialTick(false);double time=now(partial);var eye=mc.gameRenderer.getMainCamera().getPosition();
        if(time!=cachedTime||!eye.equals(cachedEye)||revision!=cachedRevision){
            cachedTime=time;cachedEye=eye;cachedRevision=revision;
            for(var lanes:uniforms)for(var value:lanes)value.zero();
            var active=rings.stream().filter(r->r.age(partial)<r.profile.ringLife)
                .sorted(Comparator.<Ring>comparingInt(r->r.profile==Profile.GROUND_MAIN_CANNON?0:1).thenComparingDouble(r->r.center.distanceToSqr(eye)).thenComparingDouble(r->-r.born)).limit(RING_SLOTS).toList();
            for(int i=0;i<active.size();i++){
                var ring=active.get(i);double maximum=ring.profile.radius(ring.diameter),age=ring.age(partial);
                uniforms[i][0].set((float)(ring.center.x-eye.x),(float)(ring.center.y-eye.y),(float)(ring.center.z-eye.z),(float)WeaponMuzzleModel.ringRadius(maximum,age,ring.profile.ringLife));
                uniforms[i][1].set((float)ring.normal.x,(float)ring.normal.y,(float)ring.normal.z,(float)Math.max(.035,maximum*.10));
                uniforms[i][2].set((float)(ring.profile.refraction*WeaponMuzzleModel.fade(age,ring.profile.ringLife)),0,0,0);
            }
        }
        return uniforms[slot][lane];
    }
}
