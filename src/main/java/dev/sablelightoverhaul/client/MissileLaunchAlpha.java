package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;

/** Fade existing exhaust opacity without changing its UV, thermal encoding or geometry. */
final class MissileLaunchAlpha implements VertexConsumer {
    private VertexConsumer target;private float alpha;
    VertexConsumer bind(VertexConsumer target,double alpha){this.target=target;this.alpha=(float)Math.clamp(alpha,0,1);return this;}
    @Override public VertexConsumer addVertex(float x,float y,float z){target.addVertex(x,y,z);return this;}
    @Override public VertexConsumer setColor(int r,int g,int b,int a){target.setColor(r,g,b,Math.round(a*alpha));return this;}
    @Override public VertexConsumer setUv(float u,float v){target.setUv(u,v);return this;}
    @Override public VertexConsumer setUv1(int u,int v){target.setUv1(u,v);return this;}
    @Override public VertexConsumer setUv2(int u,int v){target.setUv2(u,v);return this;}
    @Override public VertexConsumer setNormal(float x,float y,float z){target.setNormal(x,y,z);return this;}
}
