package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.combat.DetachedGrains;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.variants.VariantHooks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Limited flight, visible homing stingers, particle wrap and the worker actions. */
final class SwarmMotion {
    private static final String WRAP = "form/swarm_wrap";
    private static final int WRAP_GRAINS = 500;
    private final List<Stinger> stings = new ArrayList<>();
    private final SwarmWrapVisual wrapVisual=new SwarmWrapVisual();
    private UUID wrapped;
    private long wrapUntil;
    private double energy = 100;
    private boolean wetWings;
    private long soakedUntil;
    private long crouchedAt=-1;
    private BlockPos previousPlot;
    private boolean sprinted;
    private long dashReady;
    private long hopUntil;
    private int nextStinger;
    private boolean showingVortex;

    private static final class Stinger {
        final UUID target;
        final long until;
        final int stream;
        Vec3 position;
        Vec3 shown;
        Vec3 older;
        long showAt;
        Vec3 goal = Vec3.ZERO;
        final ArrayDeque<Vec3> route = new ArrayDeque<>();
        long replan;
        int stalls;

        Stinger(LivingEntity aim, Vec3 start, long limit,int stream) {
            target = aim.getUUID();
            position = shown = older = start;
            until = limit;
            this.stream=stream;
        }
    }

    boolean action(ServerPlayer p, boolean primary, int held) {
        if (!primary) return held >= 10 ? vortex(p, true) : work(p);
        boolean wrap = held >= 10;
        LivingEntity aim = FormPhysics.aim(p, 12, .93, !wrap);
        if (aim == null) {
            Forms.notice(p, "round_target");
            return false;
        }
        long now = p.level().getGameTime();
        if (wrap) {
            var before=DetachedGrains.claims(p);
            if (!MorphResources.borrow(p, WRAP, WRAP_GRAINS)) {
                Forms.notice(p, "swarm_grains");
                return false;
            }
            wrapVisual.begin(p,aim,DetachedGrains.acquired(p,before));
            wrapped = aim.getUUID();
            wrapUntil = now + Math.max(10,Math.min(70,Math.round(VariantHooks.emit(p,"wrap_start",aim.position(),p.getLookAngle(),aim,30))));
            aim.stopUsingItem();
            aim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0), p);
            aim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3), p);
            return true;
        }
        if (stings.size() >= 4) FormShaderCues.stingStop(p,stings.remove(0).stream);
        int stream=nextStinger++&3;
        FormShaderCues.stingStop(p,stream);
        stings.add(new Stinger(aim, p.getEyePosition(), now + 36,stream));
        return true;
    }

    void tick(ServerPlayer p, Vec3 direction, int bits, int last, long now, boolean exterior, boolean manualVortex) {
        boolean grounded = p.onGround() || FormPhysics.support(p, p.getBoundingBox());
        boolean wet=p.isInWaterRainOrBubble()||now<soakedUntil;
        double speed=VariantHooks.emit(p,"flight",p.position(),direction,null,wet?.10:.26);
        wetWings=wet&&speed<=.1001;
        double drain=VariantHooks.emit(p,"drain",p.position(),direction,null,wetWings?1.5:1);
        if (grounded || flower(p) || hotBelow(p)) energy=100;
        else if (aboveFloor(p))energy=Math.min(100,energy+1.5);
        else energy=Math.max(0,energy-Math.max(0,drain));
        if(!Double.isFinite(energy))energy=0;

        boolean jumping = MovementIntent.set(bits, MovementIntent.JUMP);
        boolean edge = jumping && !MovementIntent.set(last, MovementIntent.JUMP);
        boolean downward = MovementIntent.set(bits, MovementIntent.SNEAK);
        Vec3 current = p.getDeltaMovement();
        double dy = current.y;
        if (!exterior && grounded && edge) {
            hopUntil = now + 8;
            dy = Math.max(.42, current.y);
        } else if (!exterior && jumping && energy > 0 && !wetWings) {
            dy = .30;
            p.resetFallDistance();
        } else if (!exterior && now >= hopUntil && !grounded) {
            dy = wetWings || energy <= 0 ? Math.min(current.y, -.23) : downward ? -.21 : Math.max(-.035, Math.min(.025, current.y));
            if (!wetWings && energy > 0 && !downward) p.resetFallDistance();
        }
        if (!grounded && direction.lengthSqr() > .2) {
            if(wet && speed>.31 && MovementIntent.set(bits,MovementIntent.FORWARD)) {
                Vec3 flow=p.getLookAngle().normalize().scale(speed);
                current = flow.add(0,jumping?Math.max(0,.3-flow.y):downward?Math.min(0,-.21-flow.y):0,0);
            } else current=direction.scale(Math.max(.07,Math.min(.8,speed))).add(0,dy,0);
        } else {
            current = new Vec3(current.x, dy, current.z);
        }
        if(!exterior)FormPhysics.motion(p, current);

        boolean sprint = p.isSprinting() && MovementIntent.set(bits, MovementIntent.FORWARD);
        if (!exterior && sprint && !sprinted && !wetWings && energy >= 12 && now >= dashReady) {
            if (dash(p)) {
                energy -= 12;
                dashReady = now + 24;
            }
        }
        sprinted = sprint;
        boolean stillCrouch=downward&&!exterior&&!MovementIntent.set(bits,MovementIntent.FORWARD)&&!manualVortex;
        if(stillCrouch){
            if(crouchedAt<0)crouchedAt=now;
            if(now-crouchedAt>=4)vortex(p,false,(int)Math.min(30,now-crouchedAt));
        } else if(crouchedAt>=0) {
            long held=now-crouchedAt;
            crouchedAt=-1;
            if(!exterior&&!manualVortex&&held>=10)vortex(p,true);
        } else if(!manualVortex&&now%8==0){
            gather(p);
            BlockPos floor=p.blockPosition();
            if(MovementIntent.set(bits,MovementIntent.FORWARD)&&!floor.equals(previousPlot)){
                previousPlot=floor;
                if(WorkerFields.use(p,false)>0)VariantHooks.emit(p,"pollinate");
            }
        }

        stings.removeIf(shot -> !flight(p, shot, now));
        if (wrapped != null) {
            if ((now&1)==0 && now<wrapUntil && p.serverLevel().getEntity(wrapped) instanceof LivingEntity target
                    && target.isAlive() && target.distanceToSqr(p)<=24*24) wrapVisual.update(p,target);
            if (now >= wrapUntil || !(p.serverLevel().getEntity(wrapped) instanceof LivingEntity a)
                    || !FormPhysics.validTarget(p, a, true) || a.distanceToSqr(p) > 24 * 24) {
                var ended=p.serverLevel().getEntity(wrapped);
                if(ended instanceof LivingEntity living)VariantHooks.emit(p,"wrap_end",living);
                recall(p);
            } else if (now % 8 == 0) {
                if(FormPhysics.hurt(p, a, "form/swarm_wrap", 1, true))Forms.formCredit(p,20,true);
                a.stopUsingItem();
                if (a instanceof Mob mob) mob.setTarget(null);
                FormShaderCues.swarmJab(p,a);
            }
        }
    }

    private boolean dash(ServerPlayer p) {
        Vec3 aim = p.getLookAngle().normalize(), start = p.position(), end = start;
        AABB body = p.getBoundingBox();
        for (double d = .20; d <= 6.001; d += .20) {
            Vec3 next = start.add(aim.scale(d));
            if (!FormDimensions.clear(p, body.move(next.subtract(start)))) break;
            end = next;
        }
        if (end.distanceToSqr(start) < .25) return false;
        FormTransitions.place(p,end);
        VariantHooks.emit(p,"dash",start,end.subtract(start));
        int hits=0;
        for (var a : FormPhysics.select(p, new AABB(start, end).inflate(.86), start, 7, 12,
                actor -> FormPhysics.validTarget(p, actor, false))) {
            Vec3 middle = FormPhysics.center(a);
            if (segment2(start.add(0, .25, 0), end.add(0, .25, 0), middle) < 1.2
                    && FormPhysics.visible(p, start.add(0, .25, 0), middle)) {
                if(FormPhysics.hurt(p, a, "form/swarm_dash", 3, false))hits++;
            }
        }
        if(hits>0)Forms.formCredit(p,Math.min(120,hits*30),true);
        double lift=p.getBbHeight()*.5;
        FormShaderCues.swarmDash(p,start.add(0,lift,0),end.add(0,lift,0));
        return true;
    }

    private static double segment2(Vec3 a, Vec3 b, Vec3 at) {
        Vec3 d = b.subtract(a);
        double f = Math.max(0, Math.min(1, at.subtract(a).dot(d) / Math.max(.001, d.lengthSqr())));
        return a.add(d.scale(f)).distanceToSqr(at);
    }

    private boolean flight(ServerPlayer p, Stinger shot, long now) {
        if (now >= shot.until || !(p.serverLevel().getEntity(shot.target) instanceof LivingEntity a)
                || !FormPhysics.validTarget(p, a, true)) return false;
        Vec3 from=shot.position, aim=closest(a,from);
        if(!shot.route.isEmpty()&&shot.goal.distanceToSqr(aim)>4)shot.route.clear();
        Vec3 toward=shot.route.isEmpty()?aim:shot.route.peekFirst();
        Vec3 delta=toward.subtract(from);
        Vec3 next=from.add(delta.normalize().scale(Math.min(delta.length(),.575)));
        if(!StingerNavigation.open(p,from,next)){
            if(now>=shot.replan){
                shot.route.clear();
                shot.route.addAll(StingerNavigation.find(p,from,aim,shot.target.hashCode()%2==0));
                shot.goal=aim;
                shot.replan=now+6;
            }
            return ++shot.stalls<18;
        }
        if(!shot.route.isEmpty()&&next.distanceToSqr(toward)<.01)shot.route.removeFirst();
        shot.stalls=0;
        shot.position=next;
        boolean contact=a.getBoundingBox().inflate(.07).contains(next)
                || a.getBoundingBox().inflate(.07).clip(from,next).isPresent();
        if(now>=shot.showAt||contact){
            FormShaderCues.swarmSting(p,shot.stream,shot.shown,shot.older,next,false);
            shot.older=shot.shown;
            shot.shown=next;
            shot.showAt=now+2;
        }
        if (contact) {
            double damage=3+VariantHooks.emit(p,"sting_bonus",next,delta.normalize(),a,0);
            if(FormPhysics.hurt(p,a,"form/swarm_stinger",(float)Math.min(20,Math.max(0,damage)),true)){
                if(FormPhysics.validTarget(p,a,false))Forms.formCredit(p,25,true);
            }
            return false;
        }
        return true;
    }

    private static Vec3 closest(LivingEntity a,Vec3 from) {
        AABB box=a.getBoundingBox().deflate(.02);
        return new Vec3(net.minecraft.util.Mth.clamp(from.x,box.minX,box.maxX),
                net.minecraft.util.Mth.clamp(from.y,box.minY,box.maxY),
                net.minecraft.util.Mth.clamp(from.z,box.minZ,box.maxZ));
    }

    private boolean work(ServerPlayer p) {
        Vec3 middle = p.position().add(0, .25, 0);
        double reach=5*FormDimensions.effectiveScale(p,MorphSessions.current(p));
        int hits=0;
        for (LivingEntity actor : FormPhysics.enemies(p, middle, reach, 6)) {
            if (FormPhysics.hurt(p, actor, "form/swarm_worker", 2, false)) {
                hits++;
                if (actor.getBbWidth() < 1.4) {
                    FormPhysics.propel(actor, FormPhysics.flat(actor.position().subtract(middle)).scale(.55).add(0, .24, 0));
                }
                actor.stopUsingItem();
                energy = Math.min(100, energy + 8);
            }
        }
        int harvested=WorkerFields.use(p,true);
        if (harvested > 0) com.whitecloud233.modid.omniparticles.growth.Growth.unlock(p, "scout");
        gather(p);
        if (hits>0)Forms.formCredit(p,Math.min(125,hits*25),true);
        VariantHooks.emit(p,"worker_burst",middle,p.getLookAngle());
        FormShaderCues.swarmWorker(p,reach,p.getLookAngle(),hits,harvested);
        showingVortex=false;
        return true;
    }

    boolean vortex(ServerPlayer player,boolean release){return vortex(player,release,10);}

    boolean vortex(ServerPlayer player,boolean release,int held) {
        long tick = player.level().getGameTime();
        if (!release && tick % 4 != 0) return false;
        Vec3 center = player.position().add(0, .36, 0), view = player.getLookAngle().normalize();
        boolean activated=release || held>=10;
        double radius=(activated?5:4)*FormDimensions.effectiveScale(player,MorphSessions.current(player));
        AABB range = new AABB(center, center).inflate(radius);
        int count = 0, items = 0;
        for (var stack : player.level().getEntities(player,range,
                e -> e.isAlive()&&(e instanceof ItemEntity||e instanceof net.minecraft.world.entity.ExperienceOrb
                    || e instanceof net.minecraft.world.entity.projectile.AbstractArrow
                    || e instanceof net.minecraft.world.entity.projectile.Snowball||e instanceof net.minecraft.world.entity.item.PrimedTnt))) {
            if (++count > 16) break;
            if (!FormPhysics.visible(player, center, stack.position())) continue;
            stack.setDeltaMovement(release ? view.scale(.85).add(0, .30, 0)
                    : center.subtract(stack.position()).normalize().scale(.26).add(0, .17, 0));
            stack.hurtMarked = true;
            if (activated && stack instanceof ItemEntity && ++items == 3)
                com.whitecloud233.modid.omniparticles.growth.Growth.unlock(player, "singularity");
            // Native item leases and pickup rules are untouched.
        }
        int hits=0;
        boolean sliced=false;
        for (LivingEntity a : FormPhysics.enemies(player, center, radius, 10)) {
            Vec3 toward = center.subtract(a.position()).normalize();
            VariantHooks.emit(player,"vortex_contact",a.position(),toward,a,release?1:0);
            if (release) {
                if (FormPhysics.hurt(player, a, "form/swarm_vortex", 3, false)) {
                    FormPhysics.propel(a, view.scale(.66).add(0, .25, 0));
                    hits++;
                }
            } else {
                FormPhysics.propel(a, toward.scale(activated?.32:.20).add(0,activated?.18:.08,0));
                if(activated&&FormPhysics.hurt(player,a,"form/swarm_vortex_slice",1.5f,false))sliced=true;
                hits++;
            }
        }
        boolean water=com.whitecloud233.modid.omniparticles.elements.ElementLoadout.equipped(player)
                .orElse(null)==com.whitecloud233.modid.omniparticles.elements.Element.WATER ||
                FormMotion.friendlyPuddleAt(player,player.position());
        if(release){
            VariantHooks.emit(player,"vortex_release",center,view);
            FormShaderCues.swarmRelease(player,radius,water,hits,view);
        } else {
            double power=activated?1:Math.min(.95,.45+.50*((held-4)/6d));
            FormShaderCues.swarmVortex(player,radius,water,power,hits,sliced);
        }
        showingVortex=!release;
        return true;
    }

    boolean wet() { return wetWings; }
    void soak(long until) { soakedUntil=Math.max(soakedUntil,until);wetWings=true; }

    private void gather(ServerPlayer p) {
        double radius=Math.max(0,Math.min(11,VariantHooks.emit(p,"gather",p.position(),null,null,5)));
        int limit=radius>5.1?12:6;
        List<Vec3> presented=new ArrayList<>(6);
        Vec3 middle=p.position().add(0,.25,0);
        for(var actor:p.level().getEntities(p,new AABB(middle,middle).inflate(radius),
                e->e.isAlive()&&(e instanceof ItemEntity||e instanceof net.minecraft.world.entity.ExperienceOrb))){
            if(limit<=0)break;
            if(actor.position().distanceToSqr(middle)>radius*radius||!FormPhysics.visible(p,middle,actor.position()))continue;
            Vec3 goal=middle.subtract(actor.position()).normalize();
            double arc=actor.distanceToSqr(p)>2.25?.13:0;
            actor.setDeltaMovement(goal.scale(radius>5.1?1.05:.5).add(-goal.z*arc,arc,goal.x*arc));
            actor.hurtMarked=true;
            if(presented.size()<6)presented.add(actor.position().add(0,.15,0));
            if(actor instanceof ItemEntity item&&actor.distanceToSqr(p)<=2.25){
                int before=item.getItem().getCount();
                item.playerTouch(p);
                if (!item.isAlive() || item.getItem().getCount() < before) {
                    com.whitecloud233.modid.omniparticles.growth.Growth.unlock(p, "scout");
                    com.whitecloud233.modid.omniparticles.growth.Growth.relay(p, "swarm");
                    if (com.whitecloud233.modid.omniparticles.study.StudyHarvest.workerCredit(p,item)) Forms.formCredit(p,20,false);
                }
            }
            limit--;
        }
        FormShaderCues.swarmGather(p,presented);
    }

    private static boolean aboveFloor(ServerPlayer p) {
        if(p.onGround())return true;
        return FormPhysics.clip(p,p.position(),p.position().add(0,-3,0)).getType()==HitResult.Type.BLOCK;
    }

    private static boolean hotBelow(ServerPlayer p) {
        if(p.level().getGameTime()%10!=0)return false;
        for(int i=1;i<=4;i++){
            var state=p.level().getBlockState(p.blockPosition().below(i));
            if(state.is(Blocks.MAGMA_BLOCK)||state.is(Blocks.CAMPFIRE)
                    ||state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA))return true;
        }
        return false;
    }

    private static boolean flower(ServerPlayer p) {
        return p.level().getBlockState(BlockPos.containing(p.position())).is(BlockTags.FLOWERS);
    }

    private void recall(ServerPlayer p) {
        wrapVisual.clear(p);
        if (wrapped != null) MorphResources.release(p, WRAP);
        wrapped = null;
    }

    void leave(ServerPlayer p) {
        recall(p);
        for(var shot:stings)FormShaderCues.stingStop(p,shot.stream);
        stings.clear();
        if(showingVortex)FormShaderCues.vortexStop(p);
        showingVortex=false;
        sprinted = false;
        wetWings=false;
        soakedUntil=0;
        crouchedAt=-1;
        previousPlot=null;
        energy = 100;
    }
}
