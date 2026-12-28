package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.study.StudySamples;
import com.whitecloud233.modid.omniparticles.study.PracticeTarget;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** One caster's ray, consecutive contact and owner-only brittle marks. */
final class Deconstruction {
    private record Mark(int stacks,long until,int slot,boolean extended) {}
    void extend(UUID actor, long now) {
        marks.computeIfPresent(actor, (id, mark) -> mark.until <= now || mark.extended ? mark
                : new Mark(mark.stacks, mark.until + 20, mark.slot, true));
    }
    private final Map<UUID,Mark> marks=new HashMap<>();
    private Map<UUID,Integer> progress=Map.of();
    private final DeconstructVisual visual=new DeconstructVisual();
    private long pulseAt,legalAt;
    private boolean channel,pulsed;
    private UUID lesson;
    private int nextMarkSlot=19000;

    boolean beaming(){return channel;}
    boolean marked(UUID target,long now){var mark=marks.get(target);return mark!=null&&mark.until>now&&mark.stacks>0;}
    void press(ServerPlayer owner,long now,boolean held) {
        channel=true;
        pulsed=false;
        pulseAt=now+4;  // six 30-Hz steps in the original
        progress=Map.of();
        StudySamples.begin(owner);
        lesson = PracticeTarget.token(owner);
        PracticeTarget.resetBeam(owner);
        if(held) {
            var cast=CombatTuning.now(owner);
            visual.begin(owner,trace(owner,cast),cast,now);
        }
    }

    private DeconstructPaths.Sight trace(ServerPlayer owner,CombatTuning cast) {
        if (lesson == null) return DeconstructPaths.trace(owner,cast);
        Vec3 at = PracticeTarget.aimed(owner);
        return new DeconstructPaths.Sight(at,null,at,java.util.List.of());
    }

    void release(ServerPlayer owner,long now,boolean cancel) {
        visual.stop(owner);
        if(channel&&!cancel&&!pulsed&&now>=legalAt) pulse(owner,now,false);
        if (channel) StudySamples.release(owner,!cancel);
        channel=false;
        lesson=null;
        progress=Map.of();
    }

    void tick(ServerPlayer owner,long now) {
        if(channel&&now>=pulseAt&&now>=legalAt) pulse(owner,now,true);
        for(var it=marks.entrySet().iterator();it.hasNext();) {
            var entry=it.next();
            Mark mark=entry.getValue();
            if(mark.until<=now||!(owner.serverLevel().getEntity(entry.getKey()) instanceof LivingEntity target)
                    ||!target.isAlive()) {
                BrittleVisual.stop(owner,mark.slot);
                it.remove();
                continue;
            }
            if(now%2==0) BrittleVisual.show(owner,target,mark.slot,mark.stacks);
        }
    }

    private void pulse(ServerPlayer owner,long now,boolean render) {
        pulsed=true;
        pulseAt=now+4;
        var cast=CombatTuning.now(owner);
        // A lesson ending mid-hold must not redirect the remaining pulses to a real mob.
        if (lesson != null) {
            Vec3 point = lesson.equals(PracticeTarget.token(owner)) ? PracticeTarget.pulse(owner, now) : null;
            if (point != null) legalAt = now + 4;
            if (render) visual.update(owner, new DeconstructPaths.Sight(point,null,point,java.util.List.of()),
                    java.util.List.of(), cast, now);
            progress = Map.of();
            return;
        }
        var hit=DeconstructPaths.trace(owner,cast);
        var target=hit.target();
        var old=target==null?null:marks.get(target.getUUID());
        boolean enemy=target!=null && CombatWorld.canHit(owner,target,false);
        boolean catalyst=com.whitecloud233.modid.omniparticles.elements.ElementCombat.catalyst(owner,target,cast.element());
        boolean wet=cast.is(Element.WATER) && com.whitecloud233.modid.omniparticles.elements.ElementCombat.wetted(owner,target);
        float amount=cast.damage(1.5f*(1+(old!=null&&old.until>now?old.stacks*.1f:0)));
        if(target==null||!CombatWorld.damage(owner,target,"deconstruct",amount,hit.contact(),true,true)) {
            StudySamples.missed(owner);
            if(render)visual.update(owner,hit,hit.legs(),cast,now);
            progress=Map.of();
            return;
        }
        legalAt=now+4;
        visual.accepted(target);
        boolean healing = owner.getHealth() < owner.getMaxHealth();
        if (healing) owner.heal(.5f);
        if (enemy) {
            int credit = Math.round((16 + (wet?6*cast.strength():0)) * (healing?.5f:1f));
            com.whitecloud233.modid.omniparticles.elements.ElementSurplus.creditCombat(owner,credit,false);
        }
        if (CombatLinks.beamBonus(owner,target)) mark(owner,target,cast,now,true);
        var side=DeconstructBranches.afterHit(owner,target,hit,cast);
        if(render) visual.update(owner,hit,side.legs(),cast,now);

        var next=new HashMap<UUID,Integer>();
        advance(owner,target,catalyst?9:6,cast,now,next);
        for(var actor:side.hits()) advance(owner,actor,3,cast,now,next);
        progress=next;
        UUID id = target.getUUID();
        var mark = marks.get(id);
        StudySamples.Layers layers = mark == null ? null : new StudySamples.Layers(mark.stacks,mark.until,
                () -> marks.get(id) == mark && Assimilation.availableSample(owner,id,false)
                        && CombatWorld.canHit(owner,target,false) && owner.distanceToSqr(target) <= 28*28
                        && CombatWorld.clear(owner,owner.getEyePosition(),target.getEyePosition()),
                cost -> consume(owner,target,mark,cost));
        boolean peeled = mark != null && mark.stacks > (old != null && old.until > now ? old.stacks : 0);
        StudySamples.contact(owner,id,hit.contact(),false,enemy && peeled,layers);
    }

