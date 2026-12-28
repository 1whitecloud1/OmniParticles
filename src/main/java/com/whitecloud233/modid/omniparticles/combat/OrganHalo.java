package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Worn prisms, reserved marks, and a deployed ring use exactly the same numbered inventory. */
final class OrganHalo {
    private static final String NAME = "halo";
    private static final class Mark {
        final LivingEntity target;
        final int visual;
        int slots, power, pulse;
        long born, end, next, visualSent=Long.MIN_VALUE;
        CombatTuning mod;
        boolean heal, beamBonus;
        boolean active(ServerPlayer owner, long now) {
            return !heal && now < Math.min(end,born+40) && CombatWorld.canHit(owner,target,false);
        }
        Mark(LivingEntity target,int visual) { this.target=target;this.visual=visual; }
    }
    private static final class Ring {
        final Vec3 at;
        final CombatTuning cast;
        final long born, until;
        int slots;
        boolean guard;
        long next;
        Ring(Vec3 at, CombatTuning mod, int slots, boolean guard, long now) {
            this.at = at; this.cast = mod; this.slots = slots; this.guard = guard;this.born=now;
            until = now + SpecialMotion.ticks(120);
            next = now + SpecialMotion.ticks(24);
        }
    }
    private final IntSupplier foreignSlots;
    private OrganSlots slots;
    private Ring ring;
    private boolean guard;
    private long assistDue;
    long equippedAt=-1, shotAt=-1, blockAt=-1, volleyAt=-1;
    int alternation;
    Vec3 alertDirection=Vec3.ZERO;
    private final ArrayList<Mark> marks = new ArrayList<>(3);
    private final Map<UUID, Long> bumped = new HashMap<>();

    OrganHalo(IntSupplier foreignSlots) { this.foreignSlots=foreignSlots; }

    boolean equipped() { return slots != null; }
    boolean guarding() { return ring == null ? guard : ring.guard; }
    boolean deployed() { return ring != null; }
    int free() { return slots == null ? -1 : slots.free(); }
    int max() { return slots == null ? 0 : slots.maximum(); }
    int objects() { return marks.size() + (ring == null ? 0 : 1); }
    int marking() { return marks.size(); }
    long oldest() { return marks.isEmpty() ? Long.MAX_VALUE : marks.get(0).born; }

    void equip(ServerPlayer owner, long now) {
        if (slots != null) return;
        var mod = CombatTuning.now(owner);
        slots = new OrganSlots(mod.overdrive() ? 9 : 6, now);
        equippedAt=now; shotAt=blockAt=volleyAt=-1;alternation=0;alertDirection=Vec3.ZERO;
        if (ring != null) slots.take(slots.count(),now);
        guard = ring != null && ring.guard;
        MorphResources.attach(owner,NAME);
    }

    void detach(ServerPlayer owner, boolean full) {
        for (var mark : marks) {
            hide(owner,mark);
            if (ring!=null)ring.slots |= mark.slots;
        }
        marks.clear(); bumped.clear(); slots = null; assistDue = 0;
        if (full && ring!=null) { OrganShaderFx.stop(owner,OrganShaderFx.HALO_RING); ring=null; }
        MorphResources.detach(owner,NAME);
    }

    void evict(ServerPlayer owner) {
        if (marks.isEmpty()) return;
        Mark mark=marks.remove(0);
        hide(owner,mark);
        give(mark.slots);
    }

    private Mark newMark(LivingEntity target) {
        int used=0;
        for(var mark:marks)used|=1<<(mark.visual-OrganShaderFx.PRISM_START);
        return new Mark(target,OrganShaderFx.PRISM_START+Integer.numberOfTrailingZeros(~used));
    }

    private static void show(ServerPlayer owner,Mark mark,long now) {
        boolean moving=mark.target.getDeltaMovement().lengthSqr()>.0001;
        if(mark.visualSent!=Long.MIN_VALUE && now-mark.visualSent<(moving?1:4))return;
        var phase=mark.mod.is(Element.AMBER)&&!mark.heal?OrganShaderFx.RESONANCE:OrganShaderFx.ORBIT;
        if(OrganShaderFx.prism(owner,mark.visual,mark.target.position(),mark.target.getBbHeight(),
            Integer.bitCount(mark.slots),phase,mark.mod))mark.visualSent=now;
    }

    private static void hide(ServerPlayer owner,Mark mark) {
        if(mark.visualSent!=Long.MIN_VALUE)OrganShaderFx.stop(owner,mark.visual);
        mark.visualSent=Long.MIN_VALUE;
    }

    private static void show(ServerPlayer owner,Ring field,long now) {
        if(now<field.until)OrganShaderFx.ward(owner,field.at,field.cast.radius(4),
            Integer.bitCount(field.slots),field.guard,field.until-now,field.until-field.born,field.cast);
    }

