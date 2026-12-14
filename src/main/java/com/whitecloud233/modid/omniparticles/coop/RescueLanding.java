package com.whitecloud233.modid.omniparticles.coop;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Collision and support constraints for one server-clocked rescue step. */
final class RescueLanding {
    private static final double STEP=.675;
    private static final int[][] ADJ={{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
    private RescueLanding(){}

    static boolean advance(ServerPlayer guest,ServerPlayer owner) {
        Vec3 base=guest.position(), ledge=owner.position(), landing=null;
        double best=Double.POSITIVE_INFINITY;
        for(var o:ADJ)for(double dy:new double[]{0,-.5,.5}){
            Vec3 at=ledge.add(o[0]*1.1,dy,o[1]*1.1);
            AABB box=guest.getBoundingBox().move(at.subtract(base));
            if(!clear(guest,box)||guest.level().noCollision(guest,box.move(0,-.12,0))
                    ||!guest.level().getEntitiesOfClass(ServerPlayer.class,box,other->other!=guest).isEmpty())continue;
            double dist=base.distanceToSqr(at);
            if(dist<best){best=dist;landing=at;}
        }
        if(landing==null)return false;
        Vec3 delta;
        if(base.y<landing.y-.12)delta=new Vec3(0,Math.min(STEP,landing.y-base.y),0);
        else {
            delta=landing.subtract(base);
            if(delta.lengthSqr()<.0064)return false;
            if(delta.length()>STEP)delta=delta.normalize().scale(STEP);
        }
        AABB box=guest.getBoundingBox();
        if(!clear(guest,box.expandTowards(delta)))return false;
        Vec3 next=base.add(delta);
        guest.setDeltaMovement(Vec3.ZERO);
        guest.resetFallDistance();
        guest.connection.teleport(next.x,next.y,next.z,guest.getYRot(),guest.getXRot());
        return true;
    }

    private static boolean clear(ServerPlayer player,AABB box) {
        var level=player.serverLevel();
        return level.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
                BlockPos.containing(box.maxX,box.maxY,box.maxZ))
                &&level.getWorldBorder().isWithinBounds(box)
                &&level.noCollision(player,box.deflate(1e-5));
    }
}
