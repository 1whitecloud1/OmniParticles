package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.elements.Element;
import net.minecraft.server.level.ServerPlayer;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals.Motif;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.whitecloud233.modid.omniparticles.elements.InfusionActions;
import com.whitecloud233.modid.omniparticles.elements.ElementCombat;
import java.util.ArrayDeque;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;

final class BallRules extends VariantRule {
    private int frost, dry, combo;
    private long comboUntil, until;
    private UUID stuck;
    private double speed;
    private boolean pressure;
    private BlockPos previous;
    private Vec3 lampPosition;
    private double lampDistance;
    private int lampSlot;
    private record Spore(Vec3 point,long expires) {}
    private final ArrayDeque<Spore> trail = new ArrayDeque<>();

    BallRules(ServerPlayer p, Element e) { super(p,e); }

    @Override double apply(String event, Vec3 at, Vec3 dir, LivingEntity target, double value) {
        if (event.equals("rolling")) speed = value;
        if (event.equals("roll_stop")) speed = 0;
        switch (coat) {
            case STEAM -> {
                if (event.equals("rolling") || event.equals("roll_cell")) {
                    var foot = BlockPos.containing(at.add(0,-.12,0));
                    if (foot.equals(previous)) break;
                    previous = foot;
                    var floor = world.getBlockState(foot);
                    boolean cold = p.isInWater() || floor.is(BlockTags.ICE) || floor.is(BlockTags.SNOW) || floor.is(Blocks.WATER);
                    frost = Math.min(4,frost + (cold ? 2 : speed >= 1.2 || ++dry%2 == 0 ? 1 : 0));
                } else if (frost >= 4 && (event.equals("impact") || event.equals("brake") && !foes(at,3.5).isEmpty())) {
                    frost = 0;
                    for (var a : foes(at,3.5)) { hit(a,3); a.igniteForSeconds(2); blind(a,40); }
                    burst(Motif.THERMAL_FLASH,at,3.5);
                }
            }
            case STORM -> {
                if (event.equals("rolling") && speed >= .55) pull(at,3.5,.32,true);
                if (event.equals("blast") && style().equals("rolling") && speed >= .55) {
                    InfusionActions.addCharge(p,1f);
                    return value * .5;
                }
                if (event.equals("bounce") || event.equals("impact")) {
                    boolean metal = false;
                    if (target != null) for (var piece : target.getArmorSlots())
                        metal |= piece.getDescriptionId().matches(".*[.](iron|golden|chainmail|netherite|copper)_.*");
                    if (target == null) {
                        var cell = BlockPos.containing(at);
                        metal = world.hasChunkAt(cell) && world.getBlockState(cell).getBlock().getDescriptionId().matches(".*(iron_|copper|lightning_rod|chain).*");
                    }
                    if ((metal || speed >= .55) && once(p,"rail",12)) {
                        InfusionActions.addCharge(p,1f);
                        int damage = metal ? 3 : 2;
                        foes(at,5).stream().limit(3).forEach(a -> arc(a,damage,10));
                    }
                }
            }
            case PULSE -> {
                if (now() >= comboUntil) combo = 0;
                if (event.equals("impact_bonus")) return value + 1.5*combo;
                if (event.equals("impact")) {
                    if (combo > 0) for (var other : foes(at,3)) if (other != target) push(other,at,.6,.1);
                    lift(p,combo > 0 ? .42 : .32);
                    if (combo == 3) { combo = 0; burst(Motif.ELASTIC_WAVE,at,3); break; }
                }
                if (event.equals("bounce") || event.equals("impact")) {
                    combo = Math.min(3,combo+1);
                    comboUntil = after(180);
                    burst(Motif.ELASTIC_WAVE,at);
                }
            }
            case LANTERN -> {
                if (event.equals("rolling")) walkLamp(at);
                if (event.equals("rolling") && (trail.isEmpty() || trail.getLast().point.distanceToSqr(at) >= .64)) {
                    if (trail.size() == 64) trail.removeFirst();
                    trail.addLast(new Spore(at,after(120)));
                }
                if (!trail.isEmpty() && event.equals("tick") && now()%8 == 0) {
                    while (!trail.isEmpty() && trail.getFirst().expires <= now()) trail.removeFirst();
                    if (!trail.isEmpty() && now()%16 == 0)
                        dispatchVisual(Motif.SPORE_BLOOM,trail.getLast().point,null,.6,.22,false);
                    for (var spore : trail) for (var a : nearby(spore.point,1.65)) {
                        if (friend(a) && once(a,"spores",60)) { effect(a,MobEffects.MOVEMENT_SPEED,40,0); a.heal(1); }
                        else if (enemy(a) && once(a,"pollen",12)) { slow(a,20,0); ElementCombat.afflict(p,a,a.position()); }
                    }
                }
            }
            case WATER -> {
                if (event.equals("drive") && p.isInWater()) {
                    pressure = true;
                    effect(p,MobEffects.WATER_BREATHING,40,0);
                    for (var a : foes(at,3)) if (a.position().subtract(at).normalize().dot(dir) < -.4) push(a,at,.65,.1);
                    return Math.max(1.15,value);
                }
                if (event.equals("brake") && (pressure || speed > .5)) {
                    pressure = false;
                    for (var a : foes(at,3.5)) { hit(a,2); slow(a,40,1); push(a,at,1,.15); }
                    burst(Motif.HYDRO_VORTEX,at,3.5);
                }
            }
            case AMBER -> {
                if (event.equals("impact_bonus") && heavy(target)) return value + 2;
                if (event.equals("impact") && direct(target)) {
                    if (heavy(target)) { slow(target,50,2); burst(Motif.CRYSTAL_CHIME,target.position()); }
                    else { stuck = target.getUUID(); until = after(36); }
                }
                if (stuck == null) break;
                var a = actor(stuck);
                if (!direct(a)) { stuck = null; break; }
                if (event.equals("rolling")) {
                    Vec3 goal = at.add(flat(dir).scale(.8));
                    if (until > now() && a.distanceToSqr(goal) < 25 && clear(a.position(),goal)
                            && world.noCollision(a,a.getBoundingBox().move(goal.subtract(a.position())))) {
                        move(a,goal.subtract(a.position()).scale(.8));
                        break;
                    }
                } else if (!(event.equals("bounce") || event.equals("brake") || event.equals("roll_stop") || now() >= until)) break;
                stuck = null;
                hit(a,3); push(a,at,1.25,.22); burst(Motif.CRYSTAL_CHIME,a.position());
            }
        }
        return value;
    }

    private void walkLamp(Vec3 at) {
        Vec3 old = lampPosition;
        lampPosition = at;
        if (old == null) return;
        double travel = old.distanceTo(at);
        if (travel > 6) { lampDistance=0; return; }
        lampDistance += travel;
        if (lampDistance < 4) return;
        lampDistance %= 4;
        Vec3 bulb = at.add(0,1,0);
        VariantObjects.stationary(p,VariantObjects.Style.DANDELION,lampSlot++%4,bulb,1,240);
        burst(Motif.LOTUS_LANTERN,bulb);
    }

    private boolean heavy(LivingEntity a) {
        return a == null || a instanceof Player || stuck != null || a.getBbWidth() > 1.6 || a.getBbHeight() > 2.4;
    }
}
