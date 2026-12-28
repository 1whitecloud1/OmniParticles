package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/** Side contacts of an accepted primary hit. Reflection geometry is resolved before the hit. */
final class DeconstructBranches {
    record Result(List<DeconstructPaths.Leg> legs,List<LivingEntity> hits) {}
    private DeconstructBranches() {}

    static Result afterHit(ServerPlayer owner,LivingEntity target,DeconstructPaths.Sight sight,CombatTuning cast) {
        var legs=new ArrayList<>(sight.legs());
        var hits=new ArrayList<LivingEntity>(3);
        if(cast.is(Element.STEAM)) steam(owner,target,cast,hits);
        else if(cast.is(Element.STORM)) storm(owner,target,cast,legs,hits);
        else if(cast.is(Element.LANTERN)) lantern(owner,cast,legs);
        else if(cast.is(Element.WATER)) water(owner,target,sight.contact(),cast,legs,hits);
        return new Result(List.copyOf(legs.subList(0,Math.min(3,legs.size()))),List.copyOf(hits));
    }

    private static void steam(ServerPlayer owner, LivingEntity first, CombatTuning cast, List<LivingEntity> hits) {
        scald(first,cast);
        for (var actor : DeconstructPaths.fan(owner,cast)) {
            if (actor == first) continue;
            if (CombatWorld.damage(owner,actor,"deconstruct_arc",cast.damage(cast.strength()),actor.getEyePosition(),false,true)) {
                scald(actor,cast);
                hits.add(actor);
            }
            if (hits.size()>=DeconstructPaths.count(cast,cast.overdrive()?4:2)) break;
        }
    }

    private static void scald(LivingEntity target, CombatTuning cast) {
        target.igniteForSeconds(Math.max(1,Math.round(2*cast.strength())));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,cast.duration(60),2));
    }

    private static void storm(ServerPlayer owner,LivingEntity first,CombatTuning cast,
                              List<DeconstructPaths.Leg> legs,List<LivingEntity> hits) {
        var seen=new HashSet<java.util.UUID>();
        seen.add(first.getUUID());
        LivingEntity previous=first;
        double reach=(cast.overdrive()?7.5:6.)*cast.strength();
        for(int n=0;n<DeconstructPaths.count(cast,cast.overdrive()?3:2);n++) {
            Vec3 start=previous.getEyePosition();
            var next=CombatWorld.enemies(owner,previous.position(),reach).stream()
                    .filter(t->!seen.contains(t.getUUID())&&CombatWorld.clear(owner,start,t.getEyePosition()))
                    .findFirst().orElse(null);
            if(next==null||!CombatWorld.damage(owner,next,"deconstruct_arc",.75f*cast.strength(),
                    next.getEyePosition(),false,true)) break;
            legs.add(new DeconstructPaths.Leg(DeconstructPaths.STORM_ARC,start,next.getEyePosition()));
            hits.add(next);
            seen.add(next.getUUID());
            previous=next;
        }
    }

    private static void lantern(ServerPlayer owner,CombatTuning cast,List<DeconstructPaths.Leg> legs) {
        double radius=7*CombatShaderPayload.scale(owner)*cast.strength();
        Vec3 center=owner.position(), chest=CombatShaderPayload.chest(owner);
        var allies=new ArrayList<>(owner.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(center,center).inflate(radius), a->friendly(owner,a)&&a.distanceToSqr(center)<=radius*radius));
        if(!allies.contains(owner)) allies.add(owner);
        allies.sort(Comparator.comparingDouble(a->a.getHealth()/Math.max(1f,a.getMaxHealth())));
        int count=DeconstructPaths.count(cast,cast.overdrive()?5:3);
        for(int n=0;n<Math.min(allies.size(),count);n++) {
            var actor=allies.get(n);
            actor.heal(.5f*cast.strength());
            if(actor.getHealth()<actor.getMaxHealth()) actor.heal((cast.overdrive()?.5f:.2f)*cast.strength());
            if(actor!=owner&&legs.size()<2)
                legs.add(new DeconstructPaths.Leg(DeconstructPaths.LANTERN_HEAL,chest,actor.getEyePosition()));
        }
    }

    private static boolean friendly(ServerPlayer owner,LivingEntity actor) {
        if(!actor.isAlive()||actor.isSpectator())return false;
        if(actor==owner||owner.isAlliedTo(actor)||actor.isAlliedTo(owner))return true;
        if(actor instanceof Player player) return com.whitecloud233.modid.omniparticles.settings.PlayerRelations.friendly(owner,player);
        return actor instanceof OwnableEntity pet&&owner.getUUID().equals(pet.getOwnerUUID());
    }

    private static void water(ServerPlayer owner,LivingEntity primary,Vec3 hit,CombatTuning cast,
                              List<DeconstructPaths.Leg> legs,List<LivingEntity> hits) {
        chill(primary);
        Vec3 start=hit, aim=owner.getLookAngle();
        double total=(cast.overdrive()?5.:3.)*cast.strength();
        var seen=new HashSet<java.util.UUID>();
        seen.add(primary.getUUID());
        for(int n=0;n<DeconstructPaths.count(cast,cast.overdrive()?2:1);n++) {
            double rest=total-start.distanceTo(hit);
            if(rest<=.01) break;
            var next=DeconstructPaths.waterNext(owner,start,aim,rest,seen);
            LivingEntity actor=next.target();
            if(actor==null)break;
            seen.add(actor.getUUID());
            if(!CombatWorld.damage(owner,actor,"deconstruct_arc",cast.strength(),next.contact(),false,true)) {
                // The source can still find the next body through an unhurt earlier candidate.
                n--;
                if(seen.size()>=16) break;
                continue;
            }
            chill(actor);
            CombatWorld.push(actor,owner.position(),.25*cast.strength(),0);
            legs.add(new DeconstructPaths.Leg(DeconstructPaths.WATER_PIERCE,start,next.contact()));
            hits.add(actor);
            start=next.contact();
        }
    }

    private static void chill(LivingEntity actor) {
        actor.clearFire();
        actor.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,40,2));
    }
}
