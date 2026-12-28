package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Bounded feather clusters: an outbound trace, attach, then one returning cut per cluster. */
final class FeatherFlights {
    private final List<Flight> active = new ArrayList<>(3);

    private static final class Volley {
        final Set<UUID> paid = new HashSet<>();
        int gain;
    }
    private static final class Flight {
        final int slots, cluster;
        final boolean barrage;
        final CombatTuning mod;
        final Volley volley;
        final Set<UUID> healed = new HashSet<>();
        final long born;
        Vec3 point, heading, offset;
        double remaining;
        long until;
        int stage, visual=-1; // 0 flight, 1 stuck, 2 returning
        long sent=Long.MIN_VALUE;
        boolean bounced;
        LivingEntity target;

        Flight(int cluster,int slots, boolean barrage, CombatTuning mod, Volley volley, long born, Vec3 point, Vec3 heading) {
            this.cluster = cluster; this.slots = slots; this.barrage = barrage; this.mod = mod; this.volley = volley;
            this.born = born; this.point = point; this.heading = heading;
            remaining = mod.radius(barrage ? 18 : 16);
            until = born + SpecialMotion.ticks(120);
        }
        void show(ServerPlayer owner,long now) {
            int next=OrganShaderFx.FEATHER_START+cluster*3+stage;
            if(visual!=next) hide(owner);
            else if(sent==now || stage==OrganShaderFx.STUCK && now-sent<4) return;
            if(OrganShaderFx.feather(owner,next,point,heading,Integer.bitCount(slots),stage,mod)) {
                sent=now;
                visual=next;
            }
        }
        void hide(ServerPlayer owner) {
            if(visual>=0)OrganShaderFx.stop(owner,visual);
            visual=-1;sent=Long.MIN_VALUE;
        }
    }

    int size() { return active.size(); }
    boolean stuck() { return active.stream().anyMatch(f -> f.stage == 1); }
    long oldest() { return active.isEmpty() ? Long.MAX_VALUE : active.get(0).born; }
    void evict(ServerPlayer owner) { if (!active.isEmpty()) active.remove(0).hide(owner); }
    void clear(ServerPlayer owner) { active.forEach(f->f.hide(owner));active.clear(); }
    void detach(ServerPlayer owner) {
        active.removeIf(f -> {
            if(f.stage==OrganShaderFx.STUCK)return false;
            f.hide(owner);
            return true;
        });
    }

    private int freeCluster() {
        int used=0;
        for(var flight:active)used |= 1<<flight.cluster;
        return Integer.numberOfTrailingZeros(~used);
    }

    void launch(ServerPlayer owner, int mask, boolean barrage, CombatTuning mod, long now) {
        Vec3 start = owner.getEyePosition();
        com.whitecloud233.modid.omniparticles.study.ArmsStudies.practice(owner,"wings",mod.radius(barrage ? 18 : 16));
        LivingEntity picked = CombatWorld.aimed(owner, mod.radius(barrage ? 18 : 16), .97);
        Vec3 aim = picked == null ? owner.getLookAngle() : CombatWorld.center(picked).subtract(start).normalize();
        int slots = Integer.bitCount(mask), clusters = barrage ? Math.min(3, slots) : 1;
        var volley = new Volley();
        for (int group = 0; group < clusters; group++) {
            int chunk = 0;
            for (int i = 0, m = (slots + clusters - group - 1) / clusters; i < m && mask != 0; i++) {
                int bit = Integer.lowestOneBit(mask);
                mask ^= bit; chunk |= bit;
            }
            if (active.size() >= 3) evict(owner);
            float turn = (float)((group - (clusters - 1) * .5) * .075);
            var flight=new Flight(freeCluster(),chunk,barrage,mod,volley,now,start,aim.yRot(turn));
            active.add(flight);
            flight.show(owner,now);
        }
    }

