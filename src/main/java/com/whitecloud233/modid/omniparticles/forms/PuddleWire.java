package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.network.PayloadChannel;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;
import com.whitecloud233.modid.omniparticles.forms.client.PuddleDraw;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class PuddleWire {
    public static void register(PayloadRegistrar registrar) {
        CHANNEL.toClient(registrar, 0, Field.class, PuddleWire::write, PuddleWire::read, (field,ctx) -> {
                    PayloadChannel.client(() -> () -> PuddleDraw.accept(field));

                });
    }

    private static final String VERSION = "1";
    private static final PayloadChannel CHANNEL = new PayloadChannel("surface_field", VERSION);

    public record Field(UUID owner, int slot, ResourceLocation dimension, BlockPos anchor, long since, long stamp,
                        long expires, int tint, List<PuddleFlow.Cell> cells) {}

    private PuddleWire() {}

    static void publish(ServerPlayer player, int slot, BlockPos origin, long started, long expires,
                        int tint, List<PuddleFlow.Cell> cells) {
        long now = player.level().getGameTime();
        var field = new Field(player.getUUID(), slot, player.serverLevel().dimension().location(),origin,started,now,expires,tint,cells);
        PacketDistributor.sendToPlayersNear(player.serverLevel(), null, origin.getX() + .5, origin.getY()+.5, origin.getZ()+.5, 80, CHANNEL.wrap(field));
    }

    private static void write(Field f, FriendlyByteBuf out) {
        out.writeUUID(f.owner);
        out.writeByte(f.slot);
        out.writeResourceLocation(f.dimension);
        out.writeBlockPos(f.anchor);
        out.writeVarLong(f.since);
        out.writeVarLong(f.stamp);
        out.writeVarLong(f.expires);
        out.writeInt(f.tint);
        out.writeVarInt(f.cells.size());
        for (var cell : f.cells) {
            var p = cell.pos();
            out.writeByte(p.getX()-f.anchor.getX());
            out.writeByte(p.getY()-f.anchor.getY());
            out.writeByte(p.getZ()-f.anchor.getZ());
            out.writeByte(cell.depth());
            out.writeByte(cell.arrival());
        }
    }

    private static Field read(FriendlyByteBuf in) {
        UUID owner = in.readUUID();
        int slot = in.readByte();
        var dimension = in.readResourceLocation();
        var anchor = in.readBlockPos();
        long since = in.readVarLong(), stamp = in.readVarLong(), expires = in.readVarLong();
        int tint = in.readInt();
        int count = in.readVarInt();
        if (slot < 0 || slot > 1 || count < 0 || count > 1500 || since > stamp || expires - stamp > 120) {
            throw new IllegalArgumentException("Bad OmniParticles footprint");
        }
        List<PuddleFlow.Cell> cells = new ArrayList<>(count);
        for(int i=0; i<count;i++) {
            int x=in.readByte(), y=in.readByte(), z=in.readByte(), depth=in.readByte(), time=in.readByte();
            if(Math.abs(x)>40||y < -32||y>0||Math.abs(z)>40||depth<0||depth>8||time<0||time>40) {
                throw new IllegalArgumentException("Bad OmniParticles footprint cell");
            }
            cells.add(new PuddleFlow.Cell(anchor.offset(x,y,z),depth,time));
        }
        return new Field(owner,slot,dimension,anchor,since,stamp,expires,tint,List.copyOf(cells));
    }
}
