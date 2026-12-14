package com.whitecloud233.modid.omniparticles.render.bedrock;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.lwjgl.opengl.GL11;

/**
 * Per-world-frame bridge for authored world body draws and the Bedrock skill batch. Oculus's world pass
 * locks color/depth writes on ordinary ShaderInstance programs. Defer the existing draws
 * rather than patching that lock (which also protects shadow rendering and the G-buffer).
 */
public final class SkillFxFrame {
    private static Scene scene;
    private SkillFxFrame() {}

    public static void begin() {
        scene=null;
        if (!OculusPack.enabled()) return;
        var mc=Minecraft.getInstance();
        var target=mc.getMainRenderTarget();
        if(mc.level!=null && target!=null && target.getDepthTextureId()>0)
            scene=new Scene(mc.level,target,target.frameBufferId,target.getDepthTextureId(),
                    target.viewWidth,target.viewHeight);
    }

    /** A repeated stage in the same world frame or a shaderpack shadow pass must not submit twice. */
    static boolean suppress() {
        return scene!=null && (scene.flushed || scene.draw!=null || OculusPack.shadowPass());
    }

    static boolean defer(Runnable draw) {
        var next=scene;
        if(next==null)return false;
        if(!next.flushed && next.draw==null)next.draw=draw;
        return true;
    }

    /** Only opted-in world materials may enqueue; never submit them into the shadow pass. */
    static boolean deferBody(Runnable draw) {
        var frame=scene;
        if(frame==null || frame.flushed)return false;
        if(!OculusPack.shadowPass())frame.bodies.add(draw);
        return true;
    }

    /** Called after LevelRenderer and its pack composite return, before vanilla clears scene depth. */
    public static void finish() {
        var frame=scene;
        if(frame==null || frame.flushed)return;
        frame.flushed=true;
        Runnable batch=frame.draw;
        frame.draw=null;
        try {
            if(batch==null && frame.bodies.isEmpty())return;
            var mc=Minecraft.getInstance();
            var main=mc.getMainRenderTarget();
            if(mc.level!=frame.level || main!=frame.target || main.frameBufferId!=frame.framebuffer
                    || main.getDepthTextureId()!=frame.depthTexture || main.viewWidth!=frame.width
                    || main.viewHeight!=frame.height || OculusPack.shadowPass())return;

            try(var state=new SkillFxGlState()) {
                main.bindWrite(true);
                RenderSystem.depthFunc(GL11.GL_LEQUAL);
                // Opaque/cutout bodies contribute depth before translucent skills.
                for(var body:frame.bodies)body.run();
                if(batch!=null)batch.run();
            }
        } finally {
            frame.bodies.clear();
        }
    }

    public static void discard() { scene=null; }

    private static final class Scene {
        final ClientLevel level;
        final RenderTarget target;
        final int framebuffer,depthTexture,width,height;
        final java.util.ArrayList<Runnable> bodies=new java.util.ArrayList<>();
        Runnable draw;
        boolean flushed;

        Scene(ClientLevel level,RenderTarget target,int framebuffer,int depthTexture,int width,int height) {
            this.level=level;
            this.target=target;
            this.framebuffer=framebuffer;
            this.depthTexture=depthTexture;
            this.width=width;
            this.height=height;
        }
    }
}
