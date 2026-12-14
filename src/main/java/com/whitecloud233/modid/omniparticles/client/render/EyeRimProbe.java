package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.logging.LogUtils;
import java.nio.ByteBuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

/** Native QA only: compare this exact GPU frame before and after the eye layer. */
final class EyeRimProbe implements AutoCloseable {
    private final int width,height;
    private final ByteBuffer before;
    private EyeRimProbe(int width,int height,ByteBuffer before) { this.width=width;this.height=height;this.before=before; }

    static EyeRimProbe capture(int w,int h) {
        if(w<=0||h<=0||w>4096||h>2160) return null;
        return new EyeRimProbe(w,h,read(w,h));
    }

    private static ByteBuffer read(int w,int h) {
        var pixels=MemoryUtil.memAlloc(w*h*4);
        int read=GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw=GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            if (read!=draw) GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,draw);
            GL11.glReadPixels(0,0,w,h,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,pixels);
            return pixels;
        } catch (RuntimeException e) {
            MemoryUtil.memFree(pixels);
            throw e;
        } finally {
            if(read!=draw) GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,read);
        }
    }

    void compare(int id, EyeRimRenderer.Sample frame) {
        var after=read(width,height);
        try {
            int altered=0,center=0,low=0,maxDelta=0;
            for (int y=0;y<height;y++) for(int x=0;x<width;x++) {
                int i=4*(y*width+x);
                int r=Math.abs(Byte.toUnsignedInt(before.get(i))-Byte.toUnsignedInt(after.get(i)));
                int g=Math.abs(Byte.toUnsignedInt(before.get(i+1))-Byte.toUnsignedInt(after.get(i+1)));
                int b=Math.abs(Byte.toUnsignedInt(before.get(i+2))-Byte.toUnsignedInt(after.get(i+2)));
                int d=Math.max(r,Math.max(g,b));
                if(d==0)continue;
                altered++;
                if(y*10<=height)low++;
                if(x*10>=width*3 && x*10<=width*7 && y*10>=height*3 && y*10<=height*7)center++;
                maxDelta=Math.max(maxDelta,d);
            }
            // Stable human edgePresence=.20 leaves its lowest possible rim vertex beyond clip.
            // The pre/post frame at tick 30 is a negative control, not an expected positive.
            boolean expectsInk=id!=30;
            boolean pass=center==0 && (expectsInk ? altered>0 : altered==0);
            LogUtils.getLogger().info("OMNI_EYE_PIXEL tick={} resolution={}x{} pass={} expectsInk={} changed={} centralChanged={} lowerTenth={} maxChannelStep={} auto={} camera={} t={} rim={} swell={}",
                    id,width,height,pass,expectsInk,altered,center,low,maxDelta,frame.autoCode(),frame.cameraWord(),frame.phase(),frame.rim(),frame.swell());
        } finally { MemoryUtil.memFree(after); }
    }

    @Override public void close() { MemoryUtil.memFree(before); }
}
