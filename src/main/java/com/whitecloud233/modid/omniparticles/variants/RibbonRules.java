package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.SurfaceAlchemy;
import net.minecraft.server.level.ServerPlayer;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals.Motif;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.whitecloud233.modid.omniparticles.elements.ElementCombat;
import java.util.UUID;

final class RibbonRules extends VariantRule {
    private long expires, bindUntil;
    private UUID first, second, ally;
    private Vec3 start, end, lastBloom;
    private double vineDistance;
    private int flowerSlot;

    RibbonRules(ServerPlayer p, Element e) { super(p,e); }

    @Override double apply(String event, Vec3 at, Vec3 dir, LivingEntity a, double value) {
        switch (event) {
            case "bonus/form/ribbon_lunge" -> {
                return value + switch (coat) {
                    case STEAM -> 3;
                    case LANTERN -> 1.5;
                    case STORM, PULSE, WATER, AMBER -> 2;
                };
            }
            case "lunge" -> {
                if (a == null && coat == Element.PULSE && value > 0) { move(p,flat(dir).scale(-1.15).add(0,.72,0)); burst(Motif.ELASTIC_WAVE,at); }
                if (direct(a)) strike(at,dir,a);
            }
            case "lunge_render" -> {
                // SurfaceMotion publishes this once, using the completed
                // sweep, rather than once per target hit.
                if (coat == Element.STEAM && value > 0)
                    return VariantVisuals.burst(p,coat,Motif.WHIP_SLASH,at,at.add(dir),3,1,true) ? -1 : value;
                if (coat == Element.WATER)
                    return VariantVisuals.burst(p,coat,Motif.HYDRO_VORTEX,at,at.add(dir),3,1,true) ? -1 : value;
            }
            case "lunge_aim" -> {
                if (coat == Element.LANTERN && a == null) {
                    Vec3 eye = p.getEyePosition(), goal = eye.add(dir.normalize().scale(Math.min(5,value)));
                    a = allies(p.position(),5).stream().filter(b -> b != p && crosses(b,eye,goal,.16) && p.hasLineOfSight(b))
                            .findFirst().orElse(null);
                }
                if (coat == Element.LANTERN && a != p && friend(a) && a.distanceToSqr(p) <= 25 && p.hasLineOfSight(a)) {
                    a.heal(3); ally = a.getUUID(); expires = after(120);
                    var from = p.getEyePosition();
                    var target = a.getBoundingBox().clip(from,from.add(dir.normalize().scale(5))).orElse(a.getBoundingBox().getCenter());
                    VariantObjects.tether(p,VariantObjects.Style.LIFE_VINE,p,a,120,from,target);
                    burst(Motif.SPORE_BLOOM,target);
                    return -1;
                }
            }
            case "tick" -> {
                if (coat == Element.WATER && p.isInWaterRainOrBubble() && now()%8 == 0) effect(p,MobEffects.MOVEMENT_SPEED,20,2);
                if (coat == Element.STORM && expires > now() && now()%4 == 0) wire();
                if (coat == Element.AMBER && bindUntil > now()) {
                    var x = actor(first); var y = actor(second);
                    if (direct(x) && direct(y) && x.distanceToSqr(y) <= 6.25) {
                        for (var enemy : new LivingEntity[]{x,y}) { hit(enemy,2); stun(enemy,15); }
                        bindUntil = 0;
                    }
                }
            }
            case "climbing" -> {
                if (coat != Element.LANTERN) break;
                Vec3 was = lastBloom;
                lastBloom = at;
                if (was == null) break;
                double d = was.distanceTo(at);
                if (d > 6) { vineDistance = 0; break; }
                vineDistance += d;
                if (vineDistance >= 4) {
                    vineDistance %= 4;
                    var bloom = at.add(0,1,0);
                    VariantObjects.stationary(p,VariantObjects.Style.VINE_FLOWER,flowerSlot++%4,bloom,1,240);
                    burst(Motif.LOTUS_LANTERN,bloom);
                }
            }
            case "unclimbed" -> lastBloom = null;
            case "ally_damage" -> {
                if (coat == Element.LANTERN && a != null && a.getUUID().equals(ally) && expires > now()) return value*.75;
            }
            case "snare_cast", "snare_tick" -> {
                start = at; end = at.add(dir);
                Vec3 mid = at.lerp(end,.5);
                boolean cast = event.equals("snare_cast");
                if (cast) {
                    SurfaceAlchemy.rail(p,start,end,80);
                    if (coat == Element.STEAM) SurfaceAlchemy.smoke(p,form,start,end,ticks(90));
                }
                if (coat == Element.LANTERN) {
                    if (a == null) a = allies(mid,dir.length()*.5+2).stream().filter(b -> b != p && crosses(b,at,end,.3)).findFirst().orElse(null);
                    if (friend(a)) { ally = a.getUUID(); expires = after(30); }
                }
                if (cast || !once(p,"silk",15)) break;
                if (coat == Element.WATER) pull(mid,3.5,.32,true);
                int hits = 0;
                for (var other : foes(mid,Math.min(16,dir.length()*.5+2))) {
                    if (!crosses(other,at,end,.38)) continue;
                    switch (coat) {
                        case STEAM -> { hit(other,1); other.igniteForSeconds(2); blind(other,20); }
                        case STORM -> arc(other,1.5,10);
                        case AMBER -> { slow(other,40,3); remember(other); }
                        case LANTERN -> { if (expires > now() && once(other,"vine",30) && hit(other,1.5)) hits++; }
                        default -> {}
                    }
                }
                if (coat == Element.LANTERN && expires > now() && friend(actor(ally)) && once(p,"vine",30))
                    actor(ally).heal(hits > 0 ? 2 : 1);
            }
            case "snare_impact" -> {
                if (coat == Element.PULSE && once(p,"impact",15)) {
                    if (enemy(a)) { hit(a,1.5); lift(a,.75); burst(Motif.ELASTIC_WAVE,at); }
                    else if (end != null) for (var other : foes(at.lerp(end,.5),3.5))
                        if (crosses(other,at,end,.33)) { hit(other,1.5); lift(other,.75); burst(Motif.ELASTIC_WAVE,other.position()); }
                }
            }
            case "snare_cross" -> { if (friend(a) || enemy(a)) cross(a,dir); }
            case "mark_damage" -> {
                if (coat != Element.AMBER || a == null || bindUntil <= now()) break;
                var linked = a.getUUID().equals(first) ? actor(second) : a.getUUID().equals(second) ? actor(first) : null;
                if (enemy(linked) && once(linked,"echo",15)) {
                    hit(linked,value*.30);
                    dispatchVisual(Motif.CRYSTAL_CHIME,at,linked.position(),3,1,false);
                }
            }
        }
        return value;
    }

