package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.variants.VariantHooks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A single authored two-ended silk, tracked independently of the current body. */
final class RibbonSnare {
    private static final String GRAINS = "form/ribbon_snare";
    private End first;
    private End second;
    private ResourceKey<Level> dimension;
    private long until;
    private final Set<UUID> contacted = new HashSet<>();
    private boolean sprung, snapped;

    private static final int FIBERS = 240;

    private record End(UUID target, BlockPos block, Vec3 point, BlockState state) {
        static End actor(LivingEntity entity) { return new End(entity.getUUID(),null,null,null); }

        Vec3 live(ServerLevel level, ServerPlayer owner) {
            if (target != null) {
                return level.getEntity(target) instanceof LivingEntity entity
                        && FormPhysics.validTarget(owner, entity, true) ? FormPhysics.center(entity) : null;
            }
            return block != null && level.hasChunkAt(block)
                    && state.equals(level.getBlockState(block)) ? point : null;
        }
    }

    boolean choose(ServerPlayer player, LivingEntity one,LivingEntity two) {
        if(one!=null&&two!=null&&connect(player,End.actor(one),End.actor(two)))return true;
        Vec3 eye=player.getEyePosition();
        LivingEntity aimed=FormPhysics.aim(player,9,.94,false);
        End next=aimed==null?block(player,eye,player.getLookAngle(),9):End.actor(aimed);
        if ((next==null||aimed==one)&&one!=null){
            Vec3 middle=FormPhysics.center(one);
            next=block(player,middle,new Vec3(0,1,0),4.5);
            if(next==null)next=block(player,middle,new Vec3(0,-1,0),3.0);
            if(next!=null)return connect(player,End.actor(one),next);
        }
        if(next==null) {
            Forms.notice(player,"ribbon_empty");
            return false;
        }
        if(first==null&&one!=null&&aimed!=one)return connect(player,End.actor(one),next);
        if(first!=null&&(same(first,next)||second!=null&&same(second,next))){
            clear(player);
            return true;
        }
        long now=player.level().getGameTime();
        if(first==null||second!=null){
            clear(player);
            first=next;
            Vec3 anchor=next.live(player.serverLevel(),player);
            if(anchor!=null)FormShaderCues.ribbonHook(player,anchor);
            dimension=player.level().dimension();
            until=now+120;
            return true;
        }
        return connect(player,first,next);
    }

    private static End block(ServerPlayer p,Vec3 start,Vec3 aim,double reach) {
        var selected=FormPhysics.clip(p,start,start.add(aim.scale(reach)));
        if(selected.getType()!=HitResult.Type.BLOCK||!p.level().hasChunkAt(selected.getBlockPos()))return null;
        BlockPos at=selected.getBlockPos().immutable();
        return new End(null,at,selected.getLocation().add(Vec3.atLowerCornerOf(selected.getDirection().getNormal()).scale(.06)),
                p.level().getBlockState(at));
    }

    private boolean connect(ServerPlayer player,End from,End to){
        Vec3 a=from.live(player.serverLevel(),player), b=to.live(player.serverLevel(),player);
        if (a==null||b==null||a.distanceToSqr(b)>100||a.distanceToSqr(b)<1||!FormPhysics.visible(player,a,b))return false;
        if(!MorphResources.borrow(player,GRAINS,FIBERS))return false;
        first=from;
        second=to;
        dimension=player.level().dimension();
        long span=from.target!=null&&to.target!=null?100:120;
        until=player.level().getGameTime()+span;
        contacted.clear();
        sprung=false;
        snapped=false;
        VariantHooks.emit(player,"snare_cast",a,b.subtract(a));
        if(from.target!=null)pull(player,from,a,b);
        if(to.target!=null)pull(player,to,b,a);
        return true;
    }

    private static boolean same(End a, End b) {
        return a.target != null ? a.target.equals(b.target)
                : a.block != null && a.block.equals(b.block) && a.point.distanceToSqr(b.point) <= .8;
    }

