package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.SurfaceAlchemy;
import net.minecraft.server.level.ServerPlayer;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals.Motif;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.common.Tags;

final class SandRules extends VariantRule {
    private static final Set<Holder<MobEffect>> POLLEN = Set.of(MobEffects.POISON,MobEffects.WITHER,MobEffects.MOVEMENT_SLOWDOWN,
            MobEffects.WEAKNESS,MobEffects.BLINDNESS,MobEffects.DIG_SLOWDOWN,MobEffects.HUNGER);
    private record Ring(Vec3 at, long expires) {}
    private final ArrayDeque<Ring> rings = new ArrayDeque<>();
    private Vec3 ash, mat, screen;
    private long ashUntil, matUntil, screenUntil, guard, buried = -1;
    private BlockPos soil;
    SandRules(ServerPlayer p, Element e) { super(p,e); }

    @Override double apply(String event, Vec3 at, Vec3 dir, LivingEntity a, double value) {
        switch (event) {
            case "fan" -> {
                if (a == null) fan(at,dir,value);
                else if (enemy(a)) contact(at,a);
                return -1;
            }
            case "tick" -> passive(at);
            case "mat" -> {
                if (once(p,"mat_field",18)) SurfaceAlchemy.field(p,form,at,ticks(24));
                if (coat == Element.STEAM) { mat = at; matUntil = after(24); }
                if (coat == Element.AMBER) ring(at);
            }
            case "mat_land" -> {
                if (coat == Element.PULSE && friend(a) && once(a,"pad",12)) { lift(a,.95); burst(Motif.ELASTIC_WAVE,a.position()); }
            }
            case "emerge" -> {
                if (coat == Element.PULSE) {
                    for (var other : foes(at,3.5)) { hit(other,3); lift(other,.65); }
                    lift(p,.95); burst(Motif.ELASTIC_WAVE,at);
                }
                if (coat == Element.AMBER && buried >= 0 && now()-buried >= 20) guard = after(150);
                buried = -1;
            }
            case "damaged", "projectile", "fall", "blast" -> {
                if (coat == Element.AMBER && guard > now()) {
                    guard = 0;
                    for (var other : foes(at,3.5)) { hit(other,2); push(other,at,.85,.15); }
                    burst(Motif.CRYSTAL_CHIME,at,3.5);
                    return value*.5;
                }
            }
        }
        return value;
    }

    private void contact(Vec3 at, LivingEntity other) {
        switch (coat) {
            case STEAM -> { hit(other,2); other.igniteForSeconds(2); }
            case STORM -> { if (once(other,"arc",3)) arc(other,2.5,15); }
            case PULSE -> { hit(other,2); push(other,at,.95,.55); }
            case LANTERN -> hit(other,1.5);
            case WATER -> { hit(other,2); slow(other,60,2); push(other,at,.95,.18); other.clearFire(); }
            case AMBER -> {}
        }
    }

    private void fan(Vec3 at, Vec3 dir, double held) {
        Vec3 aim = dir.normalize();
        SurfaceAlchemy.field(p,form,at.add(aim.scale(2)),ticks(120));
        switch (coat) {
            case STEAM -> { ash = at.add(flat(aim).scale(2)); ashUntil = after(90); SurfaceAlchemy.smoke(p,form,ash,ash,ticks(90)); burst(Motif.THERMAL_FLASH,at); }
            case STORM -> {
                screen = at.add(aim.scale(3)); screenUntil = after(75);
                pull(screen,5,.38,true); intercept(screen);
                foes(screen,5).stream().limit(2).forEach(a -> { if (once(a,"arc",3)) arc(a,2.5,15); });
            }
            case LANTERN -> {
                for (var ally : allies(at,5)) if (ally == p || ally.position().subtract(at).normalize().dot(aim) > .45 && p.hasLineOfSight(ally)) {
                    ally.heal(2); effect(ally,MobEffects.MOVEMENT_SPEED,80,0); effect(ally,MobEffects.REGENERATION,60,0);
                    for (var debuff : List.copyOf(ally.getActiveEffects())) if (POLLEN.contains(debuff.getEffect()) && !debuff.isInfiniteDuration()) {
                        if (ally.removeEffect(debuff.getEffect()) && debuff.getDuration() > 60) ally.addEffect(
                                new MobEffectInstance(debuff.getEffect(),debuff.getDuration()-60,debuff.getAmplifier(),
                                        debuff.isAmbient(),debuff.isVisible(),debuff.showIcon()));
                    }
                }
                grow(at,3,2); burst(Motif.SPORE_BLOOM,at);
            }
            case WATER -> { p.clearFire(); burst(Motif.HYDRO_VORTEX,at.add(aim.scale(2)),2.5); }
            case AMBER -> { ring(at.add(aim.scale(3))); if (held >= 10) guard = after(90); }
            case PULSE -> burst(Motif.ELASTIC_WAVE,at,(3 + Math.min(20,held)/10));
        }
        var state = com.whitecloud233.modid.omniparticles.form.MorphSessions.current(p);
        double reach = (3 + Math.min(20,held)/10) * com.whitecloud233.modid.omniparticles.forms.Forms.effectiveScale(p,state);
        var limit = beamEnd(at,aim,reach,false);
        var contact = limit;
        double nearer = at.distanceToSqr(limit);
        for (var target : foes(at,reach)) {
            var point = target.getBoundingBox().clip(at,limit).orElse(null);
            if (point != null && at.distanceToSqr(point) < nearer) {
                contact = point; nearer = at.distanceToSqr(point);
            }
        }
        dispatchVisual(Motif.SAND_SURGE,at,contact,3,1,true);
    }

