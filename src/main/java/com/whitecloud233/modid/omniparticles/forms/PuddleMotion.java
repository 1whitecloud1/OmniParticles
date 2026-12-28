package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.variants.VariantHooks;
import com.whitecloud233.modid.omniparticles.variants.PuddleVariantVisuals;
import com.whitecloud233.modid.omniparticles.elements.Element;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Owns one active puddle, one purchased residual field, and an eight-tick surf itinerary. */
final class PuddleMotion {
    private static final String FIELD = "form/field_puddle";
    private static final int SURF_TIME = 8;
    private Pool live, detached;
    private Surf surf;
    private int volume = 100;
    private long cooled;

    private static final class Pool {
        final Vec3 anchor;
        final BlockPos origin;
        final long started;
        final PuddleSurface surface = new PuddleSurface();
        List<PuddleFlow.Cell> graph = List.of();
        final Set<BlockPos> cells = new HashSet<>();
        PuddleFlow pending;
        long until, publishAfter;
        int publishedTint=Integer.MIN_VALUE;
        float scale;
        Element visualRecipe;
        boolean visualPublished;

        Pool(ServerPlayer owner, Vec3 pos, long now, float scale) {
            anchor = pos;
            origin = BlockPos.containing(pos);
            started = now;
            replan(owner, scale);
        }

        void replan(ServerPlayer p, float next) {
            scale = next;
            pending = new PuddleFlow(origin, next, 0, at -> terrain(p, at));
        }

        boolean flow() {
            if (pending == null || !pending.step(20)) return false;
            graph = pending.footprint();
            cells.clear();
            graph.forEach(cell -> cells.add(cell.pos()));
            pending = null;
            return true;
        }
    }

    private static final class Surf {
        final List<Vec3> path;
        final long started;
        Vec3 last;
        int index;
        Surf(List<Vec3> path, long started, Vec3 from) { this.path=path;this.started=started;last=from; }
    }

    boolean spread(ServerPlayer player) {
        if (surf != null) return false;
        if ("spread".equals(MorphSessions.current(player).style())) {
            closeLive(player);
            VariantHooks.emit(player,"collapse");
            return FormTransitions.style(player, "");
        }
        Vec3 foot = player.position();
        if (!supported(player, foot)) {
            Forms.notice(player, "puddle_support");
            return false;
        }
        if (!FormTransitions.style(player, "spread")) return false;
        var state = MorphSessions.current(player);
        live = new Pool(player, foot, player.level().getGameTime(), FormDimensions.effectiveScale(player, state));
        FormPhysics.motion(player,Vec3.ZERO);
        return true;
    }

    boolean primary(ServerPlayer player) {
        if (surf != null) return false;
        Pool pool = live;
        if (pool == null) return spray(player, true);
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        var picked = player.level().clip(new ClipContext(eye,eye.add(look.scale(32)),
                ClipContext.Block.OUTLINE,ClipContext.Fluid.ANY,player));
        BlockPos exact = picked.getType() == HitResult.Type.BLOCK
                ? (pool.cells.contains(picked.getBlockPos()) ? picked.getBlockPos() : picked.getBlockPos().above()) : null;
        List<Vec3> path = route(player,pool,exact,look);
        if (path.isEmpty()) {
            Forms.notice(player,"puddle_no_route");
            return false;
        }
        if (!FormTransitions.style(player,"surf")) return false;
        surf = new Surf(path,player.level().getGameTime(),player.position());
        closeLive(player);
        return true;
    }

