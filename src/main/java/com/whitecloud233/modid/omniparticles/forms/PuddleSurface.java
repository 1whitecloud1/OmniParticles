package com.whitecloud233.modid.omniparticles.forms;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A footprint's timed temperature, occupants, soil and potion reactions. */
final class PuddleSurface {
    enum Kind { WATER, FOG, ICE, SHOCK, HEAL, FIRE, STRENGTH }
    private Kind kind = Kind.WATER;
    private long until;
    private int cursor;
    private AABB bounds;
    private final Set<UUID> treated = new HashSet<>();

    int tint(long now) {
        return switch (live(now)) {
            case FOG -> 0xd7e8f6;
            case ICE -> 0x8cddff;
            case SHOCK -> 0xffdf65;
            case HEAL -> 0xe68aae;
            case FIRE -> 0xe2a35e;
            case STRENGTH -> 0xb56b92;
            default -> 0x439de9;
        };
    }

    private Kind live(long now) { return now < until ? kind : Kind.WATER; }

    void activate(ServerPlayer owner, Kind next, Vec3 location, long now) {
        if (next == Kind.WATER) return;
        if (kind != next || now >= until) treated.clear();
        kind = next;
        until = now + 80;
        FormPhysics.cue(owner, next == Kind.ICE ? ParticleTypes.SNOWFLAKE
                : next == Kind.SHOCK ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CLOUD,
                location.add(0,.10,0),20,.54,.12,.048);
    }

    void sample(ServerPlayer owner, List<PuddleFlow.Cell> cells, Set<BlockPos> occupied,
                long now, java.util.function.Consumer<LivingEntity> bodyContact) {
        if (cells.isEmpty()) return;
        if (bounds == null) {
            AABB region = new AABB(cells.get(0).pos());
            for (var cell : cells) region = region.minmax(new AABB(cell.pos()));
            bounds = region.inflate(.3,.7,.3);
        }
        // Rotate the same small terrain budget regardless of total pool size.
        for(int n=0;n<Math.min(8,cells.size());n++) {
            BlockPos at = cells.get(Math.floorMod(cursor++,cells.size())).pos();
            if (!owner.level().hasChunkAt(at)) continue;
            var floor = at.below();
            BlockState below = owner.level().getBlockState(floor);
            BlockState current = owner.level().getBlockState(at);
            if (live(now) == Kind.WATER) {
                if (heat(below) || heat(current)) activate(owner,Kind.FOG,Vec3.atBottomCenterOf(at),now);
                else if (ice(below) || ice(current)) activate(owner,Kind.ICE,Vec3.atBottomCenterOf(at),now);
                else {
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        BlockPos nearby = at.relative(side);
                        if (!owner.level().hasChunkAt(nearby) || occupied.contains(nearby)) continue;
                        BlockState state = owner.level().getBlockState(nearby);
                        if (heat(state)) { activate(owner,Kind.FOG,Vec3.atBottomCenterOf(at),now); break; }
                        if (ice(state)) { activate(owner,Kind.ICE,Vec3.atBottomCenterOf(at),now); break; }
                    }
                }
            }
            if (below.getBlock() instanceof FarmBlock && below.getValue(FarmBlock.MOISTURE)<7
                    && FormPhysics.mayEdit(owner,floor,below)) {
                owner.level().setBlock(floor,below.setValue(FarmBlock.MOISTURE,7),Block.UPDATE_ALL);
            }
            if (now % 60 < 10 && current.getBlock() instanceof CropBlock crop && !crop.isMaxAge(current)
                    && below.getBlock() instanceof FarmBlock && FormPhysics.mayEdit(owner,at,current)) {
                if (owner.level().setBlock(at,crop.getStateForAge(crop.getAge(current)+1),Block.UPDATE_ALL))
                    com.whitecloud233.modid.omniparticles.study.StudyHarvest.accelerated(owner.serverLevel(),at);
            }
        }
        int limit = 32;
        for (LivingEntity a : owner.level().getEntitiesOfClass(LivingEntity.class,bounds,
                actor -> actor != owner && actor.isAlive() && occupied.contains(actor.blockPosition()))) {
            if (limit-- == 0) break;
            boolean friendly = FormPhysics.friend(owner,a);
            if (a instanceof WaterAnimal) a.setAirSupply(a.getMaxAirSupply());
            if (friendly || FormPhysics.validTarget(owner,a,false)) bodyContact.accept(a);
            switch (live(now)) {
                case ICE -> {
                    if (a.getDeltaMovement().horizontalDistanceSqr() > .0025) {
                        var v=a.getDeltaMovement();
                        a.setDeltaMovement(v.x*1.06,v.y,v.z*1.06);
                        a.hurtMarked = true;
                    }
                    if (friendly) a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,40,1,false,false),owner);
                }
                case FOG -> {
                    if (a instanceof Mob m && m.getTarget()==owner) m.setTarget(null);
                }
                case SHOCK -> {
                    if (!friendly && treated.add(a.getUUID())) FormPhysics.hurt(owner,a,"form/puddle_shock",3,false);
                }
                case HEAL -> {
                    if (friendly && treated.add(a.getUUID())) a.heal(4);
                }
                case FIRE -> {
                    if (friendly) a.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,60,0,false,false),owner);
                }
                case STRENGTH -> {
                    if (friendly) a.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,60,0,false,false),owner);
                }
                default -> {}
            }
        }
    }

    private static boolean heat(BlockState block) {
        return block.is(Blocks.FIRE) || block.is(Blocks.SOUL_FIRE) || block.is(Blocks.MAGMA_BLOCK)
                || block.getFluidState().is(FluidTags.LAVA)
                || block.getBlock() instanceof net.minecraft.world.level.block.CampfireBlock
                && block.getValue(net.minecraft.world.level.block.CampfireBlock.LIT);
    }

    private static boolean ice(BlockState block) {
        return block.is(Blocks.ICE) || block.is(Blocks.PACKED_ICE) || block.is(Blocks.BLUE_ICE)
                || block.is(Blocks.FROSTED_ICE) || block.is(Blocks.POWDER_SNOW);
    }
}
