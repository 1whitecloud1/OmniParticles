package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.item.ItemTossEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** The item is private escrow; only the destination and deadline belong to the live cast. */
final class MimicOminousDrop {
    private static final String RECEIPT = "OminousDrop";
    private record Cast(ServerLevel world, Vec3 point, long due) {}
    private static final Map<ServerPlayer, Cast> PENDING = new WeakHashMap<>();

    private MimicOminousDrop() {}

    static boolean start(ServerPlayer p) {
        var held = p.getMainHandItem();
        var data = MimicMemory.traits(p);
        if (held.isEmpty() || data.contains(RECEIPT) || PENDING.containsKey(p)) return false;
        var level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(8));
        if (!CombatWorld.loaded(p, eye, end)) return false;
        var block = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        Entity actor = MimicSampling.target(p, 8, true, Entity::isPickable);
        Vec3 at = p.position();
        if (actor != null) at = actor.getBoundingBox().clip(eye, end).orElse(actor.position());
        else if (block.getType() == HitResult.Type.BLOCK)
            at = block.getLocation().add(Vec3.atLowerCornerOf(block.getDirection().getNormal()).multiply(.15, 0, .15));
        Vec3 point = at.add(0, .6, 0);
        if (!clearance(p, point) || !held.onDroppedByPlayer(p) || held != p.getMainHandItem() || held.isEmpty()) return false;
        data.put(RECEIPT, held.split(1).save(new CompoundTag()));
        PENDING.put(p, new Cast(level, point, level.getGameTime() + 12));
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, point.x, point.y, point.z, 18, .18, .24, .18, .05);
        return true;
    }

    private static boolean clearance(ServerPlayer p, Vec3 point) {
        var level = p.serverLevel();
        var box = EntityType.ITEM.getDimensions().makeBoundingBox(point);
        return level.isInWorldBounds(BlockPos.containing(point)) && level.getWorldBorder().isWithinBounds(box)
                && level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                && level.noCollision(box);
    }

    static void tick(ServerPlayer p) {
        var cast = PENDING.get(p);
        if (cast == null) {
            // A quit, death or restart can leave a receipt but never a live cast.
            if (p.tickCount % 20 == 0) refund(p);
            return;
        }
        if (p.serverLevel() != cast.world || p.isChangingDimension() || !p.isAlive() || p.isSpectator()
                || !"ominous_item_spawner".equals(MimicAppearance.species(MimicMemory.active(p)))) {
            cancel(p);
            return;
        }
        if (cast.world.getGameTime() < cast.due) return;
        PENDING.remove(p);
        var data = MimicMemory.traits(p);
        var stack = ItemStack.of(data.getCompound(RECEIPT));
        var point = cast.point;
        if (!stack.isEmpty() && clearance(p, point)) {
            var drop = new ItemEntity(cast.world, point.x, point.y, point.z, stack, 0, -.02, 0);
            drop.setThrower(p.getUUID());
            drop.setDefaultPickUpDelay();
            if (!MinecraftForge.EVENT_BUS.post(new ItemTossEvent(drop, p)) && cast.world.addFreshEntity(drop)) {
                data.remove(RECEIPT);
                return;
            }
        }
        refund(p);
        MimicSampling.notify(p, "mimic.omniparticles.drop.returned");
    }

    static void cancel(ServerPlayer p) {
        if (PENDING.remove(p) != null) refund(p);
    }

    private static void refund(ServerPlayer p) {
        if (!p.isAlive() || p.hasDisconnected()) return;
        var data = MimicMemory.traits(p);
        if (!data.contains(RECEIPT)) return;
        var stack = ItemStack.of(data.getCompound(RECEIPT));
        if (stack.isEmpty() || MimicItems.give(p, stack)) data.remove(RECEIPT);
    }
}
