package com.whitecloud233.modid.omniparticles.visual;

import com.whitecloud233.modid.omniparticles.network.PayloadChannel;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;
import com.whitecloud233.modid.omniparticles.client.render.EyeRimRenderer;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** An owner-only, one-shot presentation receipt; no path from client to adaptation. */
public final class EyeCues {
    public static void register(PayloadRegistrar registrar) {
        WIRE.toClient(registrar, 0, Cue.class, EyeCues::write, EyeCues::read, (msg,ctx) -> {
                    PayloadChannel.client(() -> () -> EyeRimRenderer.accept(msg));

                });
    }

    public static final int SOUL_FLOAT=34;
    private static final String VERSION="1";
    private static final PayloadChannel WIRE = new PayloadChannel("eye_cue", VERSION);
    private EyeCues() {}

    public record Cue(UUID owner,int actor,ResourceLocation dimension,int kind) {}

    static void soulFloat(ServerPlayer owner) {
        PacketDistributor.sendToPlayer(owner, WIRE.wrap(new Cue(owner.getUUID(),owner.getId(),owner.level().dimension().location(),SOUL_FLOAT)));
    }

    private static void write(Cue cue, FriendlyByteBuf out) {
        out.writeUUID(cue.owner());out.writeVarInt(cue.actor());
        out.writeResourceLocation(cue.dimension());out.writeByte(cue.kind());
    }

    private static Cue read(FriendlyByteBuf in) {
        return new Cue(in.readUUID(),in.readVarInt(),in.readResourceLocation(),in.readUnsignedByte());
    }
}
