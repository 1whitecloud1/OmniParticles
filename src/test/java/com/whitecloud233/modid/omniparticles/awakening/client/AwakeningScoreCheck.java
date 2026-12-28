package com.whitecloud233.modid.omniparticles.awakening.client;

import com.whitecloud233.modid.omniparticles.study.StudyPath;

/** Time, optical data and light placement can be verified without a live GL context. */
public final class AwakeningScoreCheck {
    private static int checks;

    private static void require(boolean ok, Object context) {
        if (!ok) throw new AssertionError(context);
        ++checks;
    }

    private static void close(double actual, double expected) {
        require(Math.abs(actual - expected) < 1.e-6, actual + " != " + expected);
    }

    public static void main(String[] args) {
        int[] cuts = {45, 47, 45, 67, 67, 67};
        int[] previews = {120, 90, 129, 241, 241, 241};
        int[] totals = {91, 196, 91, 112, 112, 112};
        int[] last = {73, 60, 83, 322, 322, 322};
        for (var path : StudyPath.values()) {
            int i = path.ordinal();
            var score = AwakeningScore.get(path);
            require(score.frames(false) == cuts[i] && score.frames(true) == previews[i], path);
            close(score.seconds(false), (i == 1 ? 150 : cuts[i]) / 60.);
            close(score.seconds(true), (i == 1 ? 150 : previews[i]) / 60.);
            close(score.seconds(false) + score.returnSeconds(), totals[i] / 60.);
            require(score.filmRow(0, false) == (i < 3 ? 0 : 256), path);
            require(score.filmRow(score.seconds(false), false) == last[i], path);
            require(score.filmRow(score.seconds(true), true) == previews[i] - 1, path);
            close(score.follow(score.seconds(false)), i < 3 ? 0 : 1);
            close(score.follow(score.seconds(false) + score.returnSeconds()), 46);
            for (int k = 0; k < 47; ++k) {
                var shot = AwakeningHandoff.sample(score, k, 90f);
                require(Double.isFinite(shot.offset().lengthSqr()) && Float.isFinite(shot.pitch())
                        && Float.isFinite(shot.yaw()) && Float.isFinite(shot.roll()) && shot.fov() > 0, path);
                if (k <= 32) close(shot.blend(), 0);
                if (k == 46) close(shot.blend(), 1);
            }
            for (int row = 0; row < 537; row++) {
                var cue = AwakeningLighting.resolve(score, row, false, .2f, .8f, -1);
                require(cue.row() == row && cue.route() == i + 1 && cue.center() == 819 + 4096 * 3276, path);
                if (row == 342) require((cue.impulse() & 255) == 255, path);
                if (row == 357 || row == 341) require((cue.impulse() & 255) == 0, path);
                if (cue.burst() != 0) require((cue.burst() & 65535) == 51 + 256 * 204, path);
                if (!score.rite) {
                    var full = AwakeningLighting.resolve(score, row, true, .1f, .9f, -1);
                    require(full.center() == score.light(row, 8) && full.burst() == score.light(row, 3), path);
                    for (int j = 0; j < 4; ++j) require(score.cells(row, j) <= 7168, path);
                }
            }
            if (!score.rite) {
                require(AwakeningLighting.resolve(score, 342, false, .5f, .5f, 12345).lamp() == 12345, path);
                for (int k = 0; k < previews[i]; k++)
                    require(score.batches(k, true) <= 19 && score.batches(k, false) <= 7, path);
            }
        }
        System.out.println("AwakeningScoreCheck passed: " + checks + " checks, 6 tracks, 3222 light rows");
    }
}
