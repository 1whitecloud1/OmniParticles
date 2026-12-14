package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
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
    private record Mark(int stacks,long until,int slot) {}
    private final Map<UUID,Mark> marks=new HashMap<>();
    private Map<UUID,Integer> progress=Map.of();
    private final DeconstructVisual visual=new DeconstructVisual();
    private long pulseAt,legalAt;
    private boolean channel,pulsed;
    private int nextMarkSlot=19000;

    boolean beaming(){return channel;}
    boolean marked(UUID target,long now){var mark=marks.get(target);return mark!=null&&mark.until>now&&mark.stacks>0;}
    void press(ServerPlayer owner,long now,boolean held) {
        channel=true;
        pulsed=false;
        pulseAt=now+4;  // six 30-Hz steps in the original
        progress=Map.of();
        if(held) {
            var cast=CombatTuning.now(owner);
            visual.begin(owner,DeconstructPaths.trace(owner,cast),cast,now);
        }
    }

    void release(ServerPlayer owner,long now,boolean cancel) {
        visual.stop(owner);
        if(channel&&!cancel&&!pulsed&&now>=legalAt) pulse(owner,now,false);
        channel=false;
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
        var hit=DeconstructPaths.trace(owner,cast);
        var target=hit.target();
        var old=target==null?null:marks.get(target.getUUID());
        float amount=1.5f*(1+(old!=null&&old.until>now?old.stacks*.1f:0));
        if(target==null||!CombatWorld.damage(owner,target,"deconstruct",amount,hit.contact(),true,true)) {
            if(render)visual.update(owner,hit,hit.legs(),cast,now);
            progress=Map.of();
            return;
        }
        legalAt=now+4;
        visual.accepted(target);
        if(owner.getHealth()<owner.getMaxHealth()) owner.heal(.5f);
        var side=DeconstructBranches.afterHit(owner,target,hit,cast);
        if(render) visual.update(owner,hit,side.legs(),cast,now);

        var next=new HashMap<UUID,Integer>();
        advance(owner,target,6,cast,now,next);
        for(var actor:side.hits()) advance(owner,actor,3,cast,now,next);
        progress=next;
    }

    private void advance(ServerPlayer owner,LivingEntity target,int amount,CombatTuning coat,long now,
                         Map<UUID,Integer> next) {
        if(!target.isAlive())return;
        UUID id=target.getUUID();
        int total=progress.getOrDefault(id,0)+amount;
        if(total>=30) {
            var old=marks.get(id);
            int limit=coat.is(Element.AMBER)?6:5;
            int stacks=Math.min(limit,1+(old!=null&&old.until>now?old.stacks:0));
            int slot=old==null?newSlot():old.slot;
            marks.put(id,new Mark(stacks,now+120,slot));
            Assimilation.layers(owner,target,stacks);
            BrittleVisual.show(owner,target,slot,stacks);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,20));
            CombatCooldowns.notice(owner,"脆化 ×"+stacks+" · 副功能引爆");
            total=0;
        }
        next.put(id,total);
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
        if(!cooldowns.ready(owner,"decon_shatter"))return;
        var cast=CombatTuning.now(owner);
        LivingEntity aimed=group?null:DeconstructPaths.trace(owner,cast).target();
        Vec3 aim=owner.getLookAngle(),eye=owner.getEyePosition();
        double range=cast.is(Element.STORM)?16+4*cast.strength():16;
        double cosine=cast.is(Element.STORM)?.65-.1*cast.strength():.65;
        boolean applied=false;
        for(var entry:Map.copyOf(marks).entrySet()) {
            var mark=entry.getValue();
            if(mark.until<=now||!(owner.serverLevel().getEntity(entry.getKey()) instanceof LivingEntity target))continue;
            Vec3 center=CombatWorld.center(target), offset=center.subtract(eye);
            if(group?offset.lengthSqr()>range*range||aim.dot(offset.normalize())<cosine
                    ||!CombatWorld.clear(owner,eye,center):aimed!=target)continue;
            Vec3 feet=target.position();
            int rgb=DeconstructColors.of(target);
            if(!CombatWorld.damage(owner,target,"deconstruct",3*mark.stacks,center,!group,false))continue;
            if(cast.is(Element.AMBER)&&mark.stacks==6&&target.isAlive()) {
                int stacks=cast.overdrive()?3:2;
                marks.put(entry.getKey(),new Mark(stacks,now+120,mark.slot));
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
        if(applied)cooldowns.start(owner,"decon_shatter",4);
        else CombatCooldowns.notice(owner,"对准有脆化标记的可见目标");
    }
}
