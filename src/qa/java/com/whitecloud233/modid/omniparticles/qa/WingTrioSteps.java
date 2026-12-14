package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.AttachedOrganRenderer;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.client.render.WingPilotPose;
import com.whitecloud233.modid.omniparticles.combat.OrganTelemetry.WingPhase;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.slf4j.LoggerFactory;

/** Combined wings, halo, & claw; all lanes are worn, not detached proxies. */
public final class WingTrioSteps {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniWingTrio");
    private static CameraType camera;
    private static double ground;
    private static boolean ready,flying,glide,land,probeAsked;
    private static long lastBody;
    private WingTrioSteps(){}
    public static boolean captureAt(int tick){return false;}
    public static void step(Minecraft mc,int t){
        var p=mc.player;
        if(t==0){
            ready=flying=glide=land=probeAsked=false;lastBody=0;
            camera=mc.options.getCameraType();mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            tap("restore","");tap("equip_element","clear");
        }
        if(t==6)tap("select_base_form","human");
        if(t==29)tap("special","wings");
        if(t==38)tap("special","halo");
        if(t==47)tap("special","claw");
        if(t==70){tap("special","wings");p.setXRot(0);p.setYRot(22);ground=p.getY();}
        if(t==78){tap("special_motion","1");tap("secondary","");}
        if(t>=80&&t<=100&&t%4==0)tap("special_motion","1");
        if(t==102){tap("special_motion","0");tap("secondary","");}
        var b=WingPilotPose.lastDraw(p);
        var row=CombatAppearance.look(p);
        boolean all=b!=null&&b.count()>lastBody&&row!=null&&row.wingOn()&&row.haloOn()&&row.clawOn()
                &&AttachedOrganRenderer.mask()==7&&!p.isCreative()&&!p.isSpectator();
        if(all&&t>=71&&t<78&&!ready&&b.phase()==WingPhase.READY&&b.air()==0){
            ready=true;shot(mc,"ready",b);
        }
        if(all&&t>=80&&t<102&&b.phase()==WingPhase.FLIGHT&&b.air()>.3&&p.getY()>ground+.33){
            if(!probeAsked){
                for(int lane=0;lane<3;lane++)AttachedOrganRenderer.probe(false,lane);
                probeAsked=true;
            }else if(!flying&&AttachedOrganRenderer.samples(false,0)>0&&AttachedOrganRenderer.samples(false,1)>0
                    &&AttachedOrganRenderer.samples(false,2)>0){
                flying=true;shot(mc,"triple-flight",b);
            }
        }
        if(all&&t>=103&&t<114&&!glide&&b.phase()==WingPhase.GLIDE&&b.air()>.4){
            glide=true;shot(mc,"triple-coast",b);
        }
        if(all&&t>=117&&t<153&&!land&&b.phase()==WingPhase.READY&&p.onGround()&&b.air()==0){
            land=true;shot(mc,"triple-land",b);
        }
        lastBody=b==null?0:b.count();
        if(t==154){
            LOG.info("OMNI_WING_TRIO_RESULT pass={} ready={} flight={} glide={} land={} fragments={},{},{}",
                    ready&&flying&&glide&&land,ready,flying,glide,land,AttachedOrganRenderer.samples(false,0),
                    AttachedOrganRenderer.samples(false,1),AttachedOrganRenderer.samples(false,2));
            tap("special_motion","0");tap("special","clear_organs");tap("restore","");mc.options.setCameraType(camera);
        }
    }
    private static void tap(String id,String value){OmniInput.send(id,value,Phase.TAP);}
    private static void shot(Minecraft mc,String key,WingPilotPose.Draw b) {
        String prefix=mc.getSingleplayerServer().getWorldData().getLevelName();
        LOG.info("OMNI_WING_TRIO_CAPTURE {} pose={} organMask={}",key,b,AttachedOrganRenderer.mask());
        Screenshot.grab(mc.gameDirectory,prefix+"-wing-trio-"+key+".png",mc.getMainRenderTarget(),
                m->LOG.info("OMNI_WING_TRIO_FRAME {} {}",key,m.getString()));
    }
}