    private void consume(ServerPlayer owner, LivingEntity target, Mark mark, int amount) {
        UUID id = target.getUUID();
        if (marks.get(id) != mark) return;
        Assimilation.availableSample(owner,id,true);
        int left = mark.stacks-amount;
        if (left == 0) {
            marks.remove(id);
            BrittleVisual.stop(owner,mark.slot);
        } else {
            marks.put(id,new Mark(left,mark.until,mark.slot,mark.extended));
            BrittleVisual.show(owner,target,mark.slot,left);
        }
        Assimilation.layers(owner,target,left);
    }

    private void advance(ServerPlayer owner,LivingEntity target,int amount,CombatTuning coat,long now,
                         Map<UUID,Integer> next) {
        if(!target.isAlive())return;
        UUID id=target.getUUID();
        int total=progress.getOrDefault(id,0)+amount;
        if(total>=30) {
            mark(owner,target,coat,now,false);
            total=0;
        }
        next.put(id,total);
    }

    void mark(ServerPlayer owner, LivingEntity target, CombatTuning coat, long now, boolean bonus) {
        UUID id=target.getUUID();
        Mark old=marks.get(id);
        int prior=old!=null && old.until>now ? old.stacks : 0;
        int stacks=Math.min(coat.is(Element.AMBER)?6:5,prior+1);
        int slot=old==null?newSlot():old.slot;
        marks.put(id,new Mark(stacks,prior>0 ? Math.max(now+120,old.until) : now+120,slot,prior>0 && old.extended));
        if (!bonus && stacks>prior && CombatWorld.canHit(owner,target,false))
            com.whitecloud233.modid.omniparticles.elements.ElementSurplus.creditCombat(owner,15,false);
        Assimilation.layers(owner,target,stacks);
        BrittleVisual.show(owner,target,slot,stacks);
        int slowdown=coat.is(Element.AMBER) && stacks>=4 ? (stacks==6?8:2) : 0;
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,stacks==6?coat.duration(45):20,slowdown));
        CombatCooldowns.notice(owner,"combat.omniparticles.deconstruct.brittle",stacks);
    }

    private int newSlot() {
        if(nextMarkSlot>=19999)nextMarkSlot=19000;
        return ++nextMarkSlot;
    }

    void clearVisuals(ServerPlayer owner) {
        for(Mark mark:marks.values())BrittleVisual.stop(owner,mark.slot);
        marks.clear();
    }

    void shatter(ServerPlayer owner,CombatCooldowns cooldowns,boolean group,long now) {
        StudySamples.cancel(owner);
        if (lesson!=null || PracticeTarget.present(owner)) { PracticeTarget.shatter(owner,now); return; }
        if(!cooldowns.ready(owner,"decon_shatter"))return;
        var cast=CombatTuning.now(owner);
        LivingEntity aimed=group?null:DeconstructPaths.trace(owner,cast).target();
        Vec3 aim=owner.getLookAngle(),eye=owner.getEyePosition();
        double range=cast.is(Element.STORM)?16+4*cast.strength():16;
        double cosine=cast.is(Element.STORM)?.65-.1*cast.strength():.65;
        boolean applied=false;
        int spent=0, refund=0;
        for(var entry:Map.copyOf(marks).entrySet()) {
            var mark=entry.getValue();
            if(mark.until<=now||!(owner.serverLevel().getEntity(entry.getKey()) instanceof LivingEntity target))continue;
            Vec3 center=CombatWorld.center(target), offset=center.subtract(eye);
            if(group?offset.lengthSqr()>range*range||aim.dot(offset.normalize())<cosine
                    ||!CombatWorld.clear(owner,eye,center):aimed!=target)continue;
            Vec3 feet=target.position();
            int rgb=DeconstructColors.of(target);
            boolean enemy=CombatWorld.canHit(owner,target,false);
            boolean wet=com.whitecloud233.modid.omniparticles.elements.ElementCombat.wetted(owner,target);
            boolean heated=target.isOnFire() || target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if(!CombatWorld.coated(owner,target,"decon_shatter",3*mark.stacks,center,!group,false,cast))continue;
            if (enemy) spent+=mark.stacks;
            refund+=ShatterEffects.landed(owner,target,feet,aim,cast,mark.stacks,enemy,heated,wet);
            if(cast.is(Element.AMBER)&&mark.stacks==6&&target.isAlive()) {
                int stacks=cast.overdrive()?3:2;
                marks.put(entry.getKey(),new Mark(stacks,now+120,mark.slot,mark.extended));
                Assimilation.layers(owner,target,stacks);
                BrittleVisual.show(owner,target,mark.slot,stacks);
            } else {
                marks.remove(entry.getKey(),mark);
                Assimilation.layers(owner,target,0);
                BrittleVisual.stop(owner,mark.slot);
            }
            applied=true;
            DeconstructShatterVisual.landed(owner,feet,rgb,aim,cast);
            CombatFx.sound(owner,feet,SoundEvents.AMETHYST_BLOCK_BREAK,.8f,1.2f);
        }
        if (applied) {
            cooldowns.start(owner,"decon_shatter",4);
            if (refund>0) cooldowns.refund(owner,"decon_shatter",refund);
            if (spent>0) com.whitecloud233.modid.omniparticles.elements.ElementSurplus.creditCombat(owner,Math.min(180,15*spent),false);
        } else CombatCooldowns.notice(owner,"combat.omniparticles.deconstruct.aim");
    }
}
