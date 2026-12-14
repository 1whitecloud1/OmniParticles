package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.SurfaceAlchemy;
import net.minecraft.server.level.ServerPlayer;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals.Motif;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.entity.Mob;

/** Spent contacts are delivered by CombatHit. In particular, an intercepted
 * stinger cannot spend a chain or heal its owner. */
final class SwarmRules extends VariantRule {
    private Vec3 smoke, end;
    private long expires, cocoonUntil;
    private UUID cocoon;
    private int juggles;
    SwarmRules(ServerPlayer p, Element e) { super(p,e); }

    @Override boolean silenced(LivingEntity actor, String action) {
        if (!action.equals("shot")) return false;
        if (coat == Element.AMBER) return now() < cocoonUntil && actor.getUUID().equals(cocoon);
        if (coat != Element.STEAM || smoke == null || now() >= expires || !SurfaceAlchemy.smokeActive(p,smoke) || !(actor instanceof Mob mob) || !friend(mob.getTarget())) return false;
        for (var point : new Vec3[]{smoke,smoke.lerp(end,.5),end}) {
            if (new net.minecraft.world.phys.AABB(point,point).inflate(1.5).clip(actor.position(),mob.getTarget().position()).isPresent()) {
                forget(actor);
                return true;
            }
        }
        return false;
    }

