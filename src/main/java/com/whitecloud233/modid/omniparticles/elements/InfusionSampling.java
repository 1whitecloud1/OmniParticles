package com.whitecloud233.modid.omniparticles.elements;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;

/** Server-owned aimed sampling, never accepts a block ID from the client. */
final class InfusionSampling {
    private InfusionSampling() {}

    static void sample(ServerPlayer player, boolean shell) {
        var level = player.serverLevel();
        var eye = player.getEyePosition();
        var end = eye.add(player.getLookAngle().scale(6));
        for (int i = 0; i <= 24; i++) if (!level.hasChunkAt(BlockPos.containing(eye.lerp(end, i / 24d)))) {
            refuse(player); return;
        }

        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK || !level.hasChunkAt(hit.getBlockPos())) { refuse(player); return; }
        var state = level.getBlockState(hit.getBlockPos());
        if (state.isAir() || state.getDestroySpeed(level, hit.getBlockPos()) < 0) { refuse(player); return; }
        var block = state.getBlock();
        String id = BuiltInRegistries.BLOCK.getKey(block).toString();
        if (!LoadoutInfusion.maySample(player,state,id)) {
            player.displayClientMessage(Component.translatable("element.omniparticles.sample.locked"), true);
            return;
        }

        var result = ElementLoadout.setSample(player, shell, id);
        if (result == ElementLoadout.Sample.REFUSED) return;
        boolean ready = result != ElementLoadout.Sample.WAITING;
        if (result == ElementLoadout.Sample.APPLIED) {
            InfusionActions.reset(player);
            ElementPackets.changed(player);
        }
        player.displayClientMessage(Component.translatable(
                shell ? "element.omniparticles.sample.shell" : "element.omniparticles.sample.core",
                block.getName(), Component.translatable(ready
                        ? "element.omniparticles.sample.ready" : "element.omniparticles.sample.waiting")), true);
    }

    private static void refuse(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("element.omniparticles.sample.aim"), true);
    }
}
