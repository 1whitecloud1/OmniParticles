package com.whitecloud233.modid.omniparticles.network;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientPackets;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.body.RemainsCue;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.UUID;

/** The P1 wire carries only intent and appearance descriptors, never world edits or inventory. */
public final class OmniNetwork {
    private static final String PROTOCOL = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Omniparticles.MODID, "forms"), () -> PROTOCOL,
            PROTOCOL::equals, PROTOCOL::equals);

    private OmniNetwork() {}

    public static void install() {
        CHANNEL.messageBuilder(Intent.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(OmniNetwork::writeIntent).decoder(OmniNetwork::readIntent)
                .consumerMainThread((msg, ctx) -> {
                    ServerPlayer sender = ctx.get().getSender();
                    if (sender != null) {
                        OmniIntents.accept(sender, msg.dimension(), msg.key(), msg.arg(), msg.sequence(), msg.phase());
                    }
                    ctx.get().setPacketHandled(true);
                }).add();
        CHANNEL.messageBuilder(State.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OmniNetwork::writeState).decoder(OmniNetwork::readState)
                .consumerMainThread((msg, ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPackets.state(msg));
                    ctx.get().setPacketHandled(true);
                }).add();
        CHANNEL.messageBuilder(Guide.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((msg, out) -> {}).decoder(in -> new Guide())
                .consumerMainThread((msg, ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientPackets::guide);
                    ctx.get().setPacketHandled(true);
                }).add();
        CHANNEL.messageBuilder(RemainsCue.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RemainsCue::write).decoder(RemainsCue::read)
                .consumerMainThread((msg,ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT,() -> () -> ClientPackets.remains(msg));
                    ctx.get().setPacketHandled(true);
                }).add();
    }

    public static void sendRemains(ServerPlayer recipient, RemainsCue cue) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> recipient), cue);
    }

    public static void sendIntent(ResourceLocation dimension, String key, String arg, long sequence,
                                  OmniIntents.Phase phase) {
        CHANNEL.sendToServer(new Intent(dimension, key, arg, sequence, phase));
    }

    public static void sendState(ServerPlayer watcher, ServerPlayer player, MorphState state, long revision) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> watcher), message(player, state, revision));
    }

    public static void broadcast(ServerPlayer player, MorphState state, long revision) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), message(player, state, revision));
    }

    public static void openGuide(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Guide());
    }

    private static State message(ServerPlayer player, MorphState state, long revision) {
        return new State(player.getUUID(), player.getId(), player.serverLevel().dimension().location(), revision, state);
    }

    private static void writeIntent(Intent msg, FriendlyByteBuf out) {
        out.writeResourceLocation(msg.dimension());
        out.writeUtf(msg.key(), 48);
        out.writeUtf(msg.arg(), 64);
        out.writeVarLong(msg.sequence());
        out.writeEnum(msg.phase());
    }

    private static Intent readIntent(FriendlyByteBuf in) {
        return new Intent(in.readResourceLocation(), in.readUtf(48), in.readUtf(64), in.readVarLong(),
                in.readEnum(OmniIntents.Phase.class));
    }

    private static void writeState(State msg, FriendlyByteBuf out) {
        out.writeUUID(msg.owner());
        out.writeVarInt(msg.entity());
        out.writeResourceLocation(msg.dimension());
        out.writeVarLong(msg.revision());
        out.writeUtf(msg.value().form(), 48);
        out.writeFloat(msg.value().scale());
        out.writeUtf(msg.value().style(), 64);
        out.writeVarLong(msg.value().since());
    }

    private static State readState(FriendlyByteBuf in) {
        var owner = in.readUUID();
        int entity = in.readVarInt();
        var dimension = in.readResourceLocation();
        long revision = in.readVarLong();
        String form = in.readUtf(48);
        float scale = in.readFloat();
        String style = in.readUtf(64);
        long since = in.readVarLong();
        if (!MorphState.valid(form, scale, style) || revision < 0L || since < 0L) {
            throw new IllegalArgumentException("Invalid OmniParticles appearance snapshot");
        }
        return new State(owner, entity, dimension, revision, new MorphState(form, scale, style, since));
    }

    private record Intent(ResourceLocation dimension, String key, String arg, long sequence, OmniIntents.Phase phase) {}
    public record State(UUID owner, int entity, ResourceLocation dimension, long revision, MorphState value) {}
    private record Guide() {}
}
