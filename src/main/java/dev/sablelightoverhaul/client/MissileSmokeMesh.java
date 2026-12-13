package dev.sablelightoverhaul.client;

import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.sablelightoverhaul.*;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Prototype continuous smoke ribbons. Uses the established smoke material/depth contract without ParticleEngine objects. */
@EventBusSubscriber(modid=SableLightOverhaul.ID,value=Dist.CLIENT)
public final class MissileSmokeMesh {
    private static final int MAX_TRACKS=128,MAX_TOTAL_NODES=8192;
    private static final LinkedHashMap<Object,Track> tracks=new LinkedHashMap<>();
    private static ClientLevel world;
    private static int epoch;
    private static Vec3 wind=Vec3.ZERO;
    private static double clock;
    public static double width=.45,expansion=.6,lifetime=160,alpha=1;
    private static int drawnSegments,drawnQuads;
    private static Demo demo;
    private static long generation, nextTrackId;
    private static final java.util.concurrent.ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "SLO missile smoke");
        thread.setDaemon(true);
        return thread;
    });
    private static Future<Map<Long, MissileSmokePreparation.Trail>> preparation;
    private static long preparingGeneration;
    private static Map<Long, MissileSmokePreparation.Trail> prepared = Map.of();
    private static int preparedNodes, liveNodes;
    private static final class Track {
        final MissileSmokePath path = new MissileSmokePath();
        final long id = nextTrackId++;
        final double seed;
        int light = LightTexture.pack(0, 15), lod = 4;
        Track(Object id) { seed = (id.hashCode() & 65535) * .017; }
    }
    private record Ring(Vec3 center,Vec3 side,Vec3 view,double radius,double alpha,double uv,int strip){}
    private record Segment(Ring a,Ring b,Track track,double depth){}
    private record Demo(Object id,Vec3 start,Vec3 forward,Vec3 side,double startTime,boolean curve){}
    private MissileSmokeMesh(){}
    public static boolean available(ClientLevel level){return level!=null&&level==Minecraft.getInstance().level&&ClientFlashes.effectsEnabled()
        &&MuzzleParticleLayer.ribbonReady();}
    private static void world(ClientLevel level){
        if(world!=level||epoch!=ClientFlashes.visualEpoch()){
            clear();world=level;epoch=ClientFlashes.visualEpoch();clock=0;wind=Vec3.ZERO;
        }
    }
    public static boolean sample(ClientLevel level,Object id,long sequence,Vec3 pos,boolean emitting){
        if(!available(level)||id==null||!MissileSmokePath.finite(pos))return false;
        world(level);Track track=tracks.get(id);
        if(track==null){
            // Stable admission: a flood of new IDs must not evict every live trail on every update.
            // Expiration releases slots. Rejection still owns the effect, avoiding fallback particle floods.
            if(!emitting||tracks.size()>=MAX_TRACKS)return true;
            track=new Track(id);tracks.put(id,track);
        }
        track.path.sample(pos.subtract(wind),sequence,clock,emitting);
        BlockPos block=BlockPos.containing(pos);
        if(level.hasChunkAt(block))track.light=LevelRenderer.getLightColor(level,block);
        trim();return true;
    }
    private static void trim(){
        int count=tracks.values().stream().mapToInt(t->t.path.nodes.size()).sum();
        while(count>MAX_TOTAL_NODES){
            Track oldest=null;double age=Double.POSITIVE_INFINITY;
            for(Track t:tracks.values())if(!t.path.nodes.isEmpty()&&t.path.nodes.getFirst().born()<age){oldest=t;age=t.path.nodes.getFirst().born();}
            if(oldest==null)break;oldest.path.nodes.removeFirst();count--;
        }
    }
    public static void stop(ClientLevel level,Object id){if(world==level){Track t=tracks.get(id);if(t!=null)t.path.stop();}}
    public static void clear(){
        tracks.clear();demo=null;drawnSegments=drawnQuads=preparedNodes=liveNodes=0;
        prepared=Map.of();generation++;
    }
    public static String stats(){return "SLO mesh smoke: tracks="+tracks.size()+" nodes="+tracks.values().stream().mapToInt(t->t.path.nodes.size()).sum()
        +" segments="+drawnSegments+" quads="+drawnQuads+" prepared="+preparedNodes+" live="+liveNodes
        +" depthWrite=false; width="+width+" expansion="+expansion+" lifetime="+(lifetime/20)+"s alpha="+alpha;}
    public static boolean demo(boolean curve){
        var mc=Minecraft.getInstance();if(!available(mc.level)||mc.player==null)return false;
        world(mc.level);Vec3 forward=mc.player.getLookAngle().normalize();Vec3 side=forward.cross(new Vec3(0,1,0));
        if(side.lengthSqr()<1e-6)side=new Vec3(1,0,0);else side=side.normalize();
        demo=new Demo(UUID.randomUUID(),mc.player.getEyePosition().add(forward.scale(12)),forward,side,clock,curve);return true;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();world(mc.level);if(mc.level==null||mc.isPaused())return;
        if(!ClientFlashes.effectsEnabled()){clear();return;}
        clock++;var step=ParticleWind.step();wind=wind.add(step.x(),0,step.z());
        if(demo!=null){
            double t=(clock-demo.startTime())/20;
            if(t>4){stop(mc.level,demo.id());demo=null;}
            else {double angle=t*.65;Vec3 p=demo.curve()?demo.start().add(demo.forward().scale(22*Math.sin(angle))).add(demo.side().scale(22*(1-Math.cos(angle))))
                :demo.start().add(demo.forward().scale(t*16));sample(mc.level,demo.id(),(long)clock,p,true);}
        }
        tracks.entrySet().removeIf(entry->{
            Track track=entry.getValue();
            track.path.expire(clock, entry.getKey() instanceof BurningMissileFragment.Trail ? 64 : lifetime);
            return track.path.nodes.isEmpty();
        });
        publishPreparation();
        if (preparation == null && !tracks.isEmpty()) {
            var snapshots = new ArrayList<MissileSmokePreparation.Input>(tracks.size());
            for (var entry : tracks.entrySet()) {
                Track track = entry.getValue();
                if (track.path.nodes.size() < 2) continue;
                var wreck = entry.getKey() instanceof BurningMissileFragment.Trail trail ? trail : null;
                snapshots.add(new MissileSmokePreparation.Input(track.id, List.copyOf(track.path.nodes), style(track, wreck)));
            }
            if (!snapshots.isEmpty()) {
                double tick = clock;
                preparingGeneration = generation;
                preparation = WORKER.submit(() -> MissileSmokePreparation.prepare(snapshots, tick));
            } else prepared = Map.of();
        } else if (tracks.isEmpty()) prepared = Map.of();
    }

    private static MissileSmokePreparation.Style style(Track track, BurningMissileFragment.Trail wreck) {
        return wreck == null ? new MissileSmokePreparation.Style(width, expansion, lifetime, .06, track.seed)
            : new MissileSmokePreparation.Style(wreck.width, 1.75, 64, 1.65, track.seed);
    }

    private static void publishPreparation() {
        if (preparation == null || !preparation.isDone()) return;
        try {
            var result = preparation.get();
            if (generation == preparingGeneration) prepared = result;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException ex) {
            com.mojang.logging.LogUtils.getLogger().error("SLO missile smoke preparation failed", ex.getCause());
        } finally {
            preparation = null;
        }
    }
    /** Called only in the translucent ParticleEngine pass, before its GL cleanup. No extra fullscreen passes. */
    public static void render(Camera camera,float partial,Frustum frustum){
        if(ThermalVision.enabled())return;
        var mc=Minecraft.getInstance();world(mc.level);drawnSegments=drawnQuads=0;
        if(!available(mc.level)||tracks.isEmpty())return;
        publishPreparation();
        preparedNodes=liveNodes=0;
        double now=clock+partial;
        Vec3 eye=camera.getPosition(), look=new Vec3(camera.getLookVector());
        Vec3 cameraLeft=new Vec3(camera.getLeftVector());
        double pixelScale=mc.getWindow().getHeight()/Math.tan(Math.toRadians(mc.options.fov().get()*.5));
        var step=ParticleWind.step();
        Vec3 drift=wind.add(step.x()*partial,0,step.z()*partial);
        List<Segment> segments=new ArrayList<>();
        for(var entry:tracks.entrySet()){
            Track track=entry.getValue();
            var wreck=entry.getKey() instanceof BurningMissileFragment.Trail trail ? trail : null;
            var style=style(track,wreck);
            var snapshot=prepared.get(track.id);
            if(snapshot!=null && !snapshot.style().equals(style)) snapshot=null;
            List<MissileSmokePath.Node> nodes=null;
            if(track.path.emitting()){
                var endpoint=wreck!=null ? wreck.endpoint(partial)
                    : dev.sablelightoverhaul.api.ClientMissileTrailApi.frameEndpoint(mc.level,entry.getKey(),partial);
                if(endpoint!=null && endpoint.emitting()){
                    // Build the live head with the camera frame's nozzle; historical snapshots never move it.
                    nodes=track.path.frameNodes(endpoint.sequence(),endpoint.displayTimeTicks(),
                        endpoint.nozzle()==null ? null : endpoint.nozzle().subtract(drift),now).nodes();
                }
            }
            if(nodes==null){
                var history=track.path.nodes;
                if(snapshot!=null && snapshot.nodes().size()==history.size()
                    && snapshot.nodes().getFirst()==history.peekFirst() && snapshot.nodes().getLast()==history.peekLast()){
                    nodes=snapshot.nodes();
                } else nodes=List.copyOf(history);
            }
            if(nodes.size()<2)continue;
            double pixels=0;
            Ring previous=null;
            Vec3 previousSide=null;
            for(int i=0;i<nodes.size();i++){
                var node=nodes.get(i);
                var before=i==0 ? node : nodes.get(i-1);
                var after=i+1==nodes.size() ? node : nodes.get(i+1);
                var shape=snapshot==null ? null : snapshot.geometry().get(node);
                double age=Math.max(0,now-node.born());
                if(shape==null){
                    shape=MissileSmokePreparation.prepareNode(node,before,after,style,now);
                    liveNodes++;
                } else preparedNodes++;
                boolean interpolate=age>=1 && shape.covers(now);
                double radius=interpolate ? shape.radiusAt(now) : MissileSmokePath.radius(age,style.width(),style.expansion());
                double opacity=interpolate ? shape.opacityAt(now) : MissileSmokePath.opacity(age,style.lifetime());
                Vec3 windPosition=node.position().add(drift);
                pixels=Math.max(pixels,radius*pixelScale/Math.max(1,eye.distanceTo(windPosition)));
                radius*=shape.widthVariation();
                Vec3 center=windPosition.add(shape.driftPerTick().scale(age));
                Vec3 tangent=shape.before()==before && shape.after()==after ? shape.tangent()
                    : MissileSmokePreparation.tangent(node,before,after);
                Vec3 view=eye.subtract(center).normalize();
                Vec3 side=tangent.cross(view);
                if(side.lengthSqr()<1e-8)side=previousSide==null ? cameraLeft : previousSide;else side=side.normalize();
                if(previousSide!=null && side.dot(previousSide)<0)side=side.scale(-1);
                previousSide=side;
                opacity*=alpha;
                if(wreck!=null)opacity=Math.min(.96,opacity*1.70);
                // Only the current visible strip defines its ends, including the freshly clipped head.
                if(before==node || after==node || before.strip()!=node.strip() || after.strip()!=node.strip())
                    opacity*=wreck==null ? 0 : .32;
                Ring ring=new Ring(center,side,view,radius,opacity,shape.uv(),node.strip());
                if(previous!=null && previous.strip()==ring.strip() && (previous.alpha()+opacity)>.005
                    && previous.center().distanceToSqr(center)>1e-8){
                    AABB box=new AABB(previous.center(),center).inflate(Math.max(previous.radius(),radius));
                    if(frustum==null || frustum.isVisible(box))
                        segments.add(new Segment(previous,ring,track,center.subtract(eye).dot(look)));
                }
                previous=ring;
            }
            // Resolve the same per-trail LOD in the geometry pass, then reuse it for all of that trail's segments.
            if(track.lod==4&&pixels<14)track.lod=2;else if(track.lod==2&&pixels>20)track.lod=4;
            else if(track.lod==2&&pixels<3)track.lod=1;else if(track.lod==1&&pixels>5)track.lod=2;
        }
        if(segments.isEmpty())return;
        segments.sort(Comparator.comparingDouble(Segment::depth).reversed());
        RenderSystem.setShader(GameRenderer::getParticleShader);
        BufferBuilder out=MuzzleParticleLayer.TYPE.begin(Tesselator.getInstance(),mc.getTextureManager());
        RenderSystem.depthMask(false); // Deliberate even when the old smoke-debug DEPTH mode is selected.
        boolean cull=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_CULL_FACE);
        RenderSystem.disableCull();
        try {
        for(Segment segment:segments){
            int lanes=segment.track().lod,light=segment.track().light;
            for(int j=0;j<lanes;j++){
                double lo=-1+2.0*j/lanes,hi=-1+2.0*(j+1)/lanes;
                vertex(out,segment.a(),lo,eye,light);vertex(out,segment.b(),lo,eye,light);
                vertex(out,segment.b(),hi,eye,light);vertex(out,segment.a(),hi,eye,light);drawnQuads++;
            }
            drawnSegments++;
        }
        MeshData mesh=out.build();if(mesh!=null)BufferUploader.drawWithShader(mesh);
        } finally {if(cull)RenderSystem.enableCull();}
    }
    private static void vertex(VertexConsumer out,Ring ring,double across,Vec3 eye,int light){
        Vec3 p=ring.center().add(ring.side().scale(across*ring.radius()))
            .add(ring.view().scale(.22*ring.radius()*(1-across*across))).subtract(eye);
        float shade=(float)(.58+.12*(1-across*across));
        out.addVertex((float)p.x,(float)p.y,(float)p.z).setUv((float)ring.uv(),(float)across)
            .setColor(shade,shade,shade,(float)ring.alpha()).setLight(GasVertexData.ribbonLight(light));
    }
}
