package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** Server-side stealth state, independent of native potion invisibility and inventory. */
final class Camouflage {
    private final CombatCooldowns cooldowns = new CombatCooldowns();
    private boolean enabled, perfect, wet, armed;
    private long pulse=-1;
    private long blendFrom, stillFrom = -1;

    boolean perfect() { return perfect; }
    HudSync.Buttons hud(ServerPlayer p){return new HudSync.Buttons(enabled?(perfect?"perfect":"blend"):"off",
            enabled?0:cooldowns.remainingTicks(p,"camo"),0,cooldowns.totalTicks(p,"camo",160),0);}

    void toggle(ServerPlayer player, long now) {
        if (enabled) { disrupt(now); enabled=false; perfect=armed=false; }
        else if (cooldowns.ready(player, "camo")) {
            enabled = true;
            pulse=-1;reset(now);
        } else return;
        CombatCooldowns.notice(player, enabled ? "combat.omniparticles.camouflage.blending" : "combat.omniparticles.camouflage.off");
    }

    void tick(ServerPlayer player, long now) {
        if (!enabled) return;
        BlockPos top = BlockPos.containing(player.getEyePosition());
        wet = player.level().isRainingAt(top) || (player.level().isRaining() && player.level().canSeeSky(top)
                && player.level().getBiome(top).value().getPrecipitationAt(top)==net.minecraft.world.level.biome.Biome.Precipitation.SNOW);
        if (player.isOnFire() || CombatHooks.brittleTarget(player,now)) { disrupt(now); return; }
        boolean next = !wet && now - blendFrom >= 12;
        perfect = next;
        if (!perfect || player.isSprinting()) stillFrom = -1;
        else if (stillFrom < 0) stillFrom = now;
        armed=perfect && stillFrom>=0 && now-stillFrom>=40 && !cooldowns.cooling(player,"camo");
        if (perfect && now % 10 == 0) {
            for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(24),
                    m -> m.getTarget() == player && m.distanceToSqr(player) > 3.6 * 3.6)) {
                mob.setTarget(null);
                mob.setLastHurtByMob(null);
            }
        }
    }

    boolean masks(ServerPlayer observer, Mob mob) {
        return perfect && mob.distanceToSqr(observer) > 3.6 * 3.6;
    }

    void disrupt(long now) {
        if (enabled) { if(now>blendFrom||armed)pulse=now; reset(now); }
    }

    float ambush(ServerPlayer player, LivingEntity victim, long now) {
        if (!enabled) return 0;
        boolean armed = perfect && stillFrom >= 0 && now - stillFrom >= 40 && !player.isSprinting()
                && !cooldowns.cooling(player, "camo") && CombatWorld.canHit(player, victim, true);
        disrupt(now);
        if (!armed) return 0;
        cooldowns.start(player, "camo", 8);
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 8, 5, false, false));
        CombatFx.puff(player, ParticleTypes.CRIT, victim.getBoundingBox().getCenter(), 9, .23);
        return (float) (3 * com.whitecloud233.modid.omniparticles.tuning.Tuning.number(player,"damage"));
    }

    void clear() {
        enabled = false; wet=armed=false; pulse=-1;
        perfect = false;
        stillFrom = -1;
    }

    DisguiseWire.State view(long now) {
        if(!enabled && (pulse<0 || now-pulse>=5))return DisguiseWire.State.OFF;
        return new DisguiseWire.State(7,(enabled?1:0)|(wet?2:0)|(armed?4:0),-1,blendFrom,0,0,pulse,
                Vec3.ZERO,new java.util.BitSet());
    }

    private void reset(long now) {
        perfect = false;
        armed=false;
        blendFrom = now;
        stillFrom = -1;
    }
}
