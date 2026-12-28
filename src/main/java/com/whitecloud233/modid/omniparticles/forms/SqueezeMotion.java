package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One server transaction: hold against a real lane for 0.3 s,
 * keep the full body at the safe start while grains travel for 1.2 s,
 * then revalidate both the lane and complete landing before moving.
 */
final class SqueezeMotion {
    private static final int PUSH = 6, TRAVEL = 24;
    private PassageGeometry.Lane waiting;
    private long since, ready;
    private Transit flight;

    private record Transit(Vec3 start, Vec3 end, PassageGeometry.Lane lane, ResourceKey<Level> dimension,
                           float width, float height, long started) {}

    boolean active() { return flight != null; }

    boolean tick(ServerPlayer p, Vec3 heading, int bits) {
        long now = p.level().getGameTime();
        if (flight != null) {
            travel(p, now);
            return true;
        }
        if (now < ready || heading.lengthSqr() < .2 || p.isShiftKeyDown()
                || MovementIntent.set(bits, MovementIntent.JUMP | MovementIntent.SNEAK)
                || !FormPhysics.support(p, p.getBoundingBox())
                || PassageGeometry.dryFloor(p, p.position(), .03, .075) == null) {
            waiting = null;
            return false;
        }
        PassageGeometry.Lane lane = PassageGeometry.contact(p, p.position(), heading);
        if (lane == null) {
            waiting = null;
            return false;
        }
        if (waiting == null || lane.direction() != waiting.direction() || depth(waiting) != depth(lane)) {
            waiting = lane;
            since = now;
            return false;
        }
        if (now - since < PUSH) return false;

        Vec3 start = p.position();
        Vec3 end = PassageGeometry.resolveExit(p, start, lane);
        waiting = null;
        if (end == null) {
            ready = now + 4;
            return false;
        }
        if (!FormTransitions.style(p, "squeeze")) return false;
        flight = new Transit(start, end, lane, p.level().dimension(), p.getBbWidth(), p.getBbHeight(), now);
        SqueezeTripWire.start(p,now,TRAVEL,start,end,lane.aperture(),lane.thickness());
        FormPhysics.motion(p, Vec3.ZERO);
        return true;
    }

    private static int depth(PassageGeometry.Lane lane) {
        return lane.direction().getAxis() == Direction.Axis.X ? lane.gate().getX() : lane.gate().getZ();
    }

    private void travel(ServerPlayer p, long now) {
        Transit t = flight;
        String form = MorphSessions.current(p).form();
        if (!MorphSessions.current(p).style().equals("squeeze") || !p.level().dimension().equals(t.dimension)
                || p.isPassenger() || !p.isAlive() || p.isSpectator() || p.getAbilities().flying
                || p.isFallFlying() || !form.equals("human") && !form.equals("swarm")
                || Math.abs(p.getBbWidth() - t.width) > .005 || Math.abs(p.getBbHeight() - t.height) > .005) {
            finish(p, now, false);
            return;
        }
        Vec3 drift = p.position().subtract(t.start);
        boolean xAxis = t.lane.direction().getAxis() == Direction.Axis.X;
        if (Math.abs(xAxis ? drift.x : drift.z) > .145 || Math.abs(drift.y) > .135
                || Math.abs(xAxis ? drift.z : drift.x) > 1.5
                || PassageGeometry.dryFloor(p, t.start, .03, .075) == null) {
            finish(p, now, false);
            return;
        }
        if (drift.lengthSqr() > .08 * .08) {
            if (!FormDimensions.swept(p, p.getBoundingBox(), drift.reverse())) {
                finish(p, now, false);
                return;
            }
            FormTransitions.place(p, t.start);
        }
        FormPhysics.motion(p, Vec3.ZERO);
        int age = (int)(now - t.started);
        if (age < TRAVEL) return;
        var current = PassageGeometry.contact(p, t.start, t.lane.direction());
        if (current == null || !current.gate().equals(t.lane.gate()) || !current.state().equals(t.lane.state())
                || current.aperture().distanceToSqr(t.lane.aperture()) > .10 * .10) {
            finish(p, now, false);
            return;
        }
        Vec3 still = PassageGeometry.resolveExit(p, t.start, current);
        if (still == null || still.distanceToSqr(t.end) > .03 * .03) {
            finish(p, now, false);
            return;
        }
        FormTransitions.place(p, still);
        finish(p, now, true);
    }

    void cancel(ServerPlayer p, long now) {
        if (active()) finish(p, now, false);
    }

    private void finish(ServerPlayer p, long now, boolean arrived) {
        Transit before = flight;
        flight = null;
        waiting = null;
        ready = now + 12;
        if ("squeeze".equals(MorphSessions.current(p).style())) FormTransitions.style(p, "");
        if (before != null) {
            SqueezeTripWire.end(p);
            if (arrived) com.whitecloud233.modid.omniparticles.growth.Growth.unlock(p, "small");
            else Forms.notice(p, "squeeze_changed");
        }
    }

    void clear() { waiting = null; flight = null; ready = 0; }
}
