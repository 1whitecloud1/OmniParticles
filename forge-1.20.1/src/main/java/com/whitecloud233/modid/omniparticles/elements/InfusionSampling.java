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
            player.displayClientMessage(Component.literal("请先获得或解锁这种功能方块"), true);
            return;
        }

        boolean ready = ElementLoadout.setSample(player, shell, id);
        if (ready) {
            InfusionActions.reset(player);
            ElementPackets.changed(player);
        }
        player.displayClientMessage(Component.literal((shell ? "外皮：" : "内核：") + id
                + (ready ? "｜已装配" : "｜等待另一种材料")), true);
    }

    private static void refuse(ServerPlayer player) {
        player.displayClientMessage(Component.literal("请对准六格内已加载的可取样方块"), true);
    }
}
