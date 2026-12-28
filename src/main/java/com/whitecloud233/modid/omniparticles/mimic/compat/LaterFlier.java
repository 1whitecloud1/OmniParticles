package com.whitecloud233.modid.omniparticles.mimic.compat;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

import java.util.UUID;

/** Gentle fliers and short-lived, visible apparitions. Neither apparition survives a chunk unload. */
final class LaterFlier extends LaterMob {
    static final int APPARITION_TICKS = 20 * 20;
    private UUID caller;

    LaterFlier(EntityType<? extends LaterFlier> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 12, true);
        setNoGravity(true);
        if (source().body().has("luminous")) setGlowingTag(true);
    }

    void calledBy(ServerPlayer player) { caller = player.getUUID(); }

    @Override protected PathNavigation createNavigation(Level level) { return new FlyingPathNavigation(this, level); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean canBreatheUnderwater() { return source().fleeting(); }

    @Override protected void registerGoals() {
        if (!source().fleeting()) {
            goalSelector.addGoal(1, new TemptGoal(this, 1.1, Ingredient.of(Items.SNOWBALL), false));
            goalSelector.addGoal(4, new WaterAvoidingRandomFlyingGoal(this, .85));
        }
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var food = player.getItemInHand(hand);
        if (source().fleeting() || !food.is(Items.SNOWBALL) || getHealth() >= getMaxHealth())
            return super.mobInteract(player, hand);
        if (!level().isClientSide) {
            heal(4);
            if (!player.isCreative()) food.shrink(1);
            playSound(SoundEvents.CAMEL_EAT, .6F, 1.5F);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world) || !isAlive() || !source().fleeting()) return;
        if (tickCount % 20 == 0) world.sendParticles(ParticleTypes.SOUL, getX(), getY(.5), getZ(), 3, .2, .16, .2, .01);
        if (source() == LaterSpecies.ELDER_GUARDIAN_GHOST && tickCount == 60 && caller != null) {
            // Only the player who invoked this echo can receive its single curse.
            var player = world.getPlayerByUUID(caller);
            if (player != null && player.isAlive() && !player.isSpectator() && !player.isCreative()
                    && distanceToSqr(player) <= 64 && hasLineOfSight(player)) {
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 160, 2), this);
                playSound(SoundEvents.ELDER_GUARDIAN_CURSE, .6F, 1);
            }
        }
        if (tickCount >= APPARITION_TICKS) {
            // Recover one component of the consumed dropper, never a copy of the player's held stack.
            if (source() == LaterSpecies.OMINOUS_ITEM_SPAWNER && caller != null && world.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))
                spawnAtLocation(Items.REDSTONE);
            discard();
        }
    }
}
