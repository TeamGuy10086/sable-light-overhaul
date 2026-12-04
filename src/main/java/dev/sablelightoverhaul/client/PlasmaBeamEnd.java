package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Independently clipped cross-section samples. No faces span different impact depths. */
final class PlasmaBeamEnd {
    static final double OVERLAP=2.2;
    record Stream(Vec3 start,Vec3 axis,double length,boolean hit,long seed) {}
    private final List<Stream> streams;
    private final double pitch;

    private PlasmaBeamEnd(List<Stream> streams,double pitch){this.streams=List.copyOf(streams);this.pitch=pitch;}

    interface Surface { double distance(Vec3 start,Vec3 axis,double length); }

    private record Collider(BlockPos pos,net.minecraft.world.phys.shapes.VoxelShape shape) {}

    static PlasmaBeamEnd prepare(ClientLevel level,PlasmaImpact.Contact contact,double radius){
        List<Collider> colliders=new ArrayList<>();
        BlockPos center=BlockPos.containing(contact.point());
        // Conservative finite swept cylinder, including wide weapon apertures. No chunk loads.
        double skew=contact.skew();
        Vec3 queryAxis=contact.tangent().scale(skew).subtract(contact.normal().scale(Math.sqrt(Math.max(0,1-skew*skew))));
        int ex=queryExtent(radius,queryAxis.x),ey=queryExtent(radius,queryAxis.y),ez=queryExtent(radius,queryAxis.z);
        for(int x=-ex;x<=ex;x++)for(int y=-ey;y<=ey;y++)for(int z=-ez;z<=ez;z++){
            BlockPos pos=center.offset(x,y,z);
            Vec3 delta=Vec3.atCenterOf(pos).subtract(contact.point());
            double axial=delta.dot(queryAxis);
            if(axial < -OVERLAP-1 || axial > 4 || delta.lengthSqr()-axial*axial > (radius+1)*(radius+1))continue;
            if(!level.hasChunkAt(pos))continue;
            var shape=level.getBlockState(pos).getCollisionShape(level,pos,CollisionContext.empty());
            if(!shape.isEmpty())colliders.add(new Collider(pos,shape));
        }
        return prepare(contact,(start,axis,length)->{
            Vec3 end=start.add(axis.scale(length));
            double closest=length;
            for(var collider:colliders){
                var hit=collider.shape.clip(start,end,collider.pos);
                if(hit!=null)closest=Math.min(closest,start.distanceTo(hit.getLocation()));
            }
            return closest;
        },radius);
    }

    private static int queryExtent(double radius,double component){
        return Math.max(4,(int)Math.ceil(radius*Math.sqrt(Math.max(0,1-component*component))+3*Math.abs(component)+1));
    }

    static PlasmaBeamEnd prepare(PlasmaImpact.Contact contact,Surface surface){
        return prepare(contact,surface,.9);
    }

    static PlasmaBeamEnd prepare(PlasmaImpact.Contact contact,Surface surface,double radius){
        double pitch=radius/5;
        Vec3 normal=contact.normal(),tangent=contact.tangent(),side=normal.cross(tangent);
        double skew=contact.skew();
        Vec3 axis=tangent.scale(skew).subtract(normal.scale(Math.sqrt(Math.max(0,1-skew*skew))));
        Vec3 up=axis.cross(side).normalize();
        List<Stream> streams=new ArrayList<>();
        for(int x=-5;x<=5;x++)for(int y=-5;y<=5;y++){
            Vec3 offset=side.scale(x*pitch).add(up.scale(y*pitch));
            if(offset.lengthSqr()>radius*radius)continue;
            Vec3 start=contact.point().subtract(axis.scale(OVERLAP)).add(offset);
            double maximum=OVERLAP+3.0;
            double distance=Math.clamp(surface.distance(start,axis,maximum),0,maximum);
            streams.add(new Stream(start,axis,distance,distance<maximum-1e-6,x*179L+y*977L));
        }
        var result=new PlasmaBeamEnd(streams,pitch);
        result.gridSide=side;
        return result;
    }

    List<Stream> streams(){return streams;}

    void depthGrid(float[] target,int slot){
        Vec3 axis=streams.getFirst().axis;
        // Derive the grid origin from symmetric sample bounds.
        Vec3 center=Vec3.ZERO;
        for(Stream stream:streams)center=center.add(stream.start);
        center=center.scale(1.0/streams.size());
        Vec3 side=gridSide,up=axis.cross(side).normalize();
        for(int y=0;y<11;y++)for(int x=0;x<11;x++){
            Vec3 desired=center.add(side.scale((x-5)*pitch)).add(up.scale((y-5)*pitch));
            Stream nearest=streams.getFirst();double distance=Double.POSITIVE_INFINITY;
            for(Stream stream:streams){
                double d=desired.distanceToSqr(stream.start);
                if(d<distance){distance=d;nearest=stream;}
            }
            target[y*44+slot*11+x]=(float)nearest.length;
        }
    }

    private Vec3 gridSide;

    org.joml.Vector4f sideUniform(PlasmaImpact.Frame frame){
        Vec3 side=frame.normal().cross(frame.tangent());
        return new org.joml.Vector4f((float)side.x,(float)side.y,(float)side.z,(float)pitch);
    }

    LaserTestRenderer.Material clipped(LaserTestRenderer.Material material,PlasmaImpact.Frame frame,
                                       PlasmaImpact.Contact contact,Vec3 eye){
        Vec3 localNormal=contact.normal(),localTangent=contact.tangent();
        Vec3 localSide=localNormal.cross(localTangent);
        Vec3 worldSide=frame.normal().cross(frame.tangent());
        java.util.function.Function<Vec3,Vec3> rotate=v->frame.tangent().scale(v.dot(localTangent))
            .add(frame.normal().scale(v.dot(localNormal))).add(worldSide.scale(v.dot(localSide)));
        Vec3 localAxis=streams.getFirst().axis;
        Vec3 worldAxis=rotate.apply(localAxis);
        Vec3 origin=frame.point().subtract(eye).subtract(worldAxis.scale(OVERLAP));
        Vec3 side=rotate.apply(localSide),up=worldAxis.cross(side).normalize();
        var cells=new ArrayList<BeamSurfaceClip.Cell>();
        Vec3 localOrigin=contact.point().subtract(localAxis.scale(OVERLAP));
        Vec3 localUp=localAxis.cross(localSide).normalize();
        for(Stream stream:streams){
            Vec3 offset=stream.start.subtract(localOrigin);
            cells.add(new BeamSurfaceClip.Cell(offset.dot(localSide),offset.dot(localUp),
                stream.length-(stream.hit?.025:0)));
        }
        return material.clipped(new BeamSurfaceClip(origin,worldAxis,side,up,pitch,cells));
    }
}
