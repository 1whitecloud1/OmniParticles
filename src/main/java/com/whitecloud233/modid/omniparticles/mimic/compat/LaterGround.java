package com.whitecloud233.modid.omniparticles.mimic.compat;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.registries.ForgeRegistries;

/** Desert mount, defensive burrower and weathering construct share surface navigation. */
final class LaterGround extends LaterMob {
    static final int OXIDATION_TICKS = 20 * 60;
    private static final ResourceLocation SCUTE = new ResourceLocation(Omniparticles.MODID, "armadillo_scute");
    private int copperTicks;
    private int curledTicks;

    LaterGround(EntityType<? extends LaterGround> type, Level level) { super(type, level); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        if (source() == LaterSpecies.CAMEL_HUSK) goalSelector.addGoal(1, new PanicGoal(this, 1.65));
        var lure = switch (source()) {
            case CAMEL_HUSK -> Items.CACTUS;
            case ARMADILLO -> Items.SPIDER_EYE;
            default -> Items.REDSTONE;
        };
        goalSelector.addGoal(2, new TemptGoal(this, 1.05, Ingredient.of(lure), false));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, .85));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
    }

    @Override public void aiStep() {
        if (!level().isClientSide && isAlive() && !isNoAi()) {
            if (source() == LaterSpecies.COPPER_GOLEM && variant() < 3 && ++copperTicks >= OXIDATION_TICKS) {
                setVariant(variant() + 1);
                copperTicks = 0;
                playSound(SoundEvents.COPPER_PLACE, .6F, .8F);
            } else if (source() == LaterSpecies.ARMADILLO) {
                if (curledTicks > 0) --curledTicks;
                if (tickCount % 10 == 0 && !isInWater() && !level().getEntitiesOfClass(LivingEntity.class,
                        getBoundingBox().inflate(5), e -> e.isAlive() && !e.isSpectator()
                                && (e.isInvertedHealAndHarm() || e instanceof Player && e.isSprinting())
                                && hasLineOfSight(e)).isEmpty()) curl();
            }
        }
        super.aiStep();
    }

    private void curl() {
        if (curledTicks == 0) playSound(SoundEvents.ARMOR_EQUIP_TURTLE, .8F, 1.3F);
        curledTicks = 60;
    }

    @Override protected boolean isImmobile() { return super.isImmobile() || variant() == 3 || curledTicks > 0 && !isInWater(); }

    @Override public boolean hurt(DamageSource damage, float amount) {
        if (curledTicks > 0 && !damage.is(DamageTypeTags.BYPASSES_ARMOR)) amount *= .4F;
        if (!super.hurt(damage, amount)) return false;
        if (source() == LaterSpecies.ARMADILLO && !isInWater()) curl();
        return true;
    }

    @Override public void thunderHit(ServerLevel level, LightningBolt bolt) {
        super.thunderHit(level, bolt);
        if (source() == LaterSpecies.COPPER_GOLEM) {
            setVariant(0);
            copperTicks = 0;
        }
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var tool = player.getItemInHand(hand);
        if (variant() > 0 && tool.canPerformAction(ToolActions.AXE_SCRAPE)) {
            if (!level().isClientSide) {
                setVariant(variant() - 1);
                copperTicks = 0;
                tool.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                playSound(SoundEvents.AXE_SCRAPE, 1, 1);
            }
        } else if (source() == LaterSpecies.ARMADILLO && tool.is(Items.BRUSH)) {
            var scute = ForgeRegistries.ITEMS.getValue(SCUTE);
            if (scute == null || scute == Items.AIR) return InteractionResult.PASS;
            if (!level().isClientSide) {
                spawnAtLocation(scute);
                tool.hurtAndBreak(16, player, p -> p.broadcastBreakEvent(hand));
                gameEvent(GameEvent.SHEAR, player);
                playSound(SoundEvents.TURTLE_SHAMBLE, 1, 1);
            }
        } else return super.mobInteract(player, hand);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public void addAdditionalSaveData(CompoundTag data) {
        super.addAdditionalSaveData(data);
        if (copperTicks > 0) data.putInt("CopperTicks", copperTicks);
    }

    @Override public void readAdditionalSaveData(CompoundTag data) {
        super.readAdditionalSaveData(data);
        copperTicks = Math.max(0, Math.min(OXIDATION_TICKS - 1, data.getInt("CopperTicks")));
    }
}
