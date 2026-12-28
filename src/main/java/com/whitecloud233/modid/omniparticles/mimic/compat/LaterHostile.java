package com.whitecloud233.modid.omniparticles.mimic.compat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraftforge.common.ToolActions;

/** The ordinary monster target selector preserves peaceful mode, teams and disguise checks. */
abstract class LaterHostile extends Monster {
    LaterHostile(EntityType<? extends LaterHostile> type, Level level) { super(type, level); }

    @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions size) { return LaterForms.source(this).body().eye(); }
    @Override protected ResourceLocation getDefaultLootTable() { return BuiltInLootTables.EMPTY; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .85));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    static final class Archer extends LaterHostile implements RangedAttackMob {
        private boolean sheared;

        Archer(EntityType<? extends Archer> type, Level level) {
            super(type, level);
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            setDropChance(EquipmentSlot.MAINHAND, 0);
        }

        @Override public MobType getMobType() { return MobType.UNDEAD; }

        @Override protected void registerGoals() {
            super.registerGoals();
            goalSelector.addGoal(2, new RangedAttackGoal(this, 1, 50, 70, 15));
        }

        @Override public void aiStep() {
            if (isAlive() && LaterForms.source(this).body().has("sunburn") && isSunBurnTick()) setSecondsOnFire(8);
            super.aiStep();
        }

        @Override public void performRangedAttack(LivingEntity target, float power) {
            if (!target.isAlive() || !hasLineOfSight(target)) return;
            var arrow = new Arrow(level(), this);
            arrow.addEffect(LaterForms.source(this).body().has("toxic_arrow")
                    ? new MobEffectInstance(MobEffects.POISON, 120) : new MobEffectInstance(MobEffects.WEAKNESS, 160));
            double dx = target.getX() - getX(), dz = target.getZ() - getZ();
            double dy = target.getY(.33) - arrow.getY() + Math.sqrt(dx * dx + dz * dz) * .2;
            arrow.shoot(dx, dy, dz, 1.6F, 14 - level().getDifficulty().getId() * 4);
            if (level().addFreshEntity(arrow)) playSound(SoundEvents.SKELETON_SHOOT, 1, 1);
        }

        @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
            var tool = player.getItemInHand(hand);
            if (sheared || !LaterForms.source(this).body().has("bog_shear") || !tool.canPerformAction(ToolActions.SHEARS_HARVEST))
                return super.mobInteract(player, hand);
            if (!level().isClientSide) {
                sheared = true;
                tool.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                playSound(SoundEvents.MOOSHROOM_SHEAR, 1, 1);
                gameEvent(GameEvent.SHEAR, player);
                spawnAtLocation(random.nextBoolean() ? Items.BROWN_MUSHROOM : Items.RED_MUSHROOM);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        @Override public void addAdditionalSaveData(CompoundTag data) {
            super.addAdditionalSaveData(data);
            if (sheared) data.putBoolean("Sheared", true);
        }

        @Override public void readAdditionalSaveData(CompoundTag data) {
            super.readAdditionalSaveData(data);
            sheared = data.getBoolean("Sheared");
        }
    }

    static final class Creaking extends LaterHostile {
        private boolean watched;

        Creaking(EntityType<? extends Creaking> type, Level level) { super(type, level); }

        @Override protected void registerGoals() {
            super.registerGoals();
            goalSelector.addGoal(1, new LeapAtTargetGoal(this, .36F));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, false));
        }

        @Override public void aiStep() {
            if (!level().isClientSide && isAlive() && !isNoAi()) {
                watched = !level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(24), p ->
                        p.isAlive() && !p.isSpectator() && distanceToSqr(p) <= 24 * 24
                                && p.getLookAngle().dot(getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize()) > .94
                                && p.hasLineOfSight(this)).isEmpty();
                if (watched) setDeltaMovement(0, getDeltaMovement().y, 0);
            }
            super.aiStep();
        }

        // Pause both movement and melee goals, but not gravity, damage or the next gaze test.
        @Override protected boolean isImmobile() { return watched || super.isImmobile(); }
    }
}
