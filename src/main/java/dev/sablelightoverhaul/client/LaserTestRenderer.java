package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sablelightoverhaul.SableLightOverhaul;
import dev.sablelightoverhaul.lighting.LaserTestBlock;
import dev.sablelightoverhaul.lighting.LaserTestBlockEntity;
import dev.sablelightoverhaul.lighting.SourceAnchor;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Quaternionf;

/** The block entity discovers emitters; the beam itself belongs to the translucent particle batch. */
public final class LaserTestRenderer implements BlockEntityRenderer<LaserTestBlockEntity> {
    static final int VOLUME_SLOTS = 4;
    private static final java.util.List<WeakReference<Beam>> volumes =
        new java.util.ArrayList<>(java.util.Collections.nCopies(VOLUME_SLOTS, null));

    static org.joml.Vector4f volumeUniform(int slot, boolean origin) {
        var reference = volumes.get(slot);
        var beam = reference == null ? null : reference.get();
        if (beam == null || !beam.volumeActive()) return new org.joml.Vector4f(0f);
        Vec3 value = origin ? beam.volumeStart.subtract(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())
                            : beam.volumeAxis;
        return new org.joml.Vector4f((float)value.x, (float)value.y, (float)value.z, origin ? (float)beam.volumeLength : (float)(4*beam.outerRadius()/.9));
    }

    static org.joml.Vector4f endSideUniform(int slot){
        var ref=volumes.get(slot);var beam=ref==null?null:ref.get();
        if(beam==null||!beam.volumeActive()||beam.impactMesh==null||beam.trace==null||beam.trace.contact==null)
            return new org.joml.Vector4f(0);
        var surface=beam.trace.contact.frame(beam.clientWorld(),partial());
        return surface==null?new org.joml.Vector4f(0):beam.impactMesh.sideUniform(surface);
    }

    private static float partial(){
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }

    public static int endDepthTexture(){
        for(int i=0;i<VOLUME_SLOTS;i++){
            var ref=volumes.get(i);var beam=ref==null?null:ref.get();
            PlasmaDepthAtlas.update(i,beam!=null&&beam.volumeActive()&&beam.trace!=null&&beam.trace.contact!=null?beam.impactMesh:null);
        }
        return PlasmaDepthAtlas.texture();
    }

    static org.joml.Vector4f extinctionUniform() {
        var result = new org.joml.Vector4f();
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        for (int i = 0; i < VOLUME_SLOTS; i++) {
            var ref = volumes.get(i);
            var beam = ref == null ? null : ref.get();
            if (beam != null) result.setComponent(i, (float)(1 - beam.energy(partial)));
        }
        return result;
    }

    static org.joml.Vector4f flowUniform(int slot) {
        var ref = volumes.get(slot);
        var beam = ref == null ? null : ref.get();
        if (beam == null || !beam.volumeActive()) return new org.joml.Vector4f(0f);
        long seed = beam.seed;
        double time = beam.flowTick();
        return new org.joml.Vector4f((float)LaserBeamMesh.phase(time, seed, .85),
            (float)LaserBeamMesh.phase(time, seed + 1, 1.71),
            (float)LaserBeamMesh.phase(time, seed + 2, .010),
            (float)LaserBeamMesh.phase(time, seed + 3, .003));
    }

    static org.joml.Vector4f colorUniform(int slot){
        var ref=volumes.get(slot);var beam=ref==null?null:ref.get();
        if(beam==null||!beam.volumeActive())return new org.joml.Vector4f(0);
        var look=beam.appearance();int rgb=look.rgb();
        if(rgb==PlasmaPalette.DEFAULT)return new org.joml.Vector4f(-1,-1,-1,1+(float)look.distortion());
        return new org.joml.Vector4f(((rgb>>16)&255)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f,1+(float)look.distortion());
    }

    private static final java.util.Set<Beam> liveBeams=
        java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private static long nextLightId;

    static int impactLightRadius(double beamRadius){
        return (int)Math.ceil(Math.clamp(beamRadius*6,2,24));
    }
    static int impactLightIntensity(double energy){
        return (int)Math.round(15*Math.clamp(energy,0,1));
    }

