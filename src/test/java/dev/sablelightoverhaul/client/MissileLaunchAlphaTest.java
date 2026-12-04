package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MissileLaunchAlphaTest {
    static final class Capture implements VertexConsumer {
        int r,g,b,a,lu,lv;float x,y,z,u,v;
        public VertexConsumer addVertex(float x,float y,float z){this.x=x;this.y=y;this.z=z;return this;}
        public VertexConsumer setColor(int r,int g,int b,int a){this.r=r;this.g=g;this.b=b;this.a=a;return this;}
        public VertexConsumer setUv(float u,float v){this.u=u;this.v=v;return this;}
        public VertexConsumer setUv1(int u,int v){return this;}
        public VertexConsumer setUv2(int u,int v){lu=u;lv=v;return this;}
        public VertexConsumer setNormal(float x,float y,float z){return this;}
    }
    @Test void shutdownOnlyChangesOpacityAndPreservesMaterialEncoding(){
        var c=new Capture();var fade=new MissileLaunchAlpha();
        fade.bind(c,.5).addVertex(1,2,3).setUv(-512,.75f).setColor(12,64,128,200).setUv2(240,240);
        assertEquals(100,c.a);assertEquals(12,c.r);assertEquals(64,c.g);assertEquals(128,c.b);
        assertEquals(-512,c.u);assertEquals(.75f,c.v);assertEquals(1,c.x);assertEquals(2,c.y);assertEquals(3,c.z);assertEquals(240,c.lu);assertEquals(240,c.lv);
        fade.bind(c,0).setColor(1,2,3,255);assertEquals(0,c.a);
    }
}
