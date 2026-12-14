package com.whitecloud233.modid.omniparticles.visual;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.render.EyeRimRenderer;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;

/** An owner-only, one-shot presentation receipt; no path from client to adaptation. */
@Mod.EventBusSubscriber(modid=Omniparticles.MODID,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class EyeCues {
    public static final int SOUL_FLOAT=34;
    private static final String VERSION="1";
    private static final net.minecraftforge.network.simple.SimpleChannel WIRE=NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Omniparticles.MODID,"eye_cue"),()->VERSION,VERSION::equals,VERSION::equals);
    private EyeCues() {}

    public record Cue(UUID owner,int actor,ResourceLocation dimension,int kind) {}

    @SubscribeEvent public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> WIRE.messageBuilder(Cue.class,0,NetworkDirection.PLAY_TO_CLIENT)
                .encoder(EyeCues::write).decoder(EyeCues::read)
                .consumerMainThread((msg,ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT,() -> () -> EyeRimRenderer.accept(msg));
                    ctx.get().setPacketHandled(true);
                }).add());
    }

    static void soulFloat(ServerPlayer owner) {
        WIRE.send(PacketDistributor.PLAYER.with(() -> owner),
                new Cue(owner.getUUID(),owner.getId(),owner.level().dimension().location(),SOUL_FLOAT));
    }

    private static void write(Cue cue, FriendlyByteBuf out) {
        out.writeUUID(cue.owner());out.writeVarInt(cue.actor());
        out.writeResourceLocation(cue.dimension());out.writeByte(cue.kind());
    }

    private static Cue read(FriendlyByteBuf in) {
        return new Cue(in.readUUID(),in.readVarInt(),in.readResourceLocation(),in.readUnsignedByte());
    }
}
