package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.AttachedOrganRenderer;
import com.whitecloud233.modid.omniparticles.client.render.BodyCoatRenderer;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.ArrayList;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.slf4j.LoggerFactory;

/** Source-cell transport, sampled on the actual Forge survival world color/depth target.
 * The measuring pass discards non-selected cells and never changes the image. */
public final class AttachmentFlowSteps {
    private static final String[] NAMES={"wing","halo","claw","all"};
    private static final String[] INTENTS={"wings","halo","claw","clear_organs"};
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniFlowQA");
    private static final ArrayList<String> misses=new ArrayList<>();
    private static CameraType camera;
    private static long serial,eyeSerial;
    private static int checks,up,down;
    private static boolean frontRecorded,rearRecorded,frontMid,rearMid,upMonotone,downMonotone;
    private static final int[] priorUp=new int[3],priorDown=new int[3];
    private static int reverseFrom,reverseEarly;
    private static int clawLevel(BodyCoatRenderer.FlowSample s){return s==null?-1:s.loans()>>12&63;}

    private AttachmentFlowSteps() {}
    private static void tap(String key,String val){OmniInput.send(key,val,Phase.TAP);}
    private static void check(String name,boolean ok,Object data){
        checks++;if(!ok)misses.add(name);
        LOG.info("OMNI_FLOW_CHECK {} pass={} {}",name,ok,data);
    }
    private static void shot(Minecraft mc,String tag){
        var name=mc.getSingleplayerServer().getWorldData().getLevelName();
        Screenshot.grab(mc.gameDirectory,name+"-flow-"+tag+".png",mc.getMainRenderTarget(),
                msg->LOG.info("OMNI_FLOW_FRAME {} {}",tag,msg.getString()));
    }
    private static BodyCoatRenderer.FlowSample take(int mode){
        var s=BodyCoatRenderer.flowSample();
        if(s==null||s.serial()<=serial||s.mode()!=mode)return null;
        serial=s.serial();return s;
    }
    private static boolean held(Minecraft mc,int wanted){
        var look=CombatAppearance.look(mc.player);
        int mask=look==null?0:(look.wingOn()?1:0)|(look.haloOn()?2:0)|(look.clawOn()?4:0);
        return mask==wanted && (look==null || look.hidden().cardinality()==look.wingCells()+look.haloCells()+look.clawCells());
    }
    private static int loanWord(int lane){return lane==3?262143:63<<(lane*6);}
    private static void stream(Minecraft mc,int lane,int mode,boolean recall){
        var s=take(mode);
        if(s==null)return;
        int[] prior=recall?priorDown:priorUp;
        for(int i=0;i<3;i++)if(lane==i||lane==3){
            int value=s.loans()>>(i*6)&63;
            if(recall){downMonotone&=value<=prior[i];}else{upMonotone&=value>=prior[i];}
            prior[i]=value;
        }
        if(s.fragments()<=0||s.loans()<=0||s.loans()>=loanWord(lane))return;
        if(recall){
            down++;
            if(!rearRecorded){shot(mc,NAMES[lane]+"-return-moving");rearRecorded=true;}
            if(!rearMid&&s.fragments()>1000){shot(mc,NAMES[lane]+"-return-mid");rearMid=true;}
        }else{
            up++;
            if(!frontRecorded){shot(mc,NAMES[lane]+"-equip-moving");frontRecorded=true;}
            if(!frontMid&&s.fragments()>1000){shot(mc,NAMES[lane]+"-equip-mid");frontMid=true;}
        }
        LOG.info("OMNI_FLOW_MOVING lane={} returning={} fragments={} word={}",NAMES[lane],recall,s.fragments(),s.loans());
    }
    private static boolean eyeNeverDrewWorld(){
        var s=BodyCoatRenderer.flowSample();return s==null||s.serial()==eyeSerial;
    }
    private static int clawGrowth(){return AttachedOrganRenderer.growth()>>12&63;}

