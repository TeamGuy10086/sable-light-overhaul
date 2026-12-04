package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DownwashProjectionTest {
    @Test void rotationPreservesHorizontalAndVerticalEllipseExtents(){
        var out=new Capture();var projection=new DownwashProjection();
        projection.bind(out,new Vec3(10,20,30),new Vec3(0,1,0),.65f);
        for(int roll=0;roll<360;roll+=15){
            double maxX=0,maxY=0;
            for(int i=0;i<360;i++){
                double angle=Math.toRadians(i+roll);
                projection.addVertex((float)(10+Math.cos(angle)),(float)(20+Math.sin(angle)),30);
                maxX=Math.max(maxX,Math.abs(out.x-10));maxY=Math.max(maxY,Math.abs(out.y-20));
            }
            assertEquals(1,maxX,1e-5);assertEquals(.65,maxY,1e-5);
        }
    }
    private static final class Capture implements VertexConsumer {
        float x,y;
        public VertexConsumer addVertex(float x,float y,float z){this.x=x;this.y=y;return this;}
        public VertexConsumer setColor(int r,int g,int b,int a){return this;}
        public VertexConsumer setUv(float u,float v){return this;}
        public VertexConsumer setUv1(int u,int v){return this;}
        public VertexConsumer setUv2(int u,int v){return this;}
        public VertexConsumer setNormal(float x,float y,float z){return this;}
    }
}
