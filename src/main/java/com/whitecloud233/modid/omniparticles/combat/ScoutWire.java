package com.whitecloud233.modid.omniparticles.combat;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Private server camera snapshots; C2S can report only six input bits and yaw, never coordinates. */
public final class ScoutWire {
    private static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(new ResourceLocation("omniparticles","scout"),
        ()->"1","1"::equals,"1"::equals);
    public record View(UUID owner,ResourceLocation dim,UUID lease,int phase,Vec3 eye,boolean landing,int left){}
    public record Steer(UUID lease,int bits,short yaw){}
    private ScoutWire(){}
    static void install(){
        BUS.messageBuilder(View.class,0,NetworkDirection.PLAY_TO_CLIENT).encoder((v,b)->{
            b.writeUUID(v.owner);b.writeResourceLocation(v.dim);b.writeUUID(v.lease);b.writeByte(v.phase);
            b.writeDouble(v.eye.x);b.writeDouble(v.eye.y);b.writeDouble(v.eye.z);b.writeBoolean(v.landing);b.writeVarInt(v.left);
        }).decoder(b->new View(b.readUUID(),b.readResourceLocation(),b.readUUID(),b.readUnsignedByte(),
            new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readBoolean(),b.readVarInt())).consumerMainThread((m,c)->{
                if(m.phase<=2&&Double.isFinite(m.eye.lengthSqr()))DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    ()->()->com.whitecloud233.modid.omniparticles.client.ScoutPilotClient.accept(m));
                c.get().setPacketHandled(true);
            }).add();
        BUS.messageBuilder(Steer.class,1,NetworkDirection.PLAY_TO_SERVER).encoder((v,b)->{
            b.writeUUID(v.lease);b.writeByte(v.bits);b.writeShort(v.yaw);
        }).decoder(b->new Steer(b.readUUID(),b.readUnsignedByte(),b.readShort())).consumerMainThread((m,c)->{
            var p=c.get().getSender();if(p!=null&&m.bits>=0&&m.bits<=63)Mobility.scoutControl(p,m);
            c.get().setPacketHandled(true);
        }).add();
    }
    static void view(ServerPlayer p,UUID lease,int phase,Vec3 eye,boolean landing,int left){
        if(!p.isRemoved()&&!p.serverLevel().getServer().isStopped())BUS.send(PacketDistributor.PLAYER.with(()->p),
            new View(p.getUUID(),p.level().dimension().location(),lease,phase,eye,landing,left));
    }
    public static void steer(UUID lease,int bits,float yaw){
        if(lease!=null&&Float.isFinite(yaw)&&bits>=0&&bits<=63)
            BUS.sendToServer(new Steer(lease,bits,(short)Math.round(yaw*65536./360.)));
    }
}