    private void give(int bits) {
        if (ring != null) ring.slots |= bits;
        else if (slots != null) slots.give(bits);
    }

    boolean consumeMark(ServerPlayer p, LivingEntity target) {
        for (var mark : marks) {
            if (mark.target == target && mark.beamBonus && mark.active(p,SpecialMotion.now(p))) {
                mark.beamBonus = false;
                OrganShaderFx.beam(p,p.position(),target.position(),OrganShaderFx.VOLLEY,1,mark.mod);
                return true;
            }
        }
        return false;
    }

    Vec3 steer(ServerPlayer p, Vec3 start, Vec3 aim, double reach) {
        if (guarding()) return aim;
        double best=.995;
        Vec3 result=aim;
        for (var mark : marks) {
            if (!mark.active(p,SpecialMotion.now(p))) continue;
            Vec3 eye=mark.target.getEyePosition(), delta=eye.subtract(start);
            double score=delta.normalize().dot(aim);
            if (score>best && delta.lengthSqr()<=reach*reach && CombatWorld.clear(p,start,eye)) {
                best=score;
                result=delta.normalize();
            }
        }
        return result;
    }

    void toggle(ServerPlayer owner, CombatCooldowns cd, long now) {
        if (slots == null || !cd.ready(owner,"halo_mode")) return;
        cd.startTicks(owner,"halo_mode",SpecialMotion.ticks(10));
        guard = !guard;
        if(ring!=null) {ring.guard=guard;show(owner,ring,now);}
        CombatCooldowns.notice(owner,guard ? "combat.omniparticles.halo.guard" : "combat.omniparticles.halo.attack");
        CombatFx.sound(owner,owner.position(),SoundEvents.AMETHYST_BLOCK_CHIME,.65f,guard?.85f:1.35f);
    }

    void deploy(ServerPlayer owner, CombatCooldowns cd, long now, Vec3 aimedCore) {
        if (slots == null || slots.free()==0 || ring != null || !cd.ready(owner,"deploy_ring")) return;
        var mod = CombatTuning.now(owner);
        cd.startTicks(owner,"deploy_ring",SpecialMotion.ticks(120));
        ring = new Ring(aimedCore == null ? owner.position().add(0,.18,0) : aimedCore,
                mod,slots.take(9,now),guard,now);
        show(owner,ring,now);
        CombatFx.sound(owner,ring.at,SoundEvents.BEACON_ACTIVATE,.55f,1.65f);
    }

    void recall(ServerPlayer owner) {
        if (ring == null) return;
        Ring restoring = ring; ring = null;
        OrganShaderFx.stop(owner,OrganShaderFx.HALO_RING);
        if (slots != null) slots.give(restoring.slots);
        CombatFx.sound(owner,owner.position(),SoundEvents.BEACON_DEACTIVATE,.5f,1.65f);
    }

    void mark(ServerPlayer owner, CombatCooldowns cd, long now) {
        if (slots == null || slots.free()==0 || ring != null) return;
        var mod = CombatTuning.now(owner);
        LivingEntity target = CombatWorld.aimed(owner,mod.radius(18),.96);
        if (target == null) {
            if (cd.ready(owner,"prism_mark") && com.whitecloud233.modid.omniparticles.study.ArmsStudies.practice(owner,"halo",mod.radius(18))) {
                cd.startTicks(owner,"prism_mark",SpecialMotion.ticks(60));
                shotAt = now;
            }
            return;
        }
        var group = marks.stream().filter(mark -> mark.target == target && !mark.heal).findFirst().orElse(null);
        int room = group == null ? (marks.size() < 3 ? 3 : 0) : 3 - Integer.bitCount(group.slots);
        if (room <= 0 || !cd.ready(owner,"prism_mark")) return;
        if(group==null) {group=newMark(target); marks.add(group);}
        else hide(owner,group);
        int stolen = slots.take(room,now);
        group.slots |= stolen; group.power = Integer.bitCount(stolen);
        group.born = now;
        group.beamBonus = true;
        shotAt=now;
        group.end = now + (mod.is(Element.AMBER) ? mod.duration(90) : SpecialMotion.ticks(60));
        group.pulse = 1;
        group.next = now + SpecialMotion.ticks(20);
        group.mod = mod;
        cd.startTicks(owner,"prism_mark",SpecialMotion.ticks(60));
        show(owner,group,now);
        CombatFx.sound(owner,owner.position(),SoundEvents.AMETHYST_BLOCK_CHIME,.7f,1.2f);
    }

