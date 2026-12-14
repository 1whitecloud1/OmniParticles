package com.whitecloud233.modid.omniparticles.network;

import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;
import com.whitecloud233.modid.omniparticles.client.ClientPackets;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.body.RemainsCue;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** The P1 wire carries only intent and appearance descriptors, never world edits or inventory. */
public final class OmniNetwork {
    public static void register(PayloadRegistrar registrar) {
        CHANNEL.toServer(registrar, 0, Intent.class, OmniNetwork::writeIntent, OmniNetwork::readIntent, (msg, ctx) -> {
                    ServerPlayer sender = PayloadChannel.sender(ctx);
                    if (sender != null) {
                        OmniIntents.accept(sender, msg.dimension(), msg.key(), msg.arg(), msg.sequence(), msg.phase());
                    }

                });
        CHANNEL.toClient(registrar, 1, State.class, OmniNetwork::writeState, OmniNetwork::readState, (msg, ctx) -> {
                    PayloadChannel.client(() -> () -> ClientPackets.state(msg));

                });
        CHANNEL.toClient(registrar, 2, Guide.class, (msg, out) -> {}, in -> new Guide(), (msg, ctx) -> {
                    PayloadChannel.client(() -> ClientPackets::guide);

                });
        CHANNEL.toClient(registrar, 3, RemainsCue.class, RemainsCue::write, RemainsCue::read, (msg,ctx) -> {
                    PayloadChannel.client(() -> () -> ClientPackets.remains(msg));

                });
    }

    private static final String PROTOCOL = "2";
    private static final PayloadChannel CHANNEL = new PayloadChannel("forms", PROTOCOL);

    private OmniNetwork() {}

    public static void sendRemains(ServerPlayer recipient, RemainsCue cue) {
        PacketDistributor.sendToPlayer(recipient, CHANNEL.wrap(cue));
    }

    public static void sendIntent(ResourceLocation dimension, String key, String arg, long sequence,
                                  OmniIntents.Phase phase) {
        CHANNEL.sendToServer(new Intent(dimension, key, arg, sequence, phase));
    }

    public static void sendState(ServerPlayer watcher, ServerPlayer player, MorphState state, long revision) {
        PacketDistributor.sendToPlayer(watcher, CHANNEL.wrap(message(player, state, revision)));
    }

    public static void broadcast(ServerPlayer player, MorphState state, long revision) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, CHANNEL.wrap(message(player, state, revision)));
    }

    public static void openGuide(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, CHANNEL.wrap(new Guide()));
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
