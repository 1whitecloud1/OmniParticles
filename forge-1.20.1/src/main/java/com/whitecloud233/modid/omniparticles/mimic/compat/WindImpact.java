package com.whitecloud233.modid.omniparticles.mimic.compat;

import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.WeightedPressurePlateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.eventbus.api.Event;

/** Wind affects only eligible bodies and a narrow whitelist of operable, unprotected vanilla mechanisms. */
final class WindImpact {
    private WindImpact() {}

    static void push(LivingEntity owner, Vec3 at, double radius, double strength, LivingEntity direct) {
        if (!(owner.level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.CLOUD,at.x,at.y,at.z,26,.25,.18,.25,.16);
        level.playSound(null,at.x,at.y,at.z,SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,.9F,.75F);
        for (var victim : level.getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(radius))) {
            if (owner==victim || !victim.isAlive() || victim.isSpectator() || victim.distanceToSqr(at)>radius*radius) continue;
            if (owner instanceof ServerPlayer p) {
                if (!CombatRelations.eligible(p,victim,victim==direct) && !com.whitecloud233.modid.omniparticles.settings.RoomRules.friendlyArea(p,victim)) continue;
            } else if (owner.isAlliedTo(victim) || victim!=direct && !(victim instanceof Player)
                    || victim instanceof Player p && p.isCreative()) continue;
            var center = victim.getBoundingBox().getCenter();
            var ray = new ClipContext(at.lerp(center,.01),center,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,owner);
            if (!loaded(level,at,center) || level.clip(ray).getType()!=HitResult.Type.MISS) continue;
            var delta = victim.position().subtract(owner.position());
            Vec3 aim = new Vec3(delta.x,0,delta.z).normalize();
            if (aim.lengthSqr()<1e-6) aim = owner.getLookAngle();
            victim.setDeltaMovement(aim.x*strength,.28,aim.z*strength);
            victim.hurtMarked = true;
        }
    }

    static boolean loaded(ServerLevel level, Vec3 start, Vec3 end) {
        var box = new AABB(start,end);
        return level.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }

    static BlockHitResult clip(Entity source, Vec3 start, Vec3 end) {
        return source.level().clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,source) {
            @Override public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
                return allowed(state) ? state.getShape(level,pos) : super.getBlockShape(state,level,pos);
            }
        });
    }

    private static boolean allowed(BlockState s) {
        return "minecraft".equals(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace())
            && (s.is(Blocks.LEVER) || s.is(BlockTags.BUTTONS) || s.is(BlockTags.WOODEN_DOORS)
                || s.is(BlockTags.WOODEN_TRAPDOORS) || s.is(BlockTags.PRESSURE_PLATES));
    }

    static void activate(ServerPlayer p, BlockHitResult hit) {
        if (hit == null || hit.getType()!=HitResult.Type.BLOCK || !p.mayBuild() || p.isSpectator()) return;
        var world=p.serverLevel();
        var pos=hit.getBlockPos();
        if (!com.whitecloud233.modid.omniparticles.settings.RoomRules.terrain(p) || !world.hasChunkAt(pos) || !world.getWorldBorder().isWithinBounds(pos)
            || !world.mayInteract(p,pos) || !world.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        var state=world.getBlockState(pos);
        if (!allowed(state)) return;
        var gate=ForgeHooks.onRightClickBlock(p,InteractionHand.MAIN_HAND,pos,hit);
        if (gate.isCanceled() || gate.getUseBlock()==Event.Result.DENY || world.getBlockState(pos)!=state) return;
        if (!state.is(BlockTags.PRESSURE_PLATES)) {
            state.use(world,p,InteractionHand.MAIN_HAND,hit);
            return;
        }
        BlockState down;
        if (state.hasProperty(PressurePlateBlock.POWERED)) down=state.setValue(PressurePlateBlock.POWERED,true);
        else if (state.hasProperty(WeightedPressurePlateBlock.POWER))
            down=state.setValue(WeightedPressurePlateBlock.POWER,Math.max(1,state.getValue(WeightedPressurePlateBlock.POWER)));
        else return;
        if (down!=state && world.setBlockAndUpdate(pos,down)) {
            world.updateNeighborsAt(pos.below(),state.getBlock());
            world.scheduleTick(pos,state.getBlock(),state.getBlock() instanceof WeightedPressurePlateBlock ? 10 : 20);
        }
    }
}