    void tick(ServerPlayer owner, long now) {
        for (var it = active.iterator(); it.hasNext();) {
            Flight f = it.next();
            if (f.until <= now) { f.hide(owner);it.remove(); continue; }
            if (f.stage == 0) {
                double step = Math.min(1.85, f.remaining);
                var hit = CombatWorld.sweep(owner, f.point, f.point.add(f.heading.scale(step)), .35, true, Set.of());
                if (hit.unloaded()) { f.hide(owner);it.remove(); continue; }
                if (f.mod.is(Element.LANTERN)) healPath(owner,f,hit.point());
                f.point = hit.point(); f.remaining -= step;
                LivingEntity target = hit.target();
                if (target != null) contact(owner, f, target);
                boolean solid = hit.wall() != null;
                if (f.mod.is(Element.PULSE) && !f.bounced && (solid || target != null)) {
                    LivingEntity other = CombatWorld.enemies(owner, f.point, 5).stream()
                            .filter(a -> a != target).findFirst().orElse(null);
                    if (other != null) f.heading = CombatWorld.center(other).subtract(f.point).normalize();
                    else if (solid) {
                        var normal = Vec3.atLowerCornerOf(hit.wall().getDirection().getNormal());
                        f.heading = f.heading.subtract(normal.scale(2 * f.heading.dot(normal)));
                    } else f.heading = f.heading.scale(-1);
                    f.bounced = true;
                    f.remaining = 5;
                    f.point = f.point.add(f.heading.scale(.4));
                } else if (solid || target != null || f.remaining <= .0001) {
                    f.stage = 1;
                    f.until = now + SpecialMotion.ticks(60)
                            + (f.mod.is(Element.AMBER) ? f.mod.duration(30) : 0);
                    f.target = target;
                    if (target != null) f.offset = f.point.subtract(target.position());
                }
            } else if (f.stage == 1) {
                if (f.target != null && f.target.isAlive() && f.target.level() == owner.level()) {
                    f.point = f.target.position().add(f.offset);
                }
            } else {
                Vec3 eye = owner.getEyePosition();
                double d = f.point.distanceTo(eye);
                if (d <= .12) { f.hide(owner);it.remove(); continue; }
                Vec3 next = f.point.lerp(eye, Math.min(1, 3.0/d));
                f.heading = next.subtract(f.point).normalize();
                f.point = next;
            }
            f.show(owner,now);
        }
    }

