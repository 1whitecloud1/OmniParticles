package com.whitecloud233.modid.omniparticles.network;

import com.whitecloud233.modid.omniparticles.client.ui.SavedWheelPins;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** Per-save, per-owner three slots. Persist inert labels/registered action identifiers, never
 * execute a stored string server-side. Every use still goes through the feature's validation. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class WheelPinWire {
    public record Slot(String id,String icon,String label){
        public static final Slot EMPTY=new Slot("","","");
        public boolean valid(){return id.matches("[a-z0-9_.:/~-]{0,96}")&&icon.matches("[a-z0-9_]{0,28}")&&label.codePoints().allMatch(c->c>=32&&c!=127&&c!=167)&&label.length()<=42;}
        void write(FriendlyByteBuf b){b.writeUtf(id,96);b.writeUtf(icon,28);b.writeUtf(label,42);}
        static Slot read(FriendlyByteBuf b){return new Slot(b.readUtf(96),b.readUtf(28),b.readUtf(42));}
    }
    public record Data(UUID owner,ResourceLocation dim,long ack,List<Slot> slots,int mask){
        void write(FriendlyByteBuf b){b.writeUUID(owner);b.writeResourceLocation(dim);b.writeVarLong(ack);b.writeByte(mask);slots.forEach(s->s.write(b));}
        static Data read(FriendlyByteBuf b){UUID owner=b.readUUID();var dim=b.readResourceLocation();long ack=b.readVarLong();int mask=b.readUnsignedByte();return new Data(owner,dim,ack,List.of(Slot.read(b),Slot.read(b),Slot.read(b)),mask);}
    }
    private record Change(ResourceLocation dim,long seq,int index,Slot slot){
        void write(FriendlyByteBuf b){b.writeResourceLocation(dim);b.writeVarLong(seq);b.writeByte(index);slot.write(b);}
        static Change read(FriendlyByteBuf b){return new Change(b.readResourceLocation(),b.readVarLong(),b.readUnsignedByte(),Slot.read(b));}
    }
    private static final SimpleChannel CH=NetworkRegistry.newSimpleChannel(new ResourceLocation("omniparticles","wheel_pins"),()->"1","1"::equals,"1"::equals);
    private static final Map<ServerPlayer,Long> sequence=new WeakHashMap<>();
    private static final String KEY="omniparticles:wheel_pins";
    public static void change(ResourceLocation dim,long seq,int i,Slot slot){if(i>=0&&i<3&&slot.valid())CH.sendToServer(new Change(dim,seq,i,slot));}
    private static void apply(ServerPlayer p,Change m){
        if(m.index<0||m.index>=3||!m.slot.valid()||!m.dim.equals(p.level().dimension().location())||m.seq<=sequence.getOrDefault(p,0L))return;
        var root=PlayerRecords.edit(p);var set=root.getCompound(KEY);var slot=new CompoundTag();slot.putString("id",m.slot.id);slot.putString("icon",m.slot.icon);slot.putString("label",m.slot.label);set.put("slot"+m.index,slot);root.put(KEY,set);sequence.put(p,m.seq);send(p);
    }
    private static void send(ServerPlayer p){var set=PlayerRecords.read(p).getCompound(KEY);var slots=new ArrayList<Slot>(3);int mask=0;
        for(int i=0;i<3;i++){var q=set.getCompound("slot"+i);Slot slot=new Slot(q.getString("id"),q.getString("icon"),q.getString("label"));if(set.contains("slot"+i)&&slot.valid())mask|=1<<i;slots.add(slot.valid()?slot:Slot.EMPTY);}
        CH.send(PacketDistributor.PLAYER.with(()->p),new Data(p.getUUID(),p.level().dimension().location(),sequence.getOrDefault(p,0L),slots,mask));}
    @Mod.EventBusSubscriber(modid="omniparticles",bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup{
        @SubscribeEvent public static void setup(FMLCommonSetupEvent e){e.enqueueWork(()->{
            CH.messageBuilder(Data.class,0,NetworkDirection.PLAY_TO_CLIENT).encoder(Data::write).decoder(Data::read).consumerMainThread((m,c)->{DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->SavedWheelPins.receive(m));c.get().setPacketHandled(true);}).add();
            CH.messageBuilder(Change.class,1,NetworkDirection.PLAY_TO_SERVER).encoder(Change::write).decoder(Change::read).consumerMainThread((m,c)->{ServerPlayer p=c.get().getSender();if(p!=null)apply(p,m);c.get().setPacketHandled(true);}).add();
            OmniIntents.register("wheel_pins",(p,a,edge)->{if(edge==OmniIntents.Phase.TAP)send(p);});});}
    }
    @SubscribeEvent public static void joined(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)send(p);}
    @SubscribeEvent public static void moved(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)send(p);}
    @SubscribeEvent public static void left(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)sequence.remove(p);}
    private WheelPinWire(){}
}