    void volley(ServerPlayer owner, CombatCooldowns cd, long now) {
        if (slots == null || slots.free()==0 || ring != null || !cd.ready(owner,"prism_volley")) return;
        var mod = CombatTuning.now(owner);
        var target = CombatWorld.aimed(owner,mod.radius(22),.95);
        Vec3 start = owner.getEyePosition(), end = start.add(owner.getLookAngle().scale(14));
        if (target == null && !CombatWorld.loaded(owner,start,end)) return;
        Vec3 point = target != null ? CombatWorld.center(target) : CombatWorld.blockClip(owner,start,end).getLocation();
        cd.startTicks(owner,"prism_volley",SpecialMotion.ticks(150));
        volleyAt=now;
        int n = Integer.bitCount(slots.take(9,now));
        if (target == null) point = point.lerp(start,.005);
        float damage = Math.min(3f*n,8f + 1.2f*n);
        int paid = 0;
        for (var a : CombatWorld.enemies(owner,point,mod.radius(4))) {
            if (hit(owner,a,damage,"halo_volley",point,mod,false,false)) paid++;
        }
        if (paid > 0) ElementSurplus.creditCombat(owner,25 * Math.min(6,n),true);
        OrganShaderFx.beam(owner,owner.position(),target==null?point:target.position(),
            OrganShaderFx.VOLLEY,n,mod);
        CombatFx.sound(owner,point,SoundEvents.AMETHYST_BLOCK_RESONATE,.8f,.8f);
    }

    boolean intercept(ServerPlayer owner, LivingEntity protectedActor, Projectile shot, long now) {
        if ((slots == null && ring == null) || !OrganProjectiles.hostile(owner,shot) || shot.getOwner() == null) return false;
        boolean defend = guarding();
        var mod = ring != null ? ring.cast : CombatTuning.now(owner);
        Vec3 center = ring != null ? ring.at : owner.position().add(0,.25,0), target = CombatWorld.center(protectedActor);
        if (ring != null && (now >= ring.until || target.distanceToSqr(center) > Math.pow(mod.radius(4),2))) return false;
        if (protectedActor != owner && (!defend || !OrganArsenal.friendly(owner,protectedActor)
                || target.distanceToSqr(center) > Math.pow(mod.radius(5),2)
                || !CombatWorld.clear(owner,center,target))) return false;
        if (!defend && SpecialMotion.faces(owner,shot.getOwner().position(),.35)) return false;
        if (ring == null) {
            if (slots.take(1,now) == 0) return false;
        } else {
            if (ring.slots == 0) return false;
            ring.slots ^= Integer.lowestOneBit(ring.slots);
        }
        Vec3 impact=shot.position(), at=ring==null?owner.position():ring.at;
        var attacker=shot.getOwner();
        blockAt=now; alertDirection=impact.subtract(owner.position()).normalize();
        if (protectedActor == owner) com.whitecloud233.modid.omniparticles.study.ArmsStudies.blocked(owner,alertDirection);
        OrganProjectiles.stop(owner,shot,defend && mod.is(Element.PULSE));
        OrganShaderFx.beam(owner,at,impact,OrganShaderFx.PARRY,1,mod);
        if(slots!=null && foreignSlots.getAsInt()+objects()<OrganArsenal.PROXY_LIMIT)
            OrganShaderFx.prism(owner,-1,impact,2,1,OrganShaderFx.DEFLECTION,mod);
        if(mod.is(Element.STORM) && attacker instanceof LivingEntity enemy && enemy.position().distanceToSqr(at)<=256
                && CombatRelations.eligible(owner,enemy,false) && CombatWorld.clear(owner,at,CombatWorld.center(enemy)))
            OrganShaderFx.beam(owner,at,enemy.position(),OrganShaderFx.LIGHTNING,1,mod);
        if(ring!=null)show(owner,ring,now);
        CombatFx.sound(owner,impact,SoundEvents.AMETHYST_BLOCK_CHIME,.75f,1.8f);
        ElementSurplus.creditCombat(owner,25,false);
        return true;
    }

    boolean shield(ServerPlayer owner, LivingEntity target, long now) {
        for (var it = marks.iterator(); it.hasNext();) {
            var mark = it.next();
            if (mark.heal && now < mark.end && mark.target == target && target.level() == owner.level()) {
                give(mark.slots); it.remove();
                hide(owner,mark);
                return true;
            }
        }
        return false;
    }

    void assist(ServerPlayer owner, LivingEntity actor, long now) {
        if (slots == null || slots.free() == 0 || ring != null || now < assistDue
                || !CombatRelations.eligible(owner,actor,true)) return;
        assistDue = now + SpecialMotion.ticks(18);
        shotAt=now; if(CombatTuning.now(owner).is(Element.STEAM))alternation^=1;
        slots.take(1,now);
        var mod = CombatTuning.now(owner);
        if (hit(owner,actor,2.5f,"halo_assist",CombatWorld.center(actor),mod,true,true)) {
            ElementSurplus.creditCombat(owner,15,false);
        }
    }

