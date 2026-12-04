package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

/** Compress after material rotation, keeping the ground silhouette level while its detail rolls. */
final class DownwashProjection implements VertexConsumer {
    private VertexConsumer target;
    private float cx,cy,cz,ux,uy,uz,compression;
    VertexConsumer bind(VertexConsumer target,Vec3 center,Vec3 up,float aspect){
        this.target=target;cx=(float)center.x;cy=(float)center.y;cz=(float)center.z;
        ux=(float)up.x;uy=(float)up.y;uz=(float)up.z;compression=1-aspect;return this;
    }
    @Override public VertexConsumer addVertex(float x,float y,float z){
        float vertical=((x-cx)*ux+(y-cy)*uy+(z-cz)*uz)*compression;
        target.addVertex(x-ux*vertical,y-uy*vertical,z-uz*vertical);return this;
    }
    @Override public VertexConsumer setColor(int r,int g,int b,int a){target.setColor(r,g,b,a);return this;}
    @Override public VertexConsumer setUv(float u,float v){target.setUv(u,v);return this;}
    @Override public VertexConsumer setUv1(int u,int v){target.setUv1(u,v);return this;}
    @Override public VertexConsumer setUv2(int u,int v){target.setUv2(u,v);return this;}
    @Override public VertexConsumer setNormal(float x,float y,float z){target.setNormal(x,y,z);return this;}
}