    static void impactLights(ClientLevel level,java.util.function.Consumer<dev.sablelightoverhaul.api.ClientSpotlightApi.PointLight> output){
        float partial=partial();
        for(var beam:liveBeams){
            if(!beam.isAlive()||beam.clientWorld()!=level||beam.offTicks>=7)continue;
            if(!beam.updateGeometry(partial)||beam.trace==null||beam.trace.contact==null)continue;
            int intensity=impactLightIntensity(beam.energy(partial));
            if(intensity==0)continue;
            var surface=beam.trace.contact.frame(level,partial);
            if(surface==null)continue;
            Vec3 point=surface.point().add(surface.normal().scale(Math.max(.06,beam.coreRadius()*.15)));
            output.accept(new dev.sablelightoverhaul.api.ClientSpotlightApi.PointLight(beam.lightId,point,
                impactLightRadius(beam.coreRadius()),intensity,beam.appearance().rgb()));
        }
    }

    private static final long CLOCK_ORIGIN = System.nanoTime();

    private static double animationTick() {
        return (System.nanoTime() - CLOCK_ORIGIN) / 50_000_000.0;
    }

    private static final double RANGE = 96;
    private static final ResourceLocation WHITE =
        ResourceLocation.fromNamespaceAndPath(SableLightOverhaul.ID, "volume_white");
    private final WeakHashMap<LaserTestBlockEntity, WeakReference<Beam>> active = new WeakHashMap<>();

    LaserTestRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public boolean shouldRenderOffScreen(LaserTestBlockEntity block) { return true; }
    @Override public int getViewDistance() { return 160; }

    @Override public void render(LaserTestBlockEntity block, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light, int overlay) {
        if (!(block.getLevel() instanceof ClientLevel level) || !powered(block)) return;
        var reference = active.get(block);
        var existing = reference == null ? null : reference.get();
        if (existing == null || !existing.isAlive()) {
            var beam = new Beam(level, block);
            active.put(block, new WeakReference<>(beam));
            Minecraft.getInstance().particleEngine.add(beam);
        }
    }

    private static ClientLevel externalLevel;
    private static final java.util.Map<Object,WeakReference<Beam>> external=new java.util.HashMap<>();

    public static boolean submit(ClientLevel level,Object id,long seed,dev.sablelightoverhaul.api.ClientLaserApi.Source source){
        java.util.Objects.requireNonNull(id);java.util.Objects.requireNonNull(source);
        if(level==null||Minecraft.getInstance().level!=level||!ClientFlashes.effectsEnabled())return false;
        if(externalLevel!=level){
            for(var ref:external.values()){var old=ref.get();if(old!=null)old.remove();}
            external.clear();externalLevel=level;
        }
        external.entrySet().removeIf(e->e.getValue().get()==null||!e.getValue().get().isAlive());
        var ref=external.get(id);var beam=ref==null?null:ref.get();
        if(beam==null||!beam.isAlive()){
            if(external.size()>=64)return false;
            beam=new Beam(level,source,seed);
            external.put(id,new WeakReference<>(beam));
            Minecraft.getInstance().particleEngine.add(beam);
        }else beam.source=source;
        return true;
    }

    public static void stop(ClientLevel level,Object id){
        if(externalLevel!=level)return;
        var ref=external.get(id);var beam=ref==null?null:ref.get();
        if(beam!=null)beam.source=null;
    }

    static double shutdownEnergy(int offTicks,float partial){
        return offTicks<0?1:Math.clamp(1-(offTicks+partial)/7.0,0,1);
    }

    private static boolean powered(LaserTestBlockEntity block) {
        var state = block.getBlockState();
        return !block.isRemoved() && state.getBlock() instanceof LaserTestBlock
            && state.getValue(BlockStateProperties.POWERED);
    }

    private record Trace(long tick, Direction facing, double fraction, PlasmaImpact.Contact contact) {}
    record Material(float u,float v,int light,double gain,BeamSurfaceClip clip,Vec3 origin,Vec3 axis,double scale,int tint) {
        Material(float u,float v,int light){this(u,v,light,1,null,null,null,1,PlasmaPalette.DEFAULT);}
        Material tinted(int rgb){return new Material(u,v,light,gain,clip,origin,axis,scale,rgb);}
        Material scaled(double factor){return new Material(u,v,light,gain*factor,clip,origin,axis,scale,tint);}
        Material clipped(BeamSurfaceClip value){return new Material(u,v,light,gain,value,origin,axis,scale,tint);}
        Material aperture(Vec3 p,Vec3 direction,double radiusScale){
            return new Material(u,v,light,gain,clip,p,direction,radiusScale,tint);
        }
        Vec3 position(Vec3 p){
            if(origin==null||scale==1)return p;
            Vec3 delta=p.subtract(origin),along=axis.scale(delta.dot(axis));
            return origin.add(along).add(delta.subtract(along).scale(scale));
        }
        void vertex(VertexConsumer out,Vec3 p,int color,int alpha){
            color=PlasmaPalette.tint(color,tint);
            out.addVertex((float)p.x,(float)p.y,(float)p.z)
                .setColor((int)(((color>>16)&255)*gain),(int)(((color>>8)&255)*gain),
                    (int)((color&255)*gain),(int)(alpha*gain)).setUv(u,v).setLight(light);
        }
    }

