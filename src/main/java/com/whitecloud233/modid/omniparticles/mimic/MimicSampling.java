package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.study.BioStudies;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;

/** Target, range, visibility and uninterrupted hold time are all server decisions. */
final class MimicSampling {
    static final int SCAN_TICKS = 12, MAX_HOLD_TICKS = 160;
    private static final int REACH = 6;
    private static final Map<ServerPlayer, Hold> HOLDS = new HashMap<>();

    private record Hold(long started, long since, ServerLevel level, String focus) {}
    private record Focus(String id, CompoundTag appearance, Entity actor) {}
    private record Sight(Vec3 start, Vec3 end, BlockHitResult hit) {}

    private MimicSampling() {}

    static void input(ServerPlayer player, String ignored, OmniIntents.Phase phase) {
        if (phase == OmniIntents.Phase.CANCEL || !allowed(player)) {
            cancel(player);
            return;
        }
        long now = player.level().getGameTime();
        if (phase == OmniIntents.Phase.PRESS) {
            if (HOLDS.containsKey(player)) return;
            Focus sample = focus(player);
            HOLDS.put(player, new Hold(now, now, player.serverLevel(), sample == null ? "" : sample.id));
        } else if (phase == OmniIntents.Phase.RELEASE) {
            Hold hold = HOLDS.get(player);
            if (hold == null) return; // Already learned while held.
            if (hold.level != player.serverLevel()) { cancel(player); return; }
            if (now - hold.started < SCAN_TICKS) {
                cancel(player);
                sampleBlock(player);
            } else {
                tick(player);
                if (HOLDS.remove(player) != null) notify(player, "mimic.omniparticles.sample.hold");
            }
        } else if (phase == OmniIntents.Phase.TAP) {
            cancel(player);
            sampleBlock(player);
        }
    }

    static void tick(ServerPlayer player) {
        Hold hold = HOLDS.get(player);
        if (hold == null) return;
        long now = player.level().getGameTime();
        if (hold.level != player.serverLevel() || !allowed(player) || now - hold.started > MAX_HOLD_TICKS) {
            cancel(player);
            return;
        }
        Focus target = focus(player);
        String id = target != null ? target.id : "";
        if (!id.equals(hold.focus)) {
            HOLDS.put(player, new Hold(hold.started, now, hold.level, id));
            return;
        }
        if (target == null || now - hold.since < SCAN_TICKS) return;
        cancel(player);
        complete(player, target.appearance, target.actor);
    }

    /** Only an actual server sighting, not a pin, pose or automatic choice, supplies evidence. */
    static void complete(ServerPlayer player, CompoundTag tag, Entity actor) {
        if (actor instanceof net.minecraft.world.entity.item.ItemEntity drop && drop.getItem().isEmpty()) return;
        if (!MimicAppearance.usable(tag)) { notify(player, "mimic.omniparticles.sample.form"); return; }
        boolean paid = Growth.enabled(player); // Load/migrate the prior book before adding a new entry.
        var discovery = MimicMemory.record(player, tag);
        if (discovery == MimicMemory.Discovery.FULL) { notify(player, "mimic.omniparticles.sample.limit"); return; }
        boolean block = MimicAppearance.BLOCK.equals(MimicAppearance.form(tag));
        String kind = MimicGrowth.kind(tag);
        if (block) Growth.scannedBlock(player, MimicAppearance.block(tag, false), "functional".equals(kind));
        else if (actor instanceof LivingEntity living) {
            BioStudies.sample(player, living);
            if (paid && "boss".equals(kind)) MimicUpkeep.observe(player, living);
        }
        if (paid && (discovery == MimicMemory.Discovery.NEW || Growth.scanOnly(player))) {
            if (block && "functional".equals(kind)) {
                notify(player, "mimic.omniparticles.growth.block", MimicAppearance.label(tag));
                return;
            }
            int drain = MimicGrowth.drain(MimicDefinitions.species(MimicAppearance.species(tag)));
            if (drain > 0) notify(player, "mimic.omniparticles.growth.heavy", MimicAppearance.label(tag), Growth.entry(kind), drain);
            else notify(player, "mimic.omniparticles.growth.entity", MimicAppearance.label(tag), Growth.entry(kind));
            return;
        }
        boolean changed = MimicForms.manualEnter(player, tag);
        if (paid) return; // Preserve the actual growth refusal or payment notice.
        if (changed) notify(player, block ? "mimic.omniparticles.sample.block" : "mimic.omniparticles.sample.registered", MimicAppearance.label(tag));
        else notify(player, block ? "mimic.omniparticles.sample.space" : "mimic.omniparticles.sample.saved");
    }

    private static boolean allowed(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isVehicle();
    }

    static boolean scanning(ServerPlayer p){return HOLDS.containsKey(p);}

    static void cancel(ServerPlayer player) { HOLDS.remove(player); }

    static BlockHitResult aimedBlock(ServerPlayer player) {
        Sight sight = sight(player);
        return sight != null && sight.hit.getType() == HitResult.Type.BLOCK ? sight.hit : null;
    }

    private static Sight sight(ServerPlayer player) { return sight(player, REACH, ClipContext.Block.OUTLINE); }

