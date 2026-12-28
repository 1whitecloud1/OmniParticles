package com.whitecloud233.modid.omniparticles.awakening.client;

import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import static com.whitecloud233.modid.omniparticles.awakening.client.AwakeningPrograms.*;

/** Visibility pages for the virtual star field and the wrist grains crossing into the live camera. */
final class AwakeningParticles {
    private AwakeningParticles() {}

    static void opening(StudyPath route, int row, int width, int height) {
        var score = AwakeningScore.get(route);
        boolean low = LayoutPrefs.lowAwakeningDetail();
        float ratio = height / (float) width;
        batch(score, row, ratio, height, true, false, low);
        batch(score, row, ratio, height, false, false, low);
        if (route != StudyPath.ARMS || program("eclipse") == null) return;
        var shader = program("eclipse");
        shader.setSampler("Sampler0", sheet("stage_halo"));
        shader.setSampler("Sampler1", sheet("stage_arms"));
        shader.safeGetUniform("Scene").set((float)row, ratio, 0f, 0f);
        draw(shader, 1, GLOW);
        if (row >= 74 && row < 78) {
            shader.safeGetUniform("Scene").set((float)row, ratio, 1f, 0f);
            draw(shader, 1, OVERLAY);
        }
    }

    static void carry(AwakeningScore score, int row, Matrix4f projection) {
        int age = row - AwakeningScore.RETURN;
        if (age < 0 || age >= 24) return;
        float ratio = Math.abs(projection.m00() / projection.m11());
        int height = Minecraft.getInstance().getMainRenderTarget().viewHeight;
        if (score.route == StudyPath.MOTION || ratio < 1 / 2.6f) batch(score, age, ratio, height, true, true, false);
        if (age < 15) batch(score, age, ratio, height, false, true, false);
    }

    private static void batch(AwakeningScore score, int row, float ratio, int height,
                              boolean stars, boolean carry, boolean thin) {
        var shader = program(stars ? "stars" : "swarm");
        if (shader == null) return;
        boolean river = score.route == StudyPath.MOTION;
        int pages = carry ? (stars ? 10 : 6) : score.batches(row, stars);
        if (ratio < 1 / 2.6f) pages = stars ? (river ? 19 : 10) : 7;
        if (score.route == StudyPath.LAW) pages = stars ? 0 : Math.min(pages, 2);
        if (pages == 0) return;
        float share = AwakeningCast.smooth(Math.max((29 - row) / 12., (row - 41) / 10.));
        if (thin) pages = stars && river && share == 0 ? (3 * pages + 7) / 8 : (pages + 1) / 2;
        shader.setSampler("Sampler0", sheet("stage_seeds"));
        shader.safeGetUniform("Scene").set((float)row, ratio, (float)score.route.ordinal() + 1, height);
        for (int i = 0; i < pages; ++i) {
            shader.safeGetUniform("Page").set((float)i, carry ? 1f : 0f, thin ? 1f : 0f, share);
            draw(shader, 1728, GLOW);
        }
    }
}
