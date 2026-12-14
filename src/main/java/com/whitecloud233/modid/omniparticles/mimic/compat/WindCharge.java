package com.whitecloud233.modid.omniparticles.mimic.compat;

import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.ProjectileImpactEvent;

/** Finite, swept, gravity-free gust. Client predicts only the trail. */
final class WindCharge extends Projectile {
    WindCharge(EntityType<? extends WindCharge> type, Level level) { super(type,level); }
    @Override protected void defineSynchedData() {}

    static boolean release(LivingEntity owner, EntityType<WindCharge> type, Vec3 direction) {
        if (!(owner.level() instanceof ServerLevel level) || direction.lengthSqr() < .01) return false;
        var shot = new WindCharge(type, level);
        shot.setOwner(owner);
        shot.setPos(owner.getEyePosition());
        if (!level.hasChunkAt(shot.blockPosition()) || !level.noCollision(shot,shot.getBoundingBox())) return false;
        shot.shoot(direction.x,direction.y,direction.z,type == WindForms.GALE ? 1.2F : 1.5F,0);
        if (!level.addFreshEntity(shot)) return false;
        owner.playSound(SoundEvents.SNOWBALL_THROW,.65F,.85F);
        return true;
    }

    @Override protected boolean canHitEntity(Entity target) {
        if (!super.canHitEntity(target) || !(target instanceof LivingEntity victim)
                || victim == getOwner() || victim.isSpectator() || !victim.isAlive()) return false;
        if (getOwner() instanceof ServerPlayer player) return CombatRelations.eligible(player,victim,true);
        return getOwner() instanceof Breeze mob && !mob.isAlliedTo(victim)
            && !(victim instanceof Breeze) && (mob.getTarget() == victim || victim instanceof Player p && !p.isCreative());
    }

    @Override public void tick() {
        super.tick();
        Vec3 from = position(), to = from.add(getDeltaMovement());
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.CLOUD, from.x,from.y,from.z,0,.015,0);
        } else {
            if (!(getOwner() instanceof LivingEntity owner) || !owner.isAlive() || owner.isRemoved()
                    || owner.level() != level() || owner.isSpectator() || tickCount > 80
                    || !WindImpact.loaded((ServerLevel)level(),from,to)
                    || !level().getWorldBorder().isWithinBounds(net.minecraft.core.BlockPos.containing(to))) { discard(); return; }
            var wall = WindImpact.clip(this,from,to);
            var hit = ProjectileUtil.getEntityHitResult(level(),this,from,wall.getLocation(),
                getBoundingBox().expandTowards(getDeltaMovement()).inflate(.45),this::canHitEntity,.15F);
            HitResult nearest = hit != null ? hit : wall;
            if (nearest.getType()!=HitResult.Type.MISS) {
                var result = ForgeEventFactory.onProjectileImpactResult(this,nearest);
                if (result == ProjectileImpactEvent.ImpactResult.STOP_AT_CURRENT_NO_DAMAGE) { discard(); return; }
                if (result != ProjectileImpactEvent.ImpactResult.SKIP_ENTITY) {
                    onHit(nearest);
                    return;
                }
                if (wall.getType()==HitResult.Type.BLOCK) { discard(); return; }
            }
        }
        setPos(to);
        updateRotation();
    }

    @Override protected void onHit(HitResult hit) {
        if (getOwner() instanceof LivingEntity owner) {
            LivingEntity direct = hit instanceof EntityHitResult h && h.getEntity() instanceof LivingEntity t ? t : null;
            if (direct!=null) direct.hurt(damageSources().mobProjectile(this,owner),1);
            WindImpact.push(owner,hit.getLocation(),3,1.15,direct);
            if (owner instanceof ServerPlayer p) {
                if (hit instanceof BlockHitResult block) WindImpact.activate(p,block);
                if (getType()==WindForms.WIND && p.distanceToSqr(hit.getLocation())<4) {
                    var away=p.position().subtract(hit.getLocation()).normalize().scale(.55);
                    p.setDeltaMovement(away.x,.78,away.z); p.hurtMarked=true; p.resetFallDistance();
                }
            }
        }
        discard();
    }
}
