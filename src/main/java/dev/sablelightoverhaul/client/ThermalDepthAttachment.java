package dev.sablelightoverhaul.client;

import static org.lwjgl.opengl.GL33.*;

/** Read-only borrowing: never copy, clear, allocate, resize or delete the scene's depth storage. */
final class ThermalDepthAttachment implements AutoCloseable {
    private final int destination, type;
    private final boolean stencil;
    private boolean closed;
    private ThermalDepthAttachment(int destination,int type,boolean stencil) {
        this.destination=destination;this.type=type;this.stencil=stencil;
    }
    static ThermalDepthAttachment borrow(int source,int destination) {
        if(source<=0 || source==destination)throw new IllegalStateException("No independent scene depth framebuffer");
        int previous=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        boolean stencil=glIsEnabled(GL_STENCIL_TEST),attached=false;
        int type=GL_NONE;
        try {
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,source);
            type=glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE);
            int name=glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
            if(name<=0 || (type!=GL_TEXTURE && type!=GL_RENDERBUFFER))throw new IllegalStateException("Scene framebuffer has no usable depth attachment");
            int level=type==GL_TEXTURE?glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_FRAMEBUFFER_ATTACHMENT_TEXTURE_LEVEL):0;
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,destination);
            if(type==GL_TEXTURE)glFramebufferTexture(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,name,level);
            else glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_RENDERBUFFER,name);
            attached=true;
            if(glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Thermal framebuffer cannot share this scene depth");
            glDisable(GL_STENCIL_TEST);
            return new ThermalDepthAttachment(destination,type,stencil);
        } catch(RuntimeException failure) {
            if(attached)detach(destination,type);
            if(stencil)glEnable(GL_STENCIL_TEST);else glDisable(GL_STENCIL_TEST);
            throw failure;
        } finally {glBindFramebuffer(GL_DRAW_FRAMEBUFFER,previous);}
    }
    private static void detach(int destination,int type) {
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,destination);
        if(type==GL_RENDERBUFFER)glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_RENDERBUFFER,0);
        else glFramebufferTexture(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,0,0);
    }
    @Override public void close() {
        if(closed)return;
        closed=true;
        int previous=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        try {detach(destination,type);}
        finally {
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,previous);
            if(stencil)glEnable(GL_STENCIL_TEST);else glDisable(GL_STENCIL_TEST);
        }
    }
}
