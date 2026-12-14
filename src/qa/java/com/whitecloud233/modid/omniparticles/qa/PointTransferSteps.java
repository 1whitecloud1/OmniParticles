package com.whitecloud233.modid.omniparticles.qa;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ScoutPilotClient;
import com.whitecloud233.modid.omniparticles.client.render.TransferPresentation;
import com.whitecloud233.modid.omniparticles.client.render.ScoutBodyDraw;
import com.whitecloud233.modid.omniparticles.combat.*;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** Real native gameplay: screen wheel, owner-only target, all three flight/return phases and changed ground. */
public final class PointTransferSteps {
    private static final org.slf4j.Logger log=LoggerFactory.getLogger("OmniTransitQA");
    private static volatile Vec3 origin,arrived,wall;private static volatile int mass;
    private static final int[] base=new int[8];private static int pass,total;private static CameraType old;
    private PointTransferSteps(){}
    private static synchronized void ck(String name,boolean yes,Object value){total++;if(yes)pass++;log.info("OMNI_TRANSFER_CHECK {} {} evidence={}",name,yes?"PASS":"FAIL",value);}
    private static void server(Minecraft m,Consumer<ServerPlayer> f){var s=m.getSingleplayerServer();var id=m.player.getUUID();s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)f.accept(p);});}
    private static void send(String id,String arg,Phase edge){OmniInput.send(id,arg,edge);}
    private static void key(String id){send(id,"",Phase.TAP);}
    private static void fill(ServerPlayer p,Vec3 near,boolean place){if(near==null)return;var b=BlockPos.containing(near);for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int y=0;y<3;y++)p.serverLevel().setBlockAndUpdate(b.offset(x,y,z),(place?Blocks.STONE:Blocks.AIR).defaultBlockState());}
    private static void steer(Minecraft m,int bits){m.options.keyUp.setDown((bits&1)!=0);if(ScoutPilotClient.currentLease()!=null)ScoutWire.steer(ScoutPilotClient.currentLease(),bits,0);}
    public static boolean captureAt(int t){return t==55||t==108||t==120||t==127||t==134||t==222||t==245||t==249||t==254;}
    public static void step(Minecraft m,int t){
        if(!Boolean.getBoolean("omniparticles.nativeQa")||!m.getSingleplayerServer().getWorldData().getLevelName().startsWith("omni-native-"))throw new IllegalStateException("temporary world required");
        if(t==0){pass=total=0;for(int j=0;j<8;j++)base[j]=TransferPresentation.draws(j);
            old=m.options.getCameraType();m.options.setCameraType(CameraType.THIRD_PERSON_BACK);key("restore");
            server(m,p->{p.setGameMode(GameType.SURVIVAL);var b=p.blockPosition().below();for(int x=-4;x<=4;x++)for(int z=-7;z<45;z++){
                var q=b.offset(x,0,z);p.serverLevel().setBlockAndUpdate(q,Blocks.STONE.defaultBlockState());for(int y=1;y<7;y++)p.serverLevel().setBlockAndUpdate(q.above(y),Blocks.AIR.defaultBlockState());}
                p.connection.teleport(b.getX()+.5,b.getY()+1,b.getZ()+.5,0,16);p.setDeltaMovement(Vec3.ZERO);origin=p.position();mass=MorphResources.mass(p);});}
        if(t==5){send("select_base_form","human",Phase.TAP);send("special","body",Phase.TAP);}
        if(t==12||t==72||t==148){m.player.setXRot(16);m.player.setYRot(0);}
        if(t>=18&&t<=135)TransferWheelSteps.step(m,t);
        if(t==110)ck("authored_preview_draw",TransferPresentation.aiming()&&TransferPresentation.distance()>2&&TransferPresentation.draws(0)>base[0],TransferPresentation.distance());
        if(t==123)server(m,p->ck("body_waits_while_grains_fly",PointTransfer.flying(p)&&origin.distanceTo(p.position())<.35,p.position()));
        if(t==143)server(m,p->{arrived=p.position();ck("real_standing_target_no_scout_fee",!PointTransfer.flying(p)&&arrived.distanceTo(origin)>2&&MorphResources.mass(p)>=mass,MorphResources.mass(p)+"/"+arrived);});
        if(t==145)for(int i=1;i<=3;i++)ck("flight_gpu_phase_"+i,TransferPresentation.draws(i)>base[i],TransferPresentation.draws(i)-base[i]);
        if(t==150)key("transfer_aim");
        if(t==156){ck("second_distinct_aim",TransferPresentation.distance()>2,TransferPresentation.distance());wall=TransferPresentation.qaPoint();TransferPresentation.confirm();}
        if(t==162)server(m,p->{ck("second_flight_started",PointTransfer.flying(p),p.position());fill(p,wall,true);});
        if(t==181)server(m,p->{ck("changed_target_stays_at_start",arrived!=null&&arrived.distanceTo(p.position())<.35&&!PointTransfer.flying(p),p.position());fill(p,wall,false);});
        if(t==183)send("special","scout",Phase.TAP);
        if(t==192){m.player.setYRot(0);m.player.setXRot(0);key("primary");}
        if(t>=202&&t<=211)steer(m,1);if(t==212){steer(m,0);m.player.setYRot(180);m.player.setXRot(9);}
        if(t==224)ck("borrowed_scout_body_shown",ScoutBodyDraw.ready()&&ScoutPilotClient.active()&&TransferPresentation.draws(4)>base[4],TransferPresentation.draws(4)-base[4]);
        if(t==235)send("primary","",Phase.PRESS);if(t==243)send("primary","",Phase.RELEASE);
        if(t==265){for(int i=5;i<=7;i++)ck("scout_regather_authored_phase_"+(i-4),TransferPresentation.draws(i)>base[i],TransferPresentation.draws(i)-base[i]);
            ck("owner_camera_return",!ScoutPilotClient.active()&&m.getCameraEntity()==m.player,ScoutPilotClient.phase());}
        if(t==272){steer(m,0);m.options.setCameraType(old);key("restore");log.info("OMNI_TRANSFER_RESULT {}/{} nativeSurvival=true",pass,total);}
    }
}

