package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Wandering trader's six-second pair. Owns real vanilla llamas and only their temporary lifecycle. */
@Mod.EventBusSubscriber(modid = "omniparticles")
public final class MimicLlamaDecoys {
    static final String TAG = "omniparticles.mimic_llama";
    private static final String OWNER = "omniparticles:mimic_llama_owner";
    private static final String TRADER = "wandering_trader";
    private static final int LIFETIME = 120, POSE_TICKS = 80;
    private static final Map<ServerPlayer, Lease> ACTIVE = new WeakHashMap<>();
    private record Lease(ServerLevel world, List<UUID> llamas, long expires, long poseEnds) {}

    private MimicLlamaDecoys() {}

    static boolean cast(ServerPlayer owner, CompoundTag shape) {
        if (!TRADER.equals(MimicAppearance.species(shape)) || ACTIVE.containsKey(owner)) return false;
        ServerLevel world = owner.serverLevel();
        long now = world.getGameTime();
        List<UUID> spawned = new ArrayList<>(2);
        for (double side : new double[]{-1.4, 1.4}) {
            Llama llama = EntityType.LLAMA.create(world);
            if (llama == null) continue;
            Vec3 point = owner.position().add(side,.1,0);
            llama.moveTo(point.x,point.y,point.z,owner.getYRot(),0);
            var bounds = llama.getBoundingBox();
            if (!world.hasChunksAt(BlockPos.containing(bounds.minX,bounds.minY,bounds.minZ),
                    BlockPos.containing(bounds.maxX,bounds.maxY,bounds.maxZ))
                    || !world.getWorldBorder().isWithinBounds(bounds)
                    || !world.mayInteract(owner,llama.blockPosition()) || !world.noCollision(llama,bounds)) continue;
            llama.addTag(TAG);
            llama.getPersistentData().putUUID(OWNER,owner.getUUID());
            llama.setOwnerUUID(owner.getUUID());
            if (world.addFreshEntity(llama)) {
                spawned.add(llama.getUUID());
                world.sendParticles(ParticleTypes.POOF,point.x,point.y+.3,point.z,10,.24,.16,.24,.03);
            }
        }
        if (spawned.isEmpty()) return false;
        boolean pose = MimicMobility.stance(owner,shape,"split");
        ACTIVE.put(owner, new Lease(world,List.copyOf(spawned),now+LIFETIME,pose?now+POSE_TICKS:-1));
        return true;
    }

    static void tick(ServerPlayer owner) {
        Lease lease = ACTIVE.get(owner);
        if (lease == null) return;
        long now = lease.world.getGameTime();
        var shape = MimicMemory.active(owner);
        if (lease.world != owner.serverLevel() || !owner.isAlive() || !activeTrader(owner,shape) || now >= lease.expires) {
            clear(owner);
            return;
        }
        if (lease.poseEnds >= 0 && now >= lease.poseEnds) {
            if ("split".equals(MimicAppearance.posture(shape))) MimicMobility.stance(owner,shape,"");
            ACTIVE.put(owner,new Lease(lease.world,lease.llamas,lease.expires,-1));
        }
    }

    static void clear(ServerPlayer owner) {
        Lease lease = ACTIVE.remove(owner);
        if (lease == null) return;
        for (UUID id : lease.llamas) {
            var actor = lease.world.getEntity(id);
            if (temporary(actor) && owner.getUUID().equals(actor.getPersistentData().getUUID(OWNER))) actor.discard();
        }
        CompoundTag shape = MimicMemory.active(owner);
        if (!TRADER.equals(MimicAppearance.species(shape)) || !"split".equals(MimicAppearance.posture(shape))) return;
        if (activeTrader(owner,shape) && owner.isAlive() && !owner.hasDisconnected()
                && MimicMobility.stance(owner,shape,"")) return;
        // Owner exits, or dimension/connection is changing. Never resume a cast pose in the next session.
        var clean = shape.copy();
        clean.remove("Pose");
        MimicMemory.select(owner,clean);
    }

    private static boolean activeTrader(ServerPlayer owner,CompoundTag shape) {
        return MimicAppearance.ENTITY.equals(MorphSessions.current(owner).form())
            && TRADER.equals(MimicAppearance.species(shape));
    }

    private static boolean temporary(Entity actor) {
        return actor instanceof Llama && actor.getTags().contains(TAG) && actor.getPersistentData().hasUUID(OWNER);
    }

    @SubscribeEvent
    public static void loaded(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.loadedFromDisk() && temporary(event.getEntity())) {
            event.setCanceled(true);
            event.getEntity().discard();
        }
    }

    @SubscribeEvent
    public static void interaction(PlayerInteractEvent.EntityInteract event) {
        if (!event.getLevel().isClientSide() && temporary(event.getTarget())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void drops(LivingDropsEvent event) {
        if (temporary(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void experience(LivingExperienceDropEvent event) {
        if (temporary(event.getEntity())) event.setDroppedExperience(0);
    }
}
