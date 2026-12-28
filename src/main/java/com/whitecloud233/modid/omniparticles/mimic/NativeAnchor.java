package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Entity locks are session state, not an edited world block, a mount, or a persisted player flag. */
final class NativeAnchor {
    private static final EntityDimensions COVER = EntityDimensions.fixed(.98F, .98F);
    private static final UUID SUSPENDED = UUID.fromString("30295d27-4867-4b2f-a350-ca5367d4d031");
    private static final Set<String> SURFACES = Set.of("shulker", "painting", "frame", "glow_frame", "bat");
    private static final Map<ServerPlayer, Lock> LOCKS = new WeakHashMap<>();

    record Lock(ServerLevel level, String species, Vec3 point, BlockPos support, Block block, Direction face) {
        boolean burrow() { return species.equals("silverfish"); }
        boolean suspended() { return !burrow() && face != null; }
    }

    private NativeAnchor() {}

    static boolean locked(ServerPlayer p) { return LOCKS.containsKey(p); }

    static boolean closedShulker(ServerPlayer p) {
        Lock lock = LOCKS.get(p);
        return lock != null && lock.species.equals("shulker") && !NativePoses.showing(p, "attack");
    }

    static EntityDimensions dimensions(ServerPlayer player, CompoundTag tag) {
        if ("silverfish".equals(MimicAppearance.species(tag))) {
            Lock lock = player == null ? null : LOCKS.get(player);
            if (lock != null && lock.burrow() || player == null && tag.getCompound("Native").contains("Burrow"))
                return COVER;
        }
        return MimicAppearance.dimensions(tag);
    }

    static void decorate(ServerPlayer player, String species, CompoundTag visual) {
        Lock lock = LOCKS.get(player);
        if (lock == null || !lock.species.equals(species)) return;
        visual.putBoolean("Locked", true);
        if (lock.burrow()) visual.putString("Burrow", BuiltInRegistries.BLOCK.getKey(lock.block).toString());
        else if (lock.face != null) visual.putString("Face", lock.face.getName());
    }

    static boolean posture(ServerPlayer p, String species) {
        if (locked(p)) {
            release(p);
            return true;
        }
        if (species.equals("silverfish")) {
            MimicSampling.notify(p, "mimic.omniparticles.native.burrow.aim");
            return true;
        }
        boolean stand = species.equals("armor_stand");
        if (!stand && !SURFACES.contains(species)) return false;
        if (!attach(p, stand ? standing(p) : surface(p, species)))
            MimicSampling.notify(p, stand ? "mimic.omniparticles.grid.ground" : "mimic.omniparticles.native.surface");
        return true;
    }

    static boolean cycleStand(ServerPlayer p) {
        if (!locked(p) && !attach(p, standing(p))) return false;
        int pose = NativePoses.nextStand(p);
        p.playSound(SoundEvents.ARMOR_STAND_HIT, .65F, 1.15F);
        MimicSampling.notify(p, "mimic.omniparticles.native.stand", pose + 1);
        return true;
    }

    private static Lock standing(ServerPlayer p) {
        if (!p.onGround()) return null;
        BlockPos under = BlockPos.containing(p.position().add(0, -.02, 0));
        var level = p.serverLevel();
        if (!loaded(level, under)) return null;
        return new Lock(level, "armor_stand", p.position(), under, level.getBlockState(under).getBlock(), null);
    }

    private static BlockHitResult hit(ServerPlayer p, int reach) {
        var hit = MimicSampling.aimedBlock(p);
        if (hit == null || hit.isInside() || p.getEyePosition().distanceToSqr(hit.getLocation()) > reach * reach
                || MimicSampling.target(p, reach, true, Entity::isPickable) != null) return null;
        return hit;
    }

    private static Lock surface(ServerPlayer p, String species) {
        var hit = hit(p, 3);
        if (hit == null) return null;
        Direction face = hit.getDirection();
        if (face == Direction.UP || (species.equals("bat") && face != Direction.DOWN)
                || (face == Direction.DOWN && !species.equals("bat") && !species.equals("shulker"))) return null;
        var level = p.serverLevel();
        BlockPos pos = hit.getBlockPos();
        if (!loaded(level, pos)) return null;
        var state = level.getBlockState(pos);
        if (!state.isFaceSturdy(level, pos, face)) return null;
        // Leave room for the mobile box even on logout or an interrupted release.
        double half = (face == Direction.DOWN ? p.getBbHeight() : p.getBbWidth()) * .5;
        Vec3 at = Vec3.atCenterOf(pos).add(0, -p.getBbHeight() * .5, 0)
            .add(Vec3.atLowerCornerOf(face.getNormal()).scale(.512 + half));
        return new Lock(level, species, at, pos, state.getBlock(), face);
    }

