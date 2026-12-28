package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.tuning.Tuning;
import com.whitecloud233.modid.omniparticles.tuning.TuningSnapshot.Timing;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.BitSet;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Source scout state machine. Survival body stays put, targetable and damageable; only the eye is piloted. */
final class GrainScout {
    static final String CLAIM="combat:scout";private final CombatCooldowns costs=new CombatCooldowns();
    private boolean flying,wrote,held; private int bits,frame;private float yaw;private long began,steered=-99,accepted=-99,pressed=-99,transfer=-1,lastMark=-99;
    private ResourceKey<Level> dim;private Vec3 origin,eye,velocity=Vec3.ZERO,landing,goal;
    private boolean marked;
    private long surveyUntil;
    private int duration;
    private double reach;
    private Timing recallDelay, transferDelay;
    private UUID lease,ticket;private BitSet grains=new BitSet();
    boolean active(){return flying;}
    Vec3 eye(){return eye;}
    boolean valid(){return landing!=null;}
    int phase(){return !flying?0:transfer>=0?2:1;}
    HudSync.Buttons hud(ServerPlayer p) {
        String state = !flying ? "ready" : transfer >= 0 ? "transfer" : valid() ? "scouting" : "blocked";
        return new HudSync.Buttons(state, flying ? 0 : costs.remainingTicks(p,"scout"), 0,
                flying ? 0 : costs.totalTicks(p,"scout",500), 0);
    }
    void control(ServerPlayer p,ScoutWire.Steer in){
        long now=p.level().getGameTime();
        if(!active()||!lease.equals(in.lease())||transfer>=0||now==accepted)return;
        bits=in.bits();yaw=in.yaw()*(360f/65536f);steered=accepted=now;
    }
    private void start(ServerPlayer p,long now){
        if(!costs.ready(p,"scout.recall"))return;
        if(flying||com.whitecloud233.modid.omniparticles.combat.PointTransfer.flying(p)||!p.isAlive()||p.isPassenger()||p.getAbilities().flying||!p.onGround()||p.isInWater()||
            ScoutTravel.ground(p,p.position(),.25)==null){
            CombatCooldowns.notice(p,"combat.omniparticles.scout.need_ground");return;}
        var prior=DetachedGrains.claims(p);
        if(!MorphResources.borrow(p,CLAIM,200,GrainRegions.SCOUT)){CombatCooldowns.notice(p,"combat.omniparticles.scout.particles");return;}
        grains=DetachedGrains.acquired(p,prior);lease=UUID.randomUUID();dim=p.level().dimension();
        reach = Tuning.number(p,"scout_reach");
        duration = (int) Tuning.number(p,"scout_time") * 20;
        recallDelay = Tuning.timing(p,"scout.recall",80);
        origin=p.position();eye=p.getEyePosition();velocity=Vec3.ZERO;goal=null;landing=ScoutTravel.ground(p,eye,reach);
        marked=false;surveyUntil=0;
        frame=0;flying=true;wrote=held=false;bits=0;steered=accepted=pressed=-99;transfer=-1;
        began=now;yaw=p.getYRot();present(p,now);
    }
    void action(ServerPlayer p,int button,Phase edge){
        long now=p.level().getGameTime();
        if(!flying){if(button==0&&(edge==Phase.TAP||edge==Phase.RELEASE))start(p,now);return;}
        if(transfer>=0)return;
        if(button==1&&(edge==Phase.TAP||edge==Phase.RELEASE)&&now-lastMark>=2){
            ScoutSurvey.mark(p,eye,now);lastMark=now;
            marked = true;
            landing = ScoutTravel.ground(p,eye,reach);
            if (landing != null && origin.distanceToSqr(landing) >= 144 && origin.distanceToSqr(eye) >= 144) {
                surveyUntil = now + 600;
                com.whitecloud233.modid.omniparticles.growth.Growth.unlock(p,"survey");
            }
            return;
        }
        if(button!=0)return;
        if(edge==Phase.PRESS){held=ScoutTravel.ground(p,eye,reach)!=null;pressed=now;}
        if (edge==Phase.TAP || edge==Phase.RELEASE && pressed>=0 && now-pressed<SpecialMotion.ticks(9)) {
            recall(p);
            return;
        }
        if (edge == Phase.RELEASE && !held && pressed>=0 && now-pressed>=SpecialMotion.ticks(9)) CombatCooldowns.notice(p,"combat.omniparticles.scout.blocked");
        if (edge == Phase.RELEASE && now-pressed >= SpecialMotion.ticks(9) && held) prepare(p,now);
        if(edge==Phase.CANCEL||edge==Phase.RELEASE){held=false;pressed=-99;}
    }
    void recall(ServerPlayer p) {
        if (!flying || transfer >= 0) return;
        if (marked) com.whitecloud233.modid.omniparticles.growth.Growth.unlock(p,"decoy");
        if (p.level().getGameTime() < surveyUntil) {
            com.whitecloud233.modid.omniparticles.study.StudyFacts.record(p,"scout_return");
        }
        end(p,false,false);
    }
    void cancel(){held=false;pressed=-99;bits=0;steered=-99;}
    private void prepare(ServerPlayer p,long now){
        held=false;pressed=-99;
        if (!costs.ready(p,"scout.transfer")) return;
        Vec3 dest=ScoutTravel.ground(p,eye,reach);
        if(dest==null){CombatCooldowns.notice(p,"combat.omniparticles.scout.continue");return;}
        transferDelay = Tuning.timing(p,"scout.transfer",500);
        ticket=ScoutReceipt.reserve(p,dest,transferDelay);if(ticket==null){CombatCooldowns.notice(p,"combat.omniparticles.scout.mass");return;}
        goal=dest;landing=dest;velocity=Vec3.ZERO;bits=0;transfer=now;wrote=false;present(p,now);
    }
    void tick(ServerPlayer p,long now){
        if(!flying)return;
        if(!p.isAlive()||p.isSpectator()||p.isPassenger()||p.isSleeping()||p.isChangingDimension()||
           p.level().dimension()!=dim||now-began>=duration||!wrote&&(p.position().distanceToSqr(origin)>.16||p.isInWater())){
            end(p,now-began<duration,false);return;}
        if(!wrote){p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;}
        if(transfer<0){
            if(held&&now-pressed>=SpecialMotion.ticks(9))prepare(p,now);
            if(transfer<0){
                // Alternate 1 and 2 exact 30 Hz collision-swept substeps per native tick.
                for(int i=0,n=((frame++&1)==0)?1:2;i<n;i++)step(p,now);
                if(now%2==0)landing=ScoutTravel.ground(p,eye,reach);
            }
        }else{
            long elapsed=now-transfer;
            if(!wrote){
                Vec3 check=ScoutTravel.ground(p,eye,reach);
                if(check==null||check.distanceToSqr(goal)>.04){
                    ScoutReceipt.settle(p,ticket);ticket=null;transfer=-1;landing=null;
                    CombatCooldowns.notice(p,"combat.omniparticles.scout.continue");present(p,now);return;}
                if(elapsed>=SpecialMotion.ticks(14)){
                    if(!ScoutReceipt.dispatch(p,ticket)){end(p,true,false);return;}
                    p.connection.teleport(goal.x,goal.y,goal.z,p.getYRot(),p.getXRot());
                    p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;wrote=true;
                }
            }
            if(wrote&&elapsed>=SpecialMotion.ticks(20)){
                boolean arrived=ScoutReceipt.settle(p,ticket);ticket=null;end(p,!arrived,arrived);if(arrived)Forms.scoutLanding(p);return;
            }
        }
        present(p,now);
    }
    private void step(ServerPlayer p,long now){
        int v=now-steered>SpecialMotion.ticks(10)?0:bits;
        double a=Math.toRadians(yaw),x=((v&4)!=0?1:0)-((v&8)!=0?1:0),z=((v&1)!=0?1:0)-((v&2)!=0?1:0),
            y=((v&16)!=0?1:0)-((v&32)!=0?1:0);
        Vec3 forward=new Vec3(-Math.sin(a),0,Math.cos(a)),side=new Vec3(forward.z,0,-forward.x);
        Vec3 wanted=ScoutTravel.limited(forward.scale(z).add(side.scale(x)).add(0,y,0),1).scale(.75);
        Vec3 delta=velocity.scale(.3).add(wanted.scale(.7));
        Vec3 cap=origin.add(ScoutTravel.limited(eye.add(delta).subtract(origin),reach));
        Vec3 next=ScoutTravel.sweep(p,eye,cap.subtract(eye));
        velocity=next.subtract(eye);eye=next;
    }
    private void present(ServerPlayer p,long now){
        // Observer sees the stationary body, not the owner's private landing choice.
        // During reassembly only, Bedrock publicly exposes the actual eye and the committed target.
        if(transfer>=0||now==began||now%4==0)
            TransitWire.send(p,transfer<0?TransitWire.SCOUT:TransitWire.REGATHER,lease.getLeastSignificantBits(),0,
                transfer<0?began:transfer,transfer<0?duration:13,0,origin,transfer<0?origin:goal,transfer<0?origin:eye);
        ScoutWire.view(p,lease,phase(),eye,valid(),Math.max(0,duration-(int)(now-began)));
        ScoutVisual.flying(p,eye,velocity,DetachedGrains.span(grains),DetachedGrains.palette(p),valid(),
            transfer<0?-1:Math.min(1,(now-transfer)/(float)SpecialMotion.ticks(20)));
    }
    void trackBody(ServerPlayer watcher,ServerPlayer owner){
        if(!active()||owner.level().dimension()!=dim)return;
        boolean moving=transfer>=0;
        TransitWire.trackPublic(watcher,owner,moving?TransitWire.REGATHER:TransitWire.SCOUT,
            lease.getLeastSignificantBits(),moving?transfer:began,moving?13:duration,
            origin,moving?goal:origin,moving?eye:origin);
    }
    private static long nowOrZero(ServerPlayer p){return p.level().getGameTime();}
    void end(ServerPlayer p,boolean hurt,boolean arrived){
        if(!flying)return;
        boolean didMove=arrived;
        if(ticket!=null)didMove|=ScoutReceipt.settle(p,ticket);
        if(!p.isRemoved()&&!p.serverLevel().getServer().isStopped()&&p.level().dimension()==dim&&!didMove)
            GrainHomeVisual.returnTo(p,eye,new Vec3(0,28,0),grains,false);
        TransitWire.send(p,TransitWire.SCOUT_STOP,lease.getLeastSignificantBits(),0,nowOrZero(p),0,-1,origin,origin,Vec3.ZERO);
        ScoutVisual.stop(p,hurt);ScoutWire.view(p,lease,0,eye,false,0);
        MorphResources.release(p,CLAIM);
        costs.startResolved(p,"scout",didMove?transferDelay:recallDelay);
        if(hurt)CombatCooldowns.notice(p,"combat.omniparticles.scout.interrupted");
        flying=wrote=held=false;transfer=-1;ticket=null;landing=goal=null;velocity=Vec3.ZERO;bits=0;grains.clear();
    }
}
