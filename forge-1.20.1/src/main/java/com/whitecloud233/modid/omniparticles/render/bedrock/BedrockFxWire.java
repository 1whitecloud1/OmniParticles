package com.whitecloud233.modid.omniparticles.render.bedrock;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod.EventBusSubscriber(modid=Omniparticles.MODID,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class BedrockFxWire {
    private static final String PROTOCOL="1";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Omniparticles.MODID,"bedrock_fx"),()->PROTOCOL,PROTOCOL::equals,PROTOCOL::equals);

    @SubscribeEvent public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(()->{ CHANNEL.registerMessage(0,BedrockFxCue.class,BedrockFxCue::encode,BedrockFxCue::decode,
                (cue,ctx)->{
                    var context=ctx.get();
                    context.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        ()->()->BedrockFxRenderer.accept(cue)));
                    context.setPacketHandled(true);
                },Optional.of(NetworkDirection.PLAY_TO_CLIENT)); });
    }

    private BedrockFxWire() {}
    public static boolean send(ServerPlayer owner,int mode,float param,Vec3 origin,float[] a,float[] b,float[] c,
                               float seconds,boolean ownerFirstPersonCw) {
        return dispatch(owner,-1,mode,param,origin,a,b,c,seconds,ownerFirstPersonCw,false,false);
    }
    public static boolean track(ServerPlayer owner,int slot,int mode,float param,Vec3 origin,float[] a,float[] b,float[] c,
                                float seconds,boolean ownerFirstPersonCw) {
        return slot>=0 && dispatch(owner,slot,mode,param,origin,a,b,c,seconds,ownerFirstPersonCw,false,false);
    }
    public static void stop(ServerPlayer owner,int slot) {
        if(slot>=0)dispatch(owner,slot,0,0,owner.position(),new float[4],new float[4],new float[4],0,false,true,false);
    }
    /** Scout findings and camera frames belong to the owner only. */
    public static boolean trackPrivate(ServerPlayer owner,int slot,int mode,float param,Vec3 origin,float[] a,float[] b,float[] c,float seconds) {
        return slot>=0&&dispatch(owner,slot,mode,param,origin,a,b,c,seconds,false,false,true);
    }
    public static void stopPrivate(ServerPlayer owner,int slot) {
        if(slot>=0)dispatch(owner,slot,0,0,owner.position(),new float[4],new float[4],new float[4],0,false,true,true);
    }
    private static boolean dispatch(ServerPlayer owner,int slot,int mode,float param,Vec3 origin,float[] a,float[] b,float[] c,
                                    float seconds,boolean first,boolean stop,boolean ownOnly) {
        if(origin==null || a==null||b==null||c==null || (!stop && (owner.isRemoved() || owner.distanceToSqr(origin)>200*200)))return false;
        var level=owner.serverLevel();
        var cue=new BedrockFxCue(level.dimension().location(),owner.getUUID(),slot,mode,param,origin,
            a.clone(),b.clone(),c.clone(),level.getGameTime(),seconds,first,stop);
        if(!cue.valid())return false;
        if(ownOnly)CHANNEL.send(PacketDistributor.PLAYER.with(()->owner),cue);
        else if(stop)CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension),cue);
        else {
            CHANNEL.send(PacketDistributor.NEAR.with(()->new PacketDistributor.TargetPoint(owner,
                    origin.x,origin.y,origin.z,48,level.dimension())),cue);
            CHANNEL.send(PacketDistributor.PLAYER.with(()->owner),cue);
        }
        return true;
    }
}
