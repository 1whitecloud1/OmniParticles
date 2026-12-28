package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.Map;
import java.util.WeakHashMap;

import static com.whitecloud233.modid.omniparticles.mimic.MimicAppearance.BLOCK;
import static com.whitecloud233.modid.omniparticles.mimic.MimicAppearance.ENTITY;

/** One transition path for sampling, re-selection, and session restoration. */
@Mod.EventBusSubscriber(modid = "omniparticles")
public final class MimicForms {
    private static final Map<ServerPlayer, Vec3> GRID = new WeakHashMap<>();
    private static final java.util.Set<ServerPlayer> ENTERING = java.util.Collections.newSetFromMap(new WeakHashMap<>());
    private MimicForms() {}

    @Mod.EventBusSubscriber(modid = "omniparticles", bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {}
        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent event) {
            event.enqueueWork(() -> {
                MimicSync.install();
                AutoEcology.install();
                com.whitecloud233.modid.omniparticles.forms.Forms.bindMimicLock(MimicForms::locked);
                MorphSessions.registerRule(BLOCK, MimicForms::allow);
                MorphSessions.registerRule(ENTITY, MimicForms::allow);
                MorphSessions.listen(MimicForms::changed);
                OmniIntents.register("mimic_scan", MimicSampling::input);
                OmniIntents.register("mimic_catalog", MimicForms::next);
                OmniIntents.register("mimic_journal", MimicJournal::request);
                OmniIntents.register("mimic_journal_select", MimicJournal::select);
                OmniIntents.register("mimic_cargo",JournalCargo::command);
                OmniIntents.register("mimic_pin",MimicJournal::pinned);
                OmniIntents.registerForm(BLOCK, "posture", MimicForms::lock);
                OmniIntents.registerForm(BLOCK, "primary", MimicStations::use);
                OmniIntents.registerForm(BLOCK, "secondary", MimicStations::secondary);
                OmniIntents.registerForm(ENTITY, "primary", MimicEntityActions::primary);
                OmniIntents.registerForm(ENTITY, "secondary", MimicEntityActions::secondary);
                OmniIntents.registerForm(ENTITY, "posture", MimicEntityActions::posture);
            });
        }
    }

    static boolean locked(ServerPlayer p) { return GRID.containsKey(p) || NativeAnchor.locked(p); }

    public static String species(ServerPlayer p) {
        if (!ENTITY.equals(MorphSessions.current(p).form())) return "";
        var id = net.minecraft.resources.ResourceLocation.tryParse(MimicMemory.active(p).getString("Type"));
        return id != null && "minecraft".equals(id.getNamespace()) ? id.getPath() : "";
    }

    /** Upkeep forms do not also receive the ordinary passive mass refill. */
    public static boolean heavy(ServerPlayer p) {
        return MimicGrowth.drain(MimicHabitat.active(p)) > 0 && Growth.enabled(p);
    }

    public static boolean reflectsArrow(ServerPlayer p) {
        var species=MimicHabitat.active(p);
        return species!=null && (species.has("reflect_arrow") || species.has("shell_guard")
            && (NativeAnchor.closedShulker(p) || "shell".equals(MimicAppearance.posture(MimicMemory.active(p)))));
    }

    static boolean mimic(String form) { return BLOCK.equals(form) || ENTITY.equals(form); }

    static boolean enter(ServerPlayer player, CompoundTag tag) {
        if ("snow_golem".equals(MimicAppearance.species(tag)) && tag.getBoolean("Pumpkin")
                && MimicMemory.traits(player).getBoolean("PumpkinSheared")) {
            tag = tag.copy();
            tag.putBoolean("Pumpkin", false);
        }
        if (!MimicAppearance.usable(tag)) return false;
        CompoundTag previous = MimicMemory.active(player);
        var before = MorphSessions.current(player);
        MimicMemory.select(player, tag);
        String version = Integer.toHexString(tag.hashCode());
        boolean accepted;
        ENTERING.add(player);
        try { accepted = MorphSessions.transition(player, MimicAppearance.form(tag), 1F, version); }
        catch (RuntimeException failure) {
            if (MorphSessions.current(player) == before) MimicMemory.select(player, previous);
            throw failure;
        } finally { ENTERING.remove(player); }
        if (!accepted) {
            MimicMemory.select(player, previous);
            return false;
        }
        GRID.remove(player);
        MimicJournal.used(player,tag);
        if (!MimicAppearance.species(tag).equals(MimicAppearance.species(previous)) && ENTITY.equals(MimicAppearance.form(tag)))
            MimicEntityActions.clear(player);
        // Resume does not pass through enter. Never replay a lit fuse on login or dimension transfer.
        if ("tnt".equals(MimicAppearance.species(tag)) && (!ENTITY.equals(before.form())
                || !"tnt".equals(MimicAppearance.species(previous)))) NativeCharge.enteredTnt(player);
        if (!tag.equals(previous) && tag.hashCode() == previous.hashCode()) {
            // Same form/pose revision can still have a new payload.
            player.refreshDimensions();
            MimicSync.publish(player, tag);
        }
        return true;
    }

    static boolean manualEnter(ServerPlayer player, CompoundTag tag) {
        if (!MimicGrowth.change(player, tag, false)) return false;
        AutoEcology.manual(player);
        return true;
    }

    private static boolean allow(ServerPlayer player, MorphState before, MorphState candidate) {
        CompoundTag tag = MimicMemory.active(player);
        if (!candidate.form().equals(MimicAppearance.form(tag)) || !MimicAppearance.usable(tag)) return false;
        if (!ENTERING.contains(player) && before.nativeBody() && !MimicUpkeep.restore(player, tag)) return false;
        return (!player.isPassenger() || AutoEcology.boatDiveInProgress(player)) && !player.isVehicle() && candidate.scale() == 1F
            && fits(player, tag, player.position());
    }

    static boolean fits(ServerPlayer player, CompoundTag tag, Vec3 target) {
        AABB box = MimicAppearance.dimensions(tag).makeBoundingBox(target).deflate(1e-6);
        return player.level().hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))
            && player.level().getWorldBorder().isWithinBounds(box) && player.level().noCollision(player, box);
    }

    private static void next(ServerPlayer player, String arg, OmniIntents.Phase phase) {
        if (phase != OmniIntents.Phase.PRESS && phase != OmniIntents.Phase.TAP) return;
        ListTag list = MimicMemory.catalog(player);
        if (list.isEmpty()) { MimicSampling.notify(player, "mimic.omniparticles.form.learn"); return; }
        int current = -1;
        if (ENTITY.equals(MorphSessions.current(player).form())) {
            String id = MimicAppearance.key(MimicMemory.active(player));
            for (int i = 0; i < list.size(); i++)
                if (id.equals(MimicAppearance.key(list.getCompound(i)))) { current = i; break; }
        }
        boolean paid = Growth.enabled(player);
        for (int i = 1; i <= list.size(); i++) {
            CompoundTag tag = list.getCompound((current + i) % list.size());
            if (!ENTITY.equals(MimicAppearance.form(tag)) || !MimicAppearance.usable(tag)) continue;
            if (paid) {
                if (!fits(player, tag, player.position()) || !Growth.canMimic(player, MimicGrowth.target(tag), MimicGrowth.kind(tag))) continue;
                manualEnter(player, tag);
                return; // Never purchase another entry on a refused order.
            }
            if (manualEnter(player, tag)) {
                MimicSampling.notify(player, "mimic.omniparticles.form.changed", MimicAppearance.label(tag));
                return;
            }
        }
        MimicSampling.notify(player, "mimic.omniparticles.form.unavailable");
    }

    private static void lock(ServerPlayer player, String ignored, OmniIntents.Phase phase) {
        if (phase != OmniIntents.Phase.PRESS && phase != OmniIntents.Phase.TAP) return;
        if (GRID.remove(player) != null) {
            StationVisitors.revoke(player);
            MimicCircuits.release(player);
            MimicSampling.notify(player, "mimic.omniparticles.grid.release");
            return;
        }
        BlockPos cell = player.blockPosition();
        Vec3 target = Vec3.atBottomCenterOf(cell);
        if (!player.onGround() || Math.abs(target.y - player.getY()) > .07
            || !player.level().getBlockState(cell.below()).isFaceSturdy(player.level(), cell.below(), net.minecraft.core.Direction.UP)
            || !fits(player, MimicMemory.active(player), target)) {
            MimicSampling.notify(player, "mimic.omniparticles.grid.ground");
            return;
        }
        player.connection.teleport(target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        GRID.put(player, target);
        MimicSampling.notify(player, StationVisitors.supported(MimicBlockEffects.current(player))
                ? "mimic.omniparticles.grid.share" : "mimic.omniparticles.grid.lock");
    }

    private static void changed(MorphSessions.Change change) {
        ServerPlayer player = change.player();
        GRID.remove(player);
        MimicSampling.cancel(player);
        boolean before = mimic(change.before().form()), after = mimic(change.after().form());
        if (!before && !after) return;
        boolean wasEntity = ENTITY.equals(change.before().form()), isEntity = ENTITY.equals(change.after().form());
        var record = com.whitecloud233.modid.omniparticles.persistence.MorphRecord.read(player);
        boolean persistedEntity = ENTITY.equals(record.form());
        if (wasEntity || isEntity) {
            boolean replay = isEntity && !ENTERING.contains(player) && !wasEntity;
            MimicHabitat.body(player, isEntity ? MimicHabitat.active(player) : null, replay, persistedEntity);
        }
        if (wasEntity && !isEntity) MimicEntityActions.clear(player);
        if (BLOCK.equals(change.before().form())) MimicBlockEffects.clear(player);
        if (before) MimicStations.release(player);
        CompoundTag tag = after ? MimicMemory.active(player) : new CompoundTag();
        if (after) {
            for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48),
                    m -> m.getTarget() == player || m.getBrain().isMemoryValue(MemoryModuleType.ATTACK_TARGET, player)))
                forgetMaskedTarget(mob, player);
        }
        if (!player.hasDisconnected()) MimicSync.publish(player, tag);
    }

    private static boolean disguised(ServerPlayer player, Mob mob) {
        String form = MorphSessions.current(player).form();
        if (BLOCK.equals(form)) return true;
        if (!ENTITY.equals(form)) return false;
        return MimicHabitat.disguised(player, mob);
    }

    private static void forgetMaskedTarget(Mob mob, ServerPlayer player) {
        if (!disguised(player, mob)) return;
        var brain = mob.getBrain();
        if (brain.isMemoryValue(MemoryModuleType.ATTACK_TARGET, player))
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        if (mob.getTarget() == player) mob.setTarget(null);
        mob.getNavigation().stop();
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void targeting(LivingChangeTargetEvent event) {
        // Cancel acquisition rather than passing a null value to a behavior's memory accessor.
        if (event.getNewTarget() instanceof ServerPlayer player && event.getEntity() instanceof Mob mob
                && disguised(player, mob)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void forcedTarget(net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent event) {
        // Some native retaliation behaviors write ATTACK_TARGET directly, bypassing the Forge event.
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide) return;
        if (mob.getTarget() instanceof ServerPlayer player) forgetMaskedTarget(mob, player);
        else if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                && mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) instanceof ServerPlayer player)
            forgetMaskedTarget(mob, player);
    }

    @SubscribeEvent
    public static void sized(EntityEvent.Size event) {
        if (!(event.getEntity() instanceof Player player)) return;
        CompoundTag tag;
        if (player instanceof ServerPlayer server) {
            if (!mimic(MorphSessions.current(server).form())) return;
            tag = MimicMemory.active(server);
        } else {
            if (player.level() == null || !player.level().isClientSide) return;
            tag = MimicSync.local(player);
        }
        if (tag == null || tag.isEmpty()) return;
        var size = NativeAnchor.dimensions(player instanceof ServerPlayer server ? server : null, tag);
        event.setNewSize(size, false);
        event.setNewEyeHeight(Math.min(tag.getFloat("Eye"), size.height * .94F));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        MimicSampling.tick(player);
        MimicUpkeep.tick(player);
        MimicVisitorActions.tick(player);
        MimicVisitorArmor.tick(player);
        MimicEntityActions.tick(player);
        MimicBlockEffects.tick(player);
        Vec3 target = GRID.get(player);
        if (target == null) return;
        if (!player.isAlive() || player.isPassenger() || player.position().distanceToSqr(target) > 1.0
                || !fits(player, MimicMemory.active(player), target)
                || !player.level().getBlockState(BlockPos.containing(target).below())
                    .isFaceSturdy(player.level(), BlockPos.containing(target).below(), net.minecraft.core.Direction.UP)) {
            GRID.remove(player);
            StationVisitors.revoke(player);
            MimicCircuits.release(player);
            return;
        }
        if (player.position().distanceToSqr(target) > .0001) {
            player.setDeltaMovement(Vec3.ZERO);
            player.connection.teleport(target.x, target.y, target.z, player.getYRot(), player.getXRot());
        }
    }

    @SubscribeEvent
    public static void clonePlayer(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer oldPlayer && event.getEntity() instanceof ServerPlayer player)
            MimicMemory.clone(oldPlayer, player, event.isWasDeath());
    }

    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target
                && mimic(MorphSessions.current(target).form())) MimicSync.to(viewer, target);
    }

    @SubscribeEvent
    public static void untrack(PlayerEvent.StopTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target
                && !viewer.hasDisconnected()) MimicSync.hide(viewer, target);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cleanup(player);
            MimicStations.logout(player);
        }
    }

    @SubscribeEvent
    public static void attacked(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        MimicHabitat.damage(event);
        var victim = event.getEntity();
        var direct = event.getSource().getDirectEntity();
        var actor = event.getSource().getEntity();
        if (actor instanceof ServerPlayer owner && direct != null && direct.getTags().contains(MimicProjectiles.SHOT_TAG)
            && !MimicEntityCombat.allowed(owner, victim)) event.setCanceled(true);
        if (actor != null && actor.getTags().contains("omniparticles.mimic_vex")) {
            var data=actor.getPersistentData();
            if (data.hasUUID("omniparticles:mimic_owner") && actor.level() instanceof net.minecraft.server.level.ServerLevel level) {
                var owner = level.getServer().getPlayerList().getPlayer(data.getUUID("omniparticles:mimic_owner"));
                if (owner == null || !MimicEntityCombat.allowed(owner, victim)) event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void hurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        NativeCharge.hurt(event);
        if (event.isCanceled()) return;
        if (event.getEntity() instanceof ServerPlayer p && NativeAnchor.closedShulker(p)
                && !"shell".equals(MimicAppearance.posture(MimicMemory.active(p)))) event.setAmount(event.getAmount() * .1F);
        MimicHabitat.hurt(event);
        MimicBlockEffects.hurt(event);
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void visitorArmorHurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        MimicVisitorArmor.hurt(event);
    }

    @SubscribeEvent
    public static void interact(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer visitor) || !(event.getTarget() instanceof ServerPlayer owner)) return;
        var species = MimicHabitat.active(owner);
        if (species != null && owner.serverLevel() == visitor.serverLevel() && visitor.hasLineOfSight(owner)
                && com.whitecloud233.modid.omniparticles.settings.PlayerRelations.friendly(owner, visitor)
                && MimicEntityUtility.visit(owner, visitor, event.getHand(), MimicMemory.active(owner), species)) {
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) cleanup(player);
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void bossHit(net.minecraftforge.event.entity.living.LivingDamageEvent event) {
        if (event.getAmount() > 0 && event.getEntity() instanceof ServerPlayer p)
            MimicUpkeep.hit(p, event.getSource().getEntity());
    }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) MimicUpkeep.clear(p);
    }

    private static void cleanup(ServerPlayer player) {
        MimicUpkeep.clear(player);
        MimicVisitorActions.clear(player);
        MimicVisitorArmor.clear(player);
        GRID.remove(player);
        MimicSampling.cancel(player);
        MimicStations.release(player);
        MimicJournal.invalidate(player);
        if (ENTITY.equals(MorphSessions.current(player).form())) MimicEntityActions.clear(player);
        MimicBlockEffects.clear(player);
    }
}
