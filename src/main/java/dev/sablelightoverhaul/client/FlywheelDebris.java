package dev.sablelightoverhaul.client;

import dev.engine_room.flywheel.api.backend.BackendManager;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.api.vertex.MutableVertexList;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visual.Effect;
import dev.engine_room.flywheel.api.visual.EffectVisual;
import dev.engine_room.flywheel.api.visualization.VisualManager;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.material.Materials;
import dev.engine_room.flywheel.lib.material.SimpleMaterial;
import dev.engine_room.flywheel.lib.model.QuadMesh;
import dev.engine_room.flywheel.lib.model.SingleMeshModel;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/** Shares a small, immutable set of opaque models across all live shell fragments. */
final class FlywheelDebris {
    private static final int MAX_INSTANCES = 4096;
    private static final ArrayList<Batch> BATCHES = new ArrayList<>();
    private static int activeCount;
    private static final Model[] MODELS = makeModels();
    private static final Model SPARK = new SingleMeshModel(new SparkMesh(),
        SimpleMaterial.builderOf(Materials.SOLID_UNSHADED_BLOCK)
            .texture(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul", "textures/particle/volume_white.png"))
            .backfaceCulling(false).useLight(false).mipmap(false).build());
    private static final Model FADING_SPARK=new SingleMeshModel(new SparkMesh(),
        SimpleMaterial.builderOf(Materials.SOLID_UNSHADED_BLOCK)
            .texture(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","textures/particle/volume_white.png"))
            .backfaceCulling(false).useLight(false).mipmap(false)
            .transparency(dev.engine_room.flywheel.api.material.Transparency.TRANSLUCENT)
            .writeMask(dev.engine_room.flywheel.api.material.WriteMask.COLOR).build());

    private final ImpactParticle fragment;
    private final EmberFragment ember;
    private boolean stopSent;
    private final Model model;
    private final int color;
    private final boolean spark;
    private final boolean ballistic;
    private final float shapeScale;
    private final ImpactParticle.BallisticFrame birth;
    private final int birthTick;
    private volatile ImpactParticle.DebrisFrame frame;

    private FlywheelDebris(ClientLevel level, ImpactParticle fragment, int color, boolean spark) {
        this.fragment = fragment;
        this.ember = null;
        this.color = color;
        this.spark = spark;
        this.ballistic = !fragment.colliding();
        this.birth=fragment.ballisticFrame();
        this.birthTick=Minecraft.getInstance().levelRenderer.getTicks();
        int roll=birth.mode()==0 ? level.random.nextInt(100) : -1;
        this.shapeScale=roll>=0 ? DebrisShapeMix.scale(roll) : 1;
        this.model = roll>=0 ? MODELS[DebrisShapeMix.model(roll)] : birth.mode()==4 ? SPARK : FADING_SPARK;
        this.frame = fragment.debrisFrame();
    }

    private FlywheelDebris(ClientLevel level, EmberFragment body) {
        ember=body;
        fragment=null;
        ballistic=true;
        birthTick=body.tick;
        spark=false;
        int roll=level.random.nextInt(100);
        shapeScale=DebrisShapeMix.scale(roll);
        model=MODELS[DebrisShapeMix.model(roll)];
        int v=Math.round(255*body.piece.tint());
        color=(v<<16)|(Math.round(.98f*v)<<8)|Math.round(.92f*v);
        int light=net.minecraft.client.renderer.LevelRenderer.getLightColor(level,
                net.minecraft.core.BlockPos.containing(body.origin));
        // Mode -1 uses analytical drag in seconds. The other modes retain their tick units.
        birth=new ImpactParticle.BallisticFrame(body.origin,body.velocity,.92f,body.size,
                (float)body.piece.delay(),100,-1,(float)body.piece.spin().x,
                (float)body.piece.omega().y,(float)body.piece.omega().x,light);
    }

    static boolean ember(ClientLevel level, EmberFragment body) {
        return submit(level,null,0,false,body);
    }

    static boolean submit(ClientLevel level, ImpactParticle fragment, int color, boolean spark) {
        return submit(level,fragment,color,spark,null);
    }

    private static boolean submit(ClientLevel level, ImpactParticle fragment, int color, boolean spark, EmberFragment body) {
        if (activeCount >= MAX_INSTANCES || !BackendManager.isBackendOn()) return false;
        var visualization = VisualizationManager.get(level);
        if (visualization == null) return false;
        var manager = visualization.effects();
        var effect = body==null ? new FlywheelDebris(level, fragment, color, spark) : new FlywheelDebris(level,body);
        for (var batch : BATCHES) {
            if (batch.level == level && batch.manager == manager) {
                batch.members.add(effect);
                activeCount++;
                return true;
            }
        }
        var batch = new Batch(level, manager);
        batch.members.add(effect);
        BATCHES.add(batch);
        activeCount++;
        manager.queueAdd(batch);
        return true;
    }

    static void tick(ClientTickEvent.Post event) {
        if (BATCHES.isEmpty()) return;
        var mc = Minecraft.getInstance();
        var visualization = mc.level != null && BackendManager.isBackendOn() ? VisualizationManager.get(mc.level) : null;
        var currentManager = visualization == null ? null : visualization.effects();
        for (var it = BATCHES.iterator(); it.hasNext();) {
            var batch = it.next();
            activeCount -= batch.members.removeIf(effect -> {
                if (effect.ember!=null) {
                    var body=effect.ember;
                    if (batch.level!=mc.level || batch.manager!=currentManager || !Embercloud.healthy()
                            || body.expired(mc.levelRenderer.getTicks())) {
                        body.batched=false;
                        return true;
                    }
                    if(body.sweep && !mc.isPaused()){
                        body.advance(mc.level,mc.levelRenderer.getTicks());
                        if(Double.isFinite(body.stopped) && !effect.stopSent){
                            effect.stopSent=true;
                            batch.members.changed();
                        }
                    }
                    return false;
                }
                if (batch.level == mc.level && batch.manager == currentManager) {
                    if (!mc.isPaused()) {
                        if(effect.ballistic)effect.fragment.tickGpu();else effect.fragment.tick();
                        if (!effect.ballistic && effect.fragment.isAlive()) effect.frame = effect.fragment.debrisFrame();
                    }
                    return !effect.fragment.isAlive();
                } else if (batch.level == mc.level && effect.fragment.isAlive()) {
                    if(effect.ballistic)effect.fragment.restoreGpuState();
                    mc.particleEngine.add(effect.fragment);
                }
                return true;
            });
            if (batch.members.isEmpty()) {
                batch.manager.queueRemove(batch);
                it.remove();
            }
        }
    }

    /** One framework effect per level/manager; individual instances still use Flywheel's batches. */
    private static final class Batch implements Effect {
        final ClientLevel level;
        final VisualManager<Effect> manager;
        final DebrisBatchMembership<FlywheelDebris> members = new DebrisBatchMembership<>();
        Batch(ClientLevel level, VisualManager<Effect> manager) { this.level=level; this.manager=manager; }
        @Override public ClientLevel level() { return level; }
        @Override public EffectVisual<?> visualize(VisualizationContext context, float partialTick) {
            return new BatchVisual(this, context, partialTick);
        }
    }

    private interface FragmentVisual { void delete(); }

    private static final class BatchVisual implements EffectVisual<Batch>, SimpleDynamicVisual {
        private final Batch batch;
        private final VisualizationContext context;
        private IdentityHashMap<FlywheelDebris, FragmentVisual> visuals = new IdentityHashMap<>();
        private ArrayList<Visual> moving = new ArrayList<>();
        private long revision = -1;
        private net.minecraft.core.Vec3i origin;
        BatchVisual(Batch batch, VisualizationContext context, float partial) {
            this.batch=batch; this.context=context; update(partial);
        }
        @Override public void beginFrame(DynamicVisual.Context frame) { update(frame.partialTick()); }
        @Override public void update(float partial) {
            var nextOrigin = context.renderOrigin();
            boolean originChanged = !nextOrigin.equals(origin);
            if (originChanged) origin = new net.minecraft.core.Vec3i(nextOrigin.getX(),nextOrigin.getY(),nextOrigin.getZ());
            // Existing GPU members only need rebasing once for a batch-wide origin change.
            if (originChanged) for (var visual : visuals.values()) {
                if (visual instanceof GpuVisual gpu) gpu.rebase(origin);
            }
            var snapshot = batch.members.snapshot();
            if (revision != snapshot.revision()) {
                var next = new IdentityHashMap<FlywheelDebris, FragmentVisual>();
                var nextMoving = new ArrayList<Visual>();
                for (var effect : snapshot.entries()) {
                    var visual = visuals.remove(effect);
                    if (visual == null) visual = effect.ballistic ? effect.new GpuVisual(context, origin) : effect.new Visual(context);
                    if (effect.ember!=null && visual instanceof GpuVisual gpu && effect.stopSent)
                        gpu.stop((float)effect.ember.stopped);
                    next.put(effect, visual);
                    if (visual instanceof Visual cpu) nextMoving.add(cpu);
                }
                for (var removed : visuals.values()) removed.delete();
                visuals=next; moving=nextMoving; revision=snapshot.revision();
            }
            // Birth parameters stay immutable between origin changes; no per-GPU-fragment frame callback.
            for (var visual : moving) visual.update(partial, origin);
        }
        @Override public void delete() {
            for (var visual : visuals.values()) visual.delete();
            visuals.clear(); moving.clear(); revision=-1;
        }
    }

    private final class GpuVisual implements FragmentVisual {
        private final BallisticInstance instance;
        GpuVisual(VisualizationContext context, net.minecraft.core.Vec3i origin){
            instance=context.instancerProvider().instancer(BallisticInstance.TYPE,model).createInstance();
            float[] d=instance.data;
            d[3]=birth.lifetime();d[4]=(float)birth.velocity().x;d[5]=(float)birth.velocity().y;d[6]=(float)birth.velocity().z;d[7]=birth.gravity();
            d[8]=birthTick;d[9]=birth.roll();d[10]=birth.size()*shapeScale;d[11]=birth.mode();
            d[12]=birth.widthScale();d[13]=birth.lengthScale();d[14]=birth.spin();d[15]=birth.light();
            d[16]=(color>>16&255)/255f;d[17]=(color>>8&255)/255f;d[18]=(color&255)/255f;d[19]=birth.mode()==3?.7f:1;
            if (ember!=null) {
                d[3]=(float)Math.min(5,ember.stopped);
                d[19]=ember.burning ? 2 : 1;
            }
            rebase(origin);
        }
        private void stop(float age) {
            if(instance.data[3]!=age){instance.data[3]=age;instance.setChanged();}
        }
        private void rebase(net.minecraft.core.Vec3i origin){
            instance.data[0]=(float)(birth.origin().x-origin.getX());instance.data[1]=(float)(birth.origin().y-origin.getY());instance.data[2]=(float)(birth.origin().z-origin.getZ());
            instance.setChanged();
        }
        @Override public void delete(){instance.delete();}
    }

    private final class Visual implements FragmentVisual {
        private final TransformedInstance instance;
        private final Matrix4f sparkPose = new Matrix4f();
        private final Vector3f line = new Vector3f();
        private final Vector3f side = new Vector3f();
        private final Vector3f normal = new Vector3f();

        Visual(VisualizationContext context) {
            instance = context.instancerProvider().instancer(InstanceTypes.TRANSFORMED, model).createInstance();
            instance.color(color >> 16 & 255, color >> 8 & 255, color & 255, 255);
        }

        public void update(float partial, net.minecraft.core.Vec3i origin) {
            var state = frame;
            double x = Mth.lerp(partial, state.previousX(), state.x());
            double y = Mth.lerp(partial, state.previousY(), state.y());
            double z = Mth.lerp(partial, state.previousZ(), state.z());
            float rx = (float)(x - origin.getX());
            float ry = (float)(y - origin.getY());
            float rz = (float)(z - origin.getZ());
            if (spark) {
                line.set(state.trailingDirection().toVector3f());
                if (line.lengthSquared() < .5f) {
                    instance.setVisible(false);
                    return;
                }
                var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
                var eye = camera.getPosition();
                side.set((float)(eye.x-x), (float)(eye.y-y), (float)(eye.z-z)).cross(line);
                if (side.lengthSquared() < 1e-6f) side.set(0, 1, 0).rotate(camera.rotation()).cross(line);
                if (side.lengthSquared() < 1e-6f) side.set(1, 0, 0).rotate(camera.rotation()).cross(line);
                side.normalize();
                line.cross(side, normal);
                line.mul(state.lineLength());
                side.mul(state.lineHalfWidth());
                sparkPose.set(line.x, line.y, line.z, 0, side.x, side.y, side.z, 0,
                    normal.x, normal.y, normal.z, 0, rx, ry, rz, 1);
                instance.setTransform(sparkPose);
                instance.setVisible(true);
            } else {
                float angle = Mth.lerp(partial, state.previousRoll(), state.roll());
                instance.setIdentityTransform().translate(rx, ry, rz)
                    .rotateY(angle * .79f).rotateX(angle).rotateZ(angle * .41f)
                    .scale(state.size()*shapeScale, state.size()*shapeScale, state.size()*shapeScale);
            }
            instance.light(state.light());
            instance.setChanged();
        }

        @Override public void delete() { instance.delete(); }
    }

    private static Model[] makeModels() {
        var material = SimpleMaterial.builderOf(Materials.SOLID_BLOCK)
            .texture(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul", "textures/particle/volume_white.png"))
            .mipmap(false).build();
        var shapes = DebrisShapes.create();
        var models = new Model[shapes.length];
        for (int i = 0; i < models.length; i++) {
            models[i] = new SingleMeshModel(new FragmentMesh(shapes[i]), material);
        }
        return models;
    }

    /** A unit strip. Per-instance axes stretch it from the head along the velocity. */
    private static final class SparkMesh implements QuadMesh {
        private static final Vector4fc BOUNDS = new Vector4f(.5f, 0, 0, Mth.sqrt(1.25f));

        @Override public int vertexCount() { return 4; }
        @Override public Vector4fc boundingSphere() { return BOUNDS; }
        @Override public void write(MutableVertexList output) {
            for (int i = 0; i < 4; i++) {
                output.x(i, i == 1 || i == 2 ? 1 : 0);
                output.y(i, i < 2 ? -1 : 1);
                output.z(i, 0);
                output.normalX(i, 0); output.normalY(i, 0); output.normalZ(i, 1);
                output.r(i, 1); output.g(i, 1); output.b(i, 1); output.a(i, 1);
                output.u(i, .5f); output.v(i, .5f);
                output.light(i, 0); output.overlay(i, OverlayTexture.NO_OVERLAY);
            }
        }
    }

    private static final class FragmentMesh implements QuadMesh, DebrisResidentMesh {
        private final Vector3f[] vertices;
        private final Vector3f[] normals;
        private final Vector4fc bounds;

        FragmentMesh(DebrisShapes.Shape shape) {
            var corners = new Vector3f[shape.vertices().length];
            for (int i=0;i<corners.length;i++) {
                var v=shape.vertices()[i];
                corners[i]=new Vector3f(v[0],v[1],v[2]);
            }
            var faces=shape.faces();
            vertices=new Vector3f[faces.length*4];
            normals=new Vector3f[faces.length];
            float radiusSquared = 0;
            for (int face = 0; face < faces.length; face++) {
                var indices = faces[face];
                var a = corners[indices[0]];
                var b = corners[indices[1]];
                var c = corners[indices[2]];
                var d = indices.length==4 ? corners[indices[3]] : c;
                var normal = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).normalize();
                if (normal.dot(new Vector3f(a).add(b).add(c)) < 0) {
                    if (indices.length==4) {
                        var swap=b; b=d; d=swap;
                    } else {
                        var swap=b; b=c; c=swap; d=c;
                    }
                    normal.negate();
                }
                normals[face] = normal;
                var quad = new Vector3f[] {a, b, c, d};
                for (int corner = 0; corner < 4; corner++) {
                    var vertex = quad[corner];
                    vertices[face * 4 + corner] = vertex;
                    radiusSquared = Math.max(radiusSquared, vertex.lengthSquared());
                }
            }
            bounds = new Vector4f(0, 0, 0, Mth.sqrt(radiusSquared));
        }

        @Override public int vertexCount() { return vertices.length; }
        @Override public Vector4fc boundingSphere() { return bounds; }

        @Override public void write(MutableVertexList output) {
            for (int i = 0; i < vertices.length; i++) {
                var vertex = vertices[i];
                var normal = normals[i / 4];
                output.x(i, vertex.x); output.y(i, vertex.y); output.z(i, vertex.z);
                output.normalX(i, normal.x); output.normalY(i, normal.y); output.normalZ(i, normal.z);
                output.r(i, 1); output.g(i, 1); output.b(i, 1); output.a(i, 1);
                output.u(i, 0.5f); output.v(i, 0.5f);
                output.light(i, 0); output.overlay(i, OverlayTexture.NO_OVERLAY);
            }
        }
    }
}
