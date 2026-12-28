package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.Map;
import java.util.WeakHashMap;

/** One activation, three impacts. Never save a pending world edit or keep a chunk loaded for it. */
final class NativeDoorBash {
    static final int INTERVAL = 9, STRIKES = 3;
    private record Door(ServerLevel level, BlockPos lower, BlockState state) {}
    private record Bash(Door door, long due, int strikes) {}
    private static final Map<ServerPlayer, Bash> PENDING = new WeakHashMap<>();

    private NativeDoorBash() {}

    static String requirement(ServerPlayer p) {
        if (p.level().getDifficulty() != Difficulty.HARD) return "mimic.omniparticles.native.door.hard";
        return RoomRules.editTerrain(p) ? "mimic.omniparticles.native.door.aim" : "mimic.omniparticles.native.door.terrain";
    }

    static boolean active(ServerPlayer p) { return PENDING.containsKey(p); }

    static boolean start(ServerPlayer p) {
        if (PENDING.containsKey(p)) return false;
        Door door = aimed(p);
        if (door == null || !ForgeEventFactory.getMobGriefingEvent(door.level, p)) return false;
        PENDING.put(p, new Bash(door, door.level.getGameTime() + INTERVAL, 1));
        impact(p, door);
        return true;
    }

    static void tick(ServerPlayer p) {
        Bash bash = PENDING.get(p);
        if (bash == null) return;
        long now = p.serverLevel().getGameTime();
        if (!bash.door.equals(aimed(p)) || now > bash.due + INTERVAL) {
            cancel(p);
            return;
        }
        if (now < bash.due) return;
        if (!ForgeEventFactory.getMobGriefingEvent(bash.door.level, p)) {
            cancel(p);
            return;
        }
        impact(p, bash.door);
        if (bash.strikes + 1 == STRIKES) {
            PENDING.remove(p);
            if (!destroy(p, bash.door)) MimicSampling.notify(p, "mimic.omniparticles.native.door.failed");
        } else PENDING.put(p, new Bash(bash.door, now + INTERVAL, bash.strikes + 1));
    }

    private static Door aimed(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (!p.isAlive() || p.isRemoved() || p.isSpectator() || p.isPassenger() || p.isVehicle()
                || p.containerMenu != p.inventoryMenu || !p.mayBuild() || level.getDifficulty() != Difficulty.HARD
                || !RoomRules.editTerrain(p)) return null;
        var hit = MimicSampling.aimedBlock(p);
        if (hit == null || p.getEyePosition().distanceToSqr(hit.getLocation()) > 16
                || MimicSampling.target(p, 4, true, Entity::isPickable) != null) return null;
        BlockPos pos = hit.getBlockPos();
        BlockState part = level.getBlockState(pos);
        if (!(part.getBlock() instanceof DoorBlock) || !part.is(BlockTags.WOODEN_DOORS) || part.getValue(DoorBlock.OPEN)
                || !"minecraft".equals(BuiltInRegistries.BLOCK.getKey(part.getBlock()).getNamespace())) return null;
        BlockPos lower = part.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        BlockPos upper = lower.above();
        if (!allowed(p, lower) || !allowed(p, upper)) return null;
        BlockState state = part.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        // Both halves must still match, including facing, hinge and power.
        return level.getBlockState(lower) == state && level.getBlockState(upper) == state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)
            ? new Door(level, lower, state) : null;
    }

    private static boolean allowed(ServerPlayer p, BlockPos pos) {
        var level = p.serverLevel();
        return level.isInWorldBounds(pos) && level.hasChunkAt(pos) && level.getWorldBorder().isWithinBounds(pos)
            && level.mayInteract(p, pos) && !level.getBlockState(pos).hasBlockEntity();
    }

    private static void impact(ServerPlayer p, Door door) {
        p.swing(InteractionHand.MAIN_HAND, true);
        door.level.playSound(null, door.lower, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.PLAYERS, .8F, 1F);
        NativePoses.gesture(p, "attack", 5);
    }

    private static boolean destroy(ServerPlayer p, Door door) {
        var level = door.level;
        BlockPos lower = door.lower, upper = lower.above();
        boolean removed = false;
        try {
            // Forge's pre-break hook sends a speculative air update. Only run it at commit,
            // once per half, and recheck the complete target after third-party callbacks.
            if (!MimicEntityUtility.mayChange(p, lower) || !MimicEntityUtility.mayChange(p, upper)
                    || !door.equals(aimed(p))) return false;
            // A vanilla door's upper half goes away via updateShape. Its loot belongs to the
            // lower half only; do not roll it before the world accepted the actual removal.
            removed = level.destroyBlock(lower, false, p);
            if (removed && level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS))
                Block.dropResources(door.state, level, lower, null, p, ItemStack.EMPTY);
            return removed;
        } finally {
            if (!removed && p.serverLevel() == level && level.hasChunkAt(lower)) {
                p.connection.send(new ClientboundBlockUpdatePacket(level, lower));
                p.connection.send(new ClientboundBlockUpdatePacket(level, upper));
            }
        }
    }

    private static void cancel(ServerPlayer p) {
        clear(p);
        MimicSampling.notify(p, "mimic.omniparticles.native.door.cancel");
    }

    static void clear(ServerPlayer p) { PENDING.remove(p); }
}
