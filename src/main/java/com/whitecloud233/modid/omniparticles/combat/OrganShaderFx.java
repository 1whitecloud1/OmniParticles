package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Mode 32 of @2d's organ_kinds.py/organ_fx.py. Gameplay owns each anchor and transition. */
final class OrganShaderFx {
    static final int MODE=32;
    static final int FEATHER=0, GUST=1, PRISM=2, WARD=3, BEAM=4, SLASH=5, SLAM=6, GROUND=7;
    static final int WING_WAKE=3200, FEATHER_START=3201, PRISM_START=3210, HALO_RING=3213, FIELD_START=3214;
    static final int FLYING=0, STUCK=1, RECALLING=2;
    static final int CONE=0, WING_SHIELD=1, RECALL_ARC=2, ROCKET=3;
    static final int ORBIT=0, DEFLECTION=1, RESONANCE=2;
    static final int VOLLEY=0, LIGHTNING=1, PARRY=2;
    static final int SWEEP=0, HOOK=1;
    static final int IMPACT=0, LEAP=1, AFTERSHOCK=2, TSUNAMI=3;
    static final int CRYSTALS=0, LAVA=1, ROOTS=2;

    private static final float TRACK_TIMEOUT=.38f;
    private static final Vec3 ZERO=Vec3.ZERO;
    private OrganShaderFx() {}

    private static float[] v(float x,float y,float z,float w) { return new float[]{x,y,z,w}; }
    private static float px(double blocks) { return (float)(16*blocks); }
    private static float word(CombatTuning mod) { return CombatShaderPayload.word(mod); }

    private static float[] axis(Vec3 direction,float value) {
        Vec3 unit=direction.normalize();
        return CombatShaderPayload.heading(unit.lengthSqr()<1e-9?new Vec3(0,0,1):unit,value);
    }
    private static float[] point(Vec3 location,Vec3 origin,float value) {
        return CombatShaderPayload.offset(location==null?origin:location,origin,value);
    }

    private static boolean fx(ServerPlayer owner,int slot,int param,Vec3 at,float[] a,float[] b,float[] c,float seconds) {
        return slot<0?BedrockFxWire.send(owner,MODE,param,at,a,b,c,seconds,false):
            BedrockFxWire.track(owner,slot,MODE,param,at,a,b,c,seconds,false);
    }

    static void stop(ServerPlayer owner,int slot) {
        if(slot>=0 && !owner.getServer().isStopped()) BedrockFxWire.stop(owner,slot);
    }

    /** A group has at most four visual quills regardless of its authoritative damage/slot count. */
    static boolean feather(ServerPlayer owner,int slot,Vec3 at,Vec3 heading,int count,int phase,CombatTuning mod) {
        int shown=Mth.clamp(count,1,4);
        return fx(owner,slot,FEATHER,at,v(0,0,0,phase),axis(heading,shown+8*((1<<shown)-1)),
            v(word(mod),0,0,0),TRACK_TIMEOUT);
    }

    static void gust(ServerPlayer owner,Vec3 at,Vec3 heading,double radius,Vec3 end,int kind,CombatTuning mod) {
        float lifetime=switch(kind) {case WING_SHIELD->.60f;case ROCKET->.50f;default->.55f;};
        fx(owner,-1,GUST,at,axis(heading,px(radius)),point(end,at,kind),v(word(mod),0,0,0),lifetime);
    }

    /** One world-aligned curtain. Remaining lifetime doubles as an age stamp for late observers. */
    static void rain(ServerPlayer owner, Vec3 eye, Vec3 aim, CombatTuning mod, int age, WingRainSweep sweep) {
        double reach = sweep == null ? WingRainRules.REACH : sweep.reach;
        float[] a = axis(aim, px(WingRainRules.HALF_WIDTH) + 128 * (mod.visual() + 1));
        float[] b = new float[4], c = new float[4];
        for (int i = 0; i < WingRainRules.LANES; i++) {
            float distance = px(sweep == null ? reach : sweep.stop(i));
            if (i < 4) b[i] = distance;
            else c[i - 4] = distance;
        }
        c[3] = px(reach) + 1024 * px(WingRainRules.HALF_HEIGHT);
        fx(owner, WingRainRules.SLOT, WingRainRules.PARAMETER, eye, a, b, c, (WingRainRules.LIFETIME - age) / 20f);
    }

    /** Match the shoulder heights of the source attachment table; unmapped forms get a detached cone. */
    private static float shoulder(ServerPlayer owner) {
        float pixels = switch(MorphSessions.current(owner).form()) {
            case "human" -> 21.4f;
            case "cube" -> 12;
            case "swarm" -> 13;
            case "puddle" -> 1.8f;
            case "ribbon" -> 2.2f;
            case "ball" -> 7.5f;
            case "paper" -> 17;
            case "sand" -> 4.2f;
            case "shell" -> 14;
            default -> 0;
        };
        return pixels*CombatShaderPayload.scale(owner);
    }

