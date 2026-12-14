package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.elements.Element;
import net.minecraft.server.level.ServerPlayer;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals.Motif;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.whitecloud233.modid.omniparticles.elements.InfusionActions;
import com.whitecloud233.modid.omniparticles.elements.ElementCombat;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.level.block.Blocks;

final class HumanRules extends VariantRule {
    private int temperature;
    private boolean coldStrike;
    private long touched, fracture = -1, detonated = -1;
    private int lastMark;
    private final Map<UUID,Long> marks = new HashMap<>();
    HumanRules(ServerPlayer p, Element e) { super(p,e); }

    @Override double apply(String event, Vec3 at, Vec3 dir, LivingEntity a, double value) {
        switch (coat) {
            case STEAM -> {
                switch (event) {
                    case "tick" -> {
                        var ground = world.getBlockState(p.getOnPos());
                        if (p.isInLava() || p.isOnFire() || ground.is(Blocks.MAGMA_BLOCK)) record(1);
                        else if (p.isInWater() || p.isInPowderSnow || ground.is(BlockTags.ICE) || ground.is(BlockTags.SNOW)) record(-1);
                    }
                    case "burst" -> { record(1); fracture = after(180); }
                    case "strike_damage" -> { if (coldStrike || fracture >= now()) return value + 2; }
                    case "strike" -> {
                        if (!direct(a)) break;
                        if (!coldStrike && fracture < now()) { coldStrike = true; slow(a,40,0); break; }
                        coldStrike = false;
                        fracture = -1;
                        push(a,p.position(),1.1,.2);
                        a.setSecondsOnFire(2);
                        for (var other : foes(at,2.5)) if (other != a) {
                            hit(other,2);
                            push(other,at,.7,.12);
                            other.setSecondsOnFire(2);
                        }
                        burst(Motif.THERMAL_FLASH,at,2.5);
                    }
                }
            }
            case STORM -> {
                if (event.equals("strike")) InfusionActions.addCharge(p,.35f);
                if (event.equals("hurt")) {
                    var nearby = foes(at,5);
                    if (!nearby.isEmpty() && InfusionActions.spend(p,1f,.5f)) {
                        int remaining = 2;
                        if (nearby.contains(a)) { arc(a,2,10); remaining--; }
                        for (var target : nearby) if (target != a && remaining-- > 0) arc(target,2,10);
                    } else InfusionActions.addCharge(p,.5f);
                }
            }
            case PULSE -> {
                boolean burst = event.equals("burst");
                if (burst || event.equals("rebound")) {
                    for (var other : foes(at,burst ? 4 : 3.5)) {
                        hit(other,burst ? 2 : 1.5);
                        if (burst) push(other,at,.8,.55); else lift(other,.52);
                    }
                    if (burst) lift(p,.72);
                    burst(Motif.ELASTIC_WAVE,at,burst ? 4 : 3.5);
                }
            }
            case LANTERN -> {
                boolean burst = event.equals("burst");
                if (burst || event.equals("tick") && now()%20 == 0 && world.isDay() && world.canSeeSky(p.blockPosition())) {
                    if (burst) for (var ally : allies(at,6)) { ally.heal(2); effect(ally,MobEffects.REGENERATION,80,0); }
                    for (var other : foes(at,6)) {
                        boolean undead = other.getMobType() == MobType.UNDEAD;
                        hit(other,(undead ? 2 : 1) + (burst ? 1 : 0));
                        push(other,at,burst ? .5 : .32,.1);
                        if (undead) other.setSecondsOnFire(2);
                        if (!burst) burst(Motif.SPORE_BLOOM,other.position());
                    }
                    if (burst) burst(Motif.SPORE_BLOOM,at,6);
                }
            }
            case WATER -> {
                if (event.equals("strike")) InfusionActions.addCharge(p,.25f);
                boolean wall = event.equals("jet_wall");
                if (wall || event.equals("jet_hit")) {
                    for (var other : foes(at,wall ? 4 : 3.5)) {
                        if (wall && other.position().subtract(at).normalize().dot(dir) > .1) continue;
                        push(other,at,wall ? 1.05 : .65,.16);
                        other.clearFire();
                        slow(other,50,1);
                        ElementCombat.afflict(p,other,other.position());
                    }
                    dispatchVisual(Motif.HYDRO_VORTEX,at,wall ? at.subtract(dir) : null,wall ? 4 : 3.5,1,false);
                }
            }
            case AMBER -> {
                switch (event) {
                    case "burst", "hurt" -> foes(at,4).stream().limit(6).forEach(this::mark);
                    case "tick" -> { if (now()%20 == 0) marks.values().removeIf(until -> until <= now()); }
                    case "strike" -> {
                        if (direct(a) && !(detonated == now() && lastMark == a.getId()) && !marked(a) && once(a,"mark",12)) mark(a);
                    }
                    case "mark_damage" -> { if (marked(a)) return value + 3; }
                    case "confirmed" -> {
                        if (!marked(a)) break;
                        lastMark = a.getId();
                        detonated = now();
                        marks.remove(a.getUUID());
                        VariantObjects.remove(p,VariantObjects.Style.AMBER_MARK,a.getUUID());
                        for (var other : foes(at,3)) if (other != a) hit(other,3);
                        burst(Motif.CRYSTAL_CHIME,at);
                    }
                }
            }
        }
        return value;
    }
    private void record(int sign) {
        if (temperature == -sign && now() - touched <= ticks(90)) fracture = Math.max(fracture,after(90));
        temperature = sign;
        touched = now();
    }
    private boolean marked(LivingEntity a) { return a != null && marks.getOrDefault(a.getUUID(),-1L) > now(); }
    private void mark(LivingEntity a) {
        marks.put(a.getUUID(),after(120));
        VariantObjects.attached(p,VariantObjects.Style.AMBER_MARK,a,120);
        ElementCombat.afflict(p,a,a.position());
    }
}
