package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.BodyCoatRenderer;
import com.whitecloud233.modid.omniparticles.client.render.ClientPassage;
import com.whitecloud233.modid.omniparticles.forms.MovementIntent;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** Real survival transitions via registered key/wheel intents. Server builds only this isolated
 * QA world's gate. Never inject progress, a visual packet, or a substitute body shader. */
public final class BodyTravelSteps {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniBodyTravel");
    private static final String[] FORMS={"native","human","cube","swarm","ribbon","ball","paper","sand","shell","puddle","native"};
    private static final int[] CODES={0,1,2,3,2,2,2,2,2,2,0},TILES={0,0,0,0,2,1,3,4,10,6,0};
    private static final boolean[][] seen=new boolean[10][3];
    private static final boolean[][] gates=new boolean[2][3];
    private static final Map<BlockPos,BlockState> changed=new HashMap<>();
    private static final int WINDOW=31,START=28;
    private static CameraType was;
    private static BlockPos gate;
    private static int seenBefore,sandStart;
    private static boolean[] landed=new boolean[2];
    // Screenshots are selected by the actual GPU phase, never an assumed input latency.
    public static boolean captureAt(int tick) {return false;}
    public static void step(Minecraft mc,int tick) {
        if(tick==0) {
            was=mc.options.getCameraType();mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            for(boolean[] row:seen)Arrays.fill(row,false);for(boolean[] row:gates)Arrays.fill(row,false);
            Arrays.fill(landed,false);send("restore","");changed.clear();
        }
        if(tick>=START&&tick<START+WINDOW*10) {
            int slot=(tick-START)/WINDOW,stage=(tick-START)%WINDOW;
            if(stage==0) {
                if(slot==7) {var prev=ClientMorphs.current(mc.player); sandStart=prev.form().equals("sand")?com.whitecloud233.modid.omniparticles.client.render.BodyCoatProfiles.tile(prev):-1;
                    LOG.info("OMNI_BODY_TRAVEL_SAND_START selected={} style={} authoritativeTile={}",prev.form(),prev.style(),sandStart);}
                if(slot==9)send("restore","");else send("select_base_form",FORMS[slot+1]);}
            var f=BodyCoatRenderer.travelSample(mc.player);
            if(f!=null && f.from()==CODES[slot]&&f.to()==CODES[slot+1]&&f.fromTile()==(slot==7?sandStart:TILES[slot])&&f.toTile()==TILES[slot+1]
                    && f.phase()>.04&&f.phase()<.99) {
                int bucket=f.phase()<.34?0:f.phase()<.67?1:2;
                if(!seen[slot][bucket]) {
                    seen[slot][bucket]=true;shot(mc,"move-"+slot+"-"+bucket);
                    LOG.info("OMNI_BODY_TRAVEL old={} new={} phase={} frame={} shaderFromTile={} shaderToTile={}",FORMS[slot],FORMS[slot+1],f.phase(),bucket,f.fromTile(),f.toTile());
                }
            }
        }
        if(tick==342)send("select_base_form","human");
        if(tick==418)send("select_base_form","swarm");
        if(tick>=352&&tick<492) {
            int index=tick<422?0:1,offset=tick-(index==0?352:428);
            if(offset==0) {
                seenBefore=ClientPassage.witnessed();
                mc.options.setCameraType(index==0?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON);
                server(mc,p->{gate=p.blockPosition().south(6).east(3);fixture(p);});
            }
            if(offset==9||offset==14||offset==19)send("motion",Integer.toString(MovementIntent.FORWARD));
            if(offset==30)send("motion","0");
            float prog=ClientPassage.lastProgress();
            if(offset>10&&ClientPassage.witnessed()>seenBefore&&ClientPassage.active(mc.player)&&prog>.015&&prog<.98) {
                int bucket=prog<.38?0:prog<.65?1:2;
                if(!gates[index][bucket]){
                    gates[index][bucket]=true;shot(mc,"squeeze-"+index+"-"+bucket);
                    LOG.info("OMNI_BODY_SQUEEZE form={} actualShader62={} phase={} camera={} crossed={}",FORMS[index==0?1:3],ClientPassage.witnessed(),prog,index==0?"third":"first",bucket);
                }
            }
            if(offset==53&&gate!=null) {
                boolean accepted=!ClientMorphs.current(mc.player).style().equals("squeeze")&&mc.player.getZ()>gate.getZ()+.8;
                landed[index]=accepted;
                LOG.info("OMNI_BODY_SQUEEZE_END camera={} arrived={}",index,accepted);
                server(mc,p->{changed.forEach((at,old)->p.level().setBlockAndUpdate(at,old));changed.clear();});
            }
        }
        if(tick==499) {
            int n=0,g=0;for(boolean[] row:seen)for(boolean v:row)if(v)n++;for(boolean[] row:gates)for(boolean v:row)if(v)g++;
            LOG.info("OMNI_BODY_TRAVEL_RESULT realTransitions={}/30 squeezeFrames={}/6 serverArrivals={}/2",
                n,g,(landed[0]?1:0)+(landed[1]?1:0));mc.options.setCameraType(was);send("restore","");
        }
    }
    private static void fixture(ServerPlayer p){
        for(int z=-1;z<=2;z++)for(int x=-1;x<=1;x++){
            BlockPos pos=gate.offset(x,0,z);
            put(p,pos.below(),Blocks.STONE.defaultBlockState());
            put(p,pos,pos.equals(gate)?Blocks.IRON_BARS.defaultBlockState():Blocks.AIR.defaultBlockState());
            put(p,pos.above(),Blocks.AIR.defaultBlockState());
        }
        p.setDeltaMovement(Vec3.ZERO);
        p.connection.teleport(gate.getX()+.5,gate.getY(),gate.getZ()+.4375-p.getBbWidth()*.5-.015,0,0);
    }
    private static void put(ServerPlayer p,BlockPos at,BlockState state){if(p.level().hasChunkAt(at)){
        changed.putIfAbsent(at.immutable(),p.level().getBlockState(at));p.level().setBlockAndUpdate(at,state);}}
    private static void send(String key,String arg){OmniInput.send(key,arg,Phase.TAP);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> action){var id=mc.player.getUUID();var srv=mc.getSingleplayerServer();
        srv.execute(()->{var p=srv.getPlayerList().getPlayer(id);if(p!=null)action.accept(p);});}
    private static void shot(Minecraft mc,String name){
        String image=mc.getSingleplayerServer().getWorldData().getLevelName()+"-body-travel-"+name+".png";
        Screenshot.grab(mc.gameDirectory,image,mc.getMainRenderTarget(),v->LOG.info("OMNI_BODY_TRAVEL_FRAME {}",v.getString()));
    }
}