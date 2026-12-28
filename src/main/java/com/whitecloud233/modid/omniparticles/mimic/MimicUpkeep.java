package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.persistence.MorphRecord;
import net.minecraft.nbt.CompoundTag;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.DragonChargePlayerPhase;
import net.minecraft.world.entity.boss.wither.WitherBoss;

/** A sampled pursuer and a later damaging hit must be the same server actor. */
final class MimicUpkeep {
    private record Pursuit(ServerLevel level, UUID actor, String key, long expires) {}
    private static final Map<ServerPlayer, Pursuit> WATCH = new WeakHashMap<>();

    private MimicUpkeep() {}

    private static boolean pursuing(Mob mob, ServerPlayer p) {
        if (mob.getTarget() == p) return true;
        if (mob instanceof WitherBoss wither)
            return wither.getAlternativeTarget(1) == p.getId() || wither.getAlternativeTarget(2) == p.getId();
        // A dragon charges a specific point rather than using Mob's target field.
        if (mob instanceof EnderDragon dragon && dragon.getPhaseManager().getCurrentPhase() instanceof DragonChargePlayerPhase charge) {
            var point = charge.getFlyTargetLocation();
            return point != null && p.getBoundingBox().inflate(.5).contains(point);
        }
        return false;
    }

    private static boolean visible(ServerPlayer p, Entity actor, int range) {
        return actor.level() == p.level() && actor.isAlive() && !actor.isInvisibleTo(p)
                && p.getEyePosition().distanceToSqr(actor.getEyePosition()) <= range * range
                && CombatWorld.clear(p, p.getEyePosition(), actor.getEyePosition());
    }

    static void observe(ServerPlayer p, LivingEntity actor) {
        if (!(actor instanceof Mob mob) || !pursuing(mob, p) || !visible(p, actor, 7)) return;
        String key = "boss|" + BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType());
        if (!Growth.known(p, key)) WATCH.put(p, new Pursuit(p.serverLevel(), actor.getUUID(), key, p.level().getGameTime() + 200));
    }

    static void hit(ServerPlayer p, Entity actor) {
        var seen = WATCH.get(p);
        if (seen == null || actor == null || seen.level != p.serverLevel() || !seen.actor.equals(actor.getUUID())
                || p.level().getGameTime() >= seen.expires || !visible(p, actor, 16)) return;
        WATCH.remove(p);
        if (Growth.enabled(p) && !p.isSpectator()) {
            Growth.unlock(p, seen.key);
            MimicSampling.notify(p, "mimic.omniparticles.growth.witness", actor.getType().getDescription());
        }
    }

    static boolean restore(ServerPlayer p, CompoundTag saved) {
        if (!Growth.enabled(p)) return true;
        var look = MimicGrowth.permitted(p, saved);
        if (!Growth.canMimic(p, MimicGrowth.target(look), MimicGrowth.kind(look))) {
            // MorphSessions retries the stored descriptor through normal human clearance checks.
            MorphRecord.write(p, new MorphState("human", 1F, "", 0));
            MimicMemory.ecologyOrigin(p, "");
            MimicSampling.notify(p, "mimic.omniparticles.growth.restricted");
            return false;
        }
        if (look != saved) MimicMemory.select(p, look);
        return true;
    }

    static void tick(ServerPlayer p) {
        long now = p.level().getGameTime();
        var seen = WATCH.get(p);
        if (seen != null && (now >= seen.expires || p.isSpectator() || !Growth.enabled(p))) clear(p);
        if (!p.isAlive() || p.isSpectator() || p.isChangingDimension()) return;
        String form = MorphSessions.current(p).form();
        if (MimicAppearance.BLOCK.equals(form)) {
            // Withdrawal is enforced by current() immediately. Persist the downgrade and release
            // menus/relays through the normal transition, without promoting an old facade.
            var look = MimicMemory.active(p);
            if (!look.getBoolean(MimicGrowth.APPEARANCE_ONLY) && Growth.enabled(p)) {
                var restricted = MimicGrowth.permitted(p, look);
                if (restricted != look) MimicForms.enter(p, restricted);
            }
        } else if (now % 20 == 0 && MimicForms.heavy(p)) {
            var look = MimicMemory.active(p);
            boolean permitted = Growth.canMimic(p, MimicGrowth.target(look), MimicGrowth.kind(look));
            if (permitted && MorphResources.spend(p, MimicGrowth.drain(MimicHabitat.active(p)))) return;
            // Use normal collision and transport checks; retry next second if the human box cannot fit.
            if (Forms.select(p, "human")) MimicSampling.notify(p, permitted
                    ? "mimic.omniparticles.growth.depleted" : "mimic.omniparticles.growth.restricted");
        }
    }

    static void clear(ServerPlayer p) { WATCH.remove(p); }
}
