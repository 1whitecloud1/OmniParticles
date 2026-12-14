package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.LoggerFactory;

public final class MimicCloudShaderSteps {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static UUID specimen;
    private static BlockPos wall;
    private static long draws;
    private static volatile boolean spawned;
    private static CameraType saved;
    private MimicCloudShaderSteps(){}
    public static void step(Minecraft mc,int tick) {
        switch(tick) {
            case 0 -> {
                draws=BedrockFxRenderer.drawnCount(30,2);spawned=false;
                saved=mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                OmniInput.send("restore","",Phase.TAP);
            }
            case 3 -> server(mc,p->{
                specimen=null;
                var source=EntityType.DRAGON_FIREBALL.create(p.serverLevel());
                if(source==null)return;
                source.setNoGravity(true);
                source.moveTo(p.getX(),p.getY()+.7,p.getZ()+3.25,180,0);
                if(p.serverLevel().addFreshEntity(source))specimen=source.getUUID();
                p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,10f);
            });
            case 9 -> OmniInput.send("mimic_scan","",Phase.PRESS);
            case 28 -> OmniInput.send("mimic_scan","",Phase.RELEASE);
            case 34 -> server(mc,p->{
                if(specimen!=null) {
                    var e=p.serverLevel().getEntity(specimen);
                    if(e!=null)e.discard();
                }
                wall=BlockPos.containing(p.position().add(0,0,4));
                for(int y=0;y<3;y++)p.serverLevel().setBlock(wall.above(y),Blocks.STONE.defaultBlockState(),3);
                p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,0);
            });
            case 42 -> OmniInput.send("primary","",Phase.TAP);
            case 62 -> server(mc,p->spawned=MorphSessions.current(p).form().equals("entity")
                && !p.serverLevel().getEntitiesOfClass(AreaEffectCloud.class,p.getBoundingBox().inflate(7),
                    cloud->p==cloud.getOwner()).isEmpty());
            case 72 -> LOG.info("OMNI_CLOUD_SHADER_RESULT actualCloud={} mode30param2={} pass={}",spawned,BedrockFxRenderer.drawnCount(30,2)-draws,
                spawned&&BedrockFxRenderer.drawnCount(30,2)>draws);
            case 137 -> {
                server(mc,p->{if(wall!=null)for(int y=0;y<3;y++)p.serverLevel().removeBlock(wall.above(y),false);});
                OmniInput.send("restore","",Phase.TAP);
                if(saved!=null)mc.options.setCameraType(saved);
            }
            default -> {}
        }
    }
    private static void server(Minecraft mc,Consumer<ServerPlayer> fn) {
        if(mc.player==null||mc.getSingleplayerServer()==null)return;
        var s=mc.getSingleplayerServer();var id=mc.player.getUUID();
        s.execute(()->{var p=s.getPlayerList().getPlayer(id);if(p!=null)fn.accept(p);});
    }
}
