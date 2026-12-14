package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.settings.PlayerRelations;
import com.whitecloud233.modid.omniparticles.settings.AutoPreferences;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Boat ownership is tied to a server session, not an inventory or durable entity. */
final class FormBoats {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Omniparticles.MODID);

    static final DeferredHolder<EntityType<?>, EntityType<ParticleBoat>> TYPE = TYPES.register("morph_boat",
            () -> EntityType.Builder.<ParticleBoat>of(ParticleBoat::new, MobCategory.MISC)
                    .sized(1.375f, .5625f).clientTrackingRange(10).updateInterval(3).noSave().noSummon()
                    .build(Omniparticles.MODID + ":morph_boat"));

    private static final Map<ServerPlayer, ParticleBoat> BOATS = new HashMap<>();
    private static final String BOARD = "omniparticles:allow_boarding";
    private static final Map<ServerPlayer, Long> DRY = new HashMap<>();
    private static final Map<ServerPlayer, Exit> WAITING = new HashMap<>();
    private static final Set<ParticleBoat> CLOSING = new HashSet<>();
    private record Exit(String form, boolean dive) {}
    private static Predicate<ServerPlayer> boarding = player -> false;

    private static boolean acceptsRiders(ServerPlayer player) {
        var data=player.getPersistentData();
        Boolean explicit=data.contains(BOARD) ? data.getBoolean(BOARD) : null;
        return com.whitecloud233.modid.omniparticles.settings.BoardingPolicy.allows(explicit,boarding.test(player),
                AutoPreferences.enabled(player,"work"),AutoPreferences.enabled(player,"board"));
    }

    static void toggleBoarding(ServerPlayer player) {
        boolean enabled = !acceptsRiders(player);
        player.getPersistentData().putBoolean(BOARD, enabled);
        Forms.notice(player, enabled ? "boarding_on" : "boarding_off");
    }

    static void clearDry(ServerPlayer p){DRY.remove(p);}

    static boolean dry(ServerPlayer player, long now) {
        ParticleBoat hull = BOATS.get(player);
        if (hull == null || !hull.isAlive() || player.getVehicle() != hull
                || !hull.onGround() || hull.isInWater() || !mayLeave(player) || WAITING.containsKey(player)) {
            DRY.remove(player);
            return false;
        }
        long since = DRY.computeIfAbsent(player, p -> now);
        if (now - since < 4) return false;
        return Forms.select(player, BaseForm.HUMAN.id());
    }

    private FormBoats() {}

    static void register(IEventBus bus) { TYPES.register(bus); }
    static void bindBoarding(Predicate<ServerPlayer> value) { boarding = value; }
    static ParticleBoat boat(ServerPlayer player) { return BOATS.get(player); }

    static boolean mayBoard(ServerPlayer actor, ParticleBoat boat) {
        Entity driver = boat.getFirstPassenger();
        if (!(driver instanceof ServerPlayer owner)) return false;
        return owner != actor && actor.isAlive() && owner.isAlive() && !actor.isSpectator() && !owner.isSpectator()
                && actor.level()==owner.level() && BOATS.get(owner) == boat && boat.drivenBy(owner)
                && acceptsRiders(owner)
                && !WAITING.containsKey(owner) && PlayerRelations.friendly(owner,actor);
    }

    static boolean atSurface(ServerPlayer player) {
        if (player.isPassenger() || !player.isAlive() || player.getAbilities().flying
                || player.isFallFlying() || player.isSpectator()) return false;
        return Double.isFinite(surface(player));
    }

    private static double surface(ServerPlayer p){
        Vec3 foot=p.position();BlockPos at=BlockPos.containing(foot.add(0,.1,0));
        if(!water(p,at)){var down=BlockPos.containing(foot.add(0,-.45,0));if(down.equals(at)||!water(p,down))return Double.NaN;at=down;}
        while(water(p,at)&&at.getY()<=foot.y+1.5){
            if(!water(p,at.above())){double y=at.getY()+p.level().getFluidState(at).getHeight(p.level(),at);
                return y>=foot.y-.45&&y<=foot.y+1.5?y:Double.NaN;}
            at=at.above();
        }
        return Double.NaN;
    }

    private static boolean water(ServerPlayer player, BlockPos at) {
        return player.level().hasChunkAt(at) && player.level().getFluidState(at).is(FluidTags.WATER);
    }

    static boolean spawn(ServerPlayer player) {
        if (!TYPE.isBound() || !atSurface(player) || BOATS.containsKey(player)) return false;
        double y=surface(player)+.02;if(!Double.isFinite(y))return false;
        Vec3 point = new Vec3(player.getX(), y, player.getZ());
        ParticleBoat carrier = TYPE.get().create(player.serverLevel());
        if (carrier == null) return false;
        carrier.setOwner(player);
        carrier.moveTo(point.x, point.y, point.z, player.getYRot(), 0);
        AABB box = carrier.getBoundingBox();
        if (!FormDimensions.loaded(player.level(), box)
                || !player.level().getWorldBorder().isWithinBounds(box)
                || !player.level().noCollision(player, box.deflate(1e-5))
                || !player.serverLevel().addFreshEntity(carrier)) return false;
        // Claim before mounting so the forms rule can distinguish this seat from a foreign one.
        BOATS.put(player, carrier);
        if (!player.startRiding(carrier, true)) {
            release(player);
            return false;
        }
        return true;
    }

    static boolean mayLeave(ServerPlayer player) {
        ParticleBoat boat = BOATS.get(player);
        return boat == null || !boat.isAlive() || boat.getPassengers().size() <= 1;
    }

    static boolean requestExit(ServerPlayer player, String form, boolean dive) {
        boolean allowed = mayLeave(player);
        if (!allowed) {
            WAITING.put(player, new Exit(form, dive));
            Forms.notice(player, "boat_wait_passenger");
            return false;
        }
        if (dive) {
            var boat = BOATS.get(player);
            if (boat == null || !water(player, BlockPos.containing(boat.position()).below())
                    && !water(player, BlockPos.containing(boat.position()))) {
                Forms.notice(player, "boat_needs_water");
                return false;
            }
        }
        boolean finished=finish(player,new Exit(form,dive));
        if(!finished)Forms.notice(player,"no_room");
        return finished;
    }

    private static boolean finish(ServerPlayer player, Exit exit) {
        boolean changed = exit.form.equals("native") ? MorphSessions.transition(player, "native", 1f, "")
                : FormTransitions.select(player, exit.form);
        if (changed && exit.dive) FormPhysics.motion(player, new Vec3(0, -.36, 0));
        return changed;
    }

    static void interceptDismount(EntityMountEvent event) {
        if (!event.isDismounting() || !(event.getEntityMounting() instanceof ServerPlayer owner)
                || !(event.getEntityBeingMounted() instanceof ParticleBoat hull) || !hull.drivenBy(owner)
                || owner.isChangingDimension() || !owner.isAlive() || CLOSING.contains(hull) || mayLeave(owner)) return;
        WAITING.putIfAbsent(owner, new Exit(BaseForm.HUMAN.id(), false));
        event.setCanceled(true);
    }

    static void tick(ServerPlayer player, long now) {
        ParticleBoat boat = BOATS.get(player);
        Exit queued = WAITING.get(player);
        if (queued != null && mayLeave(player) && finish(player, queued)) {
            WAITING.remove(player);
            return;
        }
        boolean driver = boat != null && boat.isAlive() && player.getVehicle() == boat;
        if (driver) return;
        if (boat != null && !boat.isAlive()) BOATS.remove(player);
        if (Forms.BOAT.equals(MorphSessions.current(player).form())) Forms.select(player, BaseForm.HUMAN.id());
    }

    static void release(ServerPlayer owner) {
        ParticleBoat boat = BOATS.remove(owner);
        DRY.remove(owner);
        WAITING.remove(owner);
        if (boat != null) destroy(boat);
    }

    static void destroy(ParticleBoat boat) {
        if (boat.level().isClientSide()) return;
        CLOSING.add(boat);
        try {
            boat.ejectPassengers();
            boat.discard();
        } finally {
            CLOSING.remove(boat);
        }
    }

    static void stop() {
        for (ServerPlayer player : BOATS.keySet().stream().toList()) release(player);
    }
}
