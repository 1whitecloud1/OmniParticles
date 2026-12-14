package com.whitecloud233.modid.omniparticles.forms;

import net.neoforged.fml.common.EventBusSubscriber;
import com.whitecloud233.modid.omniparticles.network.PayloadChannel;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.render.ClientPassage;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** Read-only visual snapshot from an accepted passage. Client input cannot select any coordinates. */
@EventBusSubscriber(modid=Omniparticles.MODID)
public final class SqueezeTripWire {
    public static void register(PayloadRegistrar registrar) {
        WIRE.toClient(registrar, 0, Cue.class, SqueezeTripWire::write, SqueezeTripWire::read, (v,ctx)->{PayloadChannel.client(() ->()->ClientPassage.accept(v));});
    }

    private static final String PROTOCOL="1";
    private static final PayloadChannel WIRE = new PayloadChannel("squeeze_trip", PROTOCOL);
    private static final Map<ServerPlayer,Cue> LIVE=new WeakHashMap<>();
    public record Cue(UUID owner,int actor,ResourceLocation dim,long sequence,int elapsed,int duration,
                      Vec3 start,Vec3 end,Vec3 aperture,float depth) {}
    private SqueezeTripWire(){}
    static void start(ServerPlayer p,long tick,int duration,Vec3 start,Vec3 end,Vec3 gate,float depth) {
        var cue=new Cue(p.getUUID(),p.getId(),p.level().dimension().location(),tick,0,duration,start,end,gate,depth);
        LIVE.put(p,cue);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, WIRE.wrap(cue));
    }
    static void end(ServerPlayer p) {
        var v=LIVE.remove(p);
        if(v!=null) PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, WIRE.wrap(new Cue(v.owner,v.actor,v.dim,v.sequence,0,0,
                Vec3.ZERO,Vec3.ZERO,Vec3.ZERO,0)));
    }
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking e) {
        if(!(e.getEntity() instanceof ServerPlayer watcher)||!(e.getTarget() instanceof ServerPlayer p))return;
        var v=LIVE.get(p);if(v==null||!v.dim.equals(p.level().dimension().location()))return;
        int elapsed=(int)(p.level().getGameTime()-v.sequence);
        if(elapsed<0||elapsed>=v.duration)return;
        PacketDistributor.sendToPlayer(watcher, WIRE.wrap(new Cue(v.owner,v.actor,v.dim,v.sequence,elapsed,v.duration,
                v.start,v.end,v.aperture,v.depth)));
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)LIVE.remove(p);}
    private static void write(Cue v,FriendlyByteBuf b) {
        b.writeUUID(v.owner);b.writeVarInt(v.actor);b.writeResourceLocation(v.dim);b.writeVarLong(v.sequence);
        b.writeVarInt(v.elapsed);b.writeVarInt(v.duration);
        if(v.duration>0){writeVec(b,v.start);writeVec(b,v.end);writeVec(b,v.aperture);b.writeFloat(v.depth);}
    }
    private static Cue read(FriendlyByteBuf b) {
        var owner=b.readUUID();int actor=b.readVarInt();var dim=b.readResourceLocation();long sequence=b.readVarLong();
        int elapsed=b.readVarInt(),duration=b.readVarInt();
        return duration==0?new Cue(owner,actor,dim,sequence,elapsed,0,Vec3.ZERO,Vec3.ZERO,Vec3.ZERO,0)
            :new Cue(owner,actor,dim,sequence,elapsed,duration,readVec(b),readVec(b),readVec(b),b.readFloat());
    }
    private static void writeVec(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static Vec3 readVec(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
}