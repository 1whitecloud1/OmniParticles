package com.whitecloud233.modid.omniparticles.growth;

import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.phys.Vec3;

/** Wing power is metered once per server tick, including the persisted fractional remainder. */
final class GrowthUpkeep {
    private long powered = -10, lastBonus = -40, lastWalk;
    private boolean descending;
    private int previous = -1, walked;
    private Vec3 foot, direction;
    private double credit;

    boolean available(ServerPlayer p) { return !descending && MorphResources.mass(p) > 0; }
    boolean refill(long now) { return !descending && now - powered > 1; }

    boolean power(ServerPlayer p, GrowthProfile profile) {
        if (descending) return false;
        long now = p.level().getGameTime();
        if (powered == now) return true;
        powered = now;
        if (MorphResources.mass(p) > 0) {
            int ticks = Math.max(0, profile.data.getInt("wing_ticks")) + 1;
            if (ticks < GrowthRules.FLIGHT_PERIOD) {
                profile.data.putInt("wing_ticks", ticks);
                return true;
            }
            if (MorphResources.spend(p, 1)) {
                profile.data.putInt("wing_ticks", 0);
                if (MorphResources.mass(p) > 0) return true;
            }
        }
        descending = true;
        Growth.tell(p, "exhausted");
        return false;
    }

    void tick(ServerPlayer p, MorphState state, long now, boolean rested) {
        int mass = MorphResources.mass(p);
        if (previous > 25 && mass <= 25) Growth.tell(p, "low", mass);
        previous = mass;
        if (descending) {
            if (GrowthMotion.grounded(p) || p.isInWaterOrBubble() || p.isInLava()) descending = false;
            else if (!p.isPassenger()) {
                var v = p.getDeltaMovement();
                if (v.y < -.16) { p.setDeltaMovement(v.x, -.16, v.z); p.hurtMarked = true; }
                p.resetFallDistance();
            }
            foot = null;
            return;
        }
        if (mass >= 100 || !rested || !(state.nativeBody() || state.form().equals("human")) || state.scale() != 1f
                || !GrowthMotion.mobile(p) || p.isInWaterOrBubble() || p.isInLava() || !GrowthMotion.grounded(p)) {
            foot = null;
            return;
        }
        // Vanilla's server-side ground travel counters also work in native form, where no form input is sent.
        int distance = p.getStats().getValue(Stats.CUSTOM, Stats.WALK_ONE_CM)
                + p.getStats().getValue(Stats.CUSTOM, Stats.SPRINT_ONE_CM)
                + p.getStats().getValue(Stats.CUSTOM, Stats.CROUCH_ONE_CM);
        Vec3 at = p.position(), old = foot;
        boolean moved = distance > walked;
        walked = distance;
        foot = at;
        long elapsed = now - lastWalk;
        lastWalk = now;
        if (old == null || elapsed > 5 || !moved) { direction = null; credit = 0; return; }
        Vec3 step = at.subtract(old);
        double length = step.horizontalDistance();
        if (length < .03) return;
        if (length > 1.9 || Math.abs(step.y) > 1.05) { direction = null; credit = 0; return; }
        if (direction != null && step.dot(direction) < -.5 * length) credit = 0;
        direction = new Vec3(step.x / length, 0, step.z / length);
        credit += length;
        if (credit >= 8 && now - lastBonus >= 40) {
            MorphResources.refund(p, 2);
            lastBonus = now;
            credit = 0;
        }
    }
}