    private void strike(Vec3 at, Vec3 dir, LivingEntity a) {
        switch (coat) {
            case STEAM -> {
                a.igniteForSeconds(2); blind(a,20);
                if (once(p,"recoil",3)) move(p,flat(dir).scale(-.6).add(0,.1,0));
            }
            case STORM -> {
                var other = foes(at,5).stream().filter(t -> t != a).findFirst().orElse(p);
                first = a.getUUID(); second = other.getUUID(); expires = after(90);
                arc(a,0,10); if (other != p) arc(other,2,10);
                VariantObjects.tether(p,VariantObjects.Style.STORM_LINK,a,other,90,at,other.getBoundingBox().getCenter());
            }
            case PULSE -> { lift(a,.65); lift(p,.62); burst(Motif.ELASTIC_WAVE,p.position()); }
            case LANTERN -> {
                if (once(p,"thorn",3)) {
                    p.heal(2);
                    for (var other : allies(at,4)) if (other != p) other.heal(2);
                    VariantObjects.stationary(p,VariantObjects.Style.VINE_FLOWER,"lunge_flower",p.position().add(0,1,0),1,180);
                    burst(Motif.SPORE_BLOOM,p.position());
                }
            }
            case WATER -> { side(a,dir); p.clearFire(); a.clearFire(); }
            case AMBER -> { slow(a,60,3); remember(a); burst(Motif.CRYSTAL_CHIME,p.position()); }
        }
    }

    private void remember(LivingEntity a) {
        if (bindUntil <= now()) { first = a.getUUID(); second = null; }
        else if (!a.getUUID().equals(first)) second = a.getUUID();
        bindUntil = after(90);
    }

    private void wire() {
        var x = actor(first); var y = actor(second);
        if (!direct(x) || !(y == p || direct(y)) || x.distanceToSqr(y) > 256) {
            expires = 0; VariantObjects.remove(p,VariantObjects.Style.STORM_LINK,VariantObjects.Style.STORM_LINK); return;
        }
        if (once(x,"wire",24)) hit(x,2);
        if (y != p && once(y,"wire",24)) hit(y,2);
        Vec3 a = x.position(), b = y.position();
        for (var other : foes(a.lerp(b,.5),10)) if (other != x && other != y && crosses(other,a,b,.85)
                && once(other,"cross",20)) arc(other,2,20);
    }
    private void cross(LivingEntity a, Vec3 dir) {
        if (!once(a,"cross",10)) return;
        if (friend(a)) {
            switch (coat) {
                case STORM -> effect(a,MobEffects.MOVEMENT_SPEED,60,1);
                case LANTERN -> { a.heal(1); burst(Motif.SPORE_BLOOM,a.position()); }
                case WATER -> move(a,a.getLookAngle().scale(.85));
                case PULSE -> {
                    if (a.getDeltaMovement().y > 0) { lift(a,1.25); once(a,"cushioned",120); burst(Motif.ELASTIC_WAVE,a.position()); }
                }
                default -> {}
            }
            return;
        }
        switch (coat) {
            case STEAM -> { hit(a,1.5); a.igniteForSeconds(2); blind(a,40); burst(Motif.WHIP_SLASH,a.position()); }
            case STORM -> arc(a,2,20);
            case PULSE -> {
                Vec3 away = a.getDeltaMovement().horizontalDistanceSqr() > .001 ? a.getDeltaMovement().scale(-1) : a.position().subtract(p.position());
                move(a,flat(away).scale(1.15).add(0,.45,0)); burst(Motif.ELASTIC_WAVE,a.position());
            }
            case WATER -> { side(a,start != null ? end.subtract(start) : dir); hit(a,1); slow(a,40,1); burst(Motif.HYDRO_VORTEX,a.position()); }
            case AMBER -> { slow(a,40,3); remember(a); }
            default -> { return; }
        }
        ElementCombat.afflict(p,a,a.position());
    }
    private void side(LivingEntity a, Vec3 aim) {
        var side = flat(new Vec3(-aim.z,0,aim.x));
        if (a.position().subtract(start == null ? p.position() : start).dot(side) < 0) side = side.scale(-1);
        move(a,side.scale(.8).add(0,.25,0));
    }
}
