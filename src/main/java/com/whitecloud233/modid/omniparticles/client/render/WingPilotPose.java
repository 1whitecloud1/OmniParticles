package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.combat.CombatLook.Payload;
import com.whitecloud233.modid.omniparticles.combat.OrganTelemetry.WingPhase;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.player.AbstractClientPlayer;

/** A single sampled WingStroke drives the wing joints and the human pilot using the same quantized attitude. */
public final class WingPilotPose {
    private static final float[] OFF={0,0,0,0};
    private static final Map<AbstractClientPlayer,Track> TRACKS=new WeakHashMap<>();
    private static final Map<AbstractClientPlayer,Draw> DRAWS=new WeakHashMap<>();
    private WingPilotPose(){}

    static final class Frame {
        final int lane, twist,tips,joints,spread,drive,pitch,bank,flash,opening;
        final boolean beat,thrust;
        final float[] uniform;
        Frame(int lane,int[] packed,AttachmentWingStroke s,int opening){
            this.opening=opening;
            this.lane=lane;twist=packed[0];tips=packed[1];joints=packed[2];
            spread=AttachmentWingStroke.unit(s.spread,31);
            drive=AttachmentWingStroke.unit(s.drive,15);
            pitch=AttachmentWingStroke.unit(.5+.5*s.pitch,255);
            bank=15+(int)Math.round(s.bank*15);
            flash=s.flash;beat=s.beat;thrust=s.dash||s.rush>0;
            uniform=new float[]{spread/31f,drive/15f,pitch/255f*2f-1f,(bank-15f)/15f};
        }
    }
    private static final class Track {
        AttachmentWingStroke stroke=new AttachmentWingStroke();
        Payload row;
        double now;
        float yaw;
        boolean worn;
        long equip=-1;
        Frame frame;
    }

    static Frame frame(AbstractClientPlayer p,Payload row,BodyCoatMotion.Sample m,double now,float yaw,boolean worn){
        var t=TRACKS.computeIfAbsent(p,k->new Track());
        if(t.frame!=null&&t.row==row&&t.now==now&&t.yaw==yaw&&t.worn==worn)return t.frame;
        long equip=row.pose().wingEquip();
        if(t.equip!=equip){t.stroke=new AttachmentWingStroke();t.equip=equip;}
        var phase=worn?row.pose().wingPhase():WingPhase.READY;
        int lane=row.wings()==0?3:phase==WingPhase.SHIELD?2:phase.airbornePose()?1:0;
        int opening = worn ? BedrockFxRenderer.wingRainOpening(p, now) : 0;
        t.frame=new Frame(lane,t.stroke.sample(row,m,now,yaw,lane,opening > 0),t.stroke,opening);
        t.row=row;t.now=now;t.yaw=yaw;t.worn=worn;
        return t.frame;
    }

    /** Rendered world human only. An attachment alone or first-person rim isn't a pilot-body draw. */
    static float[] body(AbstractClientPlayer p,MorphState visual,float pt,float yaw,BodyCoatMotion.Sample motion){
        if(!visual.form().equals("human")||p.isFallFlying()||p.isPassenger())return OFF;
        var row=CombatAppearance.look(p);
        if(row==null||!row.wingOn()||!AttachedOrganRenderer.ready(0))return OFF;
        return frame(p,row,motion,(p.level().getGameTime()+pt)*1.5,yaw,true).uniform;
    }

    /** QA proof is published only after a real world draw, never by the animation sampler. */
    public record Draw(long count,WingPhase phase,float serverPitch,float air,float drive,float pitch,float bank){}
    public static Draw lastDraw(AbstractClientPlayer p){return DRAWS.get(p);}
    static void afterDraw(AbstractClientPlayer p,float[] pose){
        if(!Boolean.getBoolean("omniparticles.nativeQa"))return;
        var prev=DRAWS.get(p);
        var row=CombatAppearance.look(p);
        if(row==null||!row.wingOn()||pose==OFF){
            DRAWS.remove(p);return;
        }
        DRAWS.put(p,new Draw(prev==null?1:prev.count()+1,row.pose().wingPhase(),row.pose().wingPitch(),
                pose[0],pose[1],pose[2],pose[3]));
    }
}