    private static final class Beam extends Particle {
        private final LaserTestBlockEntity block;
        private final ResourceLocation lightId=ResourceLocation.fromNamespaceAndPath(SableLightOverhaul.ID,
            "laser-impact/"+(++nextLightId));
        private dev.sablelightoverhaul.api.ClientLaserApi.Source source;
        private dev.sablelightoverhaul.api.ClientLaserApi.Frame lastSourceFrame;
        private final long seed;
        private double radius=.9;
        private final PlasmaFlowClock flow=new PlasmaFlowClock();
        private dev.sablelightoverhaul.api.ClientLaserApi.Appearance appearance(){
            return lastSourceFrame==null?dev.sablelightoverhaul.api.ClientLaserApi.Appearance.DEFAULT:lastSourceFrame.appearance();
        }
        private double flowTick(){return flow.sample(animationTick(),appearance().flowScale());}
        private double outerRadius(){return radius*appearance().outerRadiusScale();}
        private double coreRadius(){return radius*appearance().coreRadiusScale();}
        private Trace trace;
        private final PlasmaImpact impact = new PlasmaImpact();
        private int offTicks = -1;
        private PlasmaImpact.Contact preparedContact;
        private PlasmaBeamEnd impactMesh;
        private long preparedTick=Long.MIN_VALUE;
        private double preparedRadius=Double.NaN;

        private ClientLevel clientWorld(){return level;}

        private double energy(float partial) {
            return shutdownEnergy(offTicks,partial)*(block!=null?1:lastSourceFrame==null?0:lastSourceFrame.beamPower());
        }
        private Vec3 volumeStart, volumeAxis;
        private double volumeLength;
        private long volumeTick;

        private boolean volumeActive() {
            return volumeStart != null && Minecraft.getInstance().level == level && isAlive() && offTicks < 7
                && energy(0)>0 && ClientFlashes.inPackLighting() && level.getGameTime() - volumeTick <= 1 && volumeLength > .001;
        }

        private void publishVolume(long tick) {
            volumeTick = tick;
            int available = -1;
            for (int i = 0; i < volumes.size(); i++) {
                var ref = volumes.get(i);
                var other = ref == null ? null : ref.get();
                if (other == this) return;
                if (available < 0 && (other == null || !other.volumeActive())) available = i;
            }
            if (available >= 0) volumes.set(available, new WeakReference<>(this));
        }

        Beam(ClientLevel level, LaserTestBlockEntity block) {
            super(level, block.getBlockPos().getX(), block.getBlockPos().getY(), block.getBlockPos().getZ());
            this.block = block;
            this.seed=block.getBlockPos().asLong();
            liveBeams.add(this);
            hasPhysics = false;
            updateGeometry(0);
        }

        Beam(ClientLevel level,dev.sablelightoverhaul.api.ClientLaserApi.Source source,long seed){
            super(level,0,0,0);
            this.block=null;this.source=source;this.seed=seed;hasPhysics=false;
            liveBeams.add(this);
            updateGeometry(0);
        }

        private dev.sablelightoverhaul.api.ClientLaserApi.Frame sourceFrame(float partial){
            var frame=source==null?null:source.sample(level,partial);
            if(frame!=null&&frame.emitting())lastSourceFrame=frame;
            return frame;
        }

        @Override public ParticleRenderType getRenderType() { return MuzzleParticleLayer.TYPE; }

        @Override public AABB getRenderBoundingBox(float partial) {
            return getBoundingBox();
        }