    static Wake startWake(ServerPlayer owner,Vec3 at,Vec3 aim,double radius,int kind,CombatTuning mod,long now) {
        float shoulder=shoulder(owner);
        if(shoulder<=0) { gust(owner,at,aim,radius,null,kind,mod); return null; }
        var wake=new Wake(at,aim,radius,kind,mod,shoulder,now);
        wake.visual(owner,now);
        return wake;
    }

    /** Captures the real launch path, bounded to the first four blocks. Never assumes full-speed movement. */
    static final class Wake {
        private final Vec3 at, direction;
        private final float radius, mod, shoulder;
        private final int variant;
        private final long born;
        private Vec3 path=ZERO;
        private long sent=Long.MIN_VALUE;

        private Wake(Vec3 at,Vec3 direction,double radius,int variant,CombatTuning cast,float shoulder,long born) {
            this.at=at;this.direction=direction;this.radius=px(radius);this.variant=variant;
            mod=word(cast);this.shoulder=shoulder;this.born=born;
        }

        boolean visual(ServerPlayer owner,long now) {
            double age=(now-born)/20d;
            if(age>=.68 || owner.distanceToSqr(at)>=24*24) {stop(owner,WING_WAKE);return false;}
            if(sent==now)return true;
            sent=now;
            Vec3 offset=owner.position().subtract(at);
            boolean rocket=variant==ROCKET;
            Vec3 next=rocket?offset.multiply(1,0,1):offset;
            double length=next.length();
            if(path.length()<4-.000625 && length>path.length())
                path=next.scale(Math.min(1,4/length));
            float lift=rocket?px(Math.max(0,offset.y-path.y)):0;
            float coast=rocket?px(Math.max(0,offset.subtract(path).dot(direction))):0;
            fx(owner,WING_WAKE,GUST,at,axis(direction,radius),point(at.add(path),at,variant),
                v(mod,shoulder,lift,coast),(float)Math.min(TRACK_TIMEOUT,Math.max(.056,.68-age)));
            return true;
        }
    }

    static boolean prism(ServerPlayer owner,int slot,Vec3 at,double height,int count,int phase,CombatTuning mod) {
        return fx(owner,slot,PRISM,at,v(0,0,0,phase),v(px(height),Mth.clamp(count,1,3),0,word(mod)),
            v(0,0,0,0),slot<0?.45f:TRACK_TIMEOUT);
    }

    static void ward(ServerPlayer owner,Vec3 at,double radius,int count,boolean guard,long left,long total,CombatTuning mod) {
        fx(owner,HALO_RING,WARD,at,v(px(radius),Mth.clamp(count,0,9),guard?1:0,word(mod)),
            v(left/20f,total/20f,0,0),v(0,0,0,0),Math.min(TRACK_TIMEOUT,left/20f));
    }

    static void beam(ServerPlayer owner,Vec3 at,Vec3 end,int variant,int count,CombatTuning mod) {
        float lifetime=switch(variant) {case LIGHTNING->.5f;case PARRY->.4f;default->1.10f;};
        fx(owner,-1,BEAM,at,point(end,at,variant),v(Mth.clamp(count,1,9),word(mod),0,0),
            v(0,0,0,0),lifetime);
    }

    static void slash(ServerPlayer owner,Vec3 at,Vec3 aim,double radius,Vec3 end,int kind,CombatTuning mod) {
        fx(owner,-1,SLASH,at,axis(aim,px(radius)),point(end,at,kind),
            v(word(mod),0,0,0),kind==HOOK?.60f:.55f);
    }

    static void slam(ServerPlayer owner,Vec3 at,Vec3 aim,double radius,int kind,CombatTuning mod) {
        float lifetime=switch(kind) {case LEAP->.60f;case AFTERSHOCK->.55f;case TSUNAMI->1.20f;default->.90f;};
        fx(owner,-1,SLAM,at,axis(aim,px(radius)),v(kind,word(mod),0,0),
            v(0,0,0,0),lifetime);
    }

    static void ground(ServerPlayer owner,int slot,Vec3 at,Vec3 aim,double radius,int style,long left,long total,CombatTuning mod) {
        fx(owner,slot,GROUND,at,axis(aim,px(radius)),v(style,left/20f,total/20f,word(mod)),v(0,0,0,0),
            Math.min(TRACK_TIMEOUT,left/20f));
    }
}
