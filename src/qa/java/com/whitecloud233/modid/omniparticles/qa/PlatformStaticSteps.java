package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import com.whitecloud233.modid.omniparticles.forms.ParticleBoat;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Actual stationary portraits, avoiding POOF occlusion in the moving tests. */
public final class PlatformStaticSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static int hits;
    private PlatformStaticSteps() {}

    public static boolean captureAt(int tick) {
        return tick==24||tick==49||tick==73||tick==122;
    }

    public static void step(Minecraft mc,int tick) {
        switch(tick) {
            case 0 -> {
                hits=0;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.player.setXRot(28f);
            }
            case 3 -> send("become_human","");
            case 8 -> send("select_base_form","ball");
            case 24 -> observe(mc,"ball");
            case 27 -> send("become_swarm","");
            case 49 -> observe(mc,"swarm");
            case 52 -> send("toggle_puddle","");
            case 73 -> observe(mc,"puddle");
            case 76 -> send("restore","");
            case 85 -> {
                var server=mc.getSingleplayerServer();
                var id=mc.player.getUUID();
                server.execute(()->{
                    var p=server.getPlayerList().getPlayer(id);
                    if(p!=null)preparePool(p);
                });
            }
            case 100 -> send("toggle_boat","");
            case 111 -> mc.player.setXRot(36f);
            case 122 -> observe(mc,"boat");
            case 129 -> send("restore","");
            case 134 -> LOG.info("OMNI_PLATFORM_STATIC_RESULT actual={}/4",hits);
            default -> {}
        }
    }
    private static void send(String intent,String part) {
        OmniInput.send(intent,part,Phase.TAP);
    }
    private static void observe(Minecraft mc,String expected) {
        var state=ClientMorphs.current(mc.player);
        String drawn=MorphRenderer.lastDrawn(mc.player);
        boolean ok=expected.equals(state.form())&&expected.equals(drawn)
                &&(!expected.equals("boat")||mc.player.getVehicle() instanceof ParticleBoat);
        if(ok)hits++;
        LOG.info("OMNI_PLATFORM_STATIC_CASE expected={} observed={} style={} drawn={} ok={}",
                expected,state.form(),state.style(),drawn,ok);
    }
    private static void preparePool(ServerPlayer p) {
        BlockPos floor=p.blockPosition();
        var level=p.serverLevel();
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
            BlockPos at=floor.offset(dx,0,dz);
            if(!level.hasChunkAt(at))continue;
            level.setBlockAndUpdate(at.below(),Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(at, Math.abs(dx)<2&&Math.abs(dz)<2?
                    Blocks.WATER.defaultBlockState():Blocks.STONE.defaultBlockState());
        }
        Vec3 cameraPoint=Vec3.atBottomCenterOf(floor).add(0,.55,0);
        p.setDeltaMovement(Vec3.ZERO);
        p.connection.teleport(cameraPoint.x,cameraPoint.y,cameraPoint.z,0,33);
    }
}
