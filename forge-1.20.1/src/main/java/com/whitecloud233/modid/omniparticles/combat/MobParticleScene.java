package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.client.render.MobParticleRenderer;
import java.util.ArrayList;
import java.util.List;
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

/** Bounded dimension-scoped look snapshots; never spawn damage/AI, nor send a packet per grain. */
public final class MobParticleScene {
    private static final String VERSION="1";
    private static final SimpleChannel NETWORK=NetworkRegistry.newSimpleChannel(new ResourceLocation("omniparticles","mob_particle_scene"),()->VERSION,VERSION::equals,VERSION::equals);
    public static final int LIVE=2, LOOSE=25, PILE=4, GATHER=5, LIMIT=MobParticleBudget.LIMIT;
    /** Negative tile requests an external posed body, with accent-only fallback; positive/zero tiles select authored rigs. */
    public record Row(UUID victim,int actor,UUID owner,int mode,int tile,float scale,boolean rainbow,
                      Vec3 pos,float yaw,float width,float height,long born,long until,long hit,long beam,float power,
                      Vec3 impulse,Vec3 contact,float loss,double floor,long gather,Vec3 via,int pose) {}
    public record Snapshot(ResourceLocation dimension,long tick,List<Row> rows){}
    private MobParticleScene(){}
    static void install(){
        NETWORK.messageBuilder(Snapshot.class,0,NetworkDirection.PLAY_TO_CLIENT).encoder((snap,b)->{
            b.writeResourceLocation(snap.dimension);b.writeVarLong(snap.tick);b.writeVarInt(snap.rows.size());
            for(var row:snap.rows)write(row,b);
        }).decoder(b->{
            var dim=b.readResourceLocation();long tick=b.readVarLong();int n=b.readVarInt();
            if(n<0||n>LIMIT)throw new IllegalArgumentException("mob particle row count");
            var rows=new ArrayList<Row>(n);for(int i=0;i<n;i++)rows.add(read(b));
            return new Snapshot(dim,tick,List.copyOf(rows));
        }).consumerMainThread((msg,ctx)->{
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->MobParticleRenderer.accept(msg));
            ctx.get().setPacketHandled(true);
        }).add();
    }
    static void send(ServerPlayer to,long tick,List<Row> rows){
        NETWORK.send(PacketDistributor.PLAYER.with(()->to),new Snapshot(to.serverLevel().dimension().location(),tick,rows));
    }
    private static void vec(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static Vec3 vec(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void write(Row r,FriendlyByteBuf b){
        b.writeUUID(r.victim);b.writeVarInt(r.actor);b.writeUUID(r.owner);b.writeByte(r.mode);b.writeInt(r.tile);b.writeFloat(r.scale);
        b.writeBoolean(r.rainbow);vec(b,r.pos);b.writeFloat(r.yaw);b.writeFloat(r.width);b.writeFloat(r.height);b.writeVarLong(r.born);
        b.writeVarLong(r.until);b.writeLong(r.hit);b.writeLong(r.beam);b.writeFloat(r.power);vec(b,r.impulse);
        b.writeBoolean(r.contact!=null);if(r.contact!=null)vec(b,r.contact);b.writeFloat(r.loss);b.writeDouble(r.floor);b.writeLong(r.gather);
        b.writeBoolean(r.via!=null);if(r.via!=null)vec(b,r.via);b.writeByte(r.pose);
    }
    private static Row read(FriendlyByteBuf b){
        UUID victim=b.readUUID();int actor=b.readVarInt();UUID owner=b.readUUID();int mode=b.readUnsignedByte();
        if(mode!=LIVE&&mode!=LOOSE&&mode!=PILE&&mode!=GATHER)throw new IllegalArgumentException("mob particle mode");
        return new Row(victim,actor,owner,mode,b.readInt(),b.readFloat(),b.readBoolean(),vec(b),b.readFloat(),b.readFloat(),
            b.readFloat(),b.readVarLong(),b.readVarLong(),b.readLong(),b.readLong(),b.readFloat(),vec(b),b.readBoolean()?vec(b):null,
            b.readFloat(),b.readDouble(),b.readLong(),b.readBoolean()?vec(b):null,b.readUnsignedByte());
    }
}
