package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.forms.client.ClientGrowth;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** The scale packet never accepts requested values from a client. */
public final class GrowthWire {
    private static final String VERSION = "1";
    private static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Omniparticles.MODID, "body_fit"), () -> VERSION,
            VERSION::equals, VERSION::equals);

    public record Actual(UUID uuid, int entityId, ResourceLocation dimension, String shape, long revision,
                         float scale, boolean compressed) {}

    private GrowthWire() {}

    static void install() {
        CH.messageBuilder(Actual.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GrowthWire::write).decoder(GrowthWire::read)
                .consumerMainThread((msg, ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientGrowth.accept(msg));
                    ctx.get().setPacketHandled(true);
                }).add();
    }

    private static Actual msg(ServerPlayer player, FormGrowth.Fit fit) {
        return new Actual(player.getUUID(), player.getId(), player.serverLevel().dimension().location(),
                fit.shape, fit.revision, fit.actual, fit.compressed);
    }

    static void broadcast(ServerPlayer player, FormGrowth.Fit fit) {
        CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), msg(player, fit));
    }

    static void send(ServerPlayer watcher, ServerPlayer player, FormGrowth.Fit fit) {
        CH.send(PacketDistributor.PLAYER.with(() -> watcher), msg(player, fit));
    }

    private static void write(Actual value, FriendlyByteBuf out) {
        out.writeUUID(value.uuid);
        out.writeVarInt(value.entityId);
        out.writeResourceLocation(value.dimension);
        out.writeUtf(value.shape, 24);
        out.writeVarLong(value.revision);
        out.writeFloat(value.scale);
        out.writeBoolean(value.compressed);
    }

    private static Actual read(FriendlyByteBuf in) {
        Actual value = new Actual(in.readUUID(), in.readVarInt(), in.readResourceLocation(), in.readUtf(24),
                in.readVarLong(), in.readFloat(), in.readBoolean());
        if (value.revision < 0 || !Float.isFinite(value.scale) || value.scale < 1 || value.scale > 3.4f) {
            throw new IllegalArgumentException("Invalid OmniParticles fitted size");
        }
        return value;
    }
}