        @Override public void tick() {
            if(Minecraft.getInstance().level!=level){remove();return;}
            if (block!=null&&(block.getLevel() != level || level.getBlockEntity(block.getBlockPos()) != block)) {
                remove();
                return;
            }
            var externalFrame=block==null?sourceFrame(0):null;
            boolean on=block!=null?powered(block):externalFrame!=null&&externalFrame.emitting();
            offTicks = on ? -1 : offTicks + 1;
            if (offTicks >= 21) { remove(); return; }
            boolean geometry = offTicks < 7 && updateGeometry(0);
            impact.tick(level, geometry && offTicks < 0 && energy(0)>0 ? trace.contact : null, level.getGameTime(), random);
        }

        private boolean updateGeometry(float partial) {
            if(block==null)return updateExternal(partial);
            var state = block.getBlockState();
            var pos = block.getBlockPos();
            Direction facing = state.getValue(LaserTestBlock.FACING);
            Vec3 axis = Vec3.atLowerCornerOf(facing.getNormal());
            Vec3 rawStart = Vec3.atCenterOf(pos).add(axis.scale(.501));
            var anchor = SourceAnchor.capture(level, pos);
            long tick = level.getGameTime();
            if (trace == null || (offTicks < 0 && (trace.tick != tick || trace.facing != facing))) {
                trace = trace(level, anchor, rawStart, axis, facing, tick);
            }
            Vec3 start = rawStart;
            if (anchor.ship() != null) {
                var frame = anchor.pointAt(level, rawStart, partial);
                if (frame == null) return false;
                start = new Vec3(frame[0], frame[1], frame[2]);
                axis = new Vec3(new Quaternionf(frame[3], frame[4], frame[5], frame[6])
                    .transform(axis.toVector3f())).normalize();
            }
            Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            if (start.distanceToSqr(eye) > 200 * 200) {
                remove();
                return false;
            }

            double length = RANGE * trace.fraction;
            if (trace.contact != null) {
                var target = trace.contact.frame(level, partial);
                if (target != null) {
                    Vec3 delta = target.point().subtract(start);
                    length = delta.length();
                    if (length > .001) axis = delta.scale(1 / length);
                }
            }
            return publishGeometry(start,axis,length,tick);
        }

        private boolean updateExternal(float partial){
            var sampled=sourceFrame(partial);
            var frame=sampled!=null&&sampled.emitting()?sampled:lastSourceFrame;
            if(frame==null)return false;
            radius=frame.radius();
            Vec3 start=frame.muzzle(),axis=frame.direction();
            if(frame.anchor().ship()!=null){
                var pose=frame.anchor().pointAt(level,start,partial);
                if(pose==null)return false;
                start=new Vec3(pose[0],pose[1],pose[2]);
                axis=new Vec3(new Quaternionf(pose[3],pose[4],pose[5],pose[6]).transform(axis.toVector3f())).normalize();
            }
            PlasmaImpact.Contact contact=null;
            var surface=frame.surface();
            if(surface!=null){
                Vec3 incoming=axis;
                if(surface.anchor().ship()!=null){
                    var pose=surface.anchor().pointAt(level,surface.point(),partial);
                    if(pose==null)return false;
                    incoming=new Vec3(new Quaternionf(pose[3],pose[4],pose[5],pose[6]).conjugate().transform(axis.toVector3f()));
                }
                contact=PlasmaImpact.Contact.of(surface.anchor(),surface.point(),surface.normal(),incoming);
            }
            trace=new Trace(level.getGameTime(),null,1,contact);
            return publishGeometry(start,axis,frame.length(),level.getGameTime());
        }

        private boolean publishGeometry(Vec3 start,Vec3 axis,double length,long tick){
            // Flerovium tests a sphere at the particle position with radius max(bbWidth, bbHeight)/2.
            // Keep that sphere conservative even when the midpoint is behind the camera.
            double visualExtent=Math.max(5.2,Math.max(coreRadius(),outerRadius())*2.1);
            float diameter = (float)(length + 2 * visualExtent);
            setSize(diameter, diameter);
            setPos(start.x + axis.x * length * .5, start.y + axis.y * length * .5, start.z + axis.z * length * .5);
            setBoundingBox(new AABB(start, start.add(axis.scale(length))).inflate(Math.max(15.0,Math.max(coreRadius(),outerRadius())*2.1)));
            volumeStart = start;
            volumeAxis = axis;
            volumeLength = length;
            if (ClientFlashes.inPackLighting()) {
                publishVolume(tick);
            }
            return true;
        }