    private static List<Vec3> route(ServerPlayer p, Pool pool, BlockPos exact, Vec3 aim) {
        if (pool.cells.size() <= 1) return List.of();
        Map<BlockPos, BlockPos> parent = new HashMap<>();
        Map<BlockPos, Integer> steps = new HashMap<>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(pool.origin);
        steps.put(pool.origin,0);
        BlockPos best = null;
        double facing = -Double.MAX_VALUE;
        while (!queue.isEmpty()) {
            BlockPos current = queue.removeFirst();
            if (!pool.origin.equals(current) && supported(p,Vec3.atBottomCenterOf(current))) {
                double dot = Vec3.atLowerCornerOf(current.subtract(pool.origin)).dot(aim);
                if (current.equals(exact)) { best=current;break; }
                if (best==null || steps.get(current)>steps.get(best)
                        || steps.get(current).equals(steps.get(best)) && dot>facing) {
                    best=current;
                    facing=dot;
                }
            }
            for (Direction direction : new Direction[] {Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST,Direction.DOWN}) {
                BlockPos next=current.relative(direction);
                if (pool.cells.contains(next)&&!steps.containsKey(next)) {
                    parent.put(next,current);
                    steps.put(next,steps.get(current)+1);
                    queue.addLast(next);
                }
            }
        }
        if(best==null)return List.of();
        var reversed = new ArrayDeque<Vec3>();
        for(BlockPos point=best;!point.equals(pool.origin);point=parent.get(point)) reversed.addFirst(Vec3.atBottomCenterOf(point));
        return List.copyOf(reversed);
    }

    private boolean spray(ServerPlayer player, boolean active) {
        Vec3 center = player.position().add(0,.20,0);
        double range = (active ? 2.5 : 1.25) * FormDimensions.effectiveScale(player,MorphSessions.current(player));
        boolean extinguished = player.isOnFire();
        player.clearFire();
        for (var other : FormPhysics.select(player, new AABB(center,center).inflate(range),center,range,24,
                a -> FormPhysics.visible(player,center,FormPhysics.center(a)))) {
            if (FormPhysics.friend(player,other)) {
                extinguished |= other.isOnFire();
                other.clearFire();
            } else if(active && FormPhysics.validTarget(player,other,false)) {
                FormPhysics.propel(other,FormPhysics.flat(other.position().subtract(center)).scale(.38).add(0,.12,0));
                VariantHooks.emit(player,"spray",center,player.getLookAngle(),other,1);
            }
        }
        BlockPos at = player.blockPosition();
        for (Direction neighbor : new Direction[] {Direction.UP,Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST}) {
            BlockPos spot = neighbor == Direction.UP ? at : at.relative(neighbor);
            if (!player.level().hasChunkAt(spot)) continue;
            var block = player.level().getBlockState(spot);
            if ((block.is(Blocks.FIRE) || block.is(Blocks.SOUL_FIRE)) && FormPhysics.mayEdit(player,spot,block)) {
                extinguished |= player.level().removeBlock(spot,false);
            }
        }
        if(active || extinguished) {
            FormShaderCues.waterSpray(player,range);
        }
        if (active) VariantHooks.emit(player,"spray",center,player.getLookAngle());
        return true;
    }

    void tick(ServerPlayer player, Vec3 direction, long now, boolean exterior) {
        Pool pool = live;
        if (pool != null) {
            if (player.position().distanceToSqr(pool.anchor)>2.25 || !supported(player,pool.anchor)
                    || !FormDimensions.swept(player,player.getBoundingBox(),pool.anchor.subtract(player.position()))) {
                closeLive(player);
                FormTransitions.style(player,"");
                return;
            }
            if (player.position().distanceToSqr(pool.anchor)>.0025) FormTransitions.place(player,pool.anchor);
            FormPhysics.motion(player,Vec3.ZERO);
            float scale=FormDimensions.effectiveScale(player,MorphSessions.current(player));
            if(scale!=pool.scale)pool.replan(player,scale);
            pulse(player,pool,0,now);
        } else if(surf!=null) {
            advance(player,surf,now);
        } else {
            if(now%10==0) {
                spray(player,false);
                lava(player,now);
                if(player.isInWater())volume=Math.min(100,volume+15);
            }
            if (!exterior && direction.lengthSqr() > .2) {
                var move = player.getDeltaMovement();
                FormPhysics.motion(player,direction.scale(.20).add(0,move.y,0));
            }
        }
    }