    private static boolean hit(ServerPlayer owner, LivingEntity actor, float amount, String skill, Vec3 at,
                               CombatTuning mod, boolean aimed, boolean independent) {
        if (mod.is(Element.LANTERN) && actor.isInvertedHealAndHarm()) amount *= 1f+.4f*mod.strength();
        boolean paid = CombatWorld.coated(owner,actor,skill,amount,at,aimed,independent,mod);
        if (paid && mod.is(Element.WATER)) actor.clearFire();
        return paid;
    }

    void tick(ServerPlayer owner, long now) {
        Ring field = ring;
        if (field != null) {
            if (now >= field.until || !CombatWorld.loaded(owner,field.at,field.at)) recall(owner);
            else {
                if(now%4==0)show(owner,field,now);
                if (field.slots != 0 && now >= field.next) {
                    field.next = now + SpecialMotion.ticks(24);
                    var targets = CombatWorld.enemies(owner,field.at,field.cast.radius(4));
                    if (!targets.isEmpty()) {
                        var target = targets.get(0);
                        hit(owner,target,2.5f,"halo_ring",field.at,field.cast,false,false);
                        if (field.cast.is(Element.PULSE))
                            for (var a : targets) CombatWorld.push(a,field.at,.8*field.cast.strength(),.15);
                    }
                }
            }
        }
        if (slots == null) return;
        var mod = CombatTuning.now(owner);
        int assigned = 0;
        for (var it = marks.iterator(); it.hasNext();) {
            var mark = it.next();
            if (!mark.target.isAlive() || mark.target.level() != owner.level() || mark.end < now) {
                it.remove(); hide(owner,mark);give(mark.slots);continue;
            }
            show(owner,mark,now);
            if (!mark.heal && mark.pulse <= 3 && now >= mark.next && now <= mark.born + SpecialMotion.ticks(60)) {
                // Accumulate in the source's 30 Hz clock before rounding, so
                // 20/40/60 steps become 14/27/40 rather than 14/28/42.
                mark.next = mark.born + SpecialMotion.ticks(++mark.pulse * 20);
                if (hit(owner,mark.target,1.2f*mark.power,"halo_mark",CombatWorld.center(mark.target),mark.mod,true,false))
                    ElementSurplus.creditCombat(owner,15,false);
            }
            if(mark.end==now) {it.remove();hide(owner,mark);give(mark.slots);}
            else assigned |= mark.slots;
        }
        slots.advance(mod.overdrive()?9:6,assigned,ring != null,now,SpecialMotion.ticks(mod.stage()>=2?60:75));
        Vec3 at = owner.position().add(0,.2,0);
        if (now % 4 == 0 && ring == null && slots.free() != 0) {
            bumped.values().removeIf(until -> until <= now);
            for (var actor : CombatWorld.enemies(owner,at,mod.radius(guard?4:3.5))) {
                if (bumped.containsKey(actor.getUUID()) || !guard && (!(actor instanceof Creeper)
                        || SpecialMotion.faces(owner,actor.position(),.35))) continue;
                slots.take(1,now);
                bumped.put(actor.getUUID(),now+SpecialMotion.ticks(45));
                blockAt=now;alertDirection=actor.position().subtract(owner.position()).normalize();
                if (hit(owner,actor,2,"halo_intercept",at,mod,false,false))
                    CombatWorld.push(actor,at,1.2,.16);
                break;
            }
        }
        if (mod.is(Element.WATER) && now % 16 == 0) {
            owner.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,40));
            owner.clearFire();
        } else if (mod.is(Element.LANTERN) && now % 20 == 0 && marks.size()<3 && slots.free()!=0 && ring==null) {
            double r = mod.radius(8);
            var allies = owner.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(r),
                    a -> a.isAlive() && OrganArsenal.friendly(owner,a) && a.getHealth() < .7*a.getMaxHealth()
                            && CombatWorld.center(a).distanceToSqr(at) <= r*r && CombatWorld.clear(owner,at,CombatWorld.center(a))
                            && marks.stream().noneMatch(m -> m.target == a));
            allies.stream().min(Comparator.comparingDouble(a -> a.getHealth()/a.getMaxHealth())).ifPresent(ally -> {
                ally.heal(1.5f*mod.strength());
                Mark shield=newMark(ally);
                shield.born = now; shield.end = now+20; shield.slots=slots.take(1,now); shield.heal=true; shield.mod=mod;
                marks.add(shield);show(owner,shield,now);
            });
        }
    }
}
