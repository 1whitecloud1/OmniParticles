package com.whitecloud233.modid.omniparticles.awakening.client;

import com.google.gson.Gson;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;

/** The six 60 Hz exports. Frame indices, camera knots and packed light words have no game state. */
final class AwakeningScore {
    static final int HZ = 60;
    static final int CONTACT = 342, THAW = 357, RETURN = 490;
    private static final EnumMap<StudyPath, AwakeningScore> SCORES = new EnumMap<>(StudyPath.class);

    private record Data(int frames, double[] cut, double[][] track, int[][] levels, int[] index, int[][] draw, int[][] batches) {}
    private final Data data;
    final StudyPath route;
    final boolean rite;

    static AwakeningScore get(StudyPath route) {
        return SCORES.computeIfAbsent(route, AwakeningScore::new);
    }

    private AwakeningScore(StudyPath route) {
        this.route = route;
        rite = switch (route) {
            case CRAFT, BIO, ECHO -> true;
            default -> false;
        };
        String name = "/assets/omniparticles/awakening/" + route.id() + ".json";
        try (var in = AwakeningScore.class.getResourceAsStream(name)) {
            if (in == null) throw new IOException("Missing " + name);
            data = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Data.class);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read " + name, ex);
        }
        if (data.track.length != 47 || data.index.length != RETURN + data.track.length
                || data.frames < 1 || data.cut.length < 2 || !rite && (data.batches.length != data.frames || data.draw.length != data.index.length))
            throw new IllegalArgumentException("Invalid score " + name);
        for (var camera : data.track) if (camera.length != 10) throw new IllegalArgumentException(name);
        for (var row : data.index) if (row < 0 || row >= data.levels.length) throw new IllegalArgumentException(name);
        for (var words : data.levels) {
            if (words.length != (rite ? 8 : 10)) throw new IllegalArgumentException(name);
            for (int word : words) if (word < 0 || word > 0xffffff) throw new IllegalArgumentException(name);
        }
    }

    int light(int row, int field) { return data.levels[data.index[row]][field]; }
    int cells(int row, int layer) { return data.draw[row][layer]; }
    int batches(int row, boolean stars) { return data.batches[row][stars ? 0 : 1]; }
    int frames(boolean replay) { return replay ? data.frames : data.cut.length - (rite ? 0 : 1); }
    double seconds(boolean replay) { return route == StudyPath.MOTION ? 2.5 : frames(replay) / (double) HZ; }
    double returnSeconds() { return (data.track.length - 1 - (rite ? 1 : 0)) / (double) HZ; }

    int filmRow(double age, boolean replay) {
        int frames = frames(replay);
        double time = Math.min(Math.nextDown((double) frames), Math.max(0., age * (frames / seconds(replay))));
        int frame = (int) time;
        if (replay) return frame;
        double row = data.cut[frame];
        if (route == StudyPath.MOTION) row += (data.cut[frame + 1] - row) * (time - frame);
        return (int) (row + .5);
    }

    /** The last rite opening frame already contains camera knot zero. */
    double follow(double age) { return (age - seconds(false)) * HZ + (rite ? 1 : 0); }

    double sample(double k, int component) {
        int i = Math.max(0, Math.min(data.track.length - 2, (int) k));
        double from = data.track[i][component];
        return from + (data.track[i + 1][component] - from) * Math.max(0, Math.min(1, k - i));
    }
}
