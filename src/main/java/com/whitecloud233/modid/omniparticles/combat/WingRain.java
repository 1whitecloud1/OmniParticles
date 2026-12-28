package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One owner's rain field. Only the gathering beat depends on the wing input session. */
final class WingRain {
    static final String KEY = "wing_rain";
    private final ServerLevel level;
    private final CombatCooldowns cooldown;
    private final CombatTuning coating;
    private final long born;
    private final double altitude;
    private WingRainSweep sweep;
    private long lastAge = -1;

    private WingRain(ServerPlayer owner, CombatCooldowns cooldown, long now) {
        this.level = owner.serverLevel();
        this.cooldown = cooldown;
        this.coating = CombatTuning.now(owner);
        this.born = now;
        this.altitude = owner.getY() + (owner.onGround() ? 1.25 : 0);
    }

    static boolean outdoors(ServerPlayer owner) {
        var world = owner.serverLevel();
        var feet = owner.blockPosition();
        return world.dimension() == Level.OVERWORLD && world.hasChunkAt(feet) && world.isRainingAt(feet);
    }

    private static boolean canGuide(ServerPlayer owner, OrganWing wing, long now, boolean blocked) {
        return !blocked && wing.free() > 0 && !wing.gust() && wing.shieldUntil() <= now
                && owner.isAlive() && !owner.isSpectator() && !owner.isRemoved() && !owner.isShiftKeyDown()
                && !owner.isInWaterOrBubble() && owner.containerMenu == owner.inventoryMenu
                && !Forms.transiting(owner) && !PointTransfer.flying(owner) && !PointTransfer.aiming(owner)
                && !"surf".equals(MorphSessions.current(owner).style()) && SpecialMotion.allowed(owner)
                && Growth.canFly(owner);
    }

    static WingRain begin(ServerPlayer owner, OrganWing wing, CombatCooldowns cooldown, long now, boolean blocked) {
        if (wing.free() <= 0) CombatCooldowns.notice(owner, "combat.omniparticles.rain.feather");
        else if (wing.feathers.stuck() || wing.gust()) CombatCooldowns.notice(owner, "combat.omniparticles.rain.recall");
        else if (!canGuide(owner, wing, now, blocked)) CombatCooldowns.notice(owner, "combat.omniparticles.rain.blocked");
        else if (!outdoors(owner)) CombatCooldowns.notice(owner, "combat.omniparticles.rain.outdoors");
        else if (cooldown.ready(owner, KEY) && !wing.raining()) {
            CombatCooldowns.notice(owner, "combat.omniparticles.rain.aim");
            return new WingRain(owner, cooldown, now);
        }
        return null;
    }

    boolean aiming() { return sweep == null; }
    double altitude() { return altitude; }

    /** A normal release after the hold is not a cancel. Charge only at the chime, never on gather. */
    boolean tick(ServerPlayer owner, OrganWing wing, long now, boolean blocked) {
        long age = now - born;
        if (age < 0 || age >= WingRainRules.LIFETIME || owner.serverLevel() != level) return false;
        if (lastAge == age) return true;
        if (aiming()) {
            if (!canGuide(owner, wing, now, blocked)) {
                CombatCooldowns.notice(owner, "combat.omniparticles.rain.cancel");
                return false;
            }
            Vec3 eye = owner.getEyePosition(), aim = owner.getLookAngle().normalize();
            if (!Double.isFinite(eye.lengthSqr()) || !(aim.lengthSqr() > .99)) return false;
            if (age < WingRainRules.GATHER) {
                if (lastAge < 0) CombatFx.sound(owner, eye, SoundEvents.BEACON_ACTIVATE, .38f, .78f);
                OrganShaderFx.rain(owner, eye, aim, coating, (int) age, null);
                lastAge = age;
                return true;
            }
            if (!outdoors(owner)) {
                CombatCooldowns.notice(owner, "combat.omniparticles.rain.dry");
                return false;
            }
            if (!cooldown.ready(owner, KEY)) return false;
            sweep = new WingRainSweep(owner, eye, aim, coating);
            cooldown.startTicks(owner, KEY, WingRainRules.COOLDOWN);
            wing.gustAt = now;
            CombatFx.sound(owner, eye, SoundEvents.AMETHYST_BLOCK_CHIME, .72f, 1.42f);
        }
        if (lastAge < WingRainRules.LAUNCH && age >= WingRainRules.LAUNCH)
            CombatFx.sound(owner, sweep.origin, SoundEvents.TRIDENT_RIPTIDE_2, .82f, .86f);
        if (lastAge < WingRainRules.IMPACT && age >= WingRainRules.IMPACT)
            CombatFx.sound(owner, sweep.origin, SoundEvents.AMETHYST_CLUSTER_BREAK, .42f, 1.18f);
        // Refresh the frozen anchor for late observers; no client prediction of direction or walls.
        if (lastAge < WingRainRules.GATHER || age % 4 == 0)
            OrganShaderFx.rain(owner, sweep.origin, sweep.aim, coating, (int) age, sweep);
        lastAge = age;
        sweep.advance(owner, age);
        return true;
    }
}
