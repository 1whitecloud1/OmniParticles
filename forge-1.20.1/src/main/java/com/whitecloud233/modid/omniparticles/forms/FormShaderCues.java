package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Source form_moves.py and form_fx.py wire contract. Gameplay controllers supply
 * actual, committed endpoints, hits, and resources; no predictions affect the world. */
final class FormShaderCues {
    static final int MODE = 31;
    private static final int ROLL_SLOT = 0x4a00, VORTEX_SLOT = 0x4a01, STING_SLOT_BASE = 0x4a04;
    private static final float AT_30_HZ=1f/30;
    private static final float[] ZERO = {0,0,0,0};

    enum Kind {
        SHELL_ABSORB(0,.90f), SHELL_BURST(1,.90f), SHELL_GUARD(2,.55f), SHELL_RECOVER(3,.60f),
        SWARM_DASH(4,.60f), SWARM_STING(5,8*AT_30_HZ), SWARM_VORTEX(6,15*AT_30_HZ),
        SWARM_RELEASE(7,.80f), SWARM_GATHER(8,.60f), SWARM_JAB(9,.45f), SWARM_PART(10,.45f),
        RIBBON_HOOK(11,.55f), RIBBON_LUNGE(12,.70f), RIBBON_BIND(13,.80f), RIBBON_SNAP(14,.60f),
        BALL_ROLL(15,8*AT_30_HZ), BALL_HIT(16,.55f), BALL_BOUNCE(17,.45f),
        WATER_SPRAY(18,.90f), WATER_SURF(19,.70f), SAND_DIVE(20,.70f), SAND_EMERGE(21,.80f),
        BALL_PARRY(22,.40f), PAPER_SLIP(23,.40f), HANDOFF_AMBUSH(24,.55f), HANDOFF_SHOCK(25,.60f),
        SWARM_WORKER(26,.65f);
        final int id;
        final float seconds;
        Kind(int id,float seconds){this.id=id;this.seconds=seconds;}
    }

    private FormShaderCues() {}

    private static void show(ServerPlayer p,Kind k, Vec3 at, float[] a,float[] b,float[] aim) {
        BedrockFxWire.send(p,MODE,k.id,at,a,b,aim,k.seconds,true);
    }
    private static void trace(ServerPlayer p,int slot, Kind k,Vec3 at,float[] a,float[] b,float[] aim) {
        BedrockFxWire.track(p,slot,MODE,k.id,at,a,b,aim,k.seconds,true);
    }

