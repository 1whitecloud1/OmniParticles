package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.network.PayloadChannel;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;
import com.whitecloud233.modid.omniparticles.client.render.DisguiseRenderer;
import java.util.BitSet;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Only authoritative visual receipts. Perspective-dependent camouflage colours never leave the observer. */
public final class DisguiseWire {
    public static void register(PayloadRegistrar registrar) {
        BUS.toClient(registrar, 0, Frame.class, DisguiseWire::write, DisguiseWire::read, (msg,ctx)->{
                PayloadChannel.client(() ->()->DisguiseRenderer.accept(msg));

            });
    }

    private static final String VERSION="2";
    private static final PayloadChannel BUS = new PayloadChannel("disguise_body", VERSION);
    public record State(int skill,int flags,int actor,long start,long deadline,long swap,long pulse, Vec3 at,BitSet loan,int bearing) {
        public State(int skill,int flags,int actor,long start,long deadline,long swap,long pulse,Vec3 at,BitSet loan){
            this(skill,flags,actor,start,deadline,swap,pulse,at,loan,-1);
        }
        static final State OFF=new State(0,0,-1,0,0,0,0,Vec3.ZERO,new BitSet());
    }
    public record Frame(UUID owner,int id,ResourceLocation level,State view){}
    private DisguiseWire(){}
    static void publish(ServerPlayer p,State s){
        if(s.skill()==5&&(s.flags()&8)!=0){
            // The source "alert_dir" is private owner detail, not a tracking hint to reveal coordinates.
            PacketDistributor.sendToPlayersTrackingEntity(p, BUS.wrap(frame(p,State.OFF)));
            PacketDistributor.sendToPlayer(p, BUS.wrap(frame(p,s)));
        }else PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, BUS.wrap(frame(p,s)));
    }
    static void track(ServerPlayer to,ServerPlayer p,State s){PacketDistributor.sendToPlayer(to, BUS.wrap(frame(p,s.skill()==5&&(s.flags()&8)!=0?State.OFF:s)));}
    private static Frame frame(ServerPlayer p,State s){return new Frame(p.getUUID(),p.getId(),p.level().dimension().location(),s);}
    private static void write(Frame m,FriendlyByteBuf b){var s=m.view();
        b.writeUUID(m.owner());b.writeVarInt(m.id());b.writeResourceLocation(m.level());b.writeByte(s.skill());b.writeByte(s.flags());
        b.writeInt(s.actor());b.writeVarLong(s.start());b.writeVarLong(s.deadline());b.writeVarLong(s.swap());b.writeVarLong(s.pulse());
        b.writeDouble(s.at().x);b.writeDouble(s.at().y);b.writeDouble(s.at().z);b.writeByteArray(s.loan().toByteArray());b.writeByte(s.bearing());
    }
    private static Frame read(FriendlyByteBuf b){UUID owner=b.readUUID();int id=b.readVarInt();var dim=b.readResourceLocation();
        int kind=b.readUnsignedByte(), flags=b.readUnsignedByte();
        if((kind!=0&&kind!=5&&kind!=7)||flags>15)throw new IllegalArgumentException("Invalid disguise visual");
        var s=new State(kind,flags,b.readInt(),b.readVarLong(),b.readVarLong(),b.readVarLong(),b.readVarLong(),
            new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),BitSet.valueOf(b.readByteArray(216)),b.readByte());
        if(kind==5&&(flags&8)!=0?s.bearing()<0||s.bearing()>7:s.bearing()!=-1)throw new IllegalArgumentException("Invalid decoy bearing");
        return new Frame(owner,id,dim,s);
    }
}
