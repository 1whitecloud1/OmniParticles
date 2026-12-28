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
import com.whitecloud233.modid.omniparticles.network.PayloadChannel;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;

/** Requests never name a player. Even a room broadcast is rebuilt for each recipient. */
public final class TuningWire {
    private static final String VERSION = "1";
    private static final PayloadChannel CHANNEL = new PayloadChannel("tuning", VERSION);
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

    public static void register(PayloadRegistrar registrar) {
        CHANNEL.toServer(registrar, 0, Request.class, Request::write, Request::read, (m, ctx) -> {
                    var player = PayloadChannel.sender(ctx);
                    if (player != null) handle(player, m);
                });
        CHANNEL.toClient(registrar, 1, Response.class, Response::write, Response::read, (m, ctx) -> {
                    PayloadChannel.client(() -> () -> TuningScreen.receive(m.owner, m.dimension, m.reply));
                });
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
        PacketDistributor.sendToPlayer(player, CHANNEL.wrap(new Response(player.getUUID(), player.level().dimension().location(), reply)));
    }
}