        @Override public void render(VertexConsumer out, Camera camera, float partial) {
            if ((block!=null&&block.getLevel() != level) || (offTicks < 7 && !updateGeometry(partial)) || volumeStart == null) return;
            Vec3 start = volumeStart.subtract(camera.getPosition());
            Vec3 axis = volumeAxis;
            double length = volumeLength;
            var atlas = (TextureAtlas)Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
            var sprite = atlas.getSprite(WHITE);
            var material = new Material((sprite.getU0() + sprite.getU1()) * .5f,
                (sprite.getV0() + sprite.getV1()) * .5f, LightTexture.FULL_BRIGHT).tinted(appearance().rgb());
            double time = flowTick();
            int light = ClientFlashes.inPackLighting()
                ? dev.sablelightoverhaul.GasVertexData.plasmaLight(LightTexture.FULL_BRIGHT) : LightTexture.FULL_BRIGHT;
            var plasma = new Material(material.u, material.v, light).tinted(appearance().rgb());
            if(block==null&&lastSourceFrame!=null&&lastSourceFrame.phase()==dev.sablelightoverhaul.api.ClientLaserApi.Phase.CHARGING){
                double charge=lastSourceFrame.power()*shutdownEnergy(offTicks,partial);
                PlasmaGlare.draw(out,material,start,3*radius*(.35+.65*charge),charge*.8);
            }
            if (length > .001 && energy(partial) > 0) {
                var surface = trace.contact == null ? null : trace.contact.frame(level, partial);
                double gridRadius=Math.max(coreRadius(),outerRadius());
                if (surface != null && (!trace.contact.equals(preparedContact) || preparedRadius!=gridRadius || level.getGameTime()-preparedTick>=5)) {
                    impactMesh = PlasmaBeamEnd.prepare(level,trace.contact,gridRadius);
                    preparedContact = trace.contact;
                    preparedTick = level.getGameTime();
                    preparedRadius=gridRadius;
                }
                if(surface!=null){
                    Vec3 point=surface.point().add(surface.normal().scale(.06)).subtract(camera.getPosition());
                    PlasmaGlare.draw(out,material,point,outerRadius()*2.1,energy(partial)*.65);
                }
                var outer=plasma.aperture(start,axis,outerRadius()/.9);
                plasma=plasma.aperture(start,axis,coreRadius()/.9);
                var beamMaterial=surface!=null&&impactMesh!=null
                    ?impactMesh.clipped(plasma,surface,trace.contact,camera.getPosition()):plasma;
                var outerMaterial=surface!=null&&impactMesh!=null
                    ?impactMesh.clipped(outer,surface,trace.contact,camera.getPosition()):outer;
                double beamLength=surface==null?length:length+3;
                LaserBeamMesh.draw(out,beamMaterial,outerMaterial,start,axis,beamLength,time,seed,surface!=null,energy(partial));
            }
            impact.render(level, out, material, plasma, camera.getPosition(), partial, level.getGameTime(), time);
        }
    }

    private static Trace trace(ClientLevel level, SourceAnchor anchor, Vec3 start, Vec3 axis,
                               Direction facing, long tick) {
        Vec3 end = start.add(axis.scale(RANGE));
        if (anchor.ship() != null) {
            start = anchor.world(level, anchor.pos(), start);
            end = anchor.world(level, anchor.pos(), end);
            if (start == null || end == null) return new Trace(tick, facing, 0, null);
        }
        var hit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.MISS) return new Trace(tick, facing, 1, null);
        Vec3 contact = hit.getLocation();
        SourceAnchor hitBody = SourceAnchor.capture(level, hit.getBlockPos());
        Vec3 incoming = end.subtract(start).normalize();
        if (hitBody.ship() != null) {
            float[] q = hitBody.rotation(level);
            if (q == null) return new Trace(tick, facing, 1, null);
            incoming = new Vec3(new Quaternionf(q[0], q[1], q[2], q[3]).normalize().conjugate().transform(incoming.toVector3f()));
        }
        var surface = PlasmaImpact.Contact.of(hitBody, contact, Vec3.atLowerCornerOf(hit.getDirection().getNormal()), incoming);
        if (hitBody.ship() != null) contact = hitBody.world(level, hit.getBlockPos(), contact);
        double fullLength = start.distanceTo(end);
        double fraction = contact == null || fullLength < 1e-6 ? 0 : Math.clamp(start.distanceTo(contact) / fullLength, 0, 1);
        return new Trace(tick, facing, fraction, contact != null ? surface : null);
    }
}
