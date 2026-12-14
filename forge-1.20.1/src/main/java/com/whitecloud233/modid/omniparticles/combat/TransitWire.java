package com.whitecloud233.modid.omniparticles.combat;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Owner-only landing previews are separate from public, committed grain timelines. No C2S coordinates. */
public final class TransitWire {
    private static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(new ResourceLocation("omniparticles","grain_transit"),()->"1","1"::equals,"1"::equals);
    public static final int SCOUT_STOP=0,SCOUT=1,REGATHER=2,FLIGHT_STOP=58,PREVIEW_OFF=59,PREVIEW=60,FLIGHT=61;
    public record Frame(UUID owner,ResourceLocation dim,int mode,long session,int version,long start,int duration,
                        float distance,Vec3 from,Vec3 to,Vec3 eye){}
    private TransitWire(){}
    private static void vec(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static Vec3 vec(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    static void install(){BUS.messageBuilder(Frame.class,0,NetworkDirection.PLAY_TO_CLIENT).encoder((f,b)->{
        b.writeUUID(f.owner);b.writeResourceLocation(f.dim);b.writeByte(f.mode);b.writeLong(f.session);b.writeVarInt(f.version);
        b.writeLong(f.start);b.writeVarInt(f.duration);b.writeFloat(f.distance);vec(b,f.from);vec(b,f.to);vec(b,f.eye);
    }).decoder(b->new Frame(b.readUUID(),b.readResourceLocation(),b.readUnsignedByte(),b.readLong(),b.readVarInt(),
        b.readLong(),b.readVarInt(),b.readFloat(),vec(b),vec(b),vec(b))).consumerMainThread((f,c)->{
        if(Double.isFinite(f.from.lengthSqr()+f.to.lengthSqr()+f.eye.lengthSqr())&&Float.isFinite(f.distance))
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->com.whitecloud233.modid.omniparticles.client.render.TransferPresentation.accept(f));
        c.get().setPacketHandled(true);
    }).add();}
    static void trackPublic(ServerPlayer watcher,ServerPlayer owner,int mode,long session,long start,int duration,Vec3 from,Vec3 to,Vec3 eye){
        if(watcher==owner||watcher.serverLevel()!=owner.serverLevel()||watcher.isRemoved()
                ||mode!=SCOUT&&mode!=REGATHER&&mode!=FLIGHT)return;
        BUS.send(PacketDistributor.PLAYER.with(()->watcher),
            new Frame(owner.getUUID(),owner.level().dimension().location(),mode,session,0,start,duration,0,from,to,eye));
    }
    static void send(ServerPlayer p,int mode,long session,int version,long start,int duration,float distance,Vec3 from,Vec3 to,Vec3 eye){
        if(p.isRemoved()||p.serverLevel().getServer().isStopped())return;
        var f=new Frame(p.getUUID(),p.level().dimension().location(),mode,session,version,start,duration,distance,from,to,eye);
        if(mode==PREVIEW||mode==PREVIEW_OFF)BUS.send(PacketDistributor.PLAYER.with(()->p),f);
        else BUS.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),f);
    }
}