    private static void pull(ServerPlayer player, End t, Vec3 from, Vec3 to) {
        if (player.serverLevel().getEntity(t.target) instanceof LivingEntity a)
            FormPhysics.propel(a, to.subtract(from).normalize().scale(.38).add(0, .10, 0));
    }

    void tick(ServerPlayer player, SolidMotion body, long now) {
        if (first == null) return;
        if (now >= until || !player.level().dimension().equals(dimension)) {
            clear(player);
            return;
        }
        if (second == null) return;
        Vec3 a = first.live(player.serverLevel(), player), b = second.live(player.serverLevel(), player);
        if (a == null || b == null || a.distanceToSqr(b) > 256 || !FormPhysics.visible(player, a, b)) {
            clear(player);
            return;
        }
        if (now % 4 == 0) {
            VariantHooks.emit(player,"snare_tick",a,b.subtract(a));
            double rest=first.target!=null&&second.target!=null?2.8:1.8;
            if(a.distanceToSqr(b)>rest*rest){
                if(first.target!=null)pull(player,first,a,b);
                if(second.target!=null)pull(player,second,b,a);
            }else if(first.target!=null&&second.target!=null){
                VariantHooks.emit(player,"snare_impact",a,b.subtract(a));
                if(!snapped){
                    FormShaderCues.ribbonSnap(player,a.lerp(b,.5));
                    snapped=true;
                }
            }
            int n = Math.max(1, (int)Math.ceil(a.distanceTo(b) * 4));
            for (int i = 0; i <= n; i++) FormPhysics.cue(player, ParticleTypes.END_ROD, a.lerp(b, i / (double)n), 1, 0, 0, 0);
        }
        AABB zone = new AABB(a, b).inflate(.48);
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, zone,
                actor -> actor!=player&&(FormPhysics.validTarget(player, actor, false)||FormPhysics.friend(player,actor)))) {
            Vec3 center=FormPhysics.center(target);
            Vec3 old=new Vec3(target.xo,target.yo+target.getBbHeight()*.55,target.zo);
            if(!swept(a,b,old,center,.33)||!contacted.add(target.getUUID()))continue;
            if(!FormPhysics.friend(player,target))target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,30,2),player);
            VariantHooks.emit(player,"snare_cross",center,b.subtract(a),target,1);
            if(!snapped&&!FormPhysics.friend(player,target)){
                FormShaderCues.ribbonSnap(player,center);
                snapped=true;
            }
        }
        Vec3 feet=player.position().add(0,.4,0);
        Vec3 previous=new Vec3(player.xo,player.yo+.4,player.zo);
        if (!sprung && !Forms.externalMotion(player) && "ball".equals(Forms.state(player).form())
                && swept(a,b,previous,feet,.55) && body.spring(player, FormPhysics.flat(player.getLookAngle()), now)) {
            sprung = true;
            com.whitecloud233.modid.omniparticles.growth.Growth.relay(player, "ball");
            com.whitecloud233.modid.omniparticles.study.StudyFacts.record(player, "rail_turn");
        }
    }

    private static boolean swept(Vec3 a,Vec3 b,Vec3 old,Vec3 current,double reach){
        if(old.distanceToSqr(current)>16)old=current;
        int n=Math.min(18,Math.max(1,(int)Math.ceil(old.distanceTo(current)/.16)));
        for(int i=0;i<=n;i++)if(distance2(a,b,old.lerp(current,i/(double)n))<=reach*reach)return true;
        return false;
    }

    private static double distance2(Vec3 a, Vec3 b, Vec3 at) {
        Vec3 step = b.subtract(a);
        double f = Math.max(0, Math.min(1, at.subtract(a).dot(step) / Math.max(.0001, step.lengthSqr())));
        return a.add(step.scale(f)).distanceToSqr(at);
    }

    void detach(long now) {
        if(second!=null)until=Math.min(until,now+120);
        else first=null;
    }

    void clear(ServerPlayer player) {
        if (second != null) {
            MorphResources.release(player, GRAINS);
            VariantHooks.emit(player,"snare_clear");
        }
        first = second = null;
        contacted.clear();
        sprung = false;
        snapped = false;
    }
}
