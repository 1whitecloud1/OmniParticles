package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.LoggerFactory;

/** Native screenshot fixtures for original GLSL. First sequence uses the normal actual reaction. */
public final class ReactionShaderSteps {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static long flashCount,hydroCount;
    private static boolean mechanics,flash,hydro;
    private ReactionShaderSteps(){}
    public static void step(Minecraft mc,int tick) {
        if(tick<69) ElementSteps.step(mc,tick);
        switch(tick) {
            case 53 -> {
                mechanics=BedrockFxRenderer.drawnCount(24)>0;
                picture(mc,"actual-reaction");
            }
            case 79 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                withPlayer(mc,p->p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,6));
            }
            case 90 -> {
                flashCount=BedrockFxRenderer.drawnCount(24);
                withPlayer(mc,p->show(p,0));
            }
            case 96 -> picture(mc,"flash-030");
            case 103 -> {
                flash=BedrockFxRenderer.drawnCount(24)>flashCount;
                picture(mc,"flash-065");
            }
            case 125 -> {
                hydroCount=BedrockFxRenderer.drawnCount(24);
                withPlayer(mc,p->show(p,6));
            }
            case 131 -> picture(mc,"hydro-030");
            case 137 -> {
                hydro=BedrockFxRenderer.drawnCount(24)>hydroCount;
                picture(mc,"hydro-060");
            }
            case 157 -> LOG.info("OMNI_SHADER_REACTION_RESULT linked={} actualReaction={} flash={} hydro={} draws={} pass={}",
                    BedrockFxRenderer.ready(),mechanics,flash,hydro,BedrockFxRenderer.drawnCount(24),
                    BedrockFxRenderer.ready()&&mechanics&&flash&&hydro);
            default -> {}
        }
    }

    private static void show(ServerPlayer p,int kind) {
        boolean flash=kind==0;
        var anchor=p.position().add(0,0,flash?4.5:4.0);
        float seconds=flash?1.1f:.9f;
        int chestZ=(int)Math.rint((anchor.z-p.getZ())*4)+128;
        float chest=128+256*132+65536*chestZ;
        BedrockFxWire.send(p,24,kind,anchor,new float[]{0,0,flash?0:-80,flash?64:80},
                new float[]{seconds,5,flash?1:3,1},new float[]{0,chest,0,0},seconds,false);
    }
    private static void picture(Minecraft mc,String name) {
        String id=mc.getSingleplayerServer().getWorldData().getLevelName();
        Screenshot.grab(mc.gameDirectory,id+"-shader-"+name+".png",mc.getMainRenderTarget(),
                msg->LOG.info("OMNI_SHADER_SCREEN {} {}",name,msg.getString()));
    }
    private static void withPlayer(Minecraft mc,java.util.function.Consumer<ServerPlayer> task) {
        var server=mc.getSingleplayerServer();
        UUID id=mc.player.getUUID();
        server.execute(()->{
            ServerPlayer player=server.getPlayerList().getPlayer(id);
            if(player!=null)task.accept(player);
        });
    }
}