    static void shellCollect(ServerPlayer p,Vec3 source,String material,int plates, boolean recover) {
        Vec3 at=p.position();
        show(p,recover?Kind.SHELL_RECOVER:Kind.SHELL_ABSORB,at,offset(source,at,ink(material)),
                vec(half(p),height(p),plates,shellCoat(p)),ZERO);
    }
    static void shellBurst(ServerPlayer p,double radius,String material,int plates) {
        show(p,Kind.SHELL_BURST,p.position(),vec(radius*16,ink(material),plates,height(p)),vec(half(p),0,0,shellCoat(p)),ZERO);
    }
    static void shellGuard(ServerPlayer p,Vec3 toward,String material,int used) {
        show(p,Kind.SHELL_GUARD,p.position(),heading(level(toward,p),ink(material)),
                vec(half(p),height(p),used,shellCoat(p)),ZERO);
    }
    static void swarmDash(ServerPlayer p,Vec3 from,Vec3 to) {
        show(p,Kind.SWARM_DASH,from,offset(to,from,0),ZERO,ZERO);
    }
    static void swarmSting(ServerPlayer p,int stream,Vec3 from,Vec3 older,Vec3 end,boolean healing) {
        trace(p,STING_SLOT_BASE+stream,Kind.SWARM_STING,end,offset(from,end,healing?1:0),
                offset(older,end,Kind.SWARM_STING.seconds),heading(end.subtract(from).normalize(),0));
    }
    static void stingStop(ServerPlayer p,int stream) { BedrockFxWire.stop(p,STING_SLOT_BASE+stream); }
    static void swarmVortex(ServerPlayer p,double radius,boolean water,double power,int hits,boolean cutting) {
        trace(p,VORTEX_SLOT,Kind.SWARM_VORTEX,p.position(),vec(radius*16,Kind.SWARM_VORTEX.seconds,water?1:0,power),
                vec(coat(p),hits,cutting?1:0,0),ZERO);
    }
    static void swarmRelease(ServerPlayer p,double radius,boolean water,int hits,Vec3 aim) {
        vortexStop(p);
        show(p,Kind.SWARM_RELEASE,p.position(),vec(radius*16,coat(p),water?1:0,hits),ZERO,
                aim==null?ZERO:heading(aim.normalize(),0));
    }
    static void vortexStop(ServerPlayer p){BedrockFxWire.stop(p,VORTEX_SLOT);}
    static void swarmGather(ServerPlayer p,List<Vec3> loot) {
        if(loot.isEmpty())return;
        Vec3 anchor=p.position().add(0,.3,0);
        float[] a=new float[4],b=new float[4];
        for(int i=0;i<Math.min(6,loot.size());i++){
            float value=beamWord(loot.get(i),anchor);
            if(i<4)a[i]=value;
            else b[i-4]=value;
        }
        show(p,Kind.SWARM_GATHER,anchor,a,b,ZERO);
    }
    static void swarmJab(ServerPlayer p,LivingEntity target) {
        show(p,Kind.SWARM_JAB,target.position(),vec(half(target),height(target),0,0),ZERO,ZERO);
    }
    static void swarmPart(ServerPlayer p) {
        show(p,Kind.SWARM_PART,p.position(),vec(half(p),height(p),0,0),ZERO,ZERO);
    }
    static void swarmWorker(ServerPlayer p,double radius,Vec3 aim,int hits,int harvested) {
        vortexStop(p);
        show(p,Kind.SWARM_WORKER,p.position(),vec(radius*16,coat(p),hits,harvested),ZERO,heading(aim.normalize(),0));
    }
    static void ribbonHook(ServerPlayer p,Vec3 end) {
        Vec3 look=p.getLookAngle(),at=p.getEyePosition().add(-.24*look.z,-.3,.24*look.x);
        show(p,Kind.RIBBON_HOOK,at,offset(end,at,0),ZERO,ZERO);
    }
    static void ribbonLunge(ServerPlayer p,Vec3 from,Vec3 to) {
        show(p,Kind.RIBBON_LUNGE,from,offset(to,from,0),ZERO,ZERO);
    }
    static void ribbonBind(ServerPlayer p,Vec3 from,LivingEntity target) {
        double pixels=height(target);
        Vec3 at=target.position().add(0,target.getBbHeight()*.5,0);
        show(p,Kind.RIBBON_BIND,at,vec(Math.max(4.8,pixels*.25),pixels,0,0),offset(from,at,0),ZERO);
    }
    static void ribbonSnap(ServerPlayer p,Vec3 at){show(p,Kind.RIBBON_SNAP,at,ZERO,ZERO,ZERO);}

