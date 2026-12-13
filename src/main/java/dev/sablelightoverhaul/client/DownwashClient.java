package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.DownwashModel;
import dev.sablelightoverhaul.lighting.DownwashBlockEntity;
import dev.sablelightoverhaul.lighting.DownwashSettings;
import dev.sablelightoverhaul.lighting.SableGroundClip;
import dev.sablelightoverhaul.lighting.SourceAnchor;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.fml.ModList;

/** Local visual only: sparse terrain samples, no per-puff collision and no particle packets. */
public final class DownwashClient {
    private static final Map<DownwashBlockEntity,Emitter> emitters=new WeakHashMap<>();
    private static final List<DownwashParticle> particles=new ArrayList<>();
    private static final Map<Object,External> external=new LinkedHashMap<>();
    private static ClientLevel world;
    private static SpriteSet sprites;
    private static int epoch,rayBudget,spawnBudget;
    private static long clock=Long.MIN_VALUE;
    private DownwashClient(){}
    static void sprites(SpriteSet value){sprites=value;}
    private static void clearDust(){
        for(var p:particles)p.remove();particles.clear();emitters.clear();clock=Long.MIN_VALUE;
        for(var e:external.values()){e.state=new Emitter();e.frame=null;}
    }
    private static void syncWorld(ClientLevel level){
        if(world!=level){clearDust();external.clear();world=level;epoch=ClientFlashes.visualEpoch();}
        if(epoch!=ClientFlashes.visualEpoch()){clearDust();epoch=ClientFlashes.visualEpoch();}
    }
    public static boolean submit(ClientLevel level,Object id,long seed,dev.sablelightoverhaul.api.ClientDownwashApi.Source source){
        Objects.requireNonNull(id);Objects.requireNonNull(source);
        if(level==null||level!=Minecraft.getInstance().level||sprites==null||!MuzzleClientConfig.SPEC.isLoaded())return false;
        syncWorld(level);
        var e=external.get(id);
        if(e==null){if(external.size()>=64)return false;e=new External(seed,source);external.put(id,e);}
        else e.source=source;
        return true;
    }
    public static void stop(ClientLevel level,Object id){if(world==level)external.remove(id);}
    public static void sampleFrame(net.neoforged.neoforge.client.event.RenderLevelStageEvent event){
        if(event.getStage()!=net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        var mc=Minecraft.getInstance();syncWorld(mc.level);
        if(mc.level==null||!ClientFlashes.effectsEnabled())return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for(var it=external.entrySet().iterator();it.hasNext();){
            var e=it.next().getValue();
            e.frame=e.source.sample(mc.level,partial);
            if(e.frame==null)it.remove();
        }
    }
    public static void lifecycle(net.neoforged.neoforge.client.event.ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();var level=mc.level;syncWorld(level);
        if(level==null)return;
        if(!ClientFlashes.prepareEffects(level)){clearDust();return;}
        syncWorld(level);particles.removeIf(p->!p.isAlive());
        if(mc.isPaused())return;
        budget(level);
        for(var it=external.entrySet().iterator();it.hasNext();){
            var e=it.next().getValue();
            // New/offscreen sources still receive a current tick pose, independent of visibility.
            var frame=e.frame==null?e.source.sample(level,1):e.frame;
            if(frame==null){it.remove();continue;}
            if(frame.emitting()&&frame.power()>0)flow(level,e.state,frame.origin(),frame.direction(),frame.diameter(),frame.power(),e.seed,null,frame.profile());
            e.frame=null;
        }
    }
    private static void budget(ClientLevel level){
        long now=level.getGameTime();
        if(clock!=now){clock=now;rayBudget=128;spawnBudget=48;particles.removeIf(p->!p.isAlive());}
    }
    private static final class Emitter {
        Vec3 previousOrigin,previousAxis,hit,normal;
        DownwashModel.Profile profile;
        double diameter,power,scale=1;
        dev.sablelightoverhaul.api.ClientDownwashApi.Profile style;
        DownwashSettings settings;int color=0x9B8971;
        long refresh=Long.MIN_VALUE,serial;
    }
    private static final class External {
        final long seed;
        dev.sablelightoverhaul.api.ClientDownwashApi.Source source;
        dev.sablelightoverhaul.api.ClientDownwashApi.Frame frame;
        Emitter state=new Emitter();
        External(long seed,dev.sablelightoverhaul.api.ClientDownwashApi.Source source){this.seed=seed;this.source=source;}
    }
    public static void tick(DownwashBlockEntity be){
        var mc=Minecraft.getInstance();var level=mc.level;
        if(level==null||level!=be.getLevel()||mc.isPaused()||sprites==null||!ClientFlashes.prepareEffects(level))return;
        syncWorld(level);budget(level);
        BlockPos pos=be.getBlockPos();var anchor=SourceAnchor.capture(level,pos);
        Vec3 local=Vec3.atCenterOf(pos),axis=be.axis();
        Vec3 origin=anchor.world(level,pos,local),tip=anchor.world(level,pos,local.add(axis));
        if(origin==null||tip==null)return;
        axis=tip.subtract(origin).normalize();origin=origin.add(axis.scale(.75));
        flow(level,emitters.computeIfAbsent(be,key->new Emitter()),origin,axis,be.settings().width(),1,pos.asLong(),be.settings(),null);
    }
    private static void flow(ClientLevel level,Emitter state,Vec3 origin,Vec3 axis,double diameter,double power,long seed,DownwashSettings settings,dev.sablelightoverhaul.api.ClientDownwashApi.Profile style){
        var mc=Minecraft.getInstance();
        if(settings!=null&&settings.countScale()==0)return;
        if(mc.player==null||origin.distanceToSqr(mc.player.position())>128*128||axis.y>=-.05)return;
        long now=level.getGameTime();
        boolean changed=state.previousOrigin==null||state.previousOrigin.distanceToSqr(origin)>.25
            ||state.previousAxis.dot(axis)<.998||state.diameter!=diameter||state.power!=power||!Objects.equals(state.settings,settings)||!Objects.equals(state.style,style);
        if(changed||now-state.refresh>=4){
            if(rayBudget<=0)return;
            state.refresh=now;state.previousOrigin=origin;state.previousAxis=axis;
            state.diameter=diameter;state.power=power;state.scale=diameter/6;state.settings=settings;state.style=style;
            var hit=clip(level,origin,origin.add(axis.scale(settings==null?Math.min(128,48*state.scale):settings.farDistance())));
            state.profile=null;
            if(hit.getType()!=HitResult.Type.BLOCK||hit.getDirection().getStepY()<=0)return;
            if(!level.getFluidState(hit.getBlockPos()).isEmpty()||!level.getFluidState(hit.getBlockPos().above()).isEmpty())return;
            state.hit=hit.getLocation();state.normal=Vec3.atLowerCornerOf(hit.getDirection().getNormal());
            state.profile=DownwashModel.profile(axis,state.normal,origin.distanceTo(state.hit),diameter,power);
            if(settings==null&&style!=null)state.profile=DownwashModel.styled(state.profile,style.rangeScale());
            if(settings!=null){
                var base=state.profile;double strength=settings.strength(origin.distanceTo(state.hit));
                state.profile=new DownwashModel.Profile(base.normal(),base.downstream(),base.side(),settings.width()*.5,base.stretch(),
                    strength*(.3+.7*base.incidence()),base.speed()*Math.sqrt(strength),base.lift()*Math.sqrt(strength),base.incidence());
            }
            if(style!=null&&style.rgb()!=null)state.color=style.rgb();
            else if(settings==null||settings.terrainColor())state.color=BlockDebrisColor.resolve(level,Block.getId(level.getBlockState(hit.getBlockPos())),hit.getBlockPos().asLong(),0x9B8971);
            else state.color=0x9B8971;
        }
        if(state.profile==null||state.profile.strength()<=0||(settings==null&&state.profile.strength()<.015)||now%2!=0)return;
        var rng=RandomSource.create(seed^(++state.serial*0x9E3779B97F4A7C15L));
        int count;
        if(settings==null)count=Math.min(12,2+(int)Math.ceil(3*state.profile.strength()*Math.sqrt(state.scale)));
        else {double wanted=(2+3*state.profile.strength())*Math.min(1,state.profile.strength())*settings.countScale();count=Math.min(48,(int)wanted+(rng.nextDouble()<wanted-Math.floor(wanted)?1:0));}
        int rays=settings==null||settings.followGround()?5:settings.terrainColor()&&settings.perParticleColor()?1:0;
        for(int i=0;i<count&&spawnBudget>0&&rayBudget>=rays&&particles.size()<768;i++)emit(level,state,rng);
    }
    private static BlockHitResult clip(ClientLevel level,Vec3 from,Vec3 to){
        rayBudget--;
        var context=new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty());
        if(ModList.get().isLoaded("sable"))SableGroundClip.terrainOnly(context);
        return level.clip(context);
    }
    private static void emit(ClientLevel level,Emitter e,RandomSource rng){
        var p=e.profile;double angle=rng.nextDouble()*Math.PI*2;
        Vec3 radial=p.outward(angle);
        double birthRadius=p.radius()*(e.settings==null?.12+.58*Math.sqrt(rng.nextDouble()):1);
        Vec3 birth=e.hit.add(radial.scale(birthRadius));
        double lifetime=1.1+rng.nextDouble()*1.4;
        double reach=p.speed()*lifetime*.40;
        Vec3 velocity=radial.normalize().scale(reach)
            .add(p.downstream().scale((1-p.incidence())*reach*.9));
        Vec3[] path=new Vec3[5];BlockHitResult material=null;
        boolean follow=e.settings==null||e.settings.followGround();
        if(!follow){
            for(int i=0;i<path.length;i++){var at=birth.add(velocity.scale(i/4.));path[i]=new Vec3(at.x,e.hit.y+.1,at.z);}
            if(e.settings.terrainColor()&&e.settings.perParticleColor()){
                var at=path[0];var hit=clip(level,at.add(0,3,0),at.add(0,-5,0));
                if(hit.getType()==HitResult.Type.BLOCK&&level.hasChunkAt(hit.getBlockPos()))material=hit;
            }
        }else for(int i=0;i<path.length;i++){
            Vec3 at=birth.add(velocity.scale(i/4.));
            double expected=e.hit.y;
            var hit=clip(level,new Vec3(at.x,expected+3,at.z),new Vec3(at.x,expected-5,at.z));
            if(hit.getType()!=HitResult.Type.BLOCK||!level.hasChunkAt(hit.getBlockPos())
                ||!level.getFluidState(hit.getBlockPos()).isEmpty()||!level.getFluidState(hit.getBlockPos().above()).isEmpty())return;
            Vec3 point=hit.getLocation();
            // Do not teleport smoke onto a wall top or across a large terrain discontinuity.
            if(i>0&&Math.abs(point.y-path[i-1].y)>1.8)return;
            path[i]=point.add(0,.10,0);material=material==null?hit:material;
        }
        int color=e.color;
        if((e.style==null||e.style.rgb()==null)&&(e.settings==null||e.settings.terrainColor()&&e.settings.perParticleColor())&&material!=null){
            int stateId=Block.getId(level.getBlockState(material.getBlockPos()));
            color=BlockDebrisColor.resolve(level,stateId,material.getBlockPos().asLong(),0x9B8971);
        }
        double size=(.75+rng.nextDouble()*.65)*(e.settings==null?Math.sqrt(e.scale):e.settings.sizeScale());
        if(e.settings==null&&e.style!=null)size*=e.style.particleScale();
        var particle=new DownwashParticle(level,path,p,lifetime,size,color,rng.nextInt(1<<20),sprites,follow);
        particles.add(particle);Minecraft.getInstance().particleEngine.add(particle);spawnBudget--;
    }
}
