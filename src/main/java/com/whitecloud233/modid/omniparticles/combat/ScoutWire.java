package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.network.PayloadChannel;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Private server camera snapshots; C2S can report only six input bits and yaw, never coordinates. */
public final class ScoutWire {
    public static void register(PayloadRegistrar registrar) {
        BUS.toClient(registrar, 0, View.class, (v,b)->{
            b.writeUUID(v.owner);b.writeResourceLocation(v.dim);b.writeUUID(v.lease);b.writeByte(v.phase);
            b.writeDouble(v.eye.x);b.writeDouble(v.eye.y);b.writeDouble(v.eye.z);b.writeBoolean(v.landing);b.writeVarInt(v.left);
        }, b->new View(b.readUUID(),b.readResourceLocation(),b.readUUID(),b.readUnsignedByte(),
            new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readBoolean(),b.readVarInt()), (m,c)->{
                if(m.phase<=2&&Double.isFinite(m.eye.lengthSqr()))PayloadChannel.client(() ->()->com.whitecloud233.modid.omniparticles.client.ScoutPilotClient.accept(m));

            });
        BUS.toServer(registrar, 1, Steer.class, (v,b)->{
            b.writeUUID(v.lease);b.writeByte(v.bits);b.writeShort(v.yaw);
        }, b->new Steer(b.readUUID(),b.readUnsignedByte(),b.readShort()), (m,c)->{
            var p=PayloadChannel.sender(c);if(p!=null&&m.bits>=0&&m.bits<=63)Mobility.scoutControl(p,m);

        });
    }

    private static final PayloadChannel BUS = new PayloadChannel("scout", "1");
    public record View(UUID owner,ResourceLocation dim,UUID lease,int phase,Vec3 eye,boolean landing,int left){}
    public record Steer(UUID lease,int bits,short yaw){}
    private ScoutWire(){}
    static void view(ServerPlayer p,UUID lease,int phase,Vec3 eye,boolean landing,int left){
        if(!p.isRemoved()&&!p.serverLevel().getServer().isStopped())PacketDistributor.sendToPlayer(p, BUS.wrap(new View(p.getUUID(),p.level().dimension().location(),lease,phase,eye,landing,left)));
    }
    public static void steer(UUID lease,int bits,float yaw){
        if(lease!=null&&Float.isFinite(yaw)&&bits>=0&&bits<=63)
            BUS.sendToServer(new Steer(lease,bits,(short)Math.round(yaw*65536./360.)));
    }
}
