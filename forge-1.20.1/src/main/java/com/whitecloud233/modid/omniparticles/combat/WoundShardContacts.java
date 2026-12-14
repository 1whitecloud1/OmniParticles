package com.whitecloud233.modid.omniparticles.combat;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Per-fragment occupancy, sampled on the source three-tick (0.1s) cadence.
 * Only pushes a visual contact point; never attacks/moves occupants or grants wound credit. */
final class WoundShardContacts {
    static final int EXTEND=40, STOMP=6; // source 60 and 9 ticks at 30 Hz
    static final double RADIUS=1.5, FOOT=.8, PUSH=2.5;
    record Effect(boolean push,boolean stomp) {}
    private Set<UUID> inside=Set.of();
    private final Map<UUID,Long> hostileSince=new HashMap<>();
    private Vec3 point,previous;
    private long pushedAt=Long.MIN_VALUE;
    WoundShardContacts(Vec3 born){point=previous=born;}
    Vec3 point(){return point;}

    Effect visit(ServerPlayer owner,long now) {
        Vec3 at=point;
        Set<UUID> friends=new HashSet<>(),enemies=new HashSet<>();
        var candidates=owner.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(RADIUS),
                e->e!=owner&&e.isAlive()&&!e.isSpectator()&&e.getBoundingBox().distanceToSqr(at)<=RADIUS*RADIUS);
        candidates.sort(Comparator.comparingDouble(e->e.getBoundingBox().distanceToSqr(at)));
        boolean stomp=false;
        for(int i=0;i<Math.min(12,candidates.size());i++){
            var e=candidates.get(i);UUID id=e.getUUID();
            if(OrganArsenal.friendly(owner,e))friends.add(id);
            else if(CombatWorld.canHit(owner,e,e instanceof Player)&&e.position().distanceToSqr(at)<=FOOT*FOOT) {
                enemies.add(id);
                stomp|=now-hostileSince.computeIfAbsent(id,k->now)>=STOMP;
            }
        }
        hostileSince.keySet().retainAll(enemies);
        boolean newFriend=!inside.containsAll(friends);
        inside=friends;
        if(newFriend) {
            Vec3 delta=owner.position().subtract(at);
            if(delta.lengthSqr()>PUSH*PUSH)delta=delta.normalize().scale(PUSH);
            Vec3 shown=shown(now);
            point=sweep(owner,at,delta);previous=shown;pushedAt=now;
        }
        return new Effect(newFriend,stomp);
    }
    static Vec3 sweep(ServerPlayer owner,Vec3 start,Vec3 delta) {
        int steps=Math.max(1,(int)Math.ceil(delta.length()/.18));
        Vec3 safe=start;
        for(int i=1;i<=steps;i++) {
            Vec3 q=start.add(delta.scale((double)i/steps));
            // The source uses a 0.18-wide, 0.18-high box from the foot, not a center ray.
            var box=new AABB(q.x-.089,q.y+.001,q.z-.089,q.x+.089,q.y+.179,q.z+.089);
            if(!owner.serverLevel().hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
                    BlockPos.containing(box.maxX,box.maxY,box.maxZ))||
                    owner.serverLevel().getBlockCollisions(owner,box).iterator().hasNext())break;
            safe=q;
        }
        return safe;
    }
    private Vec3 shown(long now) {
        if(pushedAt==Long.MIN_VALUE||now-pushedAt>12)return point;
        return point.add(previous.subtract(point).scale(com.whitecloud233.modid.omniparticles.body.ShardGlide.weight((now-pushedAt)/20d)));
    }
    float[] glide(long now) {
        if(pushedAt==Long.MIN_VALUE||now-pushedAt>12)return new float[4];
        return DetachedGrains.offset(previous,point,1+(now-pushedAt)/20f);
    }
}
