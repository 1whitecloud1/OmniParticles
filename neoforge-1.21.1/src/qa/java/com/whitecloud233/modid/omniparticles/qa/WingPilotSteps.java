package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.AttachedOrganRenderer;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.client.render.WingPilotPose;
import com.whitecloud233.modid.omniparticles.combat.OrganTelemetry.WingPhase;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.slf4j.LoggerFactory;

/** Real isolated survival flight: no velocity, server pose, render uniform, or landing is injected. */
public final class WingPilotSteps {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniWingPilot");
    private static final String[] REQUIRED={"ready","gust-launch","ascend","cruise","turn-right","turn-left",
            "descend","coast","land","jump-tap","jump-held","nonhuman-control","first-person-no-world-body"};
    private static final Set<String> seen=new LinkedHashSet<>();
    private static CameraType camera;
    private static boolean jumpBefore,upBefore,tapSent,holdSent;
    private static int tapAt,holdAt;
    private static long priorBody,priorWing,eyeBody;
    private static float bankRight;
    private static double ground,lastY,dy;
    private WingPilotSteps() {}

    public static boolean captureAt(int tick){return false;}

    public static void step(Minecraft mc,int t){
        var p=mc.player;
        if(t==0){
            camera=mc.options.getCameraType();mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            jumpBefore=mc.options.keyJump.isDown();upBefore=mc.options.keyUp.isDown();
            mc.options.keyJump.setDown(false);mc.options.keyUp.setDown(false);
            tap("restore","");tap("equip_element","clear");tap("special_motion","0");
            seen.clear();priorBody=priorWing=0;tapSent=holdSent=false;tapAt=holdAt=-1;bankRight=0;
            ground=lastY=p.getY();dy=0;
        }
        if(t==6)tap("select_base_form","human");
        if(t==38)tap("special","wings");
        if(t==57)aim(mc,0,0);

        if(t==68){
            ground=p.getY();aim(mc,0,0);
            tap("special_motion","1");tap("secondary","");
        }
        if(t>=70 && t<186 && t%4==0)tap("special_motion","1");
        if(t==82)aim(mc,0,-23);
        if(t==103)aim(mc,0,0);
        // Rotation changes pass through the real player movement updates; no tracked body yaw is assigned.
        if(t>=127&&t<141)aim(mc,(t-126)*4f,0);
        if(t>=145&&t<160)aim(mc,56f-(t-144)*6f,0);
        if(t==166)aim(mc,-34,21);
        if(t==186){aim(mc,-34,0);tap("special_motion","0");tap("secondary","");}

        if(t==219 && p.onGround())ground=p.getY();
        if(t==230){
            aim(mc,-34,0);
            mc.options.keyJump.setDown(true);
        }
        if(t>=232&&t<=245&&!tapSent&&!p.onGround() && p.getY()>ground+.15){
            // A real vanilla jump has left the floor. Transition from key-up to
            // down/up within one network window, as a short registered wing tap.
            mc.options.keyJump.setDown(false);
            tap("special_motion","0");tap("special_motion","16");tap("special_motion","0");
            tapSent=true;tapAt=t;
        }
        if(t==246){mc.options.keyJump.setDown(false);tap("special_motion","0");}
        if(t>=263&&t<=279&&!holdSent&&p.onGround()){
            ground=p.getY();mc.options.keyJump.setDown(true);
        }
        if(t>=265&&t<=283&&!holdSent&&!p.onGround()&&p.getY()>ground+.15){
            tap("special_motion","0");tap("special_motion","17");holdSent=true;holdAt=t;
        }
        if(holdSent && t>holdAt && t<298 && t%4==0)tap("special_motion","17");
        if(t==292){
            var d=WingPilotPose.lastDraw(p);
            eyeBody=d==null?0:d.count();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if(t==298){
            var d=WingPilotPose.lastDraw(p);
            if(holdSent && eyeBody>0 && d!=null && d.count()==eyeBody)
                check(mc,"first-person-no-world-body",d,false);
            mc.options.keyJump.setDown(false);tap("special_motion","0");
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }

        if(t==326)tap("select_base_form","cube");
        if(t>=338&&t<=344){
            var row=CombatAppearance.look(p);
            if(row!=null&&row.wingOn()&&ClientMorphs.current(p).form().equals("cube")
                    &&WingPilotPose.lastDraw(p)==null&&AttachedOrganRenderer.draws(false,0)>priorWing)
                check(mc,"nonhuman-control",null,true);
        }

        var b=WingPilotPose.lastDraw(p);
        long wing=AttachedOrganRenderer.draws(false,0);
        long body=b==null?0:b.count();
        dx(p.getY());
        if(b!=null&&body>priorBody&&wing>priorWing&&!p.isCreative()&&!p.isSpectator()){
            double alt=p.getY()-ground;
            if(t>=59&&t<68&&p.onGround()&&b.phase()==WingPhase.READY&&b.air()==0)check(mc,"ready",b,true);
            if(t>=69&&t<81&&alt>.22&&b.phase()==WingPhase.FLIGHT&&b.air()>.1&&b.serverPitch()<-.19f)
                check(mc,"gust-launch",b,true);
            if(t>=83&&t<103&&alt>1&&b.phase()==WingPhase.FLIGHT&&b.air()>.7&&b.serverPitch()<-.09f&&dy>.035)
                check(mc,"ascend",b,true);
            if(t>=111&&t<126&&alt>1&&b.phase()==WingPhase.FLIGHT&&b.air()>.85&&b.drive()>.1&&Math.abs(b.serverPitch())<.17)
                check(mc,"cruise",b,true);
            if(t>=130&&t<145&&b.phase()==WingPhase.FLIGHT&&b.air()>.7&&Math.abs(b.bank())>.13
                    &&!seen.contains("turn-right")){bankRight=b.bank();check(mc,"turn-right",b,true);}
            if(t>=146&&t<164&&b.phase()==WingPhase.FLIGHT&&b.air()>.7&&Math.abs(b.bank())>.13&&b.bank()*bankRight<0)
                check(mc,"turn-left",b,true);
            if(t>=170&&t<186&&alt>.25&&b.phase()==WingPhase.FLIGHT&&b.serverPitch()>.09f&&dy<-.026)
                check(mc,"descend",b,true);
            if(t>=187&&t<200&&b.phase()==WingPhase.GLIDE&&b.air()>.5&&alt>.08)
                check(mc,"coast",b,true);
            if(t>=200&&t<229&&p.onGround()&&b.phase()==WingPhase.READY&&b.air()==0&&p.isAlive())
                check(mc,"land",b,true);
            if(tapSent&&t>tapAt&&t<tapAt+14&&b.phase()==WingPhase.FLAP&&b.air()>.12&&alt>.2)
                check(mc,"jump-tap",b,true);
            if(holdSent&&t>=holdAt+7&&t<292&&b.phase()==WingPhase.FLIGHT&&b.air()>.8&&alt>.35)
                check(mc,"jump-held",b,true);
        }
        priorBody=body;priorWing=wing;
        if(t==351){
            var missing=List.of(REQUIRED).stream().filter(k->!seen.contains(k)).toList();
            LOG.info("OMNI_WING_PILOT_RESULT pass={} entries={}/{} missing={} survival={} actualWorld={}",missing.isEmpty(),seen.size(),REQUIRED.length,
                    missing,!p.isCreative()&&!p.isSpectator(),mc.getSingleplayerServer().getWorldData().getLevelName());
            mc.options.keyJump.setDown(jumpBefore);mc.options.keyUp.setDown(upBefore);tap("special_motion","0");
            tap("special","clear_organs");tap("restore","");mc.options.setCameraType(camera);
        }
    }
    private static void dx(double y){dy=y-lastY;lastY=y;}
    private static void aim(Minecraft mc,float yaw,float pitch){mc.player.setYRot(yaw);mc.player.setXRot(pitch);}
    private static void tap(String id,String value){OmniInput.send(id,value,Phase.TAP);}
    private static void check(Minecraft mc,String name,WingPilotPose.Draw d,boolean screenshot){
        if(!seen.add(name))return;
        LOG.info("OMNI_WING_PILOT_CHECK {} body={} pos={} sampledDeltaY={} wingDraws={}",name,d,mc.player.position(),dy,
                AttachedOrganRenderer.draws(mc.options.getCameraType().isFirstPerson(),0));
        if(!screenshot)return;
        String file=mc.getSingleplayerServer().getWorldData().getLevelName()+"-wing-pilot-"+name+".png";
        Screenshot.grab(mc.gameDirectory,file,mc.getMainRenderTarget(),msg->LOG.info("OMNI_WING_PILOT_FRAME {} {}",name,msg.getString()));
    }
}
