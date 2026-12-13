package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.BufferUtils;
import java.nio.IntBuffer;
import static org.lwjgl.opengl.GL33.*;

/** Owns only the tile upload boundary. Driver/client memory must never inherit foreign unpack state. */
final class LightTileTexture {
    static final int MAX_TEXELS=1<<20; // At most 4 MiB of tile data, never a display-size allocation.
    private static IntBuffer staging;
    private static boolean failed;
    private LightTileTexture(){}

    static int gridSize(int extent){return extent>0?(int)(((long)extent+15L)/16L):0;}
    static boolean validGrid(int width,int height){
        int x=gridSize(width),y=gridSize(height);
        return x>0&&y>0&&x<=32768&&y<=32768&&(long)x*y<=MAX_TEXELS;
    }
    static boolean validData(int width,int height,int[] source){
        return width>0&&height>0&&width<=32768&&height<=32768&&source!=null
                &&(long)width*height<=MAX_TEXELS&&(long)width*height<=source.length;
    }
    /** Permit a retry after a resource reload; normal frames do not repeat a failed allocation. */
    static void retry(){failed=false;}
    static int upload(int texture,int width,int height,int[] source){
        if(failed||!validData(width,height,source))return 0;
        RenderSystem.assertOnRenderThread();
        int owned=texture;boolean created=false;
        try(UnpackState ignored=new UnpackState()){
            int maximum=glGetInteger(GL_MAX_TEXTURE_SIZE);
            if(width>maximum||height>maximum)return 0;
            if(owned==0||!glIsTexture(owned)){
                owned=GlStateManager._genTexture();created=true;
            }
            // Force actual GL and Blaze3D's binding cache to agree, even after a foreign raw GL bind.
            bind(owned);
            if(glGetInteger(GL_TEXTURE_BINDING_2D)!=owned){
                failed=true;
                if(created){GlStateManager._deleteTexture(owned);created=false;}
                com.mojang.logging.LogUtils.getLogger().warn("SLO tile texture binding was not confirmed; using untiled lighting until resource reload");
                return 0;
            }
            int oldWidth=glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_WIDTH);
            int oldHeight=glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_HEIGHT);
            int oldFormat=glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_INTERNAL_FORMAT);
            if(created||oldWidth!=width||oldHeight!=height||oldFormat!=GL_R32UI){
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
                glTexImage2D(GL_TEXTURE_2D,0,GL_R32UI,width,height,0,GL_RED_INTEGER,GL_UNSIGNED_INT,(IntBuffer)null);
                if(glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_WIDTH)!=width
                    ||glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_HEIGHT)!=height
                    ||glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_INTERNAL_FORMAT)!=GL_R32UI){
                    failed=true;
                    if(created){GlStateManager._deleteTexture(owned);created=false;}
                    com.mojang.logging.LogUtils.getLogger().warn("SLO tile storage allocation was not confirmed; using untiled lighting until resource reload");
                    return 0;
                }
            }
            int count=Math.multiplyExact(width,height);
            if(staging==null||staging.capacity()<count)
                staging=BufferUtils.createIntBuffer(Math.max(256,Integer.highestOneBit(count-1)<<1));
            staging.clear();staging.put(source,0,count);staging.flip();
            glTexSubImage2D(GL_TEXTURE_2D,0,0,0,width,height,GL_RED_INTEGER,GL_UNSIGNED_INT,staging);
            return owned;
        }catch(RuntimeException failure){
            failed=true;
            if(created)GlStateManager._deleteTexture(owned);
            com.mojang.logging.LogUtils.getLogger().warn("SLO tile upload failed; using untiled lighting until resource reload",failure);
            return 0;
        }
    }
    private static void bind(int id){GlStateManager._bindTexture(id);glBindTexture(GL_TEXTURE_2D,id);}
    /** Changes only unit zero and unpack state; all are restored on success, early exit or Java failure. */
    static final class UnpackState implements AutoCloseable {
        private static final int[] NAMES={GL_UNPACK_ALIGNMENT,GL_UNPACK_ROW_LENGTH,GL_UNPACK_SKIP_ROWS,
                GL_UNPACK_SKIP_PIXELS,GL_UNPACK_SWAP_BYTES,GL_UNPACK_LSB_FIRST,GL_UNPACK_IMAGE_HEIGHT,GL_UNPACK_SKIP_IMAGES};
        private final int active=glGetInteger(GL_ACTIVE_TEXTURE),pbo=glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING);
        private final int[] values=new int[NAMES.length];
        private final int binding;
        UnpackState(){
            for(int i=0;i<NAMES.length;i++)values[i]=glGetInteger(NAMES[i]);
            RenderSystem.activeTexture(GL_TEXTURE0);glActiveTexture(GL_TEXTURE0);
            binding=glGetInteger(GL_TEXTURE_BINDING_2D);
            glBindBuffer(GL_PIXEL_UNPACK_BUFFER,0);
            for(int i=0;i<NAMES.length;i++)glPixelStorei(NAMES[i],i==0?4:0);
        }
        @Override public void close(){
            for(int i=0;i<NAMES.length;i++)glPixelStorei(NAMES[i],values[i]);
            glBindBuffer(GL_PIXEL_UNPACK_BUFFER,pbo);
            RenderSystem.activeTexture(GL_TEXTURE0);glActiveTexture(GL_TEXTURE0);bind(binding);
            RenderSystem.activeTexture(active);glActiveTexture(active);
        }
    }
}
