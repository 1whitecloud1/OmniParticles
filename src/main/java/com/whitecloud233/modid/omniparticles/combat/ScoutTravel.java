package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** World-side sweep and conservative, re-checkable landing; never requests chunk generation. */
public final class ScoutTravel {
    private ScoutTravel(){}
    static Vec3 limited(Vec3 v,double lim){double d=v.length();return d>lim?v.scale(lim/d):v;}
    static Vec3 sweep(ServerPlayer p,Vec3 a,Vec3 d){
        int n=Math.max(1,(int)Math.ceil(d.length()/.18));Vec3 last=a;
        for(int i=1;i<=n;i++){
            Vec3 at=a.add(d.scale(i/(double)n));
            AABB b=new AABB(at.x-.11,at.y,at.z-.11,at.x+.11,at.y+.22,at.z+.11);
            if(!bounds(p,b)||p.level().getBlockCollisions(p,b).iterator().hasNext())break;
            last=at;
        }
        return last;
    }
    public static Vec3 ground(ServerPlayer p,Vec3 at,double radius){
        if(at==null||!Double.isFinite(at.lengthSqr())||p.position().distanceToSqr(at)>radius*radius)return null;
        var l=p.serverLevel();var cell=BlockPos.containing(at);double w=p.getBbWidth(),h=p.getBbHeight();
        if(Math.abs(Forms.effectiveScale(p,MorphSessions.current(p))-1)<.001)h=Math.max(2,h);
        for(int dy=0;dy<5;dy++){
            BlockPos support=cell.below(dy);
            if(!l.hasChunkAt(support))return null;
            var bs=l.getBlockState(support);
            if(bs.is(Blocks.CACTUS)||bs.is(Blocks.MAGMA_BLOCK)||bs.is(Blocks.CAMPFIRE)||bs.is(Blocks.SOUL_CAMPFIRE)||
               bs.is(Blocks.POWDER_SNOW)||bs.is(Blocks.LAVA)||bs.is(Blocks.FIRE)||bs.is(Blocks.SOUL_FIRE)||
               !l.mayInteract(p,support))continue;
            double top=Double.NEGATIVE_INFINITY;
            if(bs.getFluidState().is(FluidTags.WATER))top=support.getY()+1.;
            else for(AABB b:bs.getCollisionShape(l,support).toAabbs()){
                double x=at.x-support.getX(),z=at.z-support.getZ();
                if(x>=b.minX&&x<=b.maxX&&z>=b.minZ&&z<=b.maxZ)top=Math.max(top,support.getY()+b.maxY);
            }
            if(at.y-top<-.15||at.y-top>3)continue;
            Vec3 dest=new Vec3(at.x,top,at.z);if(dest.distanceToSqr(p.position())>radius*radius)continue;
            AABB body=new AABB(dest.x-w/2,top,dest.z-w/2,dest.x+w/2,top+h,dest.z+w/2).deflate(.0001);
            if(!bounds(p,body)||l.getBlockCollisions(p,body).iterator().hasNext()||l.containsAnyLiquid(body))continue;
            if(!l.getEntities(p,body,e->e.isAlive()&&!e.isSpectator()&&!(e instanceof ItemEntity)&&!(e instanceof ExperienceOrb)
                    &&e.getBbWidth()>0&&e.getBbHeight()>0).isEmpty())continue;
            boolean safe=true;
            for(BlockPos pos:BlockPos.betweenClosed(BlockPos.containing(body.minX,body.minY,body.minZ),
                    BlockPos.containing(body.maxX,body.maxY,body.maxZ))) {
                var state=l.getBlockState(pos);
                if(!l.mayInteract(p,pos)||state.is(Blocks.FIRE)||state.is(Blocks.SOUL_FIRE)||state.is(Blocks.POWDER_SNOW)) {safe=false;break;}
            }
            if(safe)return dest;
        }
        return null;
    }
    static boolean bounds(ServerPlayer p,AABB b){
        return b.minY>=p.level().getMinBuildHeight()&&b.maxY<=p.level().getMaxBuildHeight()&&p.level().getWorldBorder().isWithinBounds(b)
            &&CombatWorld.loaded(p,new Vec3(b.minX,b.minY,b.minZ),new Vec3(b.maxX,b.maxY,b.maxZ));
    }
}
