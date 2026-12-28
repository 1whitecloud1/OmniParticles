package com.whitecloud233.modid.omniparticles.study;

import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Continuous legs use displacement; a roll uses path length. Only the return needs stored anchors. */
final class MotionRoute {
    private String leg = "";
    private Vec3 start, last, rollLast;
    private long legAt, rollAt, until;
    private double travel;
    private final ArrayDeque<Vec3> anchors = new ArrayDeque<>(3);
    private boolean returning;
    private List<Vec3> markers = List.of();
    private int visited;

    String observe(String kind, Vec3 pos, long now, boolean trace) {
        if (kind.isEmpty()) { leg = ""; return null; }
        if (!kind.equals(leg) || now - legAt > 4 || last.distanceToSqr(pos) > 16) start = pos;
        leg = kind;
        last = pos;
        legAt = now;
        Vec3 delta = pos.subtract(start);
        String event = switch (kind) {
            case "cube" -> delta.horizontalDistanceSqr() >= 4 ? "tunnel" : null;
            case "paper" -> delta.horizontalDistanceSqr() >= 16 ? "soar" : null;
            case "ribbon" -> delta.y >= 3 ? "climb" : null;
            default -> null;
        };
        if (event == null) return null;
        if (trace && !returning) {
            if (event.equals("soar") && anchors.isEmpty()) {
                anchors.add(start);
                anchors.add(pos);
                until = now + 1200;
            } else if (event.equals("climb") && anchors.size() == 2) anchors.add(pos);
        }
        start = pos;
        return event;
    }

    boolean rolling() { return rollLast != null; }

    boolean roll(boolean rolling, Vec3 pos, long now, boolean grounded) {
        if (rolling) {
            if (rollLast == null || now - rollAt > 4 || pos.distanceToSqr(rollLast) > 25) travel = 0;
            else travel += pos.subtract(rollLast).horizontalDistance();
            rollLast = pos;
            rollAt = now;
            return false;
        }
        if (rollLast == null) return false;
        if (now - rollAt > 10 || pos.distanceToSqr(rollLast) > 25) { rollLast = null; return false; }
        if (!grounded) return false;
        travel += pos.subtract(rollLast).horizontalDistance();
        rollLast = null;
        if (travel < 6) return false;
        if (!returning && anchors.size() == 3 && now < until) returning = true;
        return true;
    }

    boolean expire(long now) {
        if (anchors.isEmpty() || now < until) return false;
        anchors.clear();
        returning = false;
        return true;
    }

    Vec3 next() { return returning ? anchors.peekLast() : null; }
    int remaining() { return returning ? anchors.size() : 0; }

    boolean visit(Vec3 pos, boolean grounded) {
        if (!returning || pos.distanceToSqr(next()) > 2.25 || anchors.size() == 1 && !grounded) return false;
        anchors.removeLast();
        if (!anchors.isEmpty()) return false;
        returning = false;
        return true;
    }

    String trail(List<Vec3> points, String form, Vec3 at) {
        // StudyMarkers publishes one immutable list per placement, even when re-marking the same cells.
        if (markers != points) { markers = points; visited = 0; }
        if (!form.equals("paper") && !form.equals("ribbon") && !form.equals("ball")) return null;
        for (int i = 0; i < points.size(); i++) {
            if ((visited & (1 << i)) != 0 || at.distanceToSqr(points.get(i)) > 1.3 * 1.3) continue;
            visited |= 1 << i;
            return "trail_" + form;
        }
        return null;
    }
}
