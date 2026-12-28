package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.WeightedPressurePlateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.EntityStruckByLightningEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/** Oxidation belongs to the owner, not the sample. Never edit a catalog row in place. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID)
public final class MimicCopper {
    private static final String OXIDATION = "CopperOxidation", VARIANT = "LaterVariant";
    private static final int PERIOD = 60 * 20;
    private static final Map<ServerPlayer, Long> NEXT = new WeakHashMap<>();

    private MimicCopper() {}

    private static int stage(ServerPlayer p, CompoundTag form) {
        var data = MimicMemory.traits(p);
        int value = !RoomRules.party(p) && data.contains(OXIDATION) ? data.getInt(OXIDATION) : form.getInt(VARIANT);
        return Math.max(0, Math.min(3, value));
    }

    static void tick(ServerPlayer p, CompoundTag form, long now) {
        int stage = stage(p, form);
        long due = NEXT.computeIfAbsent(p, ignored -> now + PERIOD);
        if (stage < 3 && now >= due) {
            change(p, form, stage + 1, true);
        } else if (form.getInt(VARIANT) != stage || (stage == 3) != "shell".equals(MimicAppearance.posture(form))) {
            change(p, form, stage, false);
        }
    }

    static void clear(ServerPlayer p) { NEXT.remove(p); }

    private static boolean change(ServerPlayer p, CompoundTag form, int stage, boolean record) {
        var next = form.copy();
        next.putInt(VARIANT, stage);
        if (stage == 3) next.putString("Pose", "shell"); else next.remove("Pose");
        if (!MimicForms.enter(p, next)) return false;
        NEXT.put(p, p.level().getGameTime() + PERIOD);
        if (record && !RoomRules.party(p)) {
            MimicMemory.traits(p).putInt(OXIDATION, stage);
            next.remove("Pose");
            MimicMemory.learn(p, next);
        }
        if (stage == 3) MimicSampling.notify(p, "mimic.omniparticles.copper.statue");
        p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + .6, p.getZ(), 12, .3, .35, .3, .02);
        return true;
    }

    static boolean scrape(ServerPlayer owner, CompoundTag form) {
        int stage = stage(owner, form);
        if (stage == 0 || !change(owner, form, stage - 1, true)) return false;
        owner.playSound(SoundEvents.AXE_SCRAPE, .8F, 1F);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void lightning(EntityStruckByLightningEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()) return;
        var species = MimicHabitat.active(p);
        if (species != null && species.has("oxidation")) change(p, MimicMemory.active(p), 0, true);
    }

    /** Use the block's native interaction and scheduled release. Never simulate a block break. */
    static boolean switches(ServerPlayer p, CompoundTag shape) {
        if (stage(p, shape) >= 3 || "shell".equals(MimicAppearance.posture(shape)) || !RoomRules.editTerrain(p)
                || !p.mayBuild() || !ForgeEventFactory.getMobGriefingEvent(p.level(), p)) return false;
        var hit = MimicSampling.aimedBlock(p);
        if (hit == null || p.getEyePosition().distanceToSqr(hit.getLocation()) > 25) return false;
        var pos = hit.getBlockPos();
        if (!accessible(p, pos)) return false;
        var level = p.serverLevel();
        var state = level.getBlockState(pos);
        if (!"minecraft".equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace())) return false;
        boolean plate = state.is(BlockTags.PRESSURE_PLATES);
        if (!plate && !state.is(Blocks.LEVER) && !state.is(BlockTags.BUTTONS)
                && !state.is(BlockTags.WOODEN_DOORS) && !state.is(BlockTags.WOODEN_TRAPDOORS)) return false;
        if (state.is(BlockTags.WOODEN_DOORS)) {
            var other = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos.above();
            if (!accessible(p, other) || !level.getBlockState(other).is(state.getBlock())) return false;
        }
        var gate = ForgeHooks.onRightClickBlock(p, InteractionHand.MAIN_HAND, pos, hit);
        if (gate.isCanceled() || gate.getUseBlock() == Event.Result.DENY || level.getBlockState(pos) != state) return false;
        if (!plate) {
            return state.use(level, p, InteractionHand.MAIN_HAND, hit).consumesAction() && level.getBlockState(pos) != state;
        }
        BlockState pressed;
        if (state.hasProperty(PressurePlateBlock.POWERED)) pressed = state.setValue(PressurePlateBlock.POWERED, true);
        else if (state.hasProperty(WeightedPressurePlateBlock.POWER)) pressed = state.setValue(WeightedPressurePlateBlock.POWER, 15);
        else return false;
        if (pressed == state || !level.setBlockAndUpdate(pos, pressed)) return false;
        level.updateNeighborsAt(pos.below(), state.getBlock());
        level.scheduleTick(pos, state.getBlock(), state.getBlock() instanceof WeightedPressurePlateBlock ? 10 : 20);
        return true;
    }

    private static boolean accessible(ServerPlayer p, BlockPos pos) {
        var level = p.serverLevel();
        return level.isInWorldBounds(pos) && level.hasChunkAt(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.mayInteract(p, pos);
    }
}
