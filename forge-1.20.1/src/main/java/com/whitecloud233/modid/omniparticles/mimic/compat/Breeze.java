package com.whitecloud233.modid.omniparticles.mimic.compat;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** A real, observable highland encounter; project-specific ecology, not a Trial Chamber backport. */
final class Breeze extends Monster implements RangedAttackMob {
    Breeze(EntityType<? extends Breeze> type, Level level) {
        super(type,level);
        xpReward = 5;
    }
    @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions size) { return 1.48F; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(2,new RangedAttackGoal(this,1.05,38,56,16));
        goalSelector.addGoal(5,new WaterAvoidingRandomStrollGoal(this,.8));
        goalSelector.addGoal(6,new LookAtPlayerGoal(this,Player.class,12));
        targetSelector.addGoal(1,new HurtByTargetGoal(this));
        targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,true));
    }
    @Override public void performRangedAttack(LivingEntity target, float power) {
        if (!target.isAlive() || !hasLineOfSight(target)) return;
        var aim = target.getBoundingBox().getCenter().subtract(getEyePosition()).normalize();
        if (WindCharge.release(this,WindForms.GALE,aim) && onGround()) {
            double side = random.nextBoolean() ? .55 : -.55;
            setDeltaMovement(aim.z*side,.75,-aim.x*side);
            hasImpulse = true;
        }
    }
}
