package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import java.util.ArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Timed claw poses: charging is cancelable; an accepted slam has exactly one scheduled impact. */
final class OrganClaw {
    private static final String NAME = "claw";
    static final int READY=0, CHARGE=1, SWEEP=2, SLAM=3, LEAP=4, HOOK=5, RECOIL=6;
    private record Later(long due, Vec3 point, Vec3 aim, CombatTuning tuning) {}
    private record Bolt(long due, LivingEntity target, CombatTuning tuning) {}
    final ClawGroundFx groundFx=new ClawGroundFx();
    private final ArrayList<Bolt> bolts=new ArrayList<>();
    private final ArrayList<Later> aftershocks = new ArrayList<>(2);
    private boolean equipped, landed;
    private int phase;
    private long since, safe, launchUntil;
    private Vec3 aim = Vec3.ZERO;
    private CombatTuning armed;
    long equippedAt=-1, hitAt=-1;
    int windup, altMode;
    Vec3 visualAim=new Vec3(0,0,1);

    boolean equipped() { return equipped; }
    int phase() { return equipped ? phase : -1; }
    long since() { return since; }
    boolean launching(long now) { return equipped && launchUntil>now; }

    void equip(ServerPlayer player, long now) {
        if (equipped) return;
        equipped=true; phase=READY; since=now;
        equippedAt=now; hitAt=-1;windup=altMode=0;visualAim=player.getLookAngle();
        MorphResources.attach(player,NAME);
    }
    void detach(ServerPlayer player, boolean clear) {
        equipped=false; phase=READY; safe=launchUntil=0; armed=null;
        if(clear) {
            aftershocks.clear();bolts.clear();groundFx.clear(player);
        }
        MorphResources.detach(player,NAME);
    }
    void cancel(long now) {
        if (phase==CHARGE) { phase=READY; since=now; }
    }
    void bodyChanged(long now) {
        phase=READY; since=now; safe=launchUntil=0; armed=null;
    }

    void charge(ServerPlayer owner, CombatCooldowns cd, long now) {
        if (equipped && (phase==READY || phase==LEAP) && !cd.cooling(owner,"claw_slam")) {
            since=now; phase=CHARGE;
            visualAim=owner.getLookAngle();windup=0;
        }
    }

    boolean slam(ServerPlayer owner, CombatCooldowns cd, long now) {
        if (phase!=CHARGE || now-since<SpecialMotion.ticks(18) || !cd.ready(owner,"claw_slam")) return false;
        cd.startTicks(owner,"claw_slam",SpecialMotion.ticks(120));
        landed=false; armed=CombatTuning.now(owner); aim=SpecialMotion.forward(owner);
        phase=SLAM; since=now;
        altMode=1; visualAim=owner.getLookAngle();
        CombatFx.sound(owner,owner.position(),SoundEvents.IRON_GOLEM_ATTACK, .6f,.56f);
        return true;
    }

