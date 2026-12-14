package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.SurfaceAlchemy;
import net.minecraft.server.level.ServerPlayer;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals.Motif;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.whitecloud233.modid.omniparticles.elements.ElementCombat;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;

/** Pool occupants are tested against the reached cells, not a solid radius
 * through walls. One aggregation per update even when 56 cells are submitted. */
final class PuddleRules extends VariantRule {
    private final Set<BlockPos> cells = new HashSet<>();
    private final Set<UUID> occupants = new HashSet<>();
    private long poolAt = -1, expires;
    private Vec3 mist;
    private final Map<UUID,Long> resin = new HashMap<>();
    private record Segment(Vec3 at, long expires) {}
    private final Deque<Segment> rails = new ArrayDeque<>();
    PuddleRules(ServerPlayer p, Element e) { super(p,e); }

    @Override double apply(String event, Vec3 at, Vec3 dir, LivingEntity a, double value) {
        switch (event) {
            case "pool" -> {
                if (poolAt != now()) { cells.clear(); poolAt = now(); }
                cells.add(BlockPos.containing(at));
                if (a != null) onCell(a);
                else if (once(p,"puddle_field",30)) SurfaceAlchemy.field(p,form,at,21);
            }
            case "tick" -> {
                if (poolAt == now()) occupants();
                else if (now()-poolAt > 11) { occupants.clear(); resin.clear(); }
                if (mist != null && now() < expires && now()%6 == 0 && SurfaceAlchemy.smokeActive(p,mist)) for (var other : foes(mist,4)) blind(other,20);
                if (coat == Element.STORM && now()%6 == 0) {
                    while (!rails.isEmpty() && rails.getFirst().expires <= now()) rails.removeFirst();
                    for (var pt : rails) for (var other : foes(pt.at,1.5)) if (once(other,"rail",15)) arc(other,2,10);
                }
            }
            case "surf_cell" -> {
                if (coat != Element.STORM) break;
                var previous = rails.peekLast();
                if (previous != null && previous.expires > now()) aimedArc(previous.at,at,false);
                if (rails.size() == 96) rails.removeFirst();
                rails.addLast(new Segment(at,after(45)));
            }
            case "confirmed" -> {
                if (coat != Element.AMBER || !enemy(a) || !occupants.contains(a.getUUID()) || ready(a,"resin")) break;
                for (var id : occupants) {
                    var other = actor(id);
                    if (other != a && enemy(other)) hit(other,value*.30);
                }
                burst(Motif.CRYSTAL_CHIME,at);
            }
            case "spray", "surf_end", "collapse" -> {
                if ((event.equals("surf_end") && coat != Element.STEAM && coat != Element.AMBER)
                        || (event.equals("collapse") && coat != Element.WATER)) break;
                if (a == null) spray(at,dir);
            }
        }
        return value;
    }

    private void occupants() {
        occupants.clear();
        for (var a : world.getEntities(null,p.getBoundingBox().inflate(16,3,16))) {
            var foot = a.blockPosition();
            if (!cells.contains(foot) && !cells.contains(foot.below())) continue;
            if (a instanceof LivingEntity actor && (friend(actor) || enemy(actor))) {
                occupants.add(actor.getUUID());
                onCell(actor);
            } else if (coat == Element.WATER && (a instanceof ItemEntity || a instanceof ExperienceOrb))
                move(a,p.position().subtract(a.position()).normalize().scale(.32));
        }
        if (coat == Element.AMBER) {
            resin.keySet().retainAll(occupants);
            var locked = occupants.stream().map(this::actor).filter(this::enemy)
                    .filter(a -> now()-resin.getOrDefault(a.getUUID(),now()) >= ticks(24) && once(a,"resin",45)).toList();
            if (!locked.isEmpty()) for (var id : occupants) {
                var a = actor(id);
                if (!enemy(a)) continue;
                boolean bound = locked.contains(a);
                if (bound) { stun(a,45); ElementCombat.afflict(p,a,a.position()); burst(Motif.CRYSTAL_CHIME,a.position()); }
                hit(a,1.5*locked.size() + (bound ? .5 : 0));
            }
        }
        if (coat == Element.LANTERN && now()%10 == 0) {
            for (var a : foes(p.position(),world.isNight() ? 10 : 8)) {
                if (a instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == p) forget(a);
                if (world.isNight() && !occupants.contains(a.getUUID())) move(a,p.position().subtract(a.position()).normalize().scale(.16));
            }
        }
    }

