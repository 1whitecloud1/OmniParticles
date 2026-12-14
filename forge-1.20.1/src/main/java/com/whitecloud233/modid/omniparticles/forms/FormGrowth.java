package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Guarantees a received surplus target is never a physical scale until the
 * complete fitted body and its entrance are clear. Requested and applied
 * sizes are distinct, and manual Z size is never overwritten.
 */
final class FormGrowth {
    private static final Map<ServerPlayer, Fit> FIT = new HashMap<>();
    private static final float EPS = .00001f;
    private static final int OPEN_DWELL = 40;
    private static final double EXPAND_MARGIN = .30;

    private FormGrowth() {}

    static final class Fit {
        float wanted = 1;
        float actual = 1;
        boolean manualCompression;
        boolean compressed;
        boolean pressure;
        long openSince = -1;
        long revision;
        String shape = "";
    }

    static String shape(MorphState state) {
        if (state.scale() != 1f || BaseForm.byId(state.form()) == null) return "";
        return switch (state.form()) {
            case "shell" -> state.style().isEmpty() || state.style().equals("core") ? "shell/core" : "shell";
            case "paper" -> state.style().equals("edge") ? "paper/edge" : "paper";
            case "ball" -> state.style().equals("laden") ? "ball/laden" : "ball";
            default -> state.form();
        };
    }

    static float actual(ServerPlayer player, MorphState state) {
        Fit fit = FIT.get(player);
        return fit != null && fit.shape.equals(shape(state)) ? fit.actual : 1f;
    }

    static boolean compressed(ServerPlayer p) {
        Fit fit = FIT.get(p);
        return fit != null && fit.compressed && !shape(MorphSessions.current(p)).isEmpty();
    }

    static void request(ServerPlayer player, float target, boolean byChoice) {
        if (!Float.isFinite(target)) return;
        Fit fit = FIT.computeIfAbsent(player, p -> new Fit());
        float wanted = Math.max(1f, Math.min(3.4f, target));
        if (same(wanted, fit.wanted) && byChoice == fit.manualCompression) return;
        boolean instant = wanted > fit.wanted && !fit.pressure || byChoice;
        fit.wanted = wanted;
        fit.manualCompression = byChoice;
        if (wanted <= 1f || byChoice) fit.openSince = -1;
        reconcile(player, fit, instant);
    }

    static void changed(MorphSessions.Change change) {
        ServerPlayer player = change.player();
        Fit fit = FIT.get(player);
        if (fit == null) return;
        if (change.after().nativeBody()) {
            fit.wanted = 1;
            fit.manualCompression = false;
            fit.pressure = false;
            fit.openSince = -1;
        }
        if (!shape(change.before()).equals(shape(change.after()))) reconcile(player, fit, true);
    }

    static void tick(ServerPlayer player) {
        Fit fit = FIT.get(player);
        if (fit == null || player.level().getGameTime() % 5 != 0) return;
        reconcile(player, fit, false);
    }

    private static void reconcile(ServerPlayer p, Fit row, boolean instant) {
        if (p.isRemoved() || p.isChangingDimension() || Forms.transiting(p)) return;
        MorphState mode = MorphSessions.current(p);
        String key = shape(mode);
        if (key.isEmpty() || p.isPassenger() || !p.isAlive() || p.isSpectator()) {
            if (!row.shape.isEmpty() || !same(row.actual, 1f) || row.compressed) {
                row.openSince = -1;
                write(p, row, "", 1f, false);
            }
            return;
        }
        boolean newShape = !key.equals(row.shape);
        float current = newShape ? 1f : row.actual;
        float desired = row.manualCompression ? 1f : row.wanted;
        Vec3 foot = p.position();
        Vec3 ahead = desired > 1 ? entrance(p, mode, foot) : null;
        float safe = current;
        boolean chosen = false;
        for (float candidate : candidates(desired)) {
            double margin = !instant && row.pressure && candidate > current + EPS ? EXPAND_MARGIN : 0;
            if (fits(p, mode, foot, candidate, margin)
                    && (ahead == null || fits(p, mode, ahead, candidate, margin))) {
                safe = candidate;
                chosen = true;
                break;
            }
        }
        if (!chosen) {
            row.openSince = -1;
            return;
        }
        long now = p.level().getGameTime();
        if (safe > current + EPS && !instant && row.pressure) {
            if (row.openSince < 0) row.openSince = now;
            if (now - row.openSince < OPEN_DWELL) safe = current;
        } else row.openSince = -1;
        if (safe < current - EPS || desired - safe > .15f) row.pressure = true;
        else if (same(safe, desired)) row.pressure = false;
        boolean compressed = row.wanted - safe > .15f || row.wanted > 1 && row.manualCompression;
        if (newShape || !same(row.actual, safe) || row.compressed != compressed) {
            write(p, row, key, safe, compressed);
        }
    }

    private static Vec3 entrance(ServerPlayer p, MorphState state, Vec3 foot) {
        Vec3 move = p.getDeltaMovement();
        // Server motion is not always set by walking packets, so also read the last
        // native displacement. Both are observations, not client-selected landings.
        Vec3 travelled = foot.subtract(new Vec3(p.xo, p.yo, p.zo));
        if (travelled.horizontalDistanceSqr() > move.horizontalDistanceSqr()) move = travelled;
        if (move.horizontalDistanceSqr() < .025 * .025) return null;
        double reach = FormDimensions.boxAtScale(p, state, foot, 1f).getXsize() * .5 + .65;
        Vec3 step = foot.add(FormPhysics.flat(move).scale(reach));
        return fits(p, state, step, 1f, 0) ? step : null;
    }

    private static boolean fits(ServerPlayer p, MorphState state, Vec3 at, float scale, double margin) {
        var box = FormDimensions.boxAtScale(p, state, at, scale);
        if (margin > 0) box = box.inflate(margin * .5, 0, margin * .5).expandTowards(0, .85 * margin, 0);
        return FormDimensions.clear(p, box);
    }

    static float[] candidates(float want) {
        if (want <= 1f) return new float[] {1f};
        if (want <= 1.8f) return new float[] {want, 1f};
        return new float[] {want, Math.round((1 + (want - 1) * .5f) * 100) / 100f, 1f};
    }

    private static boolean same(float a, float b) { return Math.abs(a - b) < EPS; }

    private static void write(ServerPlayer p, Fit row, String shape, float scale, boolean compressed) {
        row.shape = shape;
        row.actual = scale;
        row.compressed = compressed;
        row.revision++;
        p.refreshDimensions();
        GrowthWire.broadcast(p, row);
    }

    static void tracking(ServerPlayer watcher, ServerPlayer target) {
        Fit fit = FIT.get(target);
        if (fit != null && fit.revision > 0) GrowthWire.send(watcher, target, fit);
    }

    static void dimension(ServerPlayer player) {
        // Authority re-evaluates after the next loaded form appears. Preserve
        // the request long enough for an already-saved P5 surplus to rebind.
        Fit fit = FIT.get(player);
        if (fit != null) {
            fit.openSince = -1;
            write(player, fit, "", 1f, false);
        }
    }

    static void forget(ServerPlayer p) { FIT.remove(p); }
    static void stop() { FIT.clear(); }
}
