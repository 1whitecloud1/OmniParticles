package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.forms.client.PuddleDraw;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class PuddleWire {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Omniparticles.MODID, "surface_field"), () -> VERSION, VERSION::equals, VERSION::equals);

    public record Field(UUID owner, int slot, ResourceLocation dimension, BlockPos anchor, long since, long stamp,
                        long expires, int tint, List<PuddleFlow.Cell> cells) {}

    private PuddleWire() {}

    static void install() {
        CHANNEL.messageBuilder(Field.class,0,NetworkDirection.PLAY_TO_CLIENT).encoder(PuddleWire::write)
                .decoder(PuddleWire::read).consumerMainThread((field,ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PuddleDraw.accept(field));
                    ctx.get().setPacketHandled(true);
                }).add();
    }

    static void publish(ServerPlayer player, int slot, BlockPos origin, long started, long expires,
                        int tint, List<PuddleFlow.Cell> cells) {
        long now = player.level().getGameTime();
        var field = new Field(player.getUUID(), slot, player.serverLevel().dimension().location(),origin,started,now,expires,tint,cells);
        var region = new PacketDistributor.TargetPoint(origin.getX() + .5,origin.getY()+.5,origin.getZ()+.5,80,player.serverLevel().dimension());
        CHANNEL.send(PacketDistributor.NEAR.with(() -> region),field);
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
