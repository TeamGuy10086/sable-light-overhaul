package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sablelightoverhaul.lighting.SourceAnchor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Heat stays in the struck surface frame. Detached ejecta keep their world-space launch frame. */
final class PlasmaImpact {
    record Contact(SourceAnchor anchor, Vec3 point, Vec3 normal, Vec3 tangent, double skew) {
        static Contact of(SourceAnchor anchor, Vec3 point, Vec3 normal, Vec3 localIncoming) {
            Vec3 projected = localIncoming.subtract(normal.scale(localIncoming.dot(normal)));
            double skew = projected.length();
            Vec3 tangent = skew > .001 ? projected.scale(1 / skew)
                : normal.cross(Math.abs(normal.y) > .9 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize();
            return new Contact(anchor, point, normal, tangent, skew);
        }

        Frame frame(ClientLevel level, float partial) {
            if (anchor.ship() == null) return new Frame(point, normal, tangent);
            float[] pose = anchor.pointAt(level, point, partial);
            if (pose == null) return null;
            return frameAt(pose);
        }

        Frame frameAt(float[] pose) {
            var q = new Quaternionf(pose[3], pose[4], pose[5], pose[6]);
            return new Frame(new Vec3(pose[0],pose[1],pose[2]), new Vec3(q.transform(normal.toVector3f())),
                new Vec3(q.transform(tangent.toVector3f())));
        }
    }

    record Frame(Vec3 point, Vec3 normal, Vec3 tangent) {
        Vec3 sparkVelocity(Vec3 radial, double skew, double spread, double lift) {
            return radial.scale(spread).add(tangent.scale(.78 * skew)).add(normal.scale(lift));
        }
    }
    private static final int HEAT_TICKS = 20;
    record HeatPatch(Vec3 point,Vec3 normal,double intensity) {}
    private record HeatFace(HeatPatch a,HeatPatch b,HeatPatch c,HeatPatch d) {}
    private record Mark(Contact contact,long tick,List<HeatFace> patches) {}
    private record Spray(Vec3 start, Vec3 velocity, long tick, int life, double radius, boolean molten) {
        Vec3 at(double age) {
            double drop = molten ? -.034 * age * age : 0;
            return start.add(velocity.scale(age)).add(0, drop, 0);
        }
    }

    private final List<Mark> marks = new ArrayList<>();
    private final List<Spray> spray = new ArrayList<>();

    void tick(ClientLevel level, Contact hit, long tick, RandomSource random) {
        marks.removeIf(mark -> tick - mark.tick >= HEAT_TICKS);
        spray.removeIf(drop -> tick - drop.tick >= drop.life);
        if (hit == null) return;
        marks.removeIf(mark -> mark.contact.anchor.equals(hit.anchor) && mark.contact.normal.equals(hit.normal)
            && mark.contact.point.distanceToSqr(hit.point) < .14);
        marks.add(new Mark(hit,tick,heatPatches(level,hit)));
        Frame frame = hit.frame(level, 1);
        if (frame == null) return;
        int jets = 3 + random.nextInt(3);
        boolean drip = random.nextBoolean();
        for (int i = 0; i < jets + (drip ? 1 : 0); i++) {
            boolean molten = i == jets;
            double angle = random.nextDouble() * Math.PI * 2;
            Vec3 planar = frame.tangent.scale(Math.cos(angle)).add(frame.normal.cross(frame.tangent).scale(Math.sin(angle)));
            double lift = molten ? .45 + .30 * random.nextDouble() : .18 + .42 * random.nextDouble();
            Vec3 velocity = frame.sparkVelocity(planar, hit.skew, .38 + .28 * random.nextDouble(), lift);
            Vec3 start = frame.point.add(frame.normal.scale(.25 + .30 * random.nextDouble())).add(planar.scale(.55 + .6 * random.nextDouble()));
            double speed = molten ? .50 + .18 * random.nextDouble() : 1.25 + .55 * random.nextDouble();
            double radius = molten ? .11 + .10 * random.nextDouble() : .07 + .08 * random.nextDouble();
            spray.add(new Spray(start, velocity.scale(speed), tick,
                molten ? 7 + random.nextInt(4) : 3 + random.nextInt(3), radius, molten));
        }
    }

    private record HeatCollider(net.minecraft.core.BlockPos pos,net.minecraft.world.phys.shapes.VoxelShape shape) {}

