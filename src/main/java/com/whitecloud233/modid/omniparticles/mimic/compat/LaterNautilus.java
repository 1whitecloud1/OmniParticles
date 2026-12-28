package com.whitecloud233.modid.omniparticles.mimic.compat;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;

/** Both shells swim in three dimensions; the undead shell can grow a coral coat. */
final class LaterNautilus extends LaterMob {
    LaterNautilus(EntityType<? extends LaterNautilus> type, Level level) {
        super(type, level);
        setPathfindingMalus(BlockPathTypes.WATER, 0);
        moveControl = new SmoothSwimmingMoveControl(this, 65, 10, .05F, .1F, false);
        lookControl = new SmoothSwimmingLookControl(this, 10);
    }

    @Override protected PathNavigation createNavigation(Level level) { return new WaterBoundPathNavigation(this, level); }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushedByFluid() { return false; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new TemptGoal(this, 1.2, Ingredient.of(Items.PUFFERFISH), false));
        goalSelector.addGoal(3, new RandomSwimmingGoal(this, .85, 50));
    }

    @Override public void travel(Vec3 input) {
        if (!isEffectiveAi() || !isInWater()) {
            super.travel(input);
            return;
        }
        moveRelative(getSpeed(), input);
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(.9));
    }

    @Override public void baseTick() {
        int air = getAirSupply();
        super.baseTick();
        if (level().isClientSide || !isAlive()) return;
        if (isInWaterOrBubble()) setAirSupply(getMaxAirSupply());
        else if (air <= -19) {
            setAirSupply(0);
            hurt(damageSources().dryOut(), 2);
        } else setAirSupply(air - 1);
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (source() != LaterSpecies.ZOMBIE_NAUTILUS || variant() != 0 || !isInWater() || !stack.is(Items.BONE_MEAL))
            return super.mobInteract(player, hand);
        if (!level().isClientSide) {
            setVariant(1);
            if (!player.isCreative()) stack.shrink(1);
            playSound(SoundEvents.BONE_MEAL_USE, 1, 1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