    private void onCell(LivingEntity a) {
        boolean friendly = friend(a);
        if (!friendly && !enemy(a)) return;
        switch (coat) {
            case STEAM -> {
                if (friendly && once(a,"spring",60)) { a.heal(1); effect(a,MobEffects.FIRE_RESISTANCE,80,0); }
                else if (!friendly && once(a,"scald",30)) hit(a,1);
            }
            case PULSE -> {
                if (a == p || friendly && a.isShiftKeyDown() || !once(a,"pad",24)) break;
                lift(a,friendly ? 1.1 : .78);
                if (friendly) once(a,"cushioned",60); else ElementCombat.afflict(p,a,a.position());
                burst(Motif.ELASTIC_WAVE,a.position());
            }
            case LANTERN -> {
                if (friendly && once(a,"lotus",45)) { a.heal(1); effect(a,MobEffects.MOVEMENT_SPEED,40,0); }
            }
            case WATER -> {
                if (!friendly) {
                    move(a,p.position().subtract(a.position()).normalize().scale(.32));
                    if (once(a,"vortex",12)) ElementCombat.afflict(p,a,a.position());
                }
            }
            case AMBER -> { if (!friendly) resin.putIfAbsent(a.getUUID(),now()); }
            default -> {}
        }
    }

    private void spray(Vec3 at, Vec3 dir) {
        switch (coat) {
            case STEAM -> {
                mist = at; expires = after(120);
                SurfaceAlchemy.smoke(p,form,at,at,ticks(120));
                burst(Motif.GEYSER_PILLAR,at);
                for (var a : foes(at,2.5)) { lift(a,1); ElementCombat.afflict(p,a,a.position()); }
            }
            case STORM, WATER -> {
                var aim = dir.normalize();
                var end = beamEnd(at,aim,6,true);
                if (at.distanceToSqr(end) < 1e-6) break;
                var from = at;
                for (var a : foes(at,6)) {
                    if (!crosses(a,at,end,coat == Element.STORM ? 1 : 2.3)) continue;
                    if (coat == Element.STORM) {
                        hit(a,2); stun(a,10);
                        var point = a.getBoundingBox().inflate(.35).clip(at,end).orElse(a.position());
                        aimedArc(from,point,true); from = point;
                    }
                    else { hit(a,2); slow(a,40,1); move(a,aim.scale(1.35).add(0,.42,0)); }
                }
                dispatchVisual(coat == Element.STORM ? Motif.CHAIN_ARC : Motif.HYDRO_VORTEX,at,end,coat == Element.STORM ? 3 : 6,1,true);
            }
            case PULSE -> { for (var a : foes(at,3.5)) { hit(a,2); lift(a,.75); } burst(Motif.ELASTIC_WAVE,at,3.5); }
            case LANTERN -> {
                for (var a : allies(at,4)) { a.heal(2); a.clearFire(); }
                for (var a : foes(at,4)) { push(a,at,.55,.16); blind(a,30); ElementCombat.afflict(p,a,a.position()); }
                burst(Motif.LOTUS_LANTERN,at,4);
            }
            case AMBER -> { for (var a : foes(at,3.5)) { hit(a,2); slow(a,60,3); stun(a,15); } burst(Motif.CRYSTAL_CHIME,at,3.5); }
        }
    }
}