    private static Sight sight(ServerPlayer player, int reach, ClipContext.Block mode) {
        Vec3 start = player.getEyePosition(), end = start.add(player.getLookAngle().scale(reach));
        if (!CombatWorld.loaded(player, start, end)) return null;
        BlockHitResult hit = player.level().clip(new ClipContext(start, end,
            mode, ClipContext.Fluid.NONE, player));
        return new Sight(start, hit.getType() == HitResult.Type.MISS ? end : hit.getLocation(), hit);
    }

    static Entity aimedEntity(ServerPlayer player) {
        Entity actor = target(player, REACH, true, candidate -> candidate instanceof net.minecraft.world.entity.boss.EnderDragonPart
                || MimicDefinitions.canRead(candidate));
        return actor instanceof net.minecraft.world.entity.boss.EnderDragonPart part ? part.parentMob : actor;
    }

    private static Focus focus(ServerPlayer player) {
        var hand = player.getMainHandItem();
        var handId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(hand.getItem());
        Entity actor = aimedEntity(player);
        if (actor != null) {
            var tag = MimicAppearance.entity(actor);
            var base = MimicAppearance.species(tag);
            for (var entry : MimicDefinitions.sourceOrder()) {
                if (entry.present() && base.equals(entry.requires()) && handId.equals(entry.material())) {
                    tag.putString("Species", entry.id());
                    tag.putString("Type", entry.type().toString());
                    if ("killer_rabbit".equals(entry.id())) tag.putString("Coat", "EVIL");
                    break;
                }
            }
            return new Focus(actor.getUUID().toString() + "/" + MimicAppearance.key(tag), tag, actor);
        }
        var block = aimedBlock(player);
        if (block != null && player.level().getBlockEntity(block.getBlockPos())
                instanceof net.minecraft.world.level.block.piston.PistonMovingBlockEntity moving) {
            var tag = MimicAppearance.moving(moving.getMovedState());
            return new Focus("moving/" + block.getBlockPos().asLong() + "/" + MimicAppearance.key(tag), tag, null);
        }
        var source = MimicDefinitions.byItem(handId);
        if (source == null || !source.present() || hand.isEmpty()) return null;
        var tag = MimicAppearance.item(source, hand);
        return new Focus(MimicAppearance.key(tag), tag, null);
    }

    static Entity target(ServerPlayer player, int reach, boolean outline, java.util.function.Predicate<Entity> filter) {
        Sight sight = sight(player, reach, outline ? ClipContext.Block.OUTLINE : ClipContext.Block.COLLIDER);
        if (sight == null) return null;
        double nearest = Math.min(reach * reach, sight.start.distanceToSqr(sight.end)) + 1e-7;
        Entity selected = null;
        for (Entity candidate : player.level().getEntities(player, new AABB(sight.start, sight.end).inflate(.5),
                entity -> entity.isAlive() && !entity.isSpectator() && !entity.isInvisibleTo(player)
                    && filter.test(entity))) {
            AABB box = candidate.getBoundingBox().inflate(Math.min(.1F, candidate.getPickRadius()));
            Vec3 point = box.contains(sight.start) ? sight.start : box.clip(sight.start, sight.end).orElse(null);
            if (point != null && sight.start.distanceToSqr(point) < nearest) {
                nearest = sight.start.distanceToSqr(point);
                selected = candidate;
            }
        }
        return selected;
    }

    private static void sampleBlock(ServerPlayer player) {
        Sight sight = sight(player);
        if (sight == null) { notify(player, "mimic.omniparticles.sample.unloaded"); return; }
        BlockPos pos = sight.hit.getType() == HitResult.Type.BLOCK ? sight.hit.getBlockPos()
            : BlockPos.containing(player.position().add(0, -.08, 0));
        ServerLevel level = player.serverLevel();
        if (!level.hasChunkAt(pos)) return;
        BlockState lower = level.getBlockState(pos), upper = null;
        if (lower.isAir() || lower.getRenderShape() == RenderShape.INVISIBLE || lower.getBlock() instanceof net.minecraft.world.level.block.GameMasterBlock) {
            notify(player, "mimic.omniparticles.sample.range");
            return;
        }
        if (lower.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            if (lower.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) pos = pos.below();
            BlockState bottom = level.getBlockState(pos), top = level.getBlockState(pos.above());
            if (bottom.is(lower.getBlock()) && top.is(lower.getBlock())
                    && bottom.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER
                    && top.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
                lower = bottom;
                upper = top;
            } else if (lower.getBlock() instanceof DoorBlock) {
                notify(player, "mimic.omniparticles.sample.door");
                return;
            }
        }
        // Outline, not the source tile inventory/loot table or any private machine NBT.
        VoxelShape shape = lower.getShape(level, pos);
        float width = 1, height = 1;
        if (!shape.isEmpty()) {
            AABB box = shape.bounds();
            width = Mth.clamp((float) Math.max(box.getXsize(), box.getZsize()), .05F, 1F);
            height = Mth.clamp((float) box.maxY, .05F, 1F);
        }
        if (upper != null) height = 2;
        complete(player, MimicAppearance.block(lower, upper, width, height), null);
    }

    static void notify(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }
}
