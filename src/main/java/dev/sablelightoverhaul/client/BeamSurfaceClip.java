package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Clip one shared beam material into adjacent cross-section cells without rebuilding its pattern. */
final class BeamSurfaceClip {
    record Cell(double x,double y,double end) {}
    record Vertex(Vec3 pos,int color,int alpha) {
        Vertex lerp(Vertex b,double t){
            int color=0;
            for(int shift:new int[]{0,8,16}){
                double a=(this.color>>shift)&255,other=(b.color>>shift)&255;
                color|=((int)Math.round(a+(other-a)*t))<<shift;
            }
            return new Vertex(pos.lerp(b.pos,t),color,(int)Math.round(alpha+(b.alpha-alpha)*t));
        }
    }
    private final Vec3 origin,axis,side,up;
    private final double pitch;
    private final List<Cell> cells;
    BeamSurfaceClip(Vec3 origin,Vec3 axis,Vec3 side,Vec3 up,double pitch,List<Cell> cells){
        this.origin=origin;this.axis=axis;this.side=side;this.up=up;this.pitch=pitch;this.cells=List.copyOf(cells);
    }

    void quad(VertexConsumer out,LaserTestRenderer.Material material,Vertex... vertices){
        boolean before=true;
        for(Vertex v:vertices)before&=v.pos.subtract(origin).dot(axis)<=0;
        if(before){for(Vertex v:vertices)material.vertex(out,v.pos,v.color,v.alpha);return;}
        for(Cell cell:cells){
            List<Vertex> polygon=new ArrayList<>(List.of(vertices));
            polygon=cut(polygon,side,cell.x-pitch*.5,false);
            polygon=cut(polygon,side,cell.x+pitch*.5,true);
            polygon=cut(polygon,up,cell.y-pitch*.5,false);
            polygon=cut(polygon,up,cell.y+pitch*.5,true);
            polygon=cut(polygon,axis,cell.end,true);
            for(int i=1;i+1<polygon.size();i++){
                Vertex[] triangle={polygon.getFirst(),polygon.get(i),polygon.get(i+1),polygon.getFirst()};
                for(Vertex v:triangle)material.vertex(out,v.pos,v.color,v.alpha);
            }
        }
    }

    private List<Vertex> cut(List<Vertex> polygon,Vec3 normal,double limit,boolean below){
        var result=new ArrayList<Vertex>();
        if(polygon.isEmpty())return result;
        Vertex previous=polygon.getLast();
        double prev=(previous.pos.subtract(origin).dot(normal)-limit)*(below?1:-1);
        for(Vertex current:polygon){
            double value=(current.pos.subtract(origin).dot(normal)-limit)*(below?1:-1);
            if((value<=0)!=(prev<=0))result.add(previous.lerp(current,prev/(prev-value)));
            if(value<=0)result.add(current);
            previous=current;prev=value;
        }
        return result;
    }
}
