package com.whitecloud233.modid.omniparticles.elements;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

final class ReactionStatus {
    private record Mark(ReactionEffect cast, long expires) {}
    private final Map<UUID, Mark> vulnerability = new HashMap<>();
    private final Map<UUID, Mark> cocoons = new HashMap<>();
    private final Map<UUID, Long> cushions = new HashMap<>();
    void expose(ReactionEffect e) {
        vulnerability.put(e.target().getUUID(), new Mark(e, e.level().getGameTime() + 100));
    }
    float damageMultiplier(LivingEntity target) {
        var row = vulnerability.get(target.getUUID());
        return row != null && row.expires > target.level().getGameTime() && row.cast.valid() ? 1.35f : 1f;
    }

    boolean exposed(LivingEntity target) { return damageMultiplier(target)>1f; }
    void cushion(Player player) { cushions.put(player.getUUID(), player.level().getGameTime() + 80); }
    boolean cushioned(LivingEntity entity) {
        return cushions.getOrDefault(entity.getUUID(), 0L) > entity.level().getGameTime();
    }
    void cocoon(ReactionEffect e, ReactionTimeline timeline) {
        var mark = new Mark(e, e.level().getGameTime() + 40);
        UUID id = e.target().getUUID();
        cocoons.put(id, mark);
        ReactionStatus.lock(e, timeline, 40, () -> cocoons.get(id) == mark);
        for (int tick : new int[]{20,40}) timeline.after(e, tick, cast -> {
            if (cocoons.get(id) == mark && cast.hit(cast.target(), 1.5f)) {
                ReactionFields.friends(cast, cast.target().position(), 6 * cast.reach()).stream()
                        .min(java.util.Comparator.comparingDouble(p -> p.getHealth() / p.getMaxHealth()))
                        .ifPresent(player -> player.heal(1.5f));
            }
        });
    }
    void breakCocoon(ServerPlayer caster, LivingEntity target) {
        UUID id = target.getUUID();
        var row = cocoons.get(id);
        if (row != null && row.expires > target.level().getGameTime() && row.cast.valid()
                && ReactionFields.friendly(caster, row.cast.owner())) {
            cocoons.remove(id);
            ReactionFields.friends(row.cast, target.position(), 6).forEach(p -> p.heal(3f));
            ElementSurplus.creditCombat(caster, 80, false);
        }
    }
    void tick(ServerLevel world) {
        long now = world.getGameTime();
        vulnerability.entrySet().removeIf(e -> e.getValue().expires <= now || !e.getValue().cast.valid());
        cocoons.entrySet().removeIf(e -> e.getValue().expires <= now || !e.getValue().cast.valid());
        cushions.entrySet().removeIf(c -> c.getValue() <= now);
    }
    static void lock(ReactionEffect e, ReactionTimeline timeline, int ticks, java.util.function.BooleanSupplier active) {
        halt(e.target());
        timeline.watch(e, ticks, (cast, remain) -> {
            if (remain == 0 || !active.getAsBoolean()) return false;
            halt(cast.target());
            return true;
        });
    }
    static void stun(LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 7, 6));
        halt(target);
    }
    private static void halt(LivingEntity target) {
        target.setDeltaMovement(Vec3.ZERO);
        target.hurtMarked = true;
        if (target instanceof Mob mob) mob.getNavigation().stop();
    }
}