    public static void step(Minecraft mc,int t) {
        if(t==0){
            checks=0;misses.clear();serial=0;
            camera=mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            tap("restore","");
            tap("equip_element","clear");
            var server=mc.getSingleplayerServer();var id=mc.player.getUUID();
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);
                if(p!=null)p.connection.teleport(p.getX(),p.getY(),p.getZ(),-35f,13f);
            });
        }
        if(t==6)tap("select_base_form","human");
        if(t>=24&&t<192){
            int lane=(t-24)/42,k=(t-24)%42,wanted=lane==3?7:1<<lane;
            int source=5+lane,moving=1+lane;
            String n=NAMES[lane];
            if(k==0){
                up=down=0;
                frontRecorded=rearRecorded=frontMid=rearMid=false;
                upMonotone=downMonotone=true;
                java.util.Arrays.fill(priorUp,0);java.util.Arrays.fill(priorDown,63);
                BodyCoatRenderer.probeFlow(source);
            }
            if(k==3){
                var s=take(source);
                check(n+"_before",s!=null&&s.loans()==0&&s.fragments()>0&&held(mc,0),s);
                shot(mc,n+"-body-before");
                tap("special",INTENTS[lane==3?0:lane]);
                if(lane==3){tap("special","halo");tap("special","claw");}
            }
            if(k>=4&&k<=19){
                stream(mc,lane,moving,false);
                if(k<17)BodyCoatRenderer.probeFlow(moving);
            }
            if(k==20)BodyCoatRenderer.probeFlow(source);
            if(k==23){
                var s=take(source);
                check(n+"_equip_body_motion",up>0&&upMonotone,"frames="+up+" monotone="+upMonotone);
                check(n+"_donors_only_hidden_when_worn",s!=null&&s.loans()==loanWord(lane)&&s.fragments()==0&&held(mc,wanted),s);
                shot(mc,n+"-body-worn");
                tap("special",lane==3?"clear_organs":"detach:"+INTENTS[lane]);
            }
            if(k>=24&&k<=36){
                stream(mc,lane,moving,true);
                if(k<35)BodyCoatRenderer.probeFlow(moving);
            }
            if(k==37)BodyCoatRenderer.probeFlow(source);
            if(k==40){
                var s=take(source);
                check(n+"_recall_body_motion",down>0&&downMonotone,"frames="+down+" monotone="+downMonotone);
                check(n+"_donors_have_returned",s!=null&&s.loans()==0&&s.fragments()>0&&held(mc,0),s);
                shot(mc,n+"-body-returned");
            }
        }
        if(t==192){
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            tap("special","claw");
            var s=BodyCoatRenderer.flowSample();eyeSerial=s==null?0:s.serial();
        }
        if(t==196){
            AttachedOrganRenderer.probe(true,2);
            BodyCoatRenderer.probeFlow(3);
        }
        if(t==198){
            // The first source frames begin just outside the screen. A zero-sample
            // query is valid evidence there, not a failed stationary claw.
            int early=AttachedOrganRenderer.samples(true,2),word=clawGrowth();
            check("first_person_early_no_world_body",early>=0&&word>0&&word<63&&eyeNeverDrewWorld(),
                    "eyeSamples="+early+" growth="+word);
            shot(mc,"first-person-early");
        }
        if(t==202)AttachedOrganRenderer.probe(true,2);
        if(t==205){
            int mid=AttachedOrganRenderer.samples(true,2);
            check("first_person_enters_from_edge",mid>0&&eyeNeverDrewWorld(),"eyeSamples="+mid+" growth="+clawGrowth());
            shot(mc,"first-person-enter");
        }
        if(t==207)AttachedOrganRenderer.probe(true,2);
        if(t==211){
            int eye=AttachedOrganRenderer.samples(true,2);
            check("first_person_organ_not_world_body",eye>0&&clawGrowth()==63&&eyeNeverDrewWorld(),
                    "eyeSamples="+eye+" growth="+clawGrowth());
            shot(mc,"first-person");
            BodyCoatRenderer.probeFlow(0);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            tap("special","detach:claw");
        }
        if(t==215)BodyCoatRenderer.probeFlow(3);
        if(t==217){
            var s=take(3);reverseFrom=clawLevel(s);
            check("return_in_flight_before_retarget",reverseFrom>0&&reverseFrom<63&&held(mc,0),s);
            tap("special","claw");
        }
        if(t==219)BodyCoatRenderer.probeFlow(3);
        if(t==221)reverseEarly=clawLevel(take(3));
        if(t==223)BodyCoatRenderer.probeFlow(3);
        if(t==225){
            var s=take(3);int now=clawLevel(s);
            check("retarget_reverses_without_pop",reverseFrom>0&&reverseEarly>0&&reverseEarly<63
                    &&now>reverseEarly&&held(mc,4),"before="+reverseFrom+" earlyRe-equip="+reverseEarly+" actual="+s);
            shot(mc,"re-equip-in-flight");
        }
        if(t==226)BodyCoatRenderer.probeFlow(7);
        if(t==229){
            var s=take(7);
            check("re-equipped_finishes",clawLevel(s)==63&&s.fragments()==0&&held(mc,4),s);
            tap("special","detach:claw");
        }
        if(t==241)BodyCoatRenderer.probeFlow(7);
        if(t==244){
            var s=take(7);
            check("re-equipped_still_returns",clawLevel(s)==0&&s.fragments()>0&&held(mc,0),s);
            tap("restore","");
            mc.options.setCameraType(camera);
            check("survival",!mc.player.isCreative()&&!mc.player.isSpectator(),"actual game");
            LOG.info("OMNI_FLOW_RESULT pass={} checks={} missing={} form={} detachedCredits=0",misses.isEmpty(),checks,misses,
                    ClientMorphs.current(mc.player).form());
        }
    }
}
