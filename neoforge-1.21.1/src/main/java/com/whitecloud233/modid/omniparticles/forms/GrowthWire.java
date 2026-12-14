package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.network.PayloadChannel;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;
import com.whitecloud233.modid.omniparticles.forms.client.ClientGrowth;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** The scale packet never accepts requested values from a client. */
public final class GrowthWire {
    public static void register(PayloadRegistrar registrar) {
        CH.toClient(registrar, 0, Actual.class, GrowthWire::write, GrowthWire::read, (msg, ctx) -> {
                    PayloadChannel.client(() -> () -> ClientGrowth.accept(msg));

                });
    }

    private static final String VERSION = "1";
    private static final PayloadChannel CH = new PayloadChannel("body_fit", VERSION);

    public record Actual(UUID uuid, int entityId, ResourceLocation dimension, String shape, long revision,
                         float scale, boolean compressed) {}

    private GrowthWire() {}

    private static Actual msg(ServerPlayer player, FormGrowth.Fit fit) {
        return new Actual(player.getUUID(), player.getId(), player.serverLevel().dimension().location(),
                fit.shape, fit.revision, fit.actual, fit.compressed);
    }

    static void broadcast(ServerPlayer player, FormGrowth.Fit fit) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, CH.wrap(msg(player, fit)));
    }

    static void send(ServerPlayer watcher, ServerPlayer player, FormGrowth.Fit fit) {
        PacketDistributor.sendToPlayer(watcher, CH.wrap(msg(player, fit)));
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
