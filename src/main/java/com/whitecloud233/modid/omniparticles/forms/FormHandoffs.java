package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Only short-lived authoritative form handoffs. A shape effect cannot grant its own ticket. */
final class FormHandoffs {
    private static Predicate<ServerPlayer> lockedMimic=p->false;
    private static final int HIDDEN_TICKS=40, AMBUSH_TICKS=30, SHOCK_COOLDOWN=16;
    private long hiddenAt=-1, ambushUntil=-1, nextShock;
    private String hiddenShape="";
    private Vec3 disguise, pendingOrigin;
    private BaseForm pending;

    static void bindMimicLock(Predicate<ServerPlayer> value){lockedMimic=value;}

    void tick(ServerPlayer p,MorphState body) {
        long now=p.level().getGameTime();
        String form=body.form();
        boolean hidden=(form.equals("block") && lockedMimic.test(p))||
                (form.equals("entity") && p.isShiftKeyDown() && p.getDeltaMovement().lengthSqr()<.012);
        if(hidden){
            if(hiddenAt<0 || !hiddenShape.equals(form)){
                hiddenAt=now; hiddenShape=form;
            }
            disguise=p.position();
        } else {
            emerge(now);
        }
    }

    private void emerge(long now) {
        if(hiddenAt>=0 && now-hiddenAt>=HIDDEN_TICKS) ambushUntil=now+AMBUSH_TICKS;
        hiddenAt=-1;
        hiddenShape="";
    }

    void change(MorphSessions.Change change) {
        if(change.before().form().equals(change.after().form()))return;
        long now=change.player().level().getGameTime();
        emerge(now);
        pending=null;
        BaseForm to=BaseForm.byId(change.after().form());
        if(to!=null && (to==BaseForm.BALL||to==BaseForm.SWARM||to==BaseForm.RIBBON)
                && disguise!=null && now<ambushUntil){
            pending=to;
            pendingOrigin=disguise;
            ambushUntil=-1;
            disguise=null;
        }
    }

    void act(ServerPlayer p,BaseForm form,SolidMotion solid,SurfaceMotion surface,SwarmMotion swarm) {
        if(pending==null)return;
        boolean matches=pending==form;
        pending=null;
        if(!matches)return;
        Vec3 aim=p.getLookAngle();
        switch(form){
            case BALL -> solid.ambush(p);
            case RIBBON -> surface.action(p,BaseForm.RIBBON,true,0);
            case SWARM -> {
                FormPhysics.motion(p,aim.scale(1.1));
                swarm.vortex(p,true);
            }
            default -> {return;}
        }
        FormShaderCues.ambush(p,pendingOrigin,aim);
    }

    void land(ServerPlayer p,float distance) {
        MorphState current=MorphSessions.current(p);
        if(distance<1||current.scale()<=1 || !(current.form().equals("cube")||current.form().equals("ball")))return;
        long now=p.level().getGameTime();
        if(now<nextShock)return;
        nextShock=now+SHOCK_COOLDOWN;
        shock(p,4*FormDimensions.effectiveScale(p,current));
    }

    static void shock(ServerPlayer p,double reach) {
        Vec3 at=p.position();
        int hits=0;
        for(var enemy:FormPhysics.enemies(p,at.add(0,.17,0),reach,18)){
            if(FormPhysics.hurt(p,enemy,"form/landing_wave",3,false)){
                FormPhysics.propel(enemy,FormPhysics.flat(enemy.position().subtract(at)).scale(.8).add(0,.13,0));
                hits++;
            }
        }
        if(hits>0)Forms.formCredit(p,Math.min(180,45*hits),true);
        FormShaderCues.shock(p,reach);
    }
}
