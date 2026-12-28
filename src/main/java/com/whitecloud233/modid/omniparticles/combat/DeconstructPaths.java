package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Terrain-clipped ray and reflected legs; no state, resources, damage or rendering. */
final class DeconstructPaths {
    static final int STORM_ARC=1, PULSE_BOUNCE=2, LANTERN_HEAL=3, WATER_PIERCE=4;
    static final double BODY_MARGIN=.24;
    record Leg(int kind,Vec3 start,Vec3 end) {}
    record Sight(Vec3 primary,LivingEntity target,Vec3 contact,List<Leg> legs) {}

    private DeconstructPaths() {}

    static double reach(ServerPlayer owner,CombatTuning cast) {
        double base=12+cast.stage();
        if(cast.is(Element.STEAM)) return cast.strength()<1?base:10+cast.stage();
        if(cast.is(Element.AMBER)||cast.is(Element.WATER)) {
            double extra=(cast.overdrive()?4:2)+(cast.is(Element.WATER)&&owner.isInWaterRainOrBubble()?5:0);
            return base+extra*cast.strength();
        }
        return base;
    }

    static Sight trace(ServerPlayer owner,CombatTuning cast) {
        Vec3 eye=owner.getEyePosition(), direction=owner.getLookAngle();
        double range=reach(owner,cast);
        if(cast.is(Element.PULSE)) return reflect(owner,cast,eye,direction,range);
        if(cast.is(Element.STEAM)) {
            var direct=straight(owner,eye,direction,range,true,Set.of());
            if (direct.target()!=null) return direct;
            var fan=fan(owner,cast);
            if (!fan.isEmpty()) {
                var target=fan.get(0);
                Vec3 point=CombatWorld.center(target);
                return new Sight(point,target,point,List.of());
            }
            return direct;
        }
        if(cast.is(Element.WATER)) {
            double near=range-(cast.overdrive()?4:2)*cast.strength();
            Sight close=straight(owner,eye,direction,near,true,Set.of());
            if(close.target()!=null) return close;
        }
        return straight(owner,eye,direction,range,true,Set.of());
    }

    static List<LivingEntity> fan(ServerPlayer owner, CombatTuning cast) {
        Vec3 start=owner.getEyePosition(), aim=owner.getLookAngle();
        double length=reach(owner,cast), width=cast.radius(cast.overdrive()?1.5:1.1)*cast.strength();
        return CombatWorld.enemies(owner,start,length).stream().filter(target -> {
            Vec3 at=CombatWorld.center(target);
            double depth=at.subtract(start).dot(aim);
            if (depth<0 || depth>length) return false;
            double band=BODY_MARGIN+width*depth/length;
            return target.getBoundingBox().distanceToSqr(start.add(aim.scale(depth)))<=band*band;
        }).toList();
    }

    private static Sight straight(ServerPlayer owner,Vec3 from,Vec3 dir,double reach,boolean direct,Set<UUID> excluded) {
        var hit=CombatWorld.sweep(owner,from,from.add(dir.scale(reach)),BODY_MARGIN,direct,excluded);
        if(hit.unloaded()||hit.target()==null) return new Sight(null,null,null,List.of());
        Vec3 contact=bodyContact(from,dir,reach,hit.target());
        if(!CombatWorld.clear(owner,from,contact)) return new Sight(null,null,null,List.of());
        return new Sight(contact,hit.target(),contact,List.of());
    }

    static Sight waterNext(ServerPlayer owner,Vec3 start,Vec3 dir,double reach,Set<UUID> excluded) {
        return straight(owner,start,dir,reach,false,excluded);
    }

    private static Sight reflect(ServerPlayer owner,CombatTuning cast,Vec3 from,Vec3 dir,double reach) {
        double budget=reach+(cast.overdrive()?8.:4.)*cast.strength();
        int bends=count(cast,cast.overdrive()?2:1);
        Vec3 primary=null;
        var legs=new ArrayList<Leg>(bends);
        for(int n=0;n<=bends;n++) {
            double len=n==0?reach:budget;
            if(len<=.01) break;
            var hit=CombatWorld.sweep(owner,from,from.add(dir.scale(len)),BODY_MARGIN,true,Set.of());
            if(hit.unloaded()) break;
            LivingEntity actor=hit.target();
            Vec3 point=actor==null?hit.point():bodyContact(from,dir,len,actor);
            if(actor!=null&&!CombatWorld.clear(owner,from,point)) break;
            if(n==0) primary=actor!=null||hit.wall()!=null?point:null;
            else legs.add(new Leg(PULSE_BOUNCE,from,point));
            if(actor!=null) return new Sight(primary,actor,point,List.copyOf(legs));
            if(hit.wall()==null) break;
            Vec3 normal=Vec3.atLowerCornerOf(hit.wall().getDirection().getNormal());
            double span=point.distanceTo(from);
            if(span<.01)break;
            dir=dir.subtract(normal.scale(2*dir.dot(normal)));
            from=point.add(normal.scale(.025));
            budget-=span+.025;
        }
        return new Sight(primary,null,null,List.copyOf(legs));
    }

    static int count(CombatTuning cast,int quantity) {
        return Math.max(1,Math.round(quantity*cast.strength()));
    }

    /** A real body face (or nearest point on that body), never the inflated box. */
    private static Vec3 bodyContact(Vec3 eye,Vec3 aim,double reach,LivingEntity target) {
        AABB body=target.getBoundingBox();
        if(body.contains(eye)) return eye;
        Vec3 clip=body.clip(eye,eye.add(aim.scale(reach))).orElse(null);
        if(clip!=null) return clip;
        double t=Math.max(0,Math.min(reach,body.getCenter().subtract(eye).dot(aim)));
        Vec3 at=clamp(eye.add(aim.scale(t)),body);
        return at.distanceToSqr(eye)>reach*reach?clamp(eye,body):at;
    }

    private static Vec3 clamp(Vec3 point,AABB box) {
        return new Vec3(Math.max(box.minX,Math.min(box.maxX,point.x)),
                Math.max(box.minY,Math.min(box.maxY,point.y)),Math.max(box.minZ,Math.min(box.maxZ,point.z)));
    }
}
