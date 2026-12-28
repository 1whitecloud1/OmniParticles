package com.whitecloud233.modid.omniparticles.awakening;

import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

/** Server-side combat hooks only: the study service advances and ends the cast. */
@net.neoforged.fml.common.EventBusSubscriber(modid = "omniparticles")
public final class AwakeningCombat {
    private static final Map<ServerPlayer, Long> ABSORBED = new WeakHashMap<>();
    private AwakeningCombat() {}

    private static boolean unguardable(DamageSource source) {
        return source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.GENERIC_KILL)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    private static boolean stunned(LivingEntity actor) {
        for (var cast : Awakening.casts()) if (cast.live() && cast.stunned(actor)) return true;
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void swing(AttackEntityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && stunned(p)) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void attack(LivingIncomingDamageEvent e) {
        if (e.getEntity().level().isClientSide || e.getAmount() <= 0) return;
        var source = e.getSource();
        if ((source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)) && source.getEntity() instanceof LivingEntity attacker
                && stunned(attacker)) {
            e.setCanceled(true);
            return;
        }
        if (!(e.getEntity() instanceof ServerPlayer p) || unguardable(source)) return;
        var cast = Awakening.current(p);
        if (cast == null) return;
        if (e.getAmount() >= 5 && cast.age() < CastClock.OPEN) cast.emit("skip");
        boolean projectile = source.is(DamageTypeTags.IS_PROJECTILE);
        if (cast instanceof StarRiver motion && (projectile || source.is(DamageTypeTags.IS_FALL)) && motion.dodge(projectile))
            e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void defend(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() <= 0 || unguardable(e.getSource())) return;
        var cast = Awakening.current(p);
        float amount = e.getAmount();
        if (cast != null && cast.age() < CastClock.GUARD) amount *= .15f;
        amount = Awakening.absorb(p, amount);
        if (amount <= 0) ABSORBED.put(p, p.level().getGameTime());
        else ABSORBED.remove(p);
        e.setAmount(amount);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void budget(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer target) || !(e.getSource().getEntity() instanceof ServerPlayer owner)
                || target == owner) return;
        var cast = Awakening.current(owner);
        if (cast == null) return;
        if (com.whitecloud233.modid.omniparticles.elements.ElementCombat.isReaction(e.getSource()))
            e.setAmount(cast.limitReaction(target, e.getAmount()));
        else if (cast.striking(target)) e.setAmount(cast.limitDirect(target, e.getAmount()));
    }

    @SubscribeEvent
    public static void knockback(LivingKnockBackEvent e) {
        if (e.getEntity().level().isClientSide) return;
        if (e.getEntity() instanceof ServerPlayer p) {
            var cast = Awakening.current(p);
            Long stamp = ABSORBED.remove(p);
            if (cast != null && cast.age() < CastClock.GUARD || stamp != null && stamp == p.level().getGameTime()) {
                e.setCanceled(true);
                return;
            }
        }
        // Ascension contacts use explicit impulses only, never the native generic hit knockback.
        for (var cast : Awakening.casts()) if (cast.striking(e.getEntity())) {
            e.setCanceled(true);
            return;
        }
    }

    // A normal skill can also use playerAttack damage. Only a matching real swing can spawn echo rays.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void aimed(AttackEntityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof LivingEntity actor
                && Awakening.current(p) instanceof Hologram echo) echo.swing(actor);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void ordinary(LivingDamageEvent.Post e) {
        if (e.getNewDamage() > 0 && e.getSource().is(DamageTypes.PLAYER_ATTACK)
                && e.getSource().getDirectEntity() instanceof ServerPlayer p && Awakening.current(p) instanceof Hologram echo)
            echo.ordinary(e.getEntity());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void impact(ProjectileImpactEvent e) {
        var shot = e.getProjectile();
        if (shot.level().isClientSide) return;
        for (var cast : Awakening.casts()) {
            if (cast instanceof CaptureField field && field.intercept(shot, e.getRayTraceResult().getLocation())) {
                e.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void teleport(EntityTeleportEvent e) {
        if (!(e.getEntity() instanceof LivingEntity actor) || actor.level().isClientSide) return;
        for (var cast : Awakening.casts()) if (cast instanceof Lattice law && law.seals(actor)) {
            e.setCanceled(true);
            return;
        }
    }

    @SubscribeEvent
    public static void expire(ServerTickEvent.Post e) {
        ABSORBED.clear();
        Awakening.expireWards();
    }
}
