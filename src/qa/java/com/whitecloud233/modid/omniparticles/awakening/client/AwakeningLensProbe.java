package com.whitecloud233.modid.omniparticles.awakening.client;

import com.whitecloud233.modid.omniparticles.study.StudyPath;
import net.minecraft.client.Minecraft;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Package access for the optional game fixture, never included in a normal build. */
public final class AwakeningLensProbe {
    private AwakeningLensProbe() {}

    public static boolean ready() {
        for (String name : AwakeningPost.PROGRAMS) if (AwakeningPrograms.program(name) == null) return false;
        for (String name : new String[]{"arena", "stage", "project", "stars", "swarm", "eclipse", "body", "sign", "pulse"})
            if (AwakeningPrograms.program(name) == null) return false;
        for (var route : StudyPath.values()) {
            if (AwakeningPrograms.program("field_" + route.id()) == null) return false;
            if (AwakeningScore.get(route).rite && AwakeningPrograms.program("film_" + route.id()) == null) return false;
        }
        return true;
    }

    /** A patch of open sky left of the central overlay in the flat testing world. An incorrectly decoded
     * packed alpha used to turn this entire area black apart from a handful of single-pixel lines. */
    public static int skyBrightness() {
        var main = Minecraft.getInstance().getMainRenderTarget();
        int previous = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        var pixels = BufferUtils.createByteBuffer(32 * 16 * 4);
        try {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
            GL11.glReadPixels(main.viewWidth / 4, 3 * main.viewHeight / 4, 32, 16,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previous);
        }
        int total = 0;
        for (int i = 0; i < pixels.capacity(); i += 4)
            total += (pixels.get(i) & 255) + (pixels.get(i + 1) & 255) + (pixels.get(i + 2) & 255);
        return total / (32 * 16 * 3);
    }

    public record Finish(int ageTicks, int row) {}

    public static Finish finish() {
        var cast = AwakeningPresentation.cast(Minecraft.getInstance().player);
        if (cast == null || cast.action != AwakeningCast.END || cast.ending >= 0) return null;
        double now = AwakeningPresentation.now(0);
        var pose = cast.pose(now);
        int row = cast.rite() ? pose.row() : AwakeningArena.row(cast, pose, -1, now);
        return new Finish((int)(now - cast.changed), row);
    }

    public static boolean film() { return AwakeningReplay.showing(); }
    public static int follow() { return AwakeningReplay.returning(); }
    public static boolean compositing() { return AwakeningPost.active(); }
    public static double duration(String path, boolean preview) {
        var score = AwakeningScore.get(StudyPath.find(path));
        return score.seconds(preview) + (preview ? 0 : score.returnSeconds());
    }
}
