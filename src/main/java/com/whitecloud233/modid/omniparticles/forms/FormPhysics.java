package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.combat.CombatHit;
import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import com.whitecloud233.modid.omniparticles.variants.VariantHooks;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Shared world queries and approved native effects, always from server facts. */
final class FormPhysics {
    private FormPhysics() {}

    static Vec3 flat(Vec3 value) { return new Vec3(value.x, 0, value.z).normalize(); }

    static void motion(ServerPlayer player, Vec3 velocity) {
        if (player.getDeltaMovement().distanceToSqr(velocity) > .000001) {
            player.setDeltaMovement(velocity);
            player.hurtMarked = true;
        }
    }

    static void propel(LivingEntity target, Vec3 velocity) {
        Vec3 existing = target.getDeltaMovement();
        target.setDeltaMovement(velocity.add(existing.scale(.25)));
        target.hurtMarked = true;
    }

    static BlockHitResult clip(ServerPlayer p, Vec3 from, Vec3 to) {
        return p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
    }

    static boolean visible(ServerPlayer p, Vec3 from, Vec3 to) {
        return FormDimensions.loaded(p.level(), new AABB(from, to).inflate(.001))
                && clip(p, from, to).getType() == HitResult.Type.MISS;
    }

    static boolean blocksClear(ServerPlayer p, AABB box) {
        Level level = p.level();
        return FormDimensions.loaded(level, box) && level.getWorldBorder().isWithinBounds(box)
                && !level.getBlockCollisions(p, box.deflate(1e-5)).iterator().hasNext();
    }

    static boolean support(ServerPlayer p, AABB box) {
        Level level = p.level();
        AABB floor = box.move(0, -.075, 0);
        return FormDimensions.loaded(level, floor)
                && level.getBlockCollisions(p, floor.deflate(1e-5)).iterator().hasNext();
    }

    static boolean friend(ServerPlayer owner, LivingEntity a) {
        if (a == owner || owner.isAlliedTo(a)) return true;
        if (a instanceof TamableAnimal pet && (pet.isOwnedBy(owner)
                || pet.getOwner() != null && owner.isAlliedTo(pet.getOwner()))) return true;
        return a instanceof Player b && com.whitecloud233.modid.omniparticles.settings.PlayerRelations.friendly(owner,b);
    }

    static boolean validTarget(ServerPlayer owner, LivingEntity a, boolean direct) {
        return CombatRelations.eligible(owner, a, direct);
    }

    static Vec3 center(LivingEntity target) {
        return new Vec3(target.getX(), target.getY(.55), target.getZ());
    }

    static LivingEntity aim(ServerPlayer owner, double reach, double cosine, boolean throughCover) {
        Vec3 eye = owner.getEyePosition(), look = owner.getLookAngle().normalize();
        List<LivingEntity> targets = select(owner, new AABB(eye, eye.add(look.scale(reach))).inflate(reach * .45),
                eye, reach, 32, a -> validTarget(owner, a, true));
        return targets.stream().filter(a -> {
            Vec3 δ = center(a).subtract(eye);
            return δ.normalize().dot(look) >= cosine && (throughCover || visible(owner, eye, center(a)));
        }).min(Comparator.<LivingEntity>comparingDouble(a -> -center(a).subtract(eye).normalize().dot(look))
                .thenComparingDouble(a -> center(a).distanceToSqr(eye))).orElse(null);
    }

    static List<LivingEntity> select(ServerPlayer owner, AABB box, Vec3 from, double reach,
                                     int max, Predicate<LivingEntity> rule) {
        return owner.level().getEntitiesOfClass(LivingEntity.class, box,
                        a -> center(a).distanceToSqr(from) <= reach * reach && rule.test(a)).stream()
                .sorted(Comparator.comparingDouble(a -> center(a).distanceToSqr(from))).limit(max).toList();
    }

    static List<LivingEntity> enemies(ServerPlayer owner, Vec3 from, double reach, int max) {
        return select(owner, new AABB(from, from).inflate(reach), from, reach, max,
                a -> validTarget(owner, a, false) && visible(owner, from, center(a)));
    }

    static boolean hurt(ServerPlayer owner, LivingEntity target, String name, float damage, boolean direct) {
        if (!validTarget(owner, target, direct)) return false;
        if (name.equals("form/swarm_worker")||name.equals("form/swarm_vortex")||name.equals("form/ribbon_lunge")) {
            double amount=VariantHooks.emit(owner,"bonus/"+name,center(target),null,target,damage);
            if(Double.isFinite(amount))damage=(float)Math.max(0,Math.min(40,amount));
        }
        damage *= com.whitecloud233.modid.omniparticles.tuning.Tuning.number(owner,"damage");
        if (!(damage > 0) || !Float.isFinite(damage)) return false;
        float before = target.getHealth() + target.getAbsorptionAmount();
        if (!target.hurt(owner.damageSources().playerAttack(owner), damage)) return false;
        float paid = before - target.getHealth() - target.getAbsorptionAmount();
        if (paid <= 0) return false;
        CombatHit.report(owner, target, name, paid, center(target));
        return true;
    }

    static boolean mayEdit(ServerPlayer player, BlockPos pos, BlockState state) {
        return mayBuild(player, pos) && !NeoForge.EVENT_BUS.post(
                new BlockEvent.BreakEvent(player.serverLevel(), pos, state, player)).isCanceled();
    }

    static boolean mayBuild(ServerPlayer player, BlockPos pos) {
        return com.whitecloud233.modid.omniparticles.settings.RoomRules.terrain(player) && player.level().hasChunkAt(pos) && player.level().mayInteract(player, pos)
                && player.getAbilities().mayBuild && !player.isSpectator() && player.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    static void cue(ServerPlayer player, ParticleOptions kind, Vec3 at, int count,
                    double horizontal, double vertical, double speed) {
        player.serverLevel().sendParticles(kind, at.x, at.y, at.z, count,
                horizontal, vertical, horizontal, speed);
    }
}
