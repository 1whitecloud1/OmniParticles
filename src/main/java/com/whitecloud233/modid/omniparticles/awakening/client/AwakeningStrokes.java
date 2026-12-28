package com.whitecloud233.modid.omniparticles.awakening.client;

import com.whitecloud233.modid.omniparticles.awakening.AwakeningFx.Cue;
import com.whitecloud233.modid.omniparticles.awakening.AwakeningFx.Phase;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Short-lived, confirmed geometry. A late hit can replace sparks without erasing a cut or restarting a pose. */
final class AwakeningStrokes {
    static final int RAY = 0, SPARK = 1, TRACE = 2;
    record Stroke(Vec3 from, Vec3 to, int mode, float power, long start, int ticks) {
        double age(double now) { return (now - start) / 20.; }
    }

    private final List<Stroke> lines = new ArrayList<>(4);
    private final List<Stroke> contacts = new ArrayList<>(5);
    private final List<Stroke> markers = new ArrayList<>(4);
    private Stroke attack;

    void clear() {
        attack = null;
        contacts.clear();
        lines.clear();
        markers.clear();
    }

    void accept(Cue cue, long now, int hand) {
        var hit = cue.impact();
        float weight = hand * (hit.burst() ? 2f : hit.heavy() ? 1.55f : 1f);
        markers.clear();
        for (var trace : hit.traces()) {
            markers.add(new Stroke(trace.start(), trace.end(), TRACE, 1, now, trace.ticks()));
        }
        if (!hit.lines().isEmpty()) {
            lines.clear();
            for (int i = 0; i + 1 < hit.lines().size(); i += 2)
                lines.add(new Stroke(hit.lines().get(i), hit.lines().get(i + 1), RAY, weight, now, 6));
        }
        if (!hit.contacts().isEmpty() || hit.burst()) {
            contacts.clear();
            for (var point : hit.contacts())
                contacts.add(new Stroke(point, point, SPARK, weight, now, 10));
            if (hit.burst()) contacts.add(new Stroke(cue.goal(), cue.goal(), SPARK, weight, now, 10));
        }
        boolean basic = cue.phase() == Phase.BASIC;
        boolean tilt = cue.route() == StudyPath.LAW && cue.phase() == Phase.PRIMARY;
        if (!basic && cue.phase() != Phase.PRIMARY && cue.phase() != Phase.SECONDARY) return;
        attack = null;
        if (tilt || !hit.lines().isEmpty()) return;
        var from = basic ? cue.origin() : cue.origin().add(0, 1.15, 0);
        var end = cue.goal();
        if (!hit.contacts().isEmpty() && (cue.route() == StudyPath.ARMS || cue.route() == StudyPath.ECHO))
            end = hit.contacts().get(0);
        else if (!basic && (cue.route() == StudyPath.MOTION || cue.route() == StudyPath.BIO || cue.route() == StudyPath.ECHO))
            end = end.add(0, 1, 0);
        attack = new Stroke(from, end, RAY, weight, now, 6);
    }

    interface Painter { void draw(Stroke stroke); }

    void draw(double now, int limit, Painter painter) {
        if (attack != null && now < attack.start + attack.ticks) {
            painter.draw(attack);
            limit--;
        }
        limit = draw(contacts, now, limit, painter);
        limit = draw(lines, now, limit, painter);
        draw(markers, now, limit, painter);
    }

    private static int draw(List<Stroke> batch, double now, int limit, Painter painter) {
        for (var stroke : batch) {
            if (limit == 0) break;
            if (now < stroke.start + stroke.ticks) {
                painter.draw(stroke);
                limit--;
            }
        }
        return limit;
    }
}
