package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.client.ui.HudStatus;
import com.whitecloud233.modid.omniparticles.elements.*;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** Owner-only read model for the Bedrock HUD. No client input ever writes wound, mass or chain data. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class HudSync {
    public record Buttons(String phase,int primaryTicks,int secondaryTicks,int primaryTotal,int secondaryTotal){
        public static final Buttons EMPTY=new Buttons("",0,0,0,0);
    }
    public record State(int grains,int mass,int surplus,int stage,int rank,int chainLeft,String focus,String main,boolean compressed,String lastOrgan,Buttons buttons){
        public static final State EMPTY=new State(1728,100,0,0,0,0,"","",false,"",Buttons.EMPTY);
    }
    public record Snapshot(ResourceLocation dimension,int actor,State view){}
    private static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(new ResourceLocation("omniparticles","hud"),()->"2","2"::equals,"2"::equals);
    private static final Map<ServerPlayer,Snapshot> sent=new WeakHashMap<>();
    private HudSync(){}
    @Mod.EventBusSubscriber(modid="omniparticles",bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent public static void init(FMLCommonSetupEvent event){event.enqueueWork(()->{
            BUS.messageBuilder(Snapshot.class,0,NetworkDirection.PLAY_TO_CLIENT).encoder(HudSync::write).decoder(HudSync::read)
            .consumerMainThread((m,c)->{DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->HudStatus.accept(m));c.get().setPacketHandled(true);}).add();
            OmniIntents.register("set_body_size",(p,arg,edge)->{if(edge!=OmniIntents.Phase.TAP||!p.isAlive()||p.isSpectator())return;
                var preset=com.whitecloud233.modid.omniparticles.forms.BodySizePreset.byId(arg);if(preset==null)return;
                float size=preset.scale();
                if (!com.whitecloud233.modid.omniparticles.growth.Growth.resize(p,size)) return;
                var current=MorphSessions.current(p);if(BaseForm.byId(current.form())!=null&&MorphSessions.transition(p,current.form(),size,current.style()))return;
                p.displayClientMessage(Component.translatable("wheel.omniparticles.size_blocked"),true);});
        });}
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p)||p.tickCount%4!=0)return;
        boolean nativeBody=MorphSessions.current(p).nativeBody();
        String main=CombatHooks.main(p);
        String focus=nativeBody?"":SpecialSkills.hudFocus(p,main);
        var s=new State(MorphResources.available(p),MorphResources.mass(p),ElementSurplus.balance(p),ElementSurplus.stage(p),CrossFormChain.rank(p),
            CrossFormChain.remaining(p),focus,main,p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).getBoolean("omniparticles.surplus_compress"),
            SpecialSkills.lastOrgan(p),SpecialSkills.hudButtons(p,focus));
        var m=new Snapshot(p.level().dimension().location(),p.getId(),s);
        if(!m.equals(sent.put(p,m))) BUS.send(PacketDistributor.PLAYER.with(()->p),m);
    }
    @SubscribeEvent public static void out(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)sent.remove(p);}
    static void write(Snapshot m,FriendlyByteBuf b){var s=m.view;b.writeResourceLocation(m.dimension);b.writeVarInt(m.actor);b.writeVarInt(s.grains);b.writeVarInt(s.mass);b.writeVarInt(s.surplus);b.writeVarInt(s.stage);b.writeVarInt(s.rank);b.writeVarInt(s.chainLeft);b.writeUtf(s.focus,32);b.writeUtf(s.main,32);b.writeBoolean(s.compressed);b.writeUtf(s.lastOrgan,16);
        var a=s.buttons;b.writeUtf(a.phase,24);b.writeVarInt(a.primaryTicks);b.writeVarInt(a.secondaryTicks);b.writeVarInt(a.primaryTotal);b.writeVarInt(a.secondaryTotal);}
    static Snapshot read(FriendlyByteBuf b){return new Snapshot(b.readResourceLocation(),b.readVarInt(),new State(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readUtf(32),b.readUtf(32),b.readBoolean(),b.readUtf(16),new Buttons(b.readUtf(24),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt())));}
}