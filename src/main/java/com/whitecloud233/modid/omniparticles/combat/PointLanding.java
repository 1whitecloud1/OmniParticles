package com.whitecloud233.modid.omniparticles.combat;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The source's 192-block server sight-ray and exact collision-shape top; never requests remote chunks. */
final class PointLanding {
    static final int REACH=192;
    private PointLanding(){}
    static Vec3 aim(ServerPlayer p){
        Vec3 eye=p.getEyePosition(),aim=p.getLookAngle(),last=eye;
        // Bound each clip to the loaded segment, not the rectangle of a 192-block diagonal.
        for(int i=0;i<REACH;i+=4){
            Vec3 end=eye.add(aim.scale(i+4));if(!CombatWorld.loaded(p,last,end))return null;
            var hit=CombatWorld.blockClip(p,last,end);last=end;
            if(hit.getType()!=HitResult.Type.BLOCK)continue;
            var face=hit.getDirection();double sz=scale(p),margin=face.getAxis().isVertical()?1.8*sz+.01:.3*sz+.01;
            var start=hit.getLocation().add(face==Direction.UP?Vec3.ZERO:Vec3.atLowerCornerOf(face.getNormal()).scale(margin));
            double down=face==Direction.UP?.025:6.;
            Vec3 q=floor(p,start,down);if(q==null){var b=BlockPos.containing(start);q=floor(p,new Vec3(b.getX()+.5,start.y,b.getZ()+.5),down);}
            return inReach(eye,q)?q:null;
        }
        return null;
    }
    static boolean supports(ServerPlayer p,Vec3 q){if(!inReach(p.getEyePosition(),q))return false;Vec3 f=floor(p,q,.025);return f!=null&&f.distanceToSqr(q)<.025*.025;}
    private static boolean inReach(Vec3 e,Vec3 q){return q!=null&&e.distanceToSqr(q)<=REACH*REACH;}
    private static double scale(ServerPlayer p){return Forms.effectiveScale(p,MorphSessions.current(p));}
    private static Vec3 floor(ServerPlayer p,Vec3 top,double down){
        var l=p.serverLevel();BlockPos cell=BlockPos.containing(top.x,top.y+.025,top.z);
        double size=scale(p),w=.6*size,h=1.8*size;
        for(int y=cell.getY(),min=BlockPos.containing(top.x,top.y-down-.001,top.z).getY();y>=min;--y){
            var at=new BlockPos(cell.getX(),y,cell.getZ());if(!l.hasChunkAt(at)||l.isOutsideBuildHeight(at))return null;
            var state=l.getBlockState(at);if(state.isAir()||state.getCollisionShape(l,at).isEmpty())continue;
            double surface=Double.NEGATIVE_INFINITY;
            for(var piece:state.getCollisionShape(l,at).toAabbs()){
                double x=top.x-at.getX(),z=top.z-at.getZ(),v=y+piece.maxY;
                if(x>=piece.minX&&x<piece.maxX&&z>=piece.minZ&&z<piece.maxZ&&v<=top.y+.025)surface=Math.max(surface,v);
            }
            if(!Double.isFinite(surface))continue;
            if(surface<top.y-down-.00001||!l.mayInteract(p,at))return null;
            var body=new AABB(top.x-w/2,surface,top.z-w/2,top.x+w/2,surface+h,top.z+w/2).deflate(.0001);
            if(!ScoutTravel.bounds(p,body)||!l.noCollision(p,body)||l.containsAnyLiquid(body))return null;
            return new Vec3(top.x,surface,top.z);
        }
        return null;
    }
}

