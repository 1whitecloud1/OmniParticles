package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.phys.Vec3;

/** Protect allied and owner shots; never rewrite source attribution of an unknown projectile. */
final class OrganProjectiles {
    private OrganProjectiles() {}

    static boolean hostile(ServerPlayer owner, Projectile shot) {
        return (shot instanceof AbstractArrow || shot instanceof AbstractHurtingProjectile
                    || shot instanceof Snowball || shot instanceof ShulkerBullet)
                && !shot.isRemoved() && shot.getOwner() instanceof LivingEntity shooter
                && CombatRelations.eligible(owner, shooter, true);
    }

    static void stop(ServerPlayer owner, Projectile shot, boolean reflect) {
        if (!reflect) {
            shot.discard();
            return;
        }
        Vec3 reversed = shot.getDeltaMovement().scale(-1.4);
        if (reversed.lengthSqr() < 1e-4) reversed = owner.getLookAngle();
        // Removing the projectile from the intercept box prevents a second impact
        // against the same actor before the next native integration.
        Vec3 start = shot.position();
        Vec3 next = start.add(reversed.normalize().scale(.4));
        if (!CombatWorld.clear(owner, start, next)) {
            shot.discard();
            return;
        }
        shot.setOwner(owner);
        shot.setPos(next);
        shot.setDeltaMovement(reversed);
        shot.hurtMarked = true;
        if (shot instanceof AbstractArrow arrow) arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
    }
}
