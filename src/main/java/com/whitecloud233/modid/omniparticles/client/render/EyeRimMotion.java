package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.form.MorphState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Owner-local endpoint playback and forceEye's 7×7 camera word. Never changes the real view. */
final class EyeRimMotion {
    private static final double DAMP = Math.pow(.64,1.5);
    private static final double TURN = (1-DAMP)/((1-.64)*1.5);
    private static final double VELOCITY_DAMP = Math.pow(1-.33,1.5);
    private Shape start = Shape.NATIVE, end = Shape.NATIVE, queued;
    private double started, span = 1, origin = 1, destination = 1;
    private Player actor;
    private Vec3 at, travel = Vec3.ZERO;
    private float yaw, pitch;
    private double cameraX, cameraY;

    record Shape(String family, String pose, float band, float scale) {
        static final Shape NATIVE = new Shape("native","",0,1);
        static Shape from(MorphState state) {
            float form = switch (state.form()) {
                case "human" -> 1;
                case "cube", "ball", "ribbon", "paper", "sand", "shell" -> 2;
                case "swarm" -> 3;
                case "block" -> 4;
                case "boat" -> 5;
                case "puddle" -> 6;
                case "entity" -> 7;
                default -> 0;
            };
            return form==0 ? NATIVE : new Shape(state.form(), state.style(), form, state.scale());
        }
    }

    record Frame(float from, float to, float phase, float trailX, float trailZ, int lag) {
        boolean showsRim() { return from>0 || to>0; }
    }

    void reset() {
        actor = null;
        at = null;
        travel = Vec3.ZERO;
        cameraX = cameraY = 0;
        settle(Shape.NATIVE);
    }

    void observe(Player player, MorphState state, double now, boolean attachedCamera) {
        Shape next = Shape.from(state);
        if (player != actor || at==null || at.distanceToSqr(player.position())>25) {
            reset();
            actor=player;
            settle(next);
            at=player.position();
            yaw=player.getYRot();
            pitch=player.getXRot();
            return;
        }
        advance(now);
        if (!next.equals(queued)) {
            if (start.equals(end)) {
                if(!next.equals(end)) begin(end,next,now);
            } else if (next.equals(start) || next.equals(end)) {
                queued=null;
                double target=next.equals(end)?1:0;
                if(target!=destination) { origin=phase(now); started=now; destination=target; }
            } else queued=next;
        }
        Vec3 delta=player.position().subtract(at).scale(2d/3);
        travel=travel.scale(VELOCITY_DAMP).add(delta.scale(1-VELOCITY_DAMP));
        if (attachedCamera && next.band>0) {
            // Source samples 30 Hz, Forge player motion 20 Hz. Analytic decay over 1.5 source samples.
            cameraX=Mth.clamp(cameraX*DAMP - TURN*Mth.wrapDegrees(player.getYRot()-yaw)/48.,-1.,1.);
            cameraY=Mth.clamp(cameraY*DAMP + TURN*(player.getXRot()-pitch)/42.
                    + 1.5*TURN*Math.max(0.,-delta.y-.23)*.48,-1.,1.);
        } else cameraX=cameraY=0;
        yaw=player.getYRot();
        pitch=player.getXRot();
        at=player.position();
    }

    Frame sample(double now) {
        advance(now);
        double a=Math.toRadians(yaw),s=Math.sin(a),c=Math.cos(a);
        int x=(int)Math.round(cameraX*3),y=(int)Math.round(cameraY*3);
        return new Frame(start.band,end.band,(float)phase(now),
                (float)Mth.clamp(5.5*(travel.x*c+travel.z*s),-1.,1.),
                (float)Mth.clamp(5.5*(travel.z*c-travel.x*s),-1.,1.),
                x==0&&y==0 ? 0 : 1+(x+3)+8*(y+3));
    }

    private void settle(Shape which) {
        start=end=which;
        origin=destination=1;
        queued=null;
    }

    private void advance(double now) {
        while (!start.equals(end)) {
            double arrived=started+span*Math.abs(destination-origin);
            if (now<arrived) return;
            Shape atEnd=destination==1 ? end:start, next=queued;
            settle(atEnd);
            if(next!=null&&!next.equals(atEnd)) begin(atEnd,next,arrived);
        }
    }

    private void begin(Shape from,Shape to,double now) {
        start=from;
        end=to;
        started=now;
        origin=0;
        destination=1;
        // animation.py: source clock runs at 30 Hz, including stance versus scale changes.
        span=(from.band==to.band
                ? (from.family.equals(to.family) && from.scale==to.scale ? 12. : 20.)
                : from.band==5||from.band==6||to.band==5||to.band==6 ? 27.
                : from.band==3||to.band==3 ? 30.:26.) / 30.;
    }

    private double phase(double now) {
        return Mth.clamp(origin+(destination==1?1:-1)*Math.max(0,now-started)/span,0,1);
    }
}
