package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.elements.AuraLedger;
import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementCombat;
import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import com.whitecloud233.modid.omniparticles.elements.Reaction;
import com.whitecloud233.modid.omniparticles.elements.SurfaceAlchemy;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Per action, shared by delayed copies of the same swing. Automatic shots have no beat. */
final class ElementBeat {
    private final ServerPlayer player;
    private final AwakeningElements elements;
    private final CastClock.Action action;
    private final AwakeningElements.Coat equipped;
    private final Map<UUID, List<AuraLedger.Trigger>> results = new HashMap<>();
    private final Set<UUID> displaced = new HashSet<>();
    private boolean terrain;

    ElementBeat(ServerPlayer player, AwakeningElements elements, CastClock.Action action) {
        this.player = player;
        this.elements = elements;
        this.action = action;
        equipped = new AwakeningElements.Coat(ElementLoadout.equipped(player).orElse(null), ElementLoadout.strength(player));
    }

    void confirmed(LivingEntity actor, Vec3 point, boolean heavy, boolean direct) {
        var id = actor.getUUID();
        if (results.putIfAbsent(id, List.of()) != null) return;
        var coat = elements.select(action, equipped, ElementCombat.reading(actor).slots());
        results.put(id, ElementCombat.contact(player, actor, point, coat.element(), coat.strength(), direct,
                heavy || action == CastClock.Action.FINISH, this::reserveMovement));
        ground(point, coat.element());
    }

    private boolean reserveMovement(LivingEntity actor) {
        return CastTargets.movable(actor) && displaced.add(actor.getUUID());
    }

    boolean moved(LivingEntity actor) { return displaced.contains(actor.getUUID()); }
    boolean triggered(LivingEntity actor, Reaction reaction) {
        return results.getOrDefault(actor.getUUID(), List.of()).stream().anyMatch(r -> r.reaction() == reaction);
    }

    void ground(Vec3 point) {
        ground(point, elements.select(action, equipped, List.of()).element());
    }

    private void ground(Vec3 point, Element element) {
        if (terrain || point == null || element == null) return;
        terrain = true;
        SurfaceAlchemy.interact(player, "strike", point, element);
    }
}
