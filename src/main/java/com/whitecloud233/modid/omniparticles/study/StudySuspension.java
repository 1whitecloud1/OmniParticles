package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.phys.Vec3;

/** A primed lattice holds the original moving objects. It never re-creates an item or changes a shooter. */
final class StudySuspension {
    private record Hold(UUID id, Vec3 velocity, Vec3 origin, long until) {}
    private static final Map<ServerPlayer, List<Hold>> HELD = new WeakHashMap<>();
    private StudySuspension() {}

    private static boolean eligible(ServerPlayer p, Entity entity) {
        if (!entity.isAlive() || p.level()!=entity.level() || p.distanceToSqr(entity)>64) return false;
        if (entity instanceof ItemEntity item) return CraftStudies.ownThrow(p,item);
        return entity instanceof AbstractArrow arrow && !(arrow instanceof ThrownTrident)
                && arrow.getOwner() instanceof LivingEntity shooter && CombatWorld.canHit(p,shooter,false);
    }
    static boolean capture(ServerPlayer p) {
        long now = p.level().getGameTime();
        var held = new ArrayList<Hold>();
        for (var entity : p.serverLevel().getEntities(p,p.getBoundingBox().inflate(8),
                e -> e instanceof AbstractArrow || e instanceof ItemEntity)) {
            if (entity.getDeltaMovement().lengthSqr() < .0025 || !eligible(p,entity)
                    || !CombatWorld.clear(p,p.getEyePosition(),entity.position()) || held.size()>=12) continue;
            held.add(new Hold(entity.getUUID(),entity.getDeltaMovement(),p.position(),now+40));
            if (entity instanceof ItemEntity item) CraftStudies.hold(p,item,true);
            motion(entity,Vec3.ZERO);
        }
        if (held.isEmpty()) return false;
        HELD.put(p,held);
        return true;
    }
    private static void motion(Entity actor, Vec3 vector) {
        actor.setDeltaMovement(vector);
        actor.hurtMarked = true;
    }
    private static void drop(ServerPlayer p, Hold row, boolean redirect) {
        var actor = p.serverLevel().getEntity(row.id);
        if (actor == null || !actor.isAlive()) return;
        if (actor instanceof ItemEntity item) CraftStudies.hold(p,item,false);
        Vec3 aim = StudySamples.direction(p,"law");
        if (aim == null) aim = p.getLookAngle();
        motion(actor,redirect ? aim.scale(Math.min(1.6,row.velocity.length())) : row.velocity);
    }
    static void tick(ServerPlayer p) {
        var held = HELD.get(p);
        if (held == null) return;
        long now = p.level().getGameTime();
        held.removeIf(row -> {
            var entity = p.serverLevel().getEntity(row.id);
            boolean valid = entity != null && eligible(p,entity) && entity.position().distanceToSqr(row.origin)<=64
                    && CombatWorld.clear(p,p.getEyePosition(),entity.position());
            if (valid && now < row.until) { motion(entity,Vec3.ZERO); return false; }
            drop(p,row,valid);
            return true;
        });
        if (held.isEmpty()) HELD.remove(p);
    }
    static void release(ServerPlayer p) {
        var held = HELD.remove(p);
        if (held != null) for (Hold row : held) drop(p,row,false);
    }
}
