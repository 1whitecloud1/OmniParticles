package com.whitecloud233.modid.omniparticles.tuning;

import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Edit;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Reply;
import com.whitecloud233.modid.omniparticles.tuning.TuningRules.Scope;
import com.whitecloud233.modid.omniparticles.tuning.client.TuningScreen;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Requests never name a player. Even a room broadcast is rebuilt for each recipient. */
public final class TuningWire {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath("omniparticles", "tuning"), () -> VERSION, VERSION::equals, VERSION::equals);
    private static final Map<ServerPlayer, Gate> GATES = new WeakHashMap<>();
    private static int sequence;

    private TuningWire() {}

    private record Request(int id, ResourceLocation dimension, Edit edit) {
        void write(FriendlyByteBuf out) {
            out.writeInt(id);
            out.writeResourceLocation(dimension);
            TuningCodec.writeEdit(edit, out);
        }

        static Request read(FriendlyByteBuf in) {
            int id = in.readInt();
            var dimension = in.readResourceLocation();
            try {
                return new Request(id, dimension, TuningCodec.readEdit(in));
            } catch (IndexOutOfBoundsException | IllegalArgumentException malformed) {
                return new Request(id, dimension, null);
            }
        }
    }

    private record Response(UUID owner, ResourceLocation dimension, Reply reply) {
        void write(FriendlyByteBuf out) {
            out.writeUUID(owner).writeResourceLocation(dimension);
            TuningCodec.writeReply(reply, out);
        }

        static Response read(FriendlyByteBuf in) {
            return new Response(in.readUUID(), in.readResourceLocation(), TuningCodec.readReply(in));
        }
    }

    private static final class Gate {
        int last, count;
        long window = -1;
        boolean accept(int id, long now) {
            if (id <= last) return false;
            last = id;
            if (window < 0 || now < window || now - window >= 20) {
                window = now;
                count = 0;
            }
            return ++count <= 12;
        }
    }

    static void install() {
        CHANNEL.messageBuilder(Request.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(Request::write).decoder(Request::read).consumerMainThread((m, ctx) -> {
                    var player = ctx.get().getSender();
                    if (player != null) handle(player, m);
                    ctx.get().setPacketHandled(true);
                }).add();
        CHANNEL.messageBuilder(Response.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Response::write).decoder(Response::read).consumerMainThread((m, ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TuningScreen.receive(m.owner, m.dimension, m.reply));
                    ctx.get().setPacketHandled(true);
                }).add();
    }

    public static int send(ResourceLocation dimension, Edit edit) {
        CHANNEL.sendToServer(new Request(++sequence, dimension, edit));
        return sequence;
    }

    private static void handle(ServerPlayer player, Request request) {
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() ||
                !player.level().dimension().location().equals(request.dimension) ||
                !GATES.computeIfAbsent(player, p -> new Gate()).accept(request.id, player.level().getGameTime())) return;
        var data = TuningData.of(player);
        var result = data.change(player, request.edit);
        sendView(player, new Reply(request.id, data.view(player), result.error()));
        if (result.changed() != null && result.changed().current().scope() == Scope.ROOM) {
            for (var other : player.serverLevel().getServer().getPlayerList().getPlayers()) {
                if (other != player) sendView(other, new Reply(0, data.view(other), null));
            }
        }
    }

    private static void sendView(ServerPlayer player, Reply reply) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new Response(player.getUUID(), player.level().dimension().location(), reply));
    }
}