    private static List<HeatFace> heatPatches(ClientLevel level,Contact contact){
        var colliders=new ArrayList<HeatCollider>();
        var base=net.minecraft.core.BlockPos.containing(contact.point);
        for(int x=-3;x<=3;x++)for(int y=-3;y<=3;y++)for(int z=-3;z<=3;z++){
            var pos=base.offset(x,y,z);
            if(!level.hasChunkAt(pos))continue;
            var shape=level.getBlockState(pos).getCollisionShape(level,pos,net.minecraft.world.phys.shapes.CollisionContext.empty());
            if(!shape.isEmpty())colliders.add(new HeatCollider(pos,shape));
        }
        Vec3 side=contact.normal.cross(contact.tangent);
        Vec3 incoming=contact.tangent.scale(contact.skew).subtract(contact.normal.scale(Math.sqrt(1-contact.skew*contact.skew)));
        Vec3 up=incoming.cross(side).normalize();
        var nodes=new HeatPatch[13][13];
        var patches=new ArrayList<HeatFace>();
        for(int x=-6;x<=6;x++)for(int y=-6;y<=6;y++){
            double radius=Math.hypot(x,y)/6.0;
            if(radius>1)continue;
            Vec3 offset=side.scale(x*.25).add(up.scale(y*.25));
            Vec3 start=contact.point.add(offset).subtract(incoming.scale(2));
            Vec3 end=contact.point.add(offset).add(incoming.scale(2));
            net.minecraft.world.phys.BlockHitResult closest=null;
            double distance=Double.POSITIVE_INFINITY;
            for(var collider:colliders){
                var hit=collider.shape.clip(start,end,collider.pos);
                if(hit!=null&&start.distanceToSqr(hit.getLocation())<distance){
                    closest=hit;distance=start.distanceToSqr(hit.getLocation());
                }
            }
            if(closest!=null){
                Vec3 normal=Vec3.atLowerCornerOf(closest.getDirection().getNormal());
                nodes[x+6][y+6]=new HeatPatch(closest.getLocation().add(normal.scale(.012)).subtract(contact.point),
                    normal,Math.pow(1-radius*radius, .7));
            }
        }
        for(int x=0;x<12;x++)for(int y=0;y<12;y++){
            HeatPatch a=nodes[x][y],b=nodes[x+1][y],c=nodes[x+1][y+1],d=nodes[x][y+1];
            if(connected(a,b)&&connected(a,c)&&connected(a,d))patches.add(new HeatFace(a,b,c,d));
        }
        return List.copyOf(patches);
    }

    static boolean connected(HeatPatch a,HeatPatch b){
        return a!=null&&b!=null&&a.normal.dot(b.normal)>.999
            &&Math.abs(b.point.subtract(a.point).dot(a.normal))<.01;
    }

    void render(ClientLevel level, VertexConsumer out, LaserTestRenderer.Material material,
                LaserTestRenderer.Material plasma, Vec3 eye, float partial, long tick, double animationTime) {
        for (Mark mark : marks) {
            Frame frame = mark.contact.frame(level, partial);
            if (frame == null) continue;
            double heat = Math.clamp(1 - (tick - mark.tick + partial) / (double)HEAT_TICKS, 0, 1);
            Vec3 localSide=mark.contact.normal.cross(mark.contact.tangent);
            Vec3 worldSide=frame.normal.cross(frame.tangent);
            double hot=heat*heat*heat;
            int color=0xff0000|((int)(32+206*hot)<<8)|(int)(18+211*hot);
            for(HeatFace face:mark.patches){
                for(HeatPatch patch:new HeatPatch[]{face.a,face.b,face.c,face.d,face.d,face.c,face.b,face.a}){
                    Vec3 p=patch.point;
                    Vec3 vertex=frame.point.subtract(eye).add(frame.tangent.scale(p.dot(mark.contact.tangent)))
                        .add(frame.normal.scale(p.dot(mark.contact.normal))).add(worldSide.scale(p.dot(localSide)));
                    material.vertex(out,vertex,color,(int)(235*heat*patch.intensity));
                }
            }
        }
        for (Spray drop : spray) {
            double age = tick - drop.tick + partial;
            Vec3 tip = drop.at(age).subtract(eye);
            if (drop.molten) {
                drawMelt(out, plasma, tip, drop, age);
            } else {
                Vec3 tail = drop.at(Math.max(0, age - 1.8)).subtract(eye);
                LaserBeamMesh.drawImpactJet(out, plasma, tail, tail.lerp(tip, .5), tip,
                    drop.radius * .55, animationTime, drop.tick * 31 + Double.doubleToLongBits(drop.start.x));
            }
        }
    }

    private static void drawMelt(VertexConsumer out, LaserTestRenderer.Material material, Vec3 center,
                                 Spray drop, double age) {
        // A compact, faceted teardrop with a hot leading face and a cooling red skin.
        Vec3 axis = drop.velocity.add(0, -.068 * age, 0).normalize();
        Vec3 right = axis.cross(Math.abs(axis.y) > .9 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize();
        Vec3 up = axis.cross(right);
        Vec3 front = center.add(axis.scale(drop.radius));
        Vec3 back = center.subtract(axis.scale(1.9 * drop.radius));
        double heat = Math.clamp(1 - age / drop.life, 0, 1);
        int red = (int)(93 + 162 * heat);
        int skin = (red << 16) | ((int)(15 + 43 * heat) << 8) | 9;
        int hot = LaserBeamMesh.warmColor(.50 + .50 * heat, .30 + .70 * heat);
        Vec3 prev = center.add(right.scale(drop.radius));
        for (int j = 1; j <= 6; j++) {
            double angle = j * Math.PI / 3;
            Vec3 next = center.add(right.scale(drop.radius * Math.cos(angle))).add(up.scale(drop.radius * Math.sin(angle)));
            material.vertex(out, front, hot, 255);
            material.vertex(out, prev, skin, 255);
            material.vertex(out, next, skin, 255);
            material.vertex(out, front, hot, 255);
            material.vertex(out, back, skin, 255);
            material.vertex(out, next, skin, 255);
            material.vertex(out, prev, skin, 255);
            material.vertex(out, back, skin, 255);
            prev = next;
        }
    }
}