    private void ring(Vec3 at) {
        rings.removeIf(r -> BlockPos.containing(r.at).equals(BlockPos.containing(at)));
        if (rings.size() == 3) rings.removeFirst();
        rings.addLast(new Ring(at,after(120)));
        VariantObjects.stationary(p,VariantObjects.Style.SAND_RING,BlockPos.containing(at),at,2.5,120);
    }

    private void passive(Vec3 at) {
        boolean hidden = style().equals("buried");
        if (hidden && buried < 0) buried = now();
        if (!hidden) buried = -1;
        switch (coat) {
            case STEAM -> {
                if (ashUntil > now() && SurfaceAlchemy.smokeActive(p,ash)) for (var a : foes(ash,2)) {
                    blind(a,20); if (once(a,"scald",30)) hit(a,1);
                }
                if (matUntil > now()) for (var a : foes(mat,2)) if (once(a,"mat",15)) hit(a,1);
            }
            case STORM -> {
                if (screenUntil > now()) { intercept(screen); intercept(at); pull(screen,5,.22,true); }
                if (!hidden) break;
                pull(at,5,.42,false);
                if (now()%20 == 0) foes(at,2.5).stream().limit(2).forEach(a -> arc(a,1.5,10));
                if (now()%40 == 0) survey();
            }
            case LANTERN -> {
                if (!hidden || now()%10 != 0 || p.blockPosition().equals(soil)) break;
                soil = p.blockPosition();
                var floor = world.getBlockState(p.getOnPos());
                if (floor.is(BlockTags.DIRT) || floor.is(Blocks.FARMLAND)) grow(at,3,2);
                if (world.isNight() || world.getMaxLocalRawBrightness(soil) <= 8) burst(Motif.SPORE_BLOOM,at);
            }
            case WATER -> {
                if (hidden && now()%20 == 0) for (var a : foes(at,3)) { hit(a,1); slow(a,30,1); }
            }
            case AMBER -> {
                while (!rings.isEmpty() && rings.getFirst().expires <= now()) rings.removeFirst();
                for (var ring : rings) {
                    for (var a : foes(ring.at,2.5)) {
                        slow(a,20,3);
                        if (once(a,"quicksand",18)) stun(a,9);
                        if (once(a,"crystal",30)) hit(a,1.5);
                    }
                }
            }
            default -> {}
        }
    }

    private void survey() {
        int budget = 8;
        BlockPos center = p.blockPosition();
        for (var pos : BlockPos.withinManhattan(center,8,8,8)) {
            if (pos.distSqr(center) > 64 || !world.hasChunkAt(pos)) continue;
            var block = world.getBlockState(pos);
            if (!block.is(Tags.Blocks.ORES) && !block.is(Blocks.CHEST) && !block.is(Blocks.ENDER_CHEST)
                    && !block.is(Blocks.TRAPPED_CHEST) && !block.is(Blocks.ANCIENT_DEBRIS)) continue;
            world.sendParticles(p,ParticleTypes.ELECTRIC_SPARK,true,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,8,.2,.2,.2,.02);
            if (--budget == 0) break;
        }
    }

    private void intercept(Vec3 at) {
        for (var shot : shots(at,5)) if (shot.getDeltaMovement().dot(at.subtract(shot.position())) > 0) shot.discard();
    }
}
