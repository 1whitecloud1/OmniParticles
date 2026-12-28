package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Track only admitted, unchanged owner throws. Ending a route never creates or deletes an item. */
@Mod.EventBusSubscriber(modid = "omniparticles")
public final class StudyParcels {
    private static final Map<ServerPlayer, Map<UUID, Parcel>> ROWS = new WeakHashMap<>();
    private static final int LIMIT = 24, LIFETIME = 400, TRAVEL = 44;
    private static final double HALF = .125, SPEED = .48;
    private StudyParcels() {}

    static final class Parcel {
        final UUID id;
        final String name;
        final int amount;
        final ServerLevel level;
        final long birth;
        private final ItemEntity actor;
        private final ItemStack original;
        private final boolean attributed;
        Vec3 pos;
        boolean held, turned, sorted;
        private Route route;

        private Parcel(ServerPlayer owner, ItemEntity actor, ItemStack stack, Vec3 position) {
            this.actor = actor;
            id = actor == null ? UUID.randomUUID() : actor.getUUID();
            level = owner.serverLevel();
            birth = level.getGameTime();
            original = stack.copy();
            attributed = actor != null && actor.getOwner() == owner;
            name = CraftMaterials.name(stack);
            amount = stack.getCount();
            pos = position;
        }

        boolean practice() { return actor == null; }
        private boolean read(ServerPlayer p) {
            long age = level.getGameTime() - birth;
            if (p.serverLevel() != level || age < 0 || age >= LIFETIME) return false;
            if (practice()) return StudyMarkers.practice(p);
            if (!actor.isAlive() || actor.level() != level || level.getEntity(id) != actor
                    || actor.getOwner() != (attributed ? p : null) || !ItemStack.matches(original, actor.getItem())
                    || actor.position().distanceToSqr(pos) > 64 || !level.hasChunkAt(actor.blockPosition())) return false;
            pos = actor.position();
            return true;
        }

        private void velocity(Vec3 delta) {
            if (practice()) { pos = pos.add(delta); return; }
            // Compensate this tick's vanilla gravity rather than changing persistent entity flags.
            if (!actor.isNoGravity() && !actor.isInWater() && !actor.isInLava()) delta = delta.add(0, .04, 0);
            actor.setDeltaMovement(delta);
            actor.hurtMarked = true;
        }

        private boolean advance(ServerPlayer p, Vec3 end) {
            Vec3 delta = end.subtract(pos);
            if (delta.lengthSqr() > SPEED * SPEED) delta = delta.normalize().scale(SPEED);
            if (!clear(p, pos, pos.add(delta))) return false;
            velocity(delta);
            return true;
        }

        boolean send(ServerPlayer p, Vec3 end, StudyDevices.Device sorter, LawStudies.Surface law) {
            if (held || route != null || !read(p) || !clear(p, pos, end) || !advance(p, end)) return false;
            route = new Route(end, sorter, law, level.getGameTime() + TRAVEL);
            return true;
        }

        int deliver(ServerPlayer p) {
            if (practice() || StudyProgress.demo(p) || !read(p) || actor.hasPickUpDelay()
                    || p.position().distanceToSqr(pos) > 256 || !CombatWorld.clear(p, p.getEyePosition(), center(pos))) return 0;
            // Exactly one native pickup. Permissions, partial transfers and remaining stack stay vanilla.
            actor.playerTouch(p);
            return actor.isRemoved() ? amount : Math.max(0, amount - actor.getItem().getCount());
        }
    }

    private static final class Route {
        final Vec3 end;
        final StudyDevices.Device sorter;
        final LawStudies.Surface law;
        final long until;
        long resume;
        boolean parked;
        Route(Vec3 end, StudyDevices.Device sorter, LawStudies.Surface law, long until) {
            this.end = end;
            this.sorter = sorter;
            this.law = law;
            this.until = until;
        }
    }

    static void clear(ServerPlayer p) { ROWS.remove(p); }
    static boolean full(ServerPlayer p) { return ROWS.getOrDefault(p, Map.of()).size() >= LIMIT; }
    private static void insert(ServerPlayer p, Parcel parcel) {
        ROWS.computeIfAbsent(p, ignored -> new LinkedHashMap<>()).putIfAbsent(parcel.id, parcel);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void thrown(ItemTossEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || !StudyProgress.active(p) || full(p)) return;
        ItemEntity actor = event.getEntity();
        if (actor.level() != p.level() || !actor.isAlive() || actor.distanceToSqr(p) > 16
                || actor.getOwner() != null && actor.getOwner() != p || !CraftMaterials.ordinary(actor.getItem())) return;
        // Forge fires before addFreshEntity. read() requires this very instance to have joined.
        insert(p, new Parcel(p, actor, actor.getItem(), actor.position()));
    }