    static void ballRoll(ServerPlayer p,Vec3 direction,double power) {
        trace(p,ROLL_SLOT,Kind.BALL_ROLL,p.position(),heading(level(direction,p),Math.min(1,power)),
                vec(half(p),Kind.BALL_ROLL.seconds,0,0),ZERO);
    }
    static void rollStop(ServerPlayer p){BedrockFxWire.stop(p,ROLL_SLOT);}
    static void ballHit(ServerPlayer p,LivingEntity target,Vec3 direction,double power) {
        show(p,Kind.BALL_HIT,target.position(),heading(level(direction,p),Math.min(1,power)),
                vec(half(target),height(target),0,0),ZERO);
    }
    static void ballBounce(ServerPlayer p,Vec3 intoSurface) {
        show(p,Kind.BALL_BOUNCE,p.position(),heading(intoSurface.normalize(),0),vec(half(p),height(p),0,0),ZERO);
    }
    static void waterSpray(ServerPlayer p,double radius) {
        show(p,Kind.WATER_SPRAY,p.position(),vec(radius*16,0,0,0),ZERO,ZERO);
    }
    static void waterSurf(ServerPlayer p) {
        show(p,Kind.WATER_SURF,p.position(),vec(Math.max(8,half(p)),0,0,0),ZERO,ZERO);
    }
    static void sand(ServerPlayer p,BlockState floor,boolean emerged) {
        String path=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(floor.getBlock()).getPath();
        int color=path.contains("red_sand")?0xd87944:path.contains("snow")?0xeef5fb:
                path.contains("gravel")?0x9d958d:path.contains("sand")?0xe7bf76:0x93704a;
        show(p,emerged?Kind.SAND_EMERGE:Kind.SAND_DIVE,p.position(),vec(color,Math.max(6,half(p)),0,0),ZERO,ZERO);
    }
    static void parry(ServerPlayer p,Vec3 incoming,boolean ball) {
        show(p,ball?Kind.BALL_PARRY:Kind.PAPER_SLIP,p.position(),heading(incoming.normalize(),0),vec(half(p),height(p),0,0),ZERO);
    }
    static void ambush(ServerPlayer p,Vec3 disguise,Vec3 attack) {
        show(p,Kind.HANDOFF_AMBUSH,disguise,heading(level(attack,p),0),vec(half(p),height(p),0,0),ZERO);
    }
    static void shock(ServerPlayer p,double reach) {
        show(p,Kind.HANDOFF_SHOCK,p.position(),vec(reach*16,0,0,0),vec(half(p),height(p),0,0),ZERO);
    }

    private static int shellCoat(ServerPlayer p){return ElementLoadout.free(p)?7:coat(p);}
    private static int coat(ServerPlayer p) {
        return ElementLoadout.free(p)?0:ElementLoadout.equipped(p).map(VariantVisuals::coatCode).orElse(0);
    }
    private static int ink(String material) {
        return switch(material) {
            case "ice" -> 0x8fe3ff;
            case "obsidian" -> 0x9a6bff;
            case "magma" -> 0xff7a2e;
            case "wood" -> 0xd09a55;
            case "metal" -> 0xd4dbe4;
            default -> 0xb9c2cc;
        };
    }
    private static double half(LivingEntity who){return 8*who.getBbWidth();}
    private static double height(LivingEntity who){return 16*who.getBbHeight();}
    private static Vec3 level(Vec3 d,ServerPlayer p) {
        Vec3 flat=d==null?Vec3.ZERO:FormPhysics.flat(d);
        return flat.lengthSqr()<.001?MovementIntent.horizontal(MovementIntent.FORWARD,p.getYRot()):flat;
    }
    private static float[] offset(Vec3 point,Vec3 origin,double w) {
        Vec3 v=point.subtract(origin);
        return vec(v.x*16,v.y*16,-v.z*16,w);
    }
    private static float[] heading(Vec3 aim,double w){return vec(aim.x,aim.y,-aim.z,w);}
    private static float[] vec(double a,double b,double c,double d){return new float[]{(float)a,(float)b,(float)c,(float)d};}
    private static float beamWord(Vec3 point,Vec3 origin) {
        Vec3 v=point.subtract(origin).scale(4);
        return scalar(v.x)+256*scalar(v.y)+65536*scalar(-v.z);
    }
    private static int scalar(double value) {
        // Python 2.7 round() ties away from zero; the word remains below 2^24.
        return 128+(int)Math.max(-127,Math.min(127,Math.copySign(Math.floor(Math.abs(value)+.5),value)));
    }
}
