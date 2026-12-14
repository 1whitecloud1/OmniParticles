package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Skill targeting is not the same as a vanilla sword attack. Direct aim may
 * select a neutral mob; it never overrides team, PvP, passenger or pet safety. */
public final class CombatRelations {
    private CombatRelations() {}

    public static boolean eligible(ServerPlayer owner, LivingEntity target, boolean direct) {
        return eligible(owner,target,direct,false);
    }

    /** A positive final native damage receipt can describe the hit that just killed its target. */
    public static boolean eligiblePaidHit(ServerPlayer owner, LivingEntity target) {
        return eligible(owner,target,true,true);
    }

    private static boolean eligible(ServerPlayer owner, LivingEntity target, boolean direct, boolean paid) {
        if (target == owner || target.level() != owner.level() || !owner.isAlive() || owner.isSpectator()
                || (!paid && !target.isAlive()) || target.isRemoved() || target.isSpectator() || !target.isAttackable()
                || target instanceof ArmorStand || owner.isAlliedTo(target) || target.isAlliedTo(owner)
                || target instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return false;
        // Bedrock combat_targets.can_target uses the same protected-player gate for
        // both area effects and direct aims. Direct aim only widens neutral-mob selection.
        if (target instanceof Player other) return opposing(owner, other);
        if (target.isVehicle()) {
            for (Entity rider : target.getIndirectPassengers()) {
                if (rider instanceof Player player && !opposing(owner, player)) return false;
            }
        }
        return direct || target instanceof Enemy || target instanceof Mob mob && mob.getTarget() == owner;
    }

    private static boolean opposing(ServerPlayer owner, Player other) {
        return owner != other && !other.isCreative() && !other.isSpectator()
                && !com.whitecloud233.modid.omniparticles.settings.PlayerRelations.friendly(owner,other)
                && owner.canHarmPlayer(other)
                && owner.serverLevel().getServer().isPvpAllowed();
    }
}