    static Parcel owned(ServerPlayer p, ItemEntity item) {
        var parcel = ROWS.getOrDefault(p, Map.of()).get(item.getUUID());
        return parcel != null && parcel.actor == item && parcel.route == null && parcel.read(p) ? parcel : null;
    }

    static void project(ServerPlayer p, Vec3 at) {
        if (!StudyMarkers.practice(p)) return;
        var held = p.getMainHandItem();
        if (!CraftMaterials.ordinary(held)) { StudyMessages.tell(p, "craft.ordinary"); return; }
        if (full(p)) { StudyMessages.tell(p, "craft.limit"); return; }
        if (p.getEyePosition().distanceToSqr(at) > 256 || !clear(p, at, at)
                || !CombatWorld.clear(p, p.getEyePosition(), center(at))) {
            StudyMessages.tell(p, "craft.blocked"); return;
        }
        insert(p, new Parcel(p, null, held.copyWithCount(1), at));
    }

    private static Vec3 center(Vec3 feet) { return feet.add(0, HALF, 0); }

    /** Sweep a real item-sized box, including the edges of diagonal channels and loaded boundaries. */
    static boolean clear(ServerPlayer p, Vec3 from, Vec3 to) {
        if (!(from.distanceToSqr(to) <= 64)) return false;
        Vec3 a = center(from), b = center(to);
        AABB span = new AABB(a, b).inflate(HALF - .0001);
        var level = p.serverLevel();
        if (span.minY < level.getMinBuildHeight() || span.maxY > level.getMaxBuildHeight()
                || !level.getWorldBorder().isWithinBounds(span)
                || !CombatWorld.loaded(p, new Vec3(span.minX, span.minY, span.minZ), new Vec3(span.maxX, span.maxY, span.maxZ))) return false;
        for (var shape : level.getBlockCollisions(p, span)) {
            for (var box : shape.toAabbs()) {
                AABB obstacle = box.inflate(HALF - .0001);
                if (obstacle.contains(a) || obstacle.contains(b) || obstacle.clip(a, b).isPresent()) return false;
            }
        }
        return true;
    }

    static void tick(ServerPlayer p) {
        var rows = ROWS.get(p);
        if (rows == null) return;
        var screens = StudySorting.current(p);
        for (var parcel : List.copyOf(rows.values())) {
            if (!parcel.read(p)) { rows.remove(parcel.id); continue; }
            if (parcel.held || parcel.sorted || !parcel.practice() && StudyProgress.demo(p)) continue;
            if (parcel.route != null) travel(p, parcel, screens);
            else if (!LawStudies.offer(p, parcel)) StudySorting.offer(p, parcel, screens);
            if (parcel.practice()) {
                Vec3 at = center(parcel.pos);
                p.serverLevel().sendParticles(p, new ItemParticleOption(ParticleTypes.ITEM, parcel.original), false,
                        at.x, at.y, at.z, 2, .035, .035, .035, .005);
                if (parcel.sorted || parcel.turned && parcel.route == null) rows.remove(parcel.id);
            }
        }
        if (rows.isEmpty()) ROWS.remove(p);
    }

    private static void travel(ServerPlayer p, Parcel parcel, List<StudyDevices.Device> screens) {
        Route route = parcel.route;
        long now = p.level().getGameTime();
        double gap = parcel.pos.distanceToSqr(route.end);
        if (now >= route.until || route.sorter != null && !screens.contains(route.sorter)
                || !clear(p, parcel.pos, route.end) || route.parked && gap > .65 * .65) {
            parcel.route = null;
            return;
        }
        if (route.law != null && route.law.delay() && gap <= 1.9 * 1.9) {
            if (route.resume == 0) route.resume = now + 20;
            if (now < route.resume) { parcel.velocity(Vec3.ZERO); return; }
        }
        if (!route.parked && gap > .38 * .38) {
            if (!parcel.advance(p, route.end)) parcel.route = null;
            return;
        }
        parcel.velocity(Vec3.ZERO);
        if (route.sorter != null && route.sorter.kind.equals("workshop") && !parcel.practice()
                && (now < parcel.birth + 12 || parcel.actor.hasPickUpDelay())) {
            route.parked = true;
            return;
        }
        parcel.route = null;
        if (route.sorter != null) StudySorting.arrived(p, parcel, route.sorter);
        else LawStudies.arrived(p, parcel, route.law);
    }
}
