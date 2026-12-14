package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.elements.Element;
import net.minecraft.server.level.ServerPlayer;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals.Motif;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.whitecloud233.modid.omniparticles.elements.ElementCombat;
import com.whitecloud233.modid.omniparticles.elements.InfusionActions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** SolidMotion remains authoritative for real plate counts and chip recovery. */
final class ShellRules extends VariantRule {
    private static final ResourceLocation SPEED = ResourceLocation.fromNamespaceAndPath("omniparticles","steam_plates_speed");
    private int plates, boosted;
    private long sun = -1;
    ShellRules(ServerPlayer p, Element e) { super(p,e); }

    @Override void close() { if (boosted != 0) speed(0); }
    private void speed(int count) {
        var attr = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr == null || boosted == count) return;
        attr.removeModifier(SPEED);
        if (count > 0) attr.addTransientModifier(new AttributeModifier(SPEED,
                count*.06,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        boosted = count;
    }

    @Override double apply(String event, Vec3 at, Vec3 dir, LivingEntity source, double value) {
        boolean chip = event.equals("chip");
        int capacity = com.whitecloud233.modid.omniparticles.forms.Forms.effectiveScale(p,com.whitecloud233.modid.omniparticles.form.MorphSessions.current(p)) > 1 ? 5 : 3;
        if (event.equals("plates") || event.equals("plate_state")) plates = (int)value;
        if (event.equals("release")) plates = 0;
        if (chip) plates = Math.max(0,plates-(int)value);
        switch (coat) {
            case STEAM -> {
                speed(plates);
                if (chip) for (var a : foes(at,3)) { push(a,at,.75,.16); blind(a,30); a.igniteForSeconds(2); }
            }
            case STORM -> {
                if (event.equals("recall")) return 5;
                if (event.equals("recall_done")) dispatchVisual(Motif.SHELL_VENT,at,dir,3,1,false);
                if (event.equals("blast") && plates >= capacity) { InfusionActions.addCharge(p,1f); return value*.4; }
                if (chip) {
                    int left = 2;
                    if (enemy(source)) { arc(source,2,10); left--; }
                    for (var a : foes(at,4.5)) if (a != source && left-- > 0) arc(a,2,10);
                }
            }
            case PULSE -> {
                if (event.equals("tick") && plates > 0 && now()%10 == 0) effect(p,MobEffects.JUMP,20,1);
                if (chip && enemy(source)) hit(source,2*value);
                if (plates > 0 && (event.equals("fall") || event.equals("landed") && value >= 3)) {
                    // LivingHurt and the ground edge can arrive in the same fall.
                    // Damage/knockback and the source ring commit together, once.
                    if (once(p,"stomp",8)) {
                        for (var a : foes(at,3)) { hit(a,2); push(a,at,.7,.35); }
                        burst(Motif.ELASTIC_WAVE,at);
                    }
                    if (event.equals("fall")) return 0;
                }
            }
            case LANTERN -> {
                if (event.equals("regrowth_credit")) sun = (sun < 0 ? now() : sun) - ticks((int)value);
                if (event.equals("plates")) {
                    if (plates <= 0 || plates >= capacity || world.getMaxLocalRawBrightness(p.blockPosition()) < 7) sun = -1;
                    else if (sun < 0) sun = now();
                    else if (now()-sun >= 80) { sun = now(); burst(Motif.SPORE_BLOOM,at); return ++plates; }
                }
                if (chip) for (var a : allies(at,3.5)) a.heal(1);
            }
            case WATER -> {
                if (event.equals("tick") && p.isInWater() && now()%6 == 0) {
                    effect(p,MobEffects.WATER_BREATHING,40,0);
                    effect(p,MobEffects.DOLPHINS_GRACE,40,0);
                    if (p.isSwimming()) move(p,p.getLookAngle().scale(.58));
                }
                if (chip) {
                    p.clearFire();
                    for (var a : foes(at,3)) { push(a,at,1,.15); rinse(a); }
                }
            }
            case AMBER -> {
                if (chip) {
                    if (enemy(source) && p.distanceToSqr(source) <= 144) { hit(source,2*value); slow(source,40,1); }
                    for (var a : foes(at,2.5)) { slow(a,40,1); ElementCombat.afflict(p,a,a.position()); }
                }
                if (event.equals("chip_at") && now()%8 == 0) for (var a : foes(at,3)) {
                    slow(a,20,2);
                    ElementCombat.afflict(p,a,a.position());
                    if (once(a,"chip",30)) hit(a,1);
                }
            }
        }
        if (chip && coat != Element.STORM) {
            if (coat == Element.STEAM) dispatchVisual(Motif.SHELL_VENT,at,null,3,Math.min(1,value/3),false);
            else if (coat == Element.PULSE) burst(Motif.SHELL_VENT,at);
            else if (coat == Element.LANTERN) burst(Motif.SPORE_BLOOM,at);
            else if (coat == Element.WATER) burst(Motif.HYDRO_VORTEX,at,3);
            else burst(Motif.CRYSTAL_CHIME,at);
        }
        return value;
    }
    private void rinse(LivingEntity a) { a.clearFire(); slow(a,40,1); ElementCombat.afflict(p,a,a.position()); }
}