    private static void healPath(ServerPlayer owner, Flight shot, Vec3 end) {
        var bounds = new net.minecraft.world.phys.AABB(shot.point,end).inflate(1);
        for (var ally : owner.serverLevel().getEntitiesOfClass(LivingEntity.class,bounds)) {
            if (ally==owner || !ally.isAlive() || !OrganArsenal.friendly(owner,ally) || ally.getHealth()>=ally.getMaxHealth()
                    || shot.healed.size()>=16 || !CombatLinks.nearSegment(CombatWorld.center(ally),shot.point,end,1)
                    || !CombatWorld.clear(owner,shot.point,CombatWorld.center(ally)) || !shot.healed.add(ally.getUUID())) continue;
            ally.heal(Integer.bitCount(shot.slots)*1.5f*shot.mod.strength());
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,shot.mod.duration(40),0),owner);
        }
    }

    private static void contact(ServerPlayer owner, Flight shot, LivingEntity target) {
        int slots = Integer.bitCount(shot.slots);
        if (shot.bounced) {
            CombatWorld.coated(owner,target,"wings_bounce",1.2f*shot.mod.strength(),shot.point,true,true,shot.mod);
            return;
        }
        boolean paid;
        if (shot.barrage) {
            float power = .9f * slots + (shot.volley.paid.contains(target.getUUID()) ? 0 : .9f);
            paid = CombatWorld.coated(owner,target,"wings_feather",power,shot.point,true,true,shot.mod);
            if (paid) shot.volley.paid.add(target.getUUID());
        } else paid = CombatWorld.coated(owner,target,"wings_feather",2f*slots,shot.point,true,false,shot.mod);
        if (!paid) return;
        int gain = shot.barrage ? Math.min(140 - shot.volley.gain, 15 * slots) : 15 * slots;
        if (gain > 0) { ElementSurplus.creditCombat(owner, gain, false); shot.volley.gain += gain; }
        if (shot.mod.is(Element.STEAM)) {
            if ((shot.slots & 0x55555) != 0) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,shot.mod.duration(60),2));
            if ((shot.slots & 0xaaaaa) != 0) target.setSecondsOnFire(Math.max(1,Math.round(2*shot.mod.strength())));
        }
        if (shot.mod.is(Element.AMBER) || shot.mod.is(Element.WATER) && owner.isInWaterOrRain()) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, shot.mod.duration(60), 1));
        }
    }

    void recall(ServerPlayer owner, CombatTuning current, long now) {
        var struck = new HashMap<UUID, Integer>();
        Vec3 eye = owner.getEyePosition();
        Set<UUID> exclude = new HashSet<>(), gathered = new HashSet<>();
        Vec3 core = CombatLinks.core(owner);
        var extracted = new HashMap<LivingEntity,Integer>();
        if (current.is(Element.STORM)) electricGrid(owner,current);
        for (Flight f : active) {
            if (f.stage == 2) continue;
            boolean crosses = CombatLinks.crosses(core,f.point,eye);
            if (current.is(Element.AMBER) && f.target != null) {
                extracted.merge(f.target,Math.min(3,Integer.bitCount(f.slots)),(a,b) -> Math.min(3,a+b));
            }
            exclude.clear();
            for (int i = 0; i < 8; i++) {
                var trace = CombatWorld.sweep(owner, f.point, eye, .6, false, exclude);
                LivingEntity a = trace.target();
                if (a == null) break;
                exclude.add(a.getUUID());
                if (crosses && !gathered.contains(a.getUUID()) && CombatLinks.gather(owner,a,core,.45,false))
                    gathered.add(a.getUUID());
                int seen = struck.getOrDefault(a.getUUID(),0);
                if (seen >= 2) continue;
                if (CombatWorld.coated(owner,a,"wings_recall",2,trace.point(),false,true,f.mod))
                    struck.put(a.getUUID(), seen+1);
            }
            Vec3 vector=eye.subtract(f.point).normalize();
            OrganShaderFx.gust(owner,owner.position(),vector.scale(-1),1,f.point,OrganShaderFx.RECALL_ARC,current);
            f.stage=OrganShaderFx.RECALLING; f.target=null; f.heading=vector;
            f.show(owner,now);
            f.until = now + Math.min(23, Math.max(2, (long)Math.ceil(f.point.distanceTo(eye)/3) + 1));
        }
        for (var entry : extracted.entrySet()) {
            LivingEntity host = entry.getKey();
            if (host.level()!=owner.level() || !host.isAlive()) continue;
            for (var enemy : CombatWorld.enemies(owner,host.position(),2))
                CombatWorld.coated(owner,enemy,"wings_crystal",entry.getValue()*current.strength(),host.position(),false,true,current);
        }
        ElementSurplus.creditCombat(owner, Math.min(100, 20 * struck.size()), false);
    }

    private void electricGrid(ServerPlayer p, CombatTuning coat) {
        var seen = new HashSet<UUID>();
        var anchors = active.stream().filter(f -> f.stage == OrganShaderFx.STUCK).map(f -> f.point).toList();
        for (int i=0; i<anchors.size(); i++) for (int j=i+1; j<anchors.size(); j++) {
            Vec3 start=anchors.get(i), end=anchors.get(j);
            if (!CombatWorld.clear(p,start,end)) continue;
            OrganShaderFx.beam(p,start,end,OrganShaderFx.LIGHTNING,1,coat);
            for (int k=0;k<8;k++) {
                var trace=CombatWorld.sweep(p,start,end,.8,false,seen);
                var enemy=trace.target();
                if (enemy==null) break;
                seen.add(enemy.getUUID());
                if (CombatWorld.coated(p,enemy,"wings_grid",2.5f*coat.strength(),trace.point(),false,true,coat))
                    enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,coat.duration(12),6),p);
            }
        }
    }
}
