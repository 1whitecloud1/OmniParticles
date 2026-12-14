package com.whitecloud233.modid.omniparticles.settings;

import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.settings.client.RoomView;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.UUID;

/** Owner-only snapshot. Every mutation rechecks room ownership and the shared sequence/dimension gate. */
@Mod.EventBusSubscriber(modid="omniparticles",bus=Mod.EventBusSubscriber.Bus.MOD)
public final class SettingsWire {
    private static final String VERSION="2";
    private static final SimpleChannel CH=NetworkRegistry.newSimpleChannel(new ResourceLocation("omniparticles","settings"),()->VERSION,VERSION::equals,VERSION::equals);
    public record Snapshot(UUID owner,ResourceLocation dimension,boolean host,boolean party,String mode,
                           boolean terrain,boolean friendly,boolean absorb,boolean writable,int bits,int decayOverride) {
        void write(FriendlyByteBuf b){b.writeUUID(owner);b.writeResourceLocation(dimension);b.writeBoolean(host);b.writeBoolean(party);
            b.writeUtf(mode,8);b.writeBoolean(terrain);b.writeBoolean(friendly);b.writeBoolean(absorb);b.writeBoolean(writable);b.writeVarInt(bits);b.writeByte(decayOverride);}
        static Snapshot read(FriendlyByteBuf b){return new Snapshot(b.readUUID(),b.readResourceLocation(),b.readBoolean(),b.readBoolean(),
            b.readUtf(8),b.readBoolean(),b.readBoolean(),b.readBoolean(),b.readBoolean(),b.readVarInt(),b.readByte());}
    }
    private SettingsWire(){}
    @SubscribeEvent public static void setup(FMLCommonSetupEvent event){ event.enqueueWork(()->{
        CH.messageBuilder(Snapshot.class,0,NetworkDirection.PLAY_TO_CLIENT).encoder(Snapshot::write).decoder(Snapshot::read)
            .consumerMainThread((m,s)->{DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->RoomView.receive(m));s.get().setPacketHandled(true);}).add();
        OmniIntents.register("settings_page",(p,a,phase)->{if(phase==OmniIntents.Phase.TAP)send(p);});
        OmniIntents.register("settings_auto",(p,a,phase)->{
            if(phase!=OmniIntents.Phase.TAP)return;int colon=a.indexOf(':');if(colon<1)return;
            String v=a.substring(colon+1);if(!v.equals("on")&&!v.equals("off"))return;
            String key=a.substring(0,colon);boolean old=AutoPreferences.enabled(p,"compact_swell");
            if(AutoPreferences.write(p,key,v.equals("on"))&&key.equals("compact_swell")&&old!=v.equals("on"))
                com.whitecloud233.modid.omniparticles.elements.ElementSurplus.preferredCompressionChanged(p);
            send(p);});
        OmniIntents.register("settings_room",(p,a,phase)->{
            if(phase!=OmniIntents.Phase.TAP)return;int colon=a.indexOf(':');if(colon<1)return;
            if(RoomRules.write(p,a.substring(0,colon),a.substring(colon+1))){
                for(ServerPlayer viewer:p.serverLevel().getServer().getPlayerList().getPlayers())send(viewer);
            }else send(p);});
    });}
    public static void send(ServerPlayer p){var r=RoomRules.of(p);
        CH.send(PacketDistributor.PLAYER.with(()->p),new Snapshot(p.getUUID(),p.serverLevel().dimension().location(),RoomRules.host(p),
            RoomRules.party(p),r.mode(),r.terrain(),r.friendly(),r.absorb(),AutoPreferences.writable(p),AutoPreferences.bits(p),r.decayOverride()));}
}