    void sweep(ServerPlayer owner, CombatCooldowns cd, long now) {
        if (!equipped || !(phase==READY || phase==CHARGE || phase==LEAP) || !cd.ready(owner,"claw_sweep")) {
            cancel(now);
            return;
        }
        cd.startTicks(owner,"claw_sweep",SpecialMotion.ticks(24));
        windup=phase==CHARGE?(int)Math.min(18,(now-since)*1.5):0;
        phase=SWEEP; since=now;
        altMode=0; visualAim=owner.getLookAngle();
        Vec3 at=owner.position().add(0,.35,0), front=SpecialMotion.forward(owner);
        var mod=CombatTuning.now(owner);
        double reach=mod.radius(5);
        var paid = new ArrayList<LivingEntity>();
        com.whitecloud233.modid.omniparticles.study.ArmsStudies.practice(owner,"claw",reach);
        for (var target : CombatWorld.enemies(owner,at,reach)) {
            if (front.dot(SpecialMotion.flat(CombatWorld.center(target).subtract(at))) < .17
                    || !CombatWorld.clear(owner,owner.getEyePosition(),CombatWorld.center(target))) continue;
            if (CombatWorld.coated(owner,target,"claw_sweep",4.5f,at,true,false,mod)) {
                CombatWorld.push(target,at,.9,.18); paid.add(target);
                if (mod.is(Element.STEAM)) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,mod.duration(90),2));
            }
        }
        if (mod.is(Element.PULSE)) {
            int count=0;
            for (var shot : owner.serverLevel().getEntitiesOfClass(Projectile.class,new AABB(at,at).inflate(4),
                    p -> OrganProjectiles.hostile(owner,p) && p.position().distanceToSqr(at)<=16
                            && front.dot(SpecialMotion.flat(p.position().subtract(at)))>.17)) {
                if (count++ == 32) break;
                OrganProjectiles.stop(owner,shot,true);
            }
        }
        if (!paid.isEmpty()) {
            CombatLinks.spread(owner,paid,mod,now);
            ElementSurplus.creditCombat(owner,Math.min(100,25*paid.size()),false);
            hitAt=now;
        }
        OrganShaderFx.slash(owner,owner.position(),front,reach,null,OrganShaderFx.SWEEP,mod);
        CombatFx.sound(owner,at,SoundEvents.PLAYER_ATTACK_SWEEP,.85f,.63f);
    }

    void secondary(ServerPlayer owner, CombatCooldowns cd, boolean leap, long now) {
        if (!equipped || phase!=READY) return;
        var mod=CombatTuning.now(owner);
        Vec3 origin=owner.position(), at=origin.add(0,.25,0), front=SpecialMotion.forward(owner);
        LivingEntity target = !leap && owner.getLookAngle().y > -.45
                ? CombatWorld.aimed(owner,mod.radius(7),.95) : null;
        boolean heavy = target != null && (target instanceof EnderDragon || target instanceof WitherBoss || target.getMaxHealth()>=50);
        if ((target==null || heavy) && !SpecialMotion.allowed(owner) || !cd.ready(owner,"claw_secondary")) return;
        cd.startTicks(owner,"claw_secondary",SpecialMotion.ticks(60)); since=now;
        visualAim=owner.getLookAngle();
        if (target != null) {
            phase=HOOK;
            Vec3 end=CombatWorld.center(target), visualEnd=target.position();
            hitAt=now;visualAim=target.getEyePosition().subtract(owner.getEyePosition()).normalize();
            if (CombatWorld.coated(owner,target,"claw_hook",3,end,true,false,mod)) {
                if (heavy) {
                    Vec3 desired=target.position().add(SpecialMotion.flat(owner.position().subtract(target.position())).scale(2));
                    Vec3 safeTo=SpecialMotion.sweep(owner,owner,owner.position(),desired);
                    SpecialMotion.place(owner, safeTo);
                    owner.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,SpecialMotion.ticks(15)));
                } else if (!(target instanceof net.minecraft.world.entity.player.Player)) {
                    Vec3 start=target.position();
                    Vec3 desired=owner.position().add(front.scale(2));
                    Vec3 landing=SpecialMotion.sweep(owner,target,start,desired);
                    SpecialMotion.place(target,landing);
                    if (landing.distanceToSqr(start)>.01) CombatLinks.pulled(owner,target);
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,SpecialMotion.ticks(30),2));
                }
            }
            OrganShaderFx.slash(owner,origin,visualEnd.subtract(origin),mod.radius(7),
                visualEnd,OrganShaderFx.HOOK,mod);
            CombatFx.sound(owner,at,SoundEvents.TRIDENT_THROW,.65f,.82f);
        } else {
            phase=LEAP; safe=now+SpecialMotion.ticks(90); launchUntil=now+SpecialMotion.ticks(9);
            burst(owner,at,mod,3.5,2.5f,"claw_leap",.7,.2);
            SpecialMotion.velocity(owner,front.scale(.72).add(0,.88+(mod.is(Element.PULSE)?.24*mod.strength():0),0));
            OrganShaderFx.slam(owner,origin,front,mod.radius(3.5),OrganShaderFx.LEAP,mod);
            CombatFx.sound(owner,at,SoundEvents.IRON_GOLEM_ATTACK,.7f,.9f);
        }
    }

    private static int burst(ServerPlayer owner,Vec3 at,CombatTuning mod,double radius,float damage,
                             String skill,double strength,double lift) {
        int paid=0;
        for (var target:CombatWorld.enemies(owner,at,mod.radius(radius))) {
            if (CombatWorld.coated(owner,target,skill,damage,at,false,false,mod)) {
                CombatWorld.push(target,at,strength,lift); paid++;
            }
        }
        return paid;
    }

    private void impact(ServerPlayer owner,long now) {
        Vec3 origin=owner.position(), at=origin.add(0,.22,0);
        hitAt=now;
        CombatTuning mod=armed;
        double radius=mod.radius(5.5+(mod.is(Element.WATER)?.5*mod.strength():0));
        double inner = mod.radius(3);
        Vec3 core = CombatLinks.core(owner);
        int paid=0;
        for (var target:CombatWorld.enemies(owner,at,radius)) {
            float amount=target.position().distanceToSqr(at)<=inner*inner?9f:5.5f;
            if (CombatWorld.coated(owner,target,"claw_slam",amount,at,false,false,mod)) {
                paid++;
                double strength=mod.is(Element.WATER)?.5+.9*mod.strength():.5;
                if (!CombatLinks.gather(owner,target,core,strength,true)) CombatWorld.push(target,at,strength,.55);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,SpecialMotion.ticks(36),3));
                if (mod.is(Element.WATER)) target.clearFire();
                if (mod.is(Element.STEAM)) target.setSecondsOnFire(3);
                if(mod.is(Element.STORM) && bolts.size()<48)
                    bolts.add(new Bolt(now+SpecialMotion.ticks(9),target,mod));
            }
        }
        if (paid>0) ElementSurplus.creditCombat(owner,Math.min(200,40*paid),true);
        if (mod.overdrive()) {
            if (aftershocks.size()>=2) aftershocks.remove(0);
            aftershocks.add(new Later(now+SpecialMotion.ticks(12),origin,aim,mod));
        }
        OrganShaderFx.slam(owner,origin,aim,radius,mod.is(Element.WATER)?OrganShaderFx.TSUNAMI:OrganShaderFx.IMPACT,mod);
        groundFx.add(owner,origin,aim,mod,now);
        CombatFx.sound(owner,at,SoundEvents.GENERIC_EXPLODE,.75f,.72f);
    }

    void tick(ServerPlayer owner,long now) {
        groundFx.tick(owner,now);
        for(var it=bolts.iterator();it.hasNext();) {
            var bolt=it.next();
            if(now<bolt.due())continue;
            it.remove();
            if(CombatRelations.eligible(owner,bolt.target(),false)
                    && CombatWorld.clear(owner,owner.position(),CombatWorld.center(bolt.target())))
                OrganShaderFx.beam(owner,owner.position(),bolt.target().position(),OrganShaderFx.LIGHTNING,1,bolt.tuning());
        }
        for (var it=aftershocks.iterator();it.hasNext();) {
            Later hit=it.next();
            if (now<hit.due()) continue;
            it.remove();
            if (CombatWorld.loaded(owner,hit.point(),hit.point())) {
                burst(owner,hit.point().add(0,.22,0),hit.tuning(),6.5,3.5f,"claw_aftershock",.4,.15);
                OrganShaderFx.slam(owner,hit.point(),hit.aim(),hit.tuning().radius(6.5),
                    OrganShaderFx.AFTERSHOCK,hit.tuning());
            }
        }
        if (!equipped) return;
        long age=now-since;
        if (phase==SLAM) {
            if (!landed && age>=SpecialMotion.ticks(8)) { landed=true; impact(owner,now); }
            if (age>=SpecialMotion.ticks(18)) { phase=RECOIL; since=now; armed=null; }
        } else if (phase==LEAP && (age>=SpecialMotion.ticks(60) || now>=launchUntil && owner.onGround())
                || phase==RECOIL && age>=SpecialMotion.ticks(12)
                || phase==SWEEP && age>=SpecialMotion.ticks(10)
                || phase==HOOK && age>=SpecialMotion.ticks(18)) {
            phase=READY; since=now;
        }
    }

    float defend(ServerPlayer owner,DamageSource hit,float amount,long now) {
        if (!equipped) return amount;
        if (hit.is(DamageTypes.FALL) && safe>now) { safe=launchUntil=0; return 0; }
        return (phase==CHARGE||phase==SLAM) && OrganArsenal.frontStrike(hit)
                && hit.getEntity()!=null && SpecialMotion.faces(owner,hit.getEntity().position(),.25) ? amount*.5f : amount;
    }
}
