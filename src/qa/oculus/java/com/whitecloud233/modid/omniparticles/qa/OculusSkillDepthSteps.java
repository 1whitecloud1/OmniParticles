package com.whitecloud233.modid.omniparticles.qa;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import com.whitecloud233.modid.omniparticles.qa.oculus.FinalColorAudit;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxCue;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL15;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Same real world FX, same camera: exposed, behind a solid wall, then exposed again.
 * The cue uses a production shader slot; no skill trigger, damage or texture is fabricated
 * as a gameplay claim. The Oculus audit provides actual non-shadow draw entry/exit. */
public final class OculusSkillDepthSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniOculusSkillDepth");
    private static final UUID OWNER=UUID.fromString("04199b15-f536-431d-b46c-c224833dbad5");
    private static final int MODE=20,SLOT=65414;
    private static final String NAME="omniparticles:bedrock_fx_20";
    private static final Map<BlockPos,BlockState> PREVIOUS=new LinkedHashMap<>();
    private static final Window[] WINDOWS={new Window("open"),new Window("wall"),new Window("uncovered")};
    private static volatile Vec3 home;
    private static volatile BlockPos marker;
    private static CameraType prior;
    private static Window current,queryWindow;
    private static int query,frameSeen=Integer.MIN_VALUE,duplicates,sampleFrame;
    private static boolean cue;
    private static final Window[] BODY={new Window("open"),new Window("wall"),new Window("uncovered")};
    private static final String BODY_NAME="omniparticles:morph_body";
    private static Window bodyWindow;
    private static int bodyQuery,bodyFrame=Integer.MIN_VALUE,bodyDuplicates;

    /** A real mode-60 body using the authored player mesh, offset from the skill probe. */
    @net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles",value=net.neoforged.api.distmarker.Dist.CLIENT)
    public static final class BodyFixture {
        @net.neoforged.bus.api.SubscribeEvent
        public static void drawOculusDepthGhost(net.neoforged.neoforge.client.event.RenderLevelStageEvent e) {
            if(e.getStage()!=net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES||!cue||home==null)return;
            var mc=Minecraft.getInstance();
            if(mc.player==null||mc.level==null)return;
            var pos=home.add(1.50,.03,6);
            var delta=pos.subtract(e.getCamera().getPosition());
            var mv=new org.joml.Matrix4f(e.getModelViewMatrix()).translate((float)delta.x,(float)delta.y,(float)delta.z);
            int light=net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level,BlockPos.containing(pos));
            com.whitecloud233.modid.omniparticles.client.render.BodyCoatRenderer.drawTransit(mc.player,mv,e.getProjectionMatrix(),
                180,light,1,1,0,60,Vec3.ZERO,Vec3.ZERO,0,0);
        }
    }

    public static void beforeBody(String program,int frame) {
        if(current==null||!BODY_NAME.equals(program))return;
        if(bodyFrame==frame){bodyDuplicates++;return;}
        bodyFrame=frame;
        int index=current==WINDOWS[0]?0:current==WINDOWS[1]?1:2;
        var window=BODY[index];
        if(bodyQuery!=0||window.count()>=16||frame%3!=0
                ||GL15.glGetQueryi(GL15.GL_SAMPLES_PASSED,GL15.GL_CURRENT_QUERY)!=0)return;
        bodyQuery=GL15.glGenQueries();
        if(bodyQuery==0)return;
        bodyWindow=window;GL15.glBeginQuery(GL15.GL_SAMPLES_PASSED,bodyQuery);
    }

    public static void afterBody() {
        if(bodyQuery==0)return;
        int id=bodyQuery;var window=bodyWindow;bodyQuery=0;bodyWindow=null;
        try{GL15.glEndQuery(GL15.GL_SAMPLES_PASSED);
            window.samples().add(GL15.glGetQueryObjecti(id,GL15.GL_QUERY_RESULT));}
        finally{GL15.glDeleteQueries(id);}
    }

    private record Window(String name,ArrayList<Integer> samples) {
        Window(String name){this(name,new ArrayList<>());}
        int max(){return samples.stream().mapToInt(Integer::intValue).max().orElse(-1);}
        int median(){var sorted=samples.stream().sorted().toList();return sorted.isEmpty()?-1:sorted.get(sorted.size()/2);}
        int count(){return samples.size();}
    }
    private OculusSkillDepthSteps(){}

    /** Invoked directly before an actual VertexBuffer draw, excluding the shadow pass. */
    public static void beforeDraw(String program,int frame) {
        if(current==null||!NAME.equals(program))return;
        if(frameSeen==frame)duplicates++;
        frameSeen=frame;
        if(query!=0||current.count()>=16||frame==sampleFrame||frame%3!=0
                ||GL15.glGetQueryi(GL15.GL_SAMPLES_PASSED,GL15.GL_CURRENT_QUERY)!=0)return;
        query=GL15.glGenQueries();
        if(query==0)return;
        sampleFrame=frame;queryWindow=current;
        GL15.glBeginQuery(GL15.GL_SAMPLES_PASSED,query);
    }
    public static void afterDraw() {
        int id=query;
        if(id==0)return;
        var bucket=queryWindow;query=0;queryWindow=null;
        try{GL15.glEndQuery(GL15.GL_SAMPLES_PASSED);
            bucket.samples().add(GL15.glGetQueryObjecti(id,GL15.GL_QUERY_RESULT));
        }finally{GL15.glDeleteQueries(id);}
    }
    public static void step(Minecraft mc,int tick) {
        if(tick==0) {
            if(!mc.gameDirectory.toPath().toAbsolutePath().normalize().endsWith(java.nio.file.Path.of("run","omni-oculus","omni-qa")))
                throw new IllegalStateException("isolated Oculus QA only");
            FinalColorAudit.requireProfile(mc);
            prior=mc.options.getCameraType();mc.options.setCameraType(CameraType.FIRST_PERSON);
            cue=false;current=null;home=null;marker=null;duplicates=0;frameSeen=sampleFrame=Integer.MIN_VALUE;
            for(var w:WINDOWS)w.samples().clear();
            for(var w:BODY)w.samples().clear();
            bodyFrame=Integer.MIN_VALUE;bodyDuplicates=0;
            OmniInput.send("restore","",Phase.TAP);OmniInput.send("combat","off",Phase.TAP);
            server(mc,p->{
                PREVIOUS.clear();
                home=Vec3.atBottomCenterOf(p.blockPosition());marker=BlockPos.containing(home).offset(0,1,3);
                p.connection.teleport(home.x,home.y,home.z,0,0);p.setDeltaMovement(Vec3.ZERO);
                patchWall(p,false);
            });
        }
        if(tick==20&&home!=null){setCue(mc,false);cue=true;}
        if(!cue||marker==null){current=null;}
        else {
            boolean hasWall=mc.level.getBlockState(marker).is(Blocks.DEEPSLATE);
            current=tick>=34&&tick<=55&&!hasWall?WINDOWS[0]:
                   tick>=88&&tick<=111&&hasWall?WINDOWS[1]:
                   tick>=154&&tick<=177&&!hasWall?WINDOWS[2]:null;
        }
        switch(tick){
            case 56 -> shot(mc,"exposed");
            case 61 -> server(mc,p->patchWall(p,true));
            case 112 -> shot(mc,"opaque-wall");
            case 120 -> server(mc,p->patchWall(p,false));
            case 178 -> shot(mc,"uncovered");
            case 188 -> {
                if(cue)setCue(mc,true);
                server(mc,p->{PREVIOUS.forEach((pos,old)->p.serverLevel().setBlockAndUpdate(pos,old));PREVIOUS.clear();});
                mc.options.setCameraType(prior);
            }
            case 195 -> {
                var open=WINDOWS[0];var wall=WINDOWS[1];var again=WINDOWS[2];
                boolean[] pass={open.count()>=8&&open.median()>=256,wall.count()>=8&&wall.max()==0,
                                again.count()>=8&&again.median()>=256,duplicates==0};
                int failed=0;for(boolean check:pass)if(!check)failed++;
                for(var w:WINDOWS)LOG.info("OMNI_OCULUS_SKILL_DEPTH_WINDOW {} frames={} medianSamples={} maxSamples={}",w.name(),w.count(),w.median(),w.max());
                LOG.info("OMNI_OCULUS_SKILL_DEPTH_DONE checks={} failures={} visible={} blocked={} restored={} duplicateFrames={}",
                        pass.length,failed,pass[0],pass[1],pass[2],duplicates);
                boolean[] bodyPass={BODY[0].count()>=8&&BODY[0].median()>=256,
                        BODY[1].count()>=8&&BODY[1].max()==0,
                        BODY[2].count()>=8&&BODY[2].median()>=256,bodyDuplicates==0};
                int bodyFailed=0;for(boolean check:bodyPass)if(!check)bodyFailed++;
                for(var w:BODY)LOG.info("OMNI_OCULUS_BODY_DEPTH_WINDOW {} frames={} medianSamples={} maxSamples={}",w.name(),w.count(),w.median(),w.max());
                LOG.info("OMNI_OCULUS_BODY_DEPTH_DONE checks={} failures={} visible={} blocked={} restored={} duplicateFrames={}",
                        bodyPass.length,bodyFailed,bodyPass[0],bodyPass[1],bodyPass[2],bodyDuplicates);
            }
            default -> {}
        }
    }
    private static void setCue(Minecraft mc,boolean stop) {
        // Mode 20 block orbit: centre/back in model pixels, flat material, opaque luminous magenta paint.
        var point=home.add(0,1.62,6);
        BedrockFxRenderer.accept(new BedrockFxCue(mc.level.dimension().location(),OWNER,SLOT,MODE,0,point,
            new float[]{0,0,0,-1},new float[]{0,0,0,0xff1887},new float[]{24,0,0,0},
            mc.level.getGameTime(),20,false,stop));
    }
    private static void patchWall(ServerPlayer p,boolean solid){
        for(int x=-2;x<=2;x++)for(int y=-1;y<=3;y++){
            var pos=marker.offset(x,y,0);
            PREVIOUS.putIfAbsent(pos,p.serverLevel().getBlockState(pos));
            p.serverLevel().setBlockAndUpdate(pos,(solid?Blocks.DEEPSLATE:Blocks.AIR).defaultBlockState());
        }
    }
    private static void server(Minecraft mc,Consumer<ServerPlayer> action){
        var world=mc.getSingleplayerServer();var id=mc.player.getUUID();
        world.execute(()->{var p=world.getPlayerList().getPlayer(id);if(p!=null)action.accept(p);});
    }
    private static void shot(Minecraft mc,String label){
        String world=mc.getSingleplayerServer().getWorldData().getLevelName();
        Screenshot.grab(mc.gameDirectory,world+"-oculus-depth-"+label+".png",mc.getMainRenderTarget(),
                result->LOG.info("OMNI_OCULUS_SKILL_DEPTH_FRAME {} {}",label,result.getString()));
    }
}
