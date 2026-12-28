package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.SurfaceAlchemy;
import net.minecraft.server.level.ServerPlayer;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals.Motif;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.whitecloud233.modid.omniparticles.elements.ElementCombat;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;

final class CubeRules extends VariantRule {
    private int pressure, vent, charge;
    private Vec3 cloud;
    private long until;

    CubeRules(ServerPlayer player, Element e) { super(player,e); }
    private boolean braced() { return style().equals("braced"); }

    @Override double apply(String event, Vec3 at, Vec3 dir, LivingEntity a, double value) {
        boolean tick = event.equals("tick"), hurt = event.equals("damaged") || event.equals("projectile")
                || event.equals("blast") || event.equals("fall");
        switch (coat) {
            case STEAM -> {
                if (tick && (braced() || p.isShiftKeyDown())) pressure = (int)Math.min(3,stationary()/20);
                if (event.equals("unbrace") || event.equals("jump") || hurt || tick && !braced() && !p.isShiftKeyDown()) {
                    moved();
                    if (pressure > 0) vent(at);
                }
                if (tick && cloud != null && now() < until && SurfaceAlchemy.smokeActive(p,cloud)) {
                    for (var other : foes(cloud,3.5)) if (once(other,"mist",30)) {
                        hit(other,vent >= 2 ? 2 : 1);
                        blind(other,20);
                    }
                }
            }
            case STORM -> {
                if (tick && (braced() || p.isShiftKeyDown())) {
                    if (braced()) for (var shot : shots(at,7)) {
                        var end = shot.position().add(shot.getDeltaMovement().normalize().scale(8));
                        if (allies(at,7).stream().anyMatch(ally -> crosses(ally,shot.position(),end,.15)) && once(shot,"magnet",150)) {
                            move(shot,at.add(0,.5,0).subtract(shot.position()).normalize().scale(Math.max(.45,shot.getDeltaMovement().length())));
                            charge++;
                            aimedArc(shot.position(),at,false);
                        }
                    }
                    if (stationary() >= 20 && once(p,"charge",30)) {
                        charge++;
                        pull(at,5,.28,true);
                        burst(Motif.CHAIN_ARC,at,4);
                    }
                } else if (tick) moved();
                if (hurt && braced() && enemy(a)) {
                    charge++;
                    if (event.equals("projectile")) value *= .25;
                }
                if (charge >= 3 || charge > 0 && event.equals("unbrace")) {
                    int n = Math.min(charge,3);
                    charge = 0;
                    for (var other : foes(at,6)) arc(other,n+1,n == 3 ? 20 : 15);
                }
                if (event.equals("unbrace")) moved();
            }
            case PULSE -> {
                if (tick) {
                    for (var ally : allies(at,p.getBbHeight()+1.5)) if (rider(ally,at)) spring(ally);
                    for (var other : foes(at,1.8)) if (once(other,"spring_foe",30)) { push(other,at,.85,.48); burst(Motif.ELASTIC_WAVE,at); }
                }
                if (event.equals("jump")) spring(p);
            }
            case LANTERN -> {
                if (tick && (braced() || stationary() >= 30) && once(p,"root",45)) {
                    grow(at,5,3);
                    for (var ally : allies(at,5)) ally.heal(1);
                    burst(Motif.SPORE_BLOOM,at);
                }
            }
            case WATER -> {
                if (tick && p.isInWater()) {
                    move(p,new Vec3(0,-.65,0));
                    effect(p,MobEffects.WATER_BREATHING,40,0);
                    peak = p.getY();
                }
                boolean slam = event.equals("fall") || event.equals("landed") && value >= 2;
                if ((slam && once(p,"land",8)) || (event.equals("brace") && once(p,"brace",45))) {
                    for (var other : foes(at,slam ? 4 : 3)) {
                        if (slam) hit(other,3); else ElementCombat.afflict(p,other,other.position());
                        push(other,at,slam ? 1.15 : .85,slam ? .55 : .35);
                        slow(other,40,1);
                    }
                    burst(Motif.HYDRO_VORTEX,at,slam ? 4 : 3);
                }
                if (event.equals("fall")) return 0;
            }
            case AMBER -> {
                if (event.equals("hurt") && enemy(a)) sticky(a);
                if (tick) {
                    for (var other : foes(at,2.5)) if (once(other,"sticky",18)) sticky(other);
                    if ((braced() || stationary() >= 20) && once(p,"sonar",60)) {
                        for (var other : foes(at,7)) {
                            p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("combat.omniparticles.sonar",
                                    other.getDisplayName(), other.blockPosition().toShortString()),true);
                            if (other.distanceToSqr(at) > 4.5 * 4.5) continue;
                            hit(other,1.5);
                            slow(other,40,2);
                            forget(other);
                        }
                        burst(Motif.CRYSTAL_CHIME,at,7);
                    }
                }
            }
        }
        return value;
    }
    private boolean rider(LivingEntity actor, Vec3 at) {
        return actor != p && Math.abs(actor.getY()-at.y-p.getBbHeight()) <= .42
                && Math.max(Math.abs(actor.getX()-at.x),Math.abs(actor.getZ()-at.z)) <= p.getBbWidth()*.5+.28;
    }
    private void unbrace() {
        if (braced()) MorphSessions.transition(p,form,MorphSessions.current(p).scale(),"");
    }
    private void vent(Vec3 at) {
        vent = pressure; pressure = 0;
        unbrace();
        cloud = at;
        until = after(90);
        SurfaceAlchemy.smoke(p,form,at,at,ticks(90));
        for (var ally : allies(at,p.getBbHeight()+1.5)) if (ally == p || rider(ally,at)) lift(ally,1.05+vent*.16);
        dispatchVisual(Motif.GEYSER_PILLAR,at,null,3,vent/3d,false);
    }
    private void spring(LivingEntity ally) {
        if (ally.isShiftKeyDown() || !once(ally,"spring",20)) return;
        if (ally == p) unbrace();
        lift(ally,1.2);
        once(ally,"cushioned",120);
        burst(Motif.ELASTIC_WAVE,p.position());
    }
    private void sticky(LivingEntity a) {
        slow(a,40,3);
        ElementCombat.afflict(p,a,a.position());
    }
}
