package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.elements.Element;
import net.minecraft.server.level.ServerPlayer;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals.Motif;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.whitecloud233.modid.omniparticles.elements.ElementCombat;
import com.whitecloud233.modid.omniparticles.elements.InfusionActions;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.projectile.Projectile;

final class PaperRules extends VariantRule {
    private int lifts, charge;
    private long charging = -1, glided = -1, kicked = -1;
    private UUID shooter;
    private final Map<UUID,Long> seals = new HashMap<>();

    PaperRules(ServerPlayer p, Element e) { super(p,e); }

    @Override boolean silenced(LivingEntity a, String event) {
        return coat == Element.AMBER && a != null && seals.getOrDefault(a.getUUID(),-1L) > now();
    }

    boolean dodge(Projectile shot, LivingEntity attacker) {
        if (coat == Element.PULSE) { reflect(shot); burst(Motif.ELASTIC_WAVE,shot.position()); return true; }
        if (coat == Element.STORM || coat == Element.WATER) {
            apply("dodge",p.position(),shot.getDeltaMovement(),attacker,0);
            shot.discard();
            return true;
        }
        return false;
    }

    private void reflect(Projectile shot) {
        if (shot.getDeltaMovement().lengthSqr() < .00001) return;
        shot.setOwner(p);
        move(shot,shot.getDeltaMovement().scale(-1.3));
    }

    @Override double apply(String event, Vec3 at, Vec3 dir, LivingEntity a, double value) {
        boolean unfold = event.equals("unfold"), landed = event.equals("landed"), tick = event.equals("tick");
        switch (coat) {
            case STEAM -> {
                if (landed) lifts = 0;
                if (event.equals("gliding") && value > 0 && lifts < 3 && once(p,"lift",45)) {
                    lift(p,.95); lifts++; burst(Motif.GEYSER_PILLAR,at); return 2;
                }
                if (unfold) {
                    for (var other : foes(at,3)) { hit(other,1.5); blind(other,40); }
                    burst(Motif.GEYSER_PILLAR,at);
                }
            }
            case STORM -> {
                if (tick) {
                    if (style().equals("glide") || style().equals("edge")) {
                        if (charging < 0) charging = now();
                        int next = Math.min(3,(int)((now()-charging)/16));
                        if (next > charge) { charge = next; InfusionActions.addCharge(p,.5f); }
                    } else charging = -1;
                }
                if (event.equals("dodge")) {
                    if (enemy(a)) shooter = a.getUUID();
                    charge = Math.max(1,charge); InfusionActions.addCharge(p,1f); burst(Motif.PRISM_TALISMAN,at);
                }
                if ((unfold || landed) && charge > 0) {
                    var target = actor(shooter);
                    int damage = 2+Math.max(0,charge-1), left = charge+1;
                    if (enemy(target) && p.distanceToSqr(target) <= 48*48) { arc(target,damage,15); left -= 2; }
                    for (var other : foes(at,6)) if (other != target && left-- > 0) arc(other,damage,15);
                    charge = 0; charging = -1; shooter = null;
                    InfusionActions.spend(p,1f,1f); burst(Motif.PRISM_TALISMAN,at);
                }
            }
            case PULSE -> {
                if (event.equals("on_wall") && value > 0 && once(p,"kick",12)) {
                    var state = com.whitecloud233.modid.omniparticles.form.MorphSessions.current(p);
                    if (!com.whitecloud233.modid.omniparticles.form.MorphSessions.transition(p,form,state.scale(),"")) return value;
                    kicked = now();
                    move(p,flat(dir).scale(-.7).add(0,1.05,0));
                    burst(Motif.ELASTIC_WAVE,at);
                    return 2;
                }
                if (event.equals("gliding")) glided = after(15);
                if (unfold && kicked != now() || landed && glided >= now()) {
                    glided = -1;
                    for (var other : foes(at,3.5)) { hit(other,2); lift(other,.55); }
                    shots(at,4).forEach(this::reflect);
                    burst(Motif.ELASTIC_WAVE,at,3.5);
                }
            }
            case LANTERN -> {
                if (event.equals("on_wall") && stationary() >= 20 && once(p,"leaf",60)) {
                    p.heal(1);
                    for (var other : foes(at,16)) forget(other);
                    burst(Motif.SPORE_BLOOM,at);
                }
                if (unfold) moved();
                if (event.equals("gliding") && once(p,"rain",30)) {
                    for (var ally : allies(at,6)) if (ally.getY() <= at.y+.2) { ally.heal(1); burst(Motif.SPORE_BLOOM,ally.position()); }
                    for (var other : foes(at,5)) if (other.getY() <= at.y+.2) {
                        blind(other,30); slow(other,30,0); ElementCombat.afflict(p,other,other.position());
                    }
                }
            }
            case WATER -> {
                if (event.equals("immersed")) {
                    var pos = p.blockPosition();
                    var fluid = world.getFluidState(pos);
                    if (!fluid.is(FluidTags.WATER)) break;
                    double y = world.getFluidState(pos.above()).is(FluidTags.WATER) ? .12 : Math.max(-.12,
                            Math.min(.12,(pos.getY()+fluid.getHeight(world,pos)-.06-p.getY())*.35));
                    move(p,flat(dir).scale(value > 0 ? .68 : .12).add(0,y,0));
                    return 2;
                }
                if (unfold || event.equals("dodge")) {
                    for (var other : foes(at,3)) { hit(other,2); slow(other,40,1); push(other,at,.9,.16); other.clearFire(); }
                    var start = p.getEyePosition();
                    dispatchVisual(Motif.WHIP_SLASH,start,beamEnd(start,p.getLookAngle(),3,true),3,1,true);
                }
            }
            case AMBER -> {
                if (unfold || tick && now()%5 == 0) {
                    seals.values().removeIf(until -> until <= now());
                    int count = unfold ? 2 : 1;
                    for (var other : foes(at,unfold ? 5 : 4)) if (once(other,"seal",120)) {
                        seals.put(other.getUUID(),after(105));
                        VariantObjects.attached(p,VariantObjects.Style.SEAL,other,105);
                        slow(other,70,4); effect(other,MobEffects.WEAKNESS,70,1);
                        other.stopUsingItem();
                        ElementCombat.afflict(p,other,other.position());
                        burst(Motif.PRISM_TALISMAN,other.position());
                        if (--count == 0) break;
                    }
                    if (tick) for (var id : java.util.List.copyOf(seals.keySet())) {
                        var actor = actor(id);
                        if (enemy(actor) && once(actor,"burn",30)) hit(actor,1.5);
                    }
                }
                if (silenced(a,"seal") && ready(a,"echo")) {
                    if (event.equals("mark_damage")) return value + 2;
                    if (event.equals("confirmed")) { once(a,"echo",30); burst(Motif.CRYSTAL_CHIME,a.position()); }
                }
            }
        }
        return value;
    }
}
