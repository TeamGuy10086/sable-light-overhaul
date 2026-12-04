package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlasmaVisualRadiusTest {
    @Test void productionMeshScalesCoreAndOuterGeometryIndependently(){
        var first=draw(1,1);var second=draw(1.1,1.4);
        assertTrue(first.core>0);assertTrue(first.outer>0);
        assertEquals(first.core*1.1,second.core,1e-5);
        assertEquals(first.outer*1.4,second.outer,1e-5);
        assertEquals(first.coreVertices,second.coreVertices);assertEquals(first.outerVertices,second.outerVertices);
        assertEquals(first.maxZ,second.maxZ,1e-6);
    }
    private static Capture draw(double core,double outer){
        var capture=new Capture();var origin=new Vec3(0,0,5);var axis=new Vec3(0,0,1);
        var a=new LaserTestRenderer.Material(.1f,0,0).aperture(origin,axis,core);
        var b=new LaserTestRenderer.Material(.9f,0,0).aperture(origin,axis,outer);
        LaserBeamMesh.draw(capture,a,b,origin,axis,8,123,42,false,1);return capture;
    }
    private static final class Capture implements VertexConsumer {
        float x,y,z,u;double core,outer,maxZ;int coreVertices,outerVertices;
        public VertexConsumer addVertex(float x,float y,float z){this.x=x;this.y=y;this.z=z;return this;}
        public VertexConsumer setColor(int r,int g,int b,int a){return this;}
        public VertexConsumer setUv(float u,float v){this.u=u;return this;}
        public VertexConsumer setUv1(int u,int v){return this;}
        public VertexConsumer setUv2(int u,int v){double radial=Math.hypot(x,y);maxZ=Math.max(maxZ,z);
            if(this.u<.5){core=Math.max(core,radial);coreVertices++;}else{outer=Math.max(outer,radial);outerVertices++;}return this;}
        public VertexConsumer setNormal(float x,float y,float z){return this;}
    }
}