    private void advance(ServerPlayer p, Surf trip, long now) {
        if(p.position().distanceToSqr(trip.last)>2.25) {
            stopSurf(p,false);
            return;
        }
        int goal=(int)Math.min(trip.path.size(),(trip.path.size()*(now-trip.started)+SURF_TIME-1)/SURF_TIME);
        while(trip.index<goal) {
            Vec3 end=trip.path.get(trip.index);
            if (trip.index+1==trip.path.size()&&!supported(p,end)
                    || !FormDimensions.swept(p,p.getBoundingBox(),end.subtract(p.position()))) {
                stopSurf(p,false);
                return;
            }
            FormTransitions.place(p,end);
            FormPhysics.cue(p,ParticleTypes.SPLASH,trip.last.lerp(end,.5),4,.15,.08,.045);
            trip.last=end;
            trip.index++;
            VariantHooks.emit(p,"surf_cell",end,p.getLookAngle());
        }
        if(trip.index==trip.path.size())stopSurf(p,true);
    }

    private void stopSurf(ServerPlayer p,boolean end) {
        surf=null;
        FormTransitions.style(p,"");
        if(end){
            FormShaderCues.waterSurf(p);
            VariantHooks.emit(p,"surf_end",p.position(),p.getLookAngle());
        } else Forms.notice(p,"puddle_no_route");
    }

    void tickDetached(ServerPlayer player,long now) {
        if(detached==null)return;
        if(now>=detached.until)closeDetached(player);
        else pulse(player,detached,1,now);
    }

    private void pulse(ServerPlayer p,Pool pool,int slot,long now) {
        boolean changed=pool.flow();
        if (slot==0) {
            if (changed && !pool.cells.isEmpty()) com.whitecloud233.modid.omniparticles.growth.Growth.relay(p, "puddle");
            pool.visualRecipe = PuddleVariantVisuals.exactRecipe(p);
            PuddleVariantVisuals.ambient(p,pool.graph,pool.visualRecipe,now,now-pool.started);
        }
        if (!pool.graph.isEmpty() && (changed || (now-pool.started)%4==0)) {
            int tint=pool.surface.tint(now);
            var surface=PuddleMaterial.surfaceFx(tint,pool.visualRecipe);
            var shown=pool.graph.stream().filter(c -> now-pool.started+1>=c.arrival()/2d).toList();
            boolean drawn=PuddleVariantVisuals.update(p,slot,pool.origin,shown,surface,surface!=null,
                    slot==0 ? 8 : (int)Math.min(8,pool.until-now));
            if (!drawn && pool.visualPublished) PuddleVariantVisuals.stop(p,slot);
            pool.visualPublished=drawn;
        }
        if(now%10==0){
            pool.surface.sample(p,pool.graph,pool.cells,now,
                    a->{ if(slot==0)VariantHooks.emit(p,"pool",a.position(),null,a,1); });
            if(slot==0)VariantHooks.emit(p,"pool",pool.anchor,p.getLookAngle());
        }
        int tint=PuddleMaterial.choose(pool.surface.tint(now),pool.visualRecipe);
        if(!pool.graph.isEmpty()&&(changed||pool.publishAfter<=now||pool.publishedTint!=tint)){
            pool.publishAfter=now+20;
            pool.publishedTint=tint;
            PuddleWire.publish(p,slot,pool.origin,pool.started,slot==0?now+45:Math.min(now+45,pool.until),
                    tint,pool.graph);
        }
    }

    private static PuddleFlow.Terrain terrain(ServerPlayer p,BlockPos at) {
        if (!p.level().hasChunkAt(at) || p.level().isOutsideBuildHeight(at) || !p.level().getWorldBorder().isWithinBounds(at))
            return PuddleFlow.Terrain.BLOCKED;
        var fluid=p.level().getFluidState(at);
        if (fluid.is(FluidTags.WATER)) return PuddleFlow.Terrain.WATER;
        if (!fluid.isEmpty()) return PuddleFlow.Terrain.BLOCKED;
        var block=p.level().getBlockState(at);
        return block.getCollisionShape(p.level(),at).isEmpty() ? PuddleFlow.Terrain.OPEN : PuddleFlow.Terrain.BLOCKED;
    }