    static Lock burrowTarget(ServerPlayer p) {
        var hit = hit(p, 4);
        if (hit == null) return null;
        var level = p.serverLevel();
        BlockPos source = hit.getBlockPos();
        if (!loaded(level, source)) return null;
        Block block = level.getBlockState(source).getBlock();
        if (block != Blocks.COBBLESTONE && block != Blocks.STONE_BRICKS && block != Blocks.MOSSY_STONE_BRICKS
                && block != Blocks.CRACKED_STONE_BRICKS && block != Blocks.CHISELED_STONE_BRICKS && block != Blocks.SMOOTH_STONE)
            return null;
        Direction face = hit.getDirection();
        Vec3 at = Vec3.atBottomCenterOf(source.relative(face));
        Lock candidate = new Lock(level, "silverfish", at, source, block, face);
        return valid(p, candidate) ? candidate : null;
    }

    private static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos) && level.hasChunkAt(pos);
    }

    private static boolean valid(ServerPlayer p, Lock lock) {
        ServerLevel level = p.serverLevel();
        if (lock == null || level != lock.level || p.isRemoved() || !p.isAlive() || p.isSpectator() || p.isChangingDimension()
                || p.isPassenger() || p.isVehicle() || p.isSleeping() || !loaded(level, lock.support)) return false;
        var tag = MimicMemory.active(p);
        if (!lock.species.equals(MimicAppearance.species(tag))) return false;
        var state = level.getBlockState(lock.support);
        if (!state.is(lock.block) || state.isAir()) return false;
        if (lock.suspended() && !state.isFaceSturdy(level, lock.support, lock.face)) return false;
        if (lock.burrow()) {
            var cell = BlockPos.containing(lock.point);
            var below = cell.below();
            if (!loaded(level, cell) || !loaded(level, below) || !level.isEmptyBlock(cell)) return false;
            var floor = level.getBlockState(below);
            if (!floor.isFaceSturdy(level, below, Direction.UP) || !floor.getFluidState().isEmpty()
                    || floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CACTUS) || floor.is(Blocks.POWDER_SNOW)
                    || floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE)) return false;
        }
        var size = lock.burrow() ? COVER : MimicAppearance.dimensions(tag);
        var box = size.makeBoundingBox(lock.point).deflate(1e-6);
        if (box.minY < level.getMinBuildHeight() || box.maxY > level.getMaxBuildHeight()
                || !level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                || !level.getWorldBorder().isWithinBounds(box) || !level.noCollision(p, box)) return false;
        return lock.face != null || !level.noCollision(p, box.move(0, -.04, 0));
    }

    static boolean attach(ServerPlayer p, Lock lock) {
        if (locked(p) || !valid(p, lock)) return false;
        LOCKS.put(p, lock);
        if (lock.suspended()) {
            var gravity = p.getAttribute(ForgeMod.ENTITY_GRAVITY.get());
            if (gravity != null && gravity.getModifier(SUSPENDED) == null)
                gravity.addTransientModifier(new AttributeModifier(SUSPENDED, "Mimic suspension", -1,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        pin(p, lock.point);
        if (lock.burrow()) {
            p.refreshDimensions();
            var dust = new BlockParticleOption(ParticleTypes.BLOCK, lock.block.defaultBlockState());
            lock.level.sendParticles(dust, lock.point.x, lock.point.y + .4, lock.point.z, 16, .36, .32, .36, .02);
            p.playSound(SoundEvents.SILVERFISH_STEP, 1, .8F);
        }
        NativePoses.publish(p);
        return true;
    }

    private static void pin(ServerPlayer p, Vec3 point) {
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        if (p.position().distanceToSqr(point) > .0001)
            p.connection.teleport(point.x, point.y, point.z, p.getYRot(), p.getXRot());
    }

    static void tick(ServerPlayer p) {
        Lock lock = LOCKS.get(p);
        if (lock == null) return;
        if (p.position().distanceToSqr(lock.point) > 1 || !valid(p, lock)) release(p);
        else pin(p, lock.point);
    }

    static void release(ServerPlayer p) {
        if (!locked(p)) return;
        clear(p);
        NativePoses.publish(p);
    }

    static void clear(ServerPlayer p) {
        Lock lock = LOCKS.remove(p);
        if (lock == null) return;
        if (lock.suspended()) {
            var gravity = p.getAttribute(ForgeMod.ENTITY_GRAVITY.get());
            if (gravity != null) gravity.removeModifier(SUSPENDED);
        }
        if (lock.burrow() && !p.isRemoved()) p.refreshDimensions();
    }
}