    @Override double apply(String event, Vec3 at, Vec3 dir, LivingEntity a, double value) {
        boolean sting = event.equals("sting"), worker = event.equals("worker_burst"), release = event.equals("vortex_release");
        boolean wet = p.isInWaterRainOrBubble();
        // Native hurt resistance rejects a second same-tick hit. Fold the
        // additive portion into the base attack before armour and acceptance.
        if (event.equals("bonus/form/swarm_vortex")) return value + switch (coat) {
            case STEAM, PULSE, AMBER -> 1.5;
            case STORM -> 4;
            case WATER -> 2;
            default -> 0;
        };
        if (event.equals("bonus/form/swarm_worker") && coat == Element.STORM) return value+1;
        switch (coat) {
            case STEAM -> {
                if (event.equals("flight") && wet) {
                    if (once(p,"steam_wings",45)) dispatchVisual(Motif.THERMAL_FLASH,at,null,3,.3,false);
                    return .26;
                }
                if (event.equals("dash")) {
                    smoke = at; end = at.add(dir); expires = after(90);
                    SurfaceAlchemy.smoke(p,form,smoke,end,ticks(90));
                    double lift = p.getBbHeight()*.5;
                    dispatchVisual(Motif.WHIP_SLASH,smoke.add(0,lift,0),end.add(0,lift,0),3,1,true);
                }
                if (event.equals("tick") && smoke != null && now() < expires && now()%6 == 0 && SurfaceAlchemy.smokeActive(p,smoke)) {
                    for (var other : foes(smoke,10)) if (crosses(other,smoke,end,2.5)) {
                        blind(other,40); other.setSecondsOnFire(2);
                        if (once(other,"scald",30)) hit(other,1);
                    }
                }
                if ((sting || worker || release || event.equals("vortex_contact")) && direct(a)) {
                    a.setSecondsOnFire(release ? 3 : 2);
                    if (release || worker || sting) blind(a,release ? 40 : 20);
                    if (!release && (worker || sting)) burst(Motif.THERMAL_FLASH,at,sting ? 1 : 3);
                }
                if (release && a == null) burst(Motif.THERMAL_FLASH,at,4);
            }
            case STORM -> {
                if (event.equals("sting_bonus") || sting) {
                    var others = foes(at,5).stream().filter(x -> x != a).limit(2).toList();
                    if (!sting) return value + (others.isEmpty() ? 1.5 : 0);
                    if (others.isEmpty()) arc(a,0,12); else others.forEach(b -> arc(b,2,10));
                }
                if (worker) arc(a,0,8);
                if (event.equals("vortex_contact")) arc(a,0,12);
                if (release && a != null) stun(a,12);
                if (release && a == null) aimedArc(at,at.add(0,3,0),false);
            }
            case PULSE -> {
                switch (event) {
                    case "sting" -> { if (direct(a)) ricochet(a); }
                    case "wrap_start" -> juggles = 0;
                    case "wrap_tick" -> {
                        if (direct(a) && juggles < 3 && once(a,"juggle",15)) { lift(a,.6); juggles++; burst(Motif.ELASTIC_WAVE,at,1); }
                    }
                    case "wrap_end" -> { if (direct(a)) { lift(a,1.1); burst(Motif.ELASTIC_WAVE,a.position()); } }
                    case "worker_burst", "vortex_release" -> {
                        if (a == null) { burst(Motif.ELASTIC_WAVE,at,release ? 4.5 : 2); break; }
                        if (!direct(a)) break;
                        if (a.getBbWidth() <= 1.6 && a.getBbHeight() <= 2.8) lift(a,release ? .95 : .55);
                    }
                }
            }
            case LANTERN -> {
                if (event.equals("drain")) return world.isNight() ? .5 : .75;
                if (a != null && (sting || worker) && once(p,"nectar",20)) {
                    for (var ally : allies(at,5)) if (ally != p) ally.heal(1.5f);
                    p.heal(1.5f);
                    if (worker) grow(at,4,2);
                    burst(Motif.SPORE_BLOOM,at);
                }
                if ((release && a == null || event.equals("wrap_start")) && once(p,"bloom",2)) {
                    for (var ally : allies(at,5)) { ally.heal(2); effect(ally,MobEffects.MOVEMENT_SPEED,60,0); }
                    grow(at,4,2); burst(Motif.SPORE_BLOOM,at,5);
                }
                if (event.equals("heal_sting") && friend(a)) {
                    a.heal(3); effect(a,MobEffects.MOVEMENT_SPEED,60,0); burst(Motif.SPORE_BLOOM,at); return 1;
                }
                if (event.equals("pollinate") && once(p,"grow",45)) { grow(at,4,3); burst(Motif.SPORE_BLOOM,at); }
            }
            case WATER -> {
                if (event.equals("drain") && wet) return 0;
                if (event.equals("flight") && wet) { effect(p,MobEffects.WATER_BREATHING,40,0); return .58; }
                if (sting) {
                    for (var other : foes(at,2.5)) { push(other,at,.6,.1); slow(other,40,1); other.clearFire(); }
                    p.clearFire(); burst(Motif.HYDRO_VORTEX,at,2.5);
                }
                if ((worker || release) && direct(a)) {
                    if (!release) for (var ally : allies(at,5)) ally.clearFire();
                    a.clearFire(); slow(a,release ? 50 : 40,1);
                }
                if (a == null && (worker || release)) burst(Motif.HYDRO_VORTEX,at,release ? 4 : 2.5);
            }
            case AMBER -> {
                if (event.equals("gather")) return 9;
                if (a == null && (worker || release)) { burst(Motif.CRYSTAL_CHIME,at,release ? 4 : 2); break; }
                if (!direct(a)) break;
                if (worker || sting || release) { slow(a,release ? 50 : 40,2); }
                if (sting) burst(Motif.CRYSTAL_CHIME,at,1.5);
                if (event.equals("wrap_start")) { cocoon = a.getUUID(); cocoonUntil = after(75);
                    VariantObjects.attached(p,VariantObjects.Style.COCOON,a,75);
                    burst(Motif.PRISM_TALISMAN,at); }
                if (event.equals("wrap_tick")) { a.stopUsingItem(); stun(a,4); move(a,Vec3.ZERO); }
                if (event.equals("wrap_end")) {
                    cocoon = null;
                    VariantObjects.remove(p,VariantObjects.Style.COCOON,a.getUUID());
                    for (var other : foes(a.position(),3)) { hit(other,2); push(other,a.position(),.85,.3); }
                    burst(Motif.CRYSTAL_CHIME,a.position());
                }
            }
        }
        return value;
    }

    private void ricochet(LivingEntity first) {
        var node = first;
        Set<UUID> visited = new HashSet<>();
        for (int hop = 0; hop < 4; hop++) {
            if (hop > 0 && !hit(node,3)) break;
            visited.add(node.getUUID());
            lift(node,.42);
            burst(Motif.ELASTIC_WAVE,node.position(),1);
            var choices = foes(node.position(),6).stream().filter(a -> !visited.contains(a.getUUID())).toList();
            if (choices.isEmpty()) break;
            node = choices.get(0);
        }
    }
}
