package dev.sablelightoverhaul.client;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Four 11x11 scalar end-depth grids, updated only when collision preprocessing changes. */
final class PlasmaDepthAtlas {
    private static int texture;
    private static final PlasmaBeamEnd[] owners=new PlasmaBeamEnd[4];
    private static final float[] depths=new float[44*11];
    private static boolean dirty=true;
    private PlasmaDepthAtlas(){}

    static void update(int slot,PlasmaBeamEnd mesh){
        if(owners[slot]==mesh)return;
        owners[slot]=mesh;
        if(mesh!=null)mesh.depthGrid(depths,slot);
        else for(int y=0;y<11;y++)for(int x=0;x<11;x++)depths[y*44+slot*11+x]=2.2f;
        dirty=true;
    }

    static int texture(){
        int previous=com.mojang.blaze3d.platform.GlStateManager._getInteger(GL11.GL_TEXTURE_BINDING_2D);
        if(texture==0){
            texture=GL11.glGenTextures();
            com.mojang.blaze3d.platform.GlStateManager._bindTexture(texture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_WRAP_S,org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_WRAP_T,org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL30.GL_R32F,44,11,0,GL11.GL_RED,GL11.GL_FLOAT,depths);
        }
        if(dirty){
            com.mojang.blaze3d.platform.GlStateManager._bindTexture(texture);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D,0,0,0,44,11,GL11.GL_RED,GL11.GL_FLOAT,depths);
            dirty=false;
        }
        com.mojang.blaze3d.platform.GlStateManager._bindTexture(previous);
        return texture;
    }
}