    private static boolean supported(ServerPlayer p,Vec3 pos) {
        AABB body = p.getBoundingBox().move(pos.subtract(p.position()));
        BlockPos at=BlockPos.containing(pos);
        return FormPhysics.blocksClear(p,body)
                && (FormPhysics.support(p,body) || p.level().getFluidState(at).is(FluidTags.WATER)
                    || p.level().getFluidState(at.below()).is(FluidTags.WATER));
    }

    private void lava(ServerPlayer p,long now) {
        if(volume<30||now<cooled)return;
        BlockPos floor = BlockPos.containing(p.position().add(0,-.12,0));
        if(!p.level().hasChunkAt(floor))return;
        var lava = p.level().getBlockState(floor);
        var fluid = lava.getFluidState();
        if(fluid.is(FluidTags.LAVA)&&FormPhysics.mayEdit(p,floor,lava)
                &&p.level().setBlock(floor,(fluid.isSource()?Blocks.OBSIDIAN:Blocks.COBBLESTONE).defaultBlockState(),Block.UPDATE_ALL)) {
            volume-=30;
            cooled=now+10;
            FormPhysics.cue(p,ParticleTypes.CLOUD,p.position(),22,.25,.28,.055);
        }
    }

    boolean cushioned(Player actor) {
        var pos = actor.blockPosition();
        return live!=null && live.cells.contains(pos) || detached!=null && detached.cells.contains(pos);
    }

    boolean containsWater(Vec3 point,long now) {
        BlockPos cell=BlockPos.containing(point.add(0,.05,0));
        return covered(live,cell,now) || detached!=null && now<detached.until && covered(detached,cell,now);
    }

    private static boolean covered(Pool pool,BlockPos cell,long now) {
        return pool!=null && (pool.graph.isEmpty() ? pool.origin.equals(cell) :
                pool.cells.contains(cell) && pool.graph.stream().anyMatch(c -> c.pos().equals(cell) &&
                        now-pool.started+1 >= c.arrival()/2d));
    }

    void react(ServerPlayer player,Vec3 hit,PuddleSurface.Kind type) {
        BlockPos pos=BlockPos.containing(hit);
        long now=player.level().getGameTime();
        if(live!=null&&(live.cells.contains(pos)||live.cells.contains(pos.below())))live.surface.activate(player,type,hit,now);
        if(detached!=null&&(detached.cells.contains(pos)||detached.cells.contains(pos.below())))detached.surface.activate(player,type,hit,now);
    }

    void leave(ServerPlayer p,boolean keep) {
        if (live!=null && keep && !live.graph.isEmpty()) {
            if(detached!=null)closeDetached(p);
            if(MorphResources.borrow(p,FIELD,240)) {
                detached=live;
                detached.visualPublished=false;
                detached.until=p.level().getGameTime()+120;
                detached.publishAfter=0;
            }
        }
        closeLive(p);
        if(!keep)closeDetached(p);
        surf=null;
        volume=100;
        cooled=0;
    }

    private void closeLive(ServerPlayer p) {
        if(live==null)return;
        PuddleWire.publish(p,0,live.origin,live.started,p.level().getGameTime(),0,List.of());
        PuddleVariantVisuals.stop(p,0);
        live=null;
    }

    private void closeDetached(ServerPlayer p) {
        if(detached==null)return;
        PuddleWire.publish(p,1,detached.origin,detached.started,p.level().getGameTime(),0,List.of());
        PuddleVariantVisuals.stop(p,1);
        detached=null;
        MorphResources.release(p,FIELD);
    }
}
