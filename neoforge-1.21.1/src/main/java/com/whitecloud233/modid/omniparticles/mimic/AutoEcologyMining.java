package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.mixin.EcologyDestroyAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Observe vanilla's accepted server-side dig, never the unvalidated left-click hook. */
final class AutoEcologyMining {
    private record Break(BlockPos pos, BlockState state, long tick) {}
    private record Aim(BlockPos pos, BlockState state, int start, Vec3 relativeEye, Vec3 contact) {}
    private Break broken;
    private Aim aim;

    void clear() { broken = null; aim = null; }
    void observeBreak(BlockPos pos, BlockState state, long now) {
        broken = new Break(pos.immutable(), state, now);
    }

    BlockState sample(ServerPlayer player, long now, boolean miningMorph) {
        if (player.isCreative() || player.isSpectator()) { clear(); return null; }
        var level = player.serverLevel();
        var gameMode = (EcologyDestroyAccessor) player.gameMode;
        if (gameMode.omni$isDestroyingBlock()) {
            BlockPos pos = gameMode.omni$destroyPos();
            if (level.hasChunkAt(pos) && level.mayInteract(player, pos)) {
                BlockState state = level.getBlockState(pos);
                var reach = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_INTERACTION_RANGE);
                var eye = player.getEyePosition();
                if (!state.isAir()) {
                    int start = gameMode.omni$destroyProgressStart();
                    if (aim != null && (!aim.pos().equals(pos) || aim.state() != state || aim.start() != start)) aim = null;
                    if (!player.hasCorrectToolForDrops(state)
                            || !AutoEcologyMiningWindow.active(gameMode.omni$gameTicks() - start,
                                    state.getDestroyProgress(player, level, pos))) { aim = null; return null; }
                    Vec3 look = player.getLookAngle();
                    var direct = clip(player, eye, eye.add(look.scale(reach)));
                    if (hits(direct, pos)) {
                        if (!miningMorph) aim = new Aim(pos.immutable(), state, start, eye.subtract(player.position()), direct.getLocation());
                        return state;
                    }
                    if (miningMorph && aim != null) {
                        Vec3 oldEye = player.position().add(aim.relativeEye());
                        var projected = clip(player, oldEye, oldEye.add(look.scale(reach)));
                        if (hits(projected, pos)
                                && reachable(player, eye, aim.contact(), reach, pos)
                                && reachable(player, eye, projected.getLocation(), reach, pos)) return state;
                    }
                    aim = null;
                    return null;
                }
            } else { aim = null; return null; }
        }
        aim = null;
        // A Forge BreakEvent alone is not a committed break. Recheck the loaded block before granting grace.
        if (broken != null && AutoEcologyMiningWindow.recentBreak(now, broken.tick())
                && level.hasChunkAt(broken.pos())
                && !level.getBlockState(broken.pos()).is(broken.state().getBlock())
                && player.hasCorrectToolForDrops(broken.state())) return broken.state();
        if (broken != null && !AutoEcologyMiningWindow.recentBreak(now, broken.tick())) clear();
        return null;
    }

    private static boolean reachable(ServerPlayer player, Vec3 eye, Vec3 contact, double reach, BlockPos pos) {
        Vec3 delta = contact.subtract(eye);
        if (delta.lengthSqr() > reach * reach) return false;
        // Extend slightly past the stored surface, since a ray ending exactly on a face can miss it.
        Vec3 end = contact.add(delta.normalize().scale(.0001));
        return hits(clip(player, eye, end), pos);
    }

    private static net.minecraft.world.phys.BlockHitResult clip(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.serverLevel().clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
    }

    private static boolean hits(net.minecraft.world.phys.BlockHitResult trace, BlockPos pos) {
        return trace.getType() == HitResult.Type.BLOCK && trace.getBlockPos().equals(pos);
    }
}
