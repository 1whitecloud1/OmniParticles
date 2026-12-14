package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ScoutPilotClient;
import com.whitecloud233.modid.omniparticles.combat.Mobility;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.combat.ScoutSurvey;
import com.whitecloud233.modid.omniparticles.combat.ScoutWire;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;
import java.util.function.Consumer;
import org.slf4j.LoggerFactory;

/** Isolated playable camera, private marks, blocked floor, interruption, recall and authorised reassembly.
 * Uses normal selection/casts and the same steering path as physical keys; no fake camera or server skill calls. */
public final class ScoutSteps {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniScoutQA");
    private static volatile boolean acceptedHurt; private static volatile Vec3 origin,firstEye,midEye,blockedAt,finalGoal;
    private static volatile BlockPos ore; private static long eyeDraws;
    private static int pass,checks;private static volatile int reserveMass;
    private static volatile MassSample blockedBefore, blockedDuring;
    private record MassSample(long tick,int mass,boolean blocked) {
        static MassSample read(ServerPlayer p) {
            return new MassSample(p.serverLevel().getGameTime(),MorphResources.mass(p),
                    Mobility.scouting(p)&&!Mobility.scoutLegal(p)&&!Mobility.scoutTransferring(p));
        }
        boolean unchangedAt(MassSample later) {
            if(!blocked||later==null||!later.blocked||later.tick<tick)return false;
            // CombatHooks naturally restores one point every 40 server ticks, capped at 100.
            long passive=Math.floorDiv(later.tick,40)-Math.floorDiv(tick,40);
            return later.mass==Math.min(100,mass+passive);
        }
    }
    private static CameraType oldCamera;
    private ScoutSteps(){}
    private static synchronized void check(String name,boolean yes,Object fact){checks++;if(yes)pass++;LOG.info("OMNI_SCOUT_CHECK {} result={} evidence={}",name,yes,fact);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> f){var s=mc.getSingleplayerServer();UUID id=mc.player.getUUID();s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)f.accept(p);});}
    private static void action(String k,String a,Phase edge){OmniInput.send(k,a,edge);}
    private static void primary(Phase e){action("primary","",e);}
    private static void move(Minecraft mc,int bits){
        mc.options.keyUp.setDown((bits&1)!=0);mc.options.keyJump.setDown((bits&16)!=0);mc.options.keyShift.setDown((bits&32)!=0);
        if(ScoutPilotClient.currentLease()!=null)ScoutWire.steer(ScoutPilotClient.currentLease(),bits,0);
    }
    private static void column(ServerPlayer p,Vec3 v,boolean solid){if(v==null)return;var pos=BlockPos.containing(v);
        for(int i=-1;i<=3;i++)p.serverLevel().setBlockAndUpdate(pos.above(i),(solid?Blocks.STONE:Blocks.AIR).defaultBlockState());}
    private static boolean containsOre(com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxCue c){
        var pos=ore;if(pos==null)return false;var cell=BlockPos.containing(c.origin());
        int x=pos.getX()-cell.getX(),y=pos.getY()-cell.getY(),z=cell.getZ()-pos.getZ();
        int wanted=(x+4)+9*(y+4)+81*(z+4);for(float[] v:new float[][]{c.a(),c.b()})
            for(float value:v)if(((int)value&1023)==wanted||((int)value>>10)==wanted)return true;
        return false;
    }
    public static boolean captureAt(int t){return t==28||t==70||t==93||t==314||t==344;}
    public static void step(Minecraft mc,int t){
        if(!Boolean.getBoolean("omniparticles.nativeQa")||!mc.getSingleplayerServer().getWorldData().getLevelName().startsWith("omni-native-"))
            throw new IllegalStateException("Disposable integrated QA world required");
        if(t==0){
            pass=checks=0;acceptedHurt=false;blockedBefore=blockedDuring=null;
            action("restore","",Phase.TAP);oldCamera=mc.options.getCameraType();mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            server(mc,p->{p.setGameMode(GameType.SURVIVAL);p.setHealth(p.getMaxHealth());var base=p.blockPosition().below();
                for(int x=-3;x<=3;x++)for(int z=-3;z<=30;z++){
                    var bp=base.offset(x,0,z);p.serverLevel().setBlockAndUpdate(bp,Blocks.STONE.defaultBlockState());
                    for(int y=1;y<=6;y++)p.serverLevel().setBlockAndUpdate(bp.above(y),Blocks.AIR.defaultBlockState());
                }
                p.connection.teleport(base.getX()+.5,base.getY()+1,base.getZ()+.5,0,0);p.setDeltaMovement(Vec3.ZERO);
                origin=p.position();
            });
        }
        if(t==3)action("select_base_form","human",Phase.TAP);
        if(t==8)action("special","scout",Phase.TAP);
        if(t==15||t==192||t==290)primary(Phase.TAP);
        if(t==27){
            check("detached_camera_survival",ScoutPilotClient.active()&&mc.options.getCameraType()==CameraType.FIRST_PERSON&&mc.getCameraEntity()!=mc.player&&!mc.player.isSpectator(),mc.getCameraEntity());
            server(mc,p->{firstEye=Mobility.scoutEye(p);check("borrow_200",firstEye!=null&&MorphResources.available(p)==1528,MorphResources.available(p));});
        }
        if(t==32){eyeDraws=BedrockFxRenderer.drawnCount(6);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.player.setYRot(0);}
        if(t>=36&&t<=43||t>=296&&t<=303)move(mc,1);
        if(t==44||t==304)move(mc,0);
        if(t==53)server(mc,p->{var eye=Mobility.scoutEye(p);midEye=eye;
            check("eye_moves_body_does_not",eye!=null&&firstEye!=null&&eye.distanceTo(firstEye)>2&&p.position().distanceTo(origin)<.35,eye);
            if(eye!=null){ore=BlockPos.containing(eye).below(2);p.serverLevel().setBlockAndUpdate(ore,Blocks.DIAMOND_ORE.defaultBlockState());}});
        if(t==60)action("secondary","",Phase.TAP);
        if(t==69){
            var marks=BedrockFxRenderer.activeCues(9,0);check("scout_frame_render",BedrockFxRenderer.drawnCount(11)>0,BedrockFxRenderer.drawnCount(11));
            check("world_eye_not_in_pilot_view",BedrockFxRenderer.ready(6)&&!BedrockFxRenderer.activeCues(6,0).isEmpty()&&mc.getCameraEntity()!=mc.player&&mc.options.getCameraType()==CameraType.FIRST_PERSON&&BedrockFxRenderer.drawnCount(6)==eyeDraws,BedrockFxRenderer.drawnCount(6)-eyeDraws);
            check("private_survey_render",marks.stream().anyMatch(ScoutSteps::containsOre)&&BedrockFxRenderer.drawnCount(9)>0,marks.size());
            var eye=ScoutPilotClient.eyePosition();check("camera_reaches_actual_eye",eye!=null&&mc.gameRenderer.getMainCamera().getPosition().distanceTo(eye)<.3,eye);
            server(mc,p->check("authoritative_mark",ScoutSurvey.count(p)==1,ScoutSurvey.count(p)));
        }
        if(t>=72&&t<=81)move(mc,16);if(t==82)move(mc,0);
        if(t==91)server(mc,p->{var v=Mobility.scoutEye(p);
            blockedBefore=MassSample.read(p);
            check("rise_blocks_landing",blockedBefore.blocked&&v!=null&&midEye!=null&&v.y-midEye.y>3,v);
            LOG.info("OMNI_SCOUT_BLOCKED_BASELINE {}",blockedBefore);});
        if(t==92)primary(Phase.PRESS);
        if(t==99)server(mc,p->blockedDuring=MassSample.read(p));
        if(t==100)primary(Phase.RELEASE);
        if(t==103)server(mc,p->{var after=MassSample.read(p);
            check("blocked_hold_no_debit",blockedBefore!=null&&blockedBefore.unchangedAt(blockedDuring)
                    &&blockedBefore.unchangedAt(after),blockedBefore+" -> "+blockedDuring+" -> "+after);
            float hp=p.getHealth();acceptedHurt=p.hurt(p.damageSources().generic(),1)&&p.getHealth()<hp;});
        if(t==112){check("damage_restores_camera",!ScoutPilotClient.active()&&mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK&&mc.getCameraEntity()==mc.player,ScoutPilotClient.phase());
            server(mc,p->check("vulnerable_body_survives",!p.isSpectator()&&acceptedHurt&&p.position().distanceTo(origin)<.35,p.getHealth()));}
        if(t==198)check("second_departure",ScoutPilotClient.active(),ScoutPilotClient.phase());
        if(t==201)action("special_recall","",Phase.TAP);
        if(t==208)check("recall_restores",!ScoutPilotClient.active()&&mc.getCameraEntity()==mc.player,ScoutPilotClient.phase());
        if(t==308){server(mc,p->{reserveMass=MorphResources.mass(p);finalGoal=Mobility.scoutEye(p);});
            primary(Phase.PRESS);}
        if(t==316){primary(Phase.RELEASE);server(mc,p->{blockedAt=Mobility.scoutEye(p);
            check("safe_transfer_reserved",Mobility.scoutTransferring(p)&&MorphResources.mass(p)<=reserveMass-24,MorphResources.mass(p));column(p,blockedAt,true);});}
        if(t==323)server(mc,p->{check("new_wall_refunded",Mobility.scouting(p)&&!Mobility.scoutTransferring(p)&&MorphResources.mass(p)>=reserveMass,MorphResources.mass(p));column(p,blockedAt,false);});
        if(t==332)primary(Phase.PRESS);if(t==341)primary(Phase.RELEASE);
        if(t==357){check("arrival_camera_restored",!ScoutPilotClient.active()&&mc.getCameraEntity()==mc.player,ScoutPilotClient.phase());
            server(mc,p->{var q=p.position();check("one_paid_legal_reassembly",finalGoal!=null&&q.distanceTo(origin)>2&&
                Math.hypot(q.x-finalGoal.x,q.z-finalGoal.z)<1.1&&MorphResources.mass(p)<=reserveMass-23,MorphResources.mass(p)+"/"+q);});}
        if(t==367){move(mc,0);if(oldCamera!=null)mc.options.setCameraType(oldCamera);
            LOG.info("OMNI_SCOUT_RESULT checks={}/{} realInput=true isolated=true",pass,checks);action("restore","",Phase.TAP);}
    }
}
