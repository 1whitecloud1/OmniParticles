package com.whitecloud233.modid.omniparticles.combat;

import net.neoforged.fml.common.EventBusSubscriber;
import com.whitecloud233.modid.omniparticles.network.PayloadChannel;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;
import com.whitecloud233.modid.omniparticles.client.ui.HudStatus;
import com.whitecloud233.modid.omniparticles.elements.*;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** Owner-only read model for the Bedrock HUD. No client input ever writes wound, mass or chain data. */
@EventBusSubscriber(modid="omniparticles")
public final class HudSync {
    public static void register(PayloadRegistrar registrar) {
        BUS.toClient(registrar, 0, Snapshot.class, HudSync::write, HudSync::read, (m,c)->{PayloadChannel.client(() ->()->HudStatus.accept(m));});
    }

    public record Buttons(String phase,int primaryTicks,int secondaryTicks,int primaryTotal,int secondaryTotal){
        public static final Buttons EMPTY=new Buttons("",0,0,0,0);
    }
    public record State(int grains,int mass,int surplus,int stage,int rank,int chainLeft,String focus,String main,boolean compressed,String lastOrgan,Buttons buttons){
        public static final State EMPTY=new State(1728,100,0,0,0,0,"","",false,"",Buttons.EMPTY);
    }
    public record Snapshot(ResourceLocation dimension,int actor,State view){}
    private static final PayloadChannel BUS = new PayloadChannel("hud", "2");
    private static final Map<ServerPlayer,Snapshot> sent=new WeakHashMap<>();
    private HudSync(){}
    @EventBusSubscriber(modid="omniparticles")
    public static final class Setup {
        @SubscribeEvent public static void init(FMLCommonSetupEvent event){event.enqueueWork(()->{
            OmniIntents.register("set_body_size",(p,arg,edge)->{if(edge!=OmniIntents.Phase.TAP||!p.isAlive()||p.isSpectator())return;
                var preset=com.whitecloud233.modid.omniparticles.forms.BodySizePreset.byId(arg);if(preset==null)return;
                float size=preset.scale();
                if (!com.whitecloud233.modid.omniparticles.growth.Growth.resize(p,size)) return;
                var current=MorphSessions.current(p);if(BaseForm.byId(current.form())!=null&&MorphSessions.transition(p,current.form(),size,current.style()))return;
                p.displayClientMessage(Component.translatable("wheel.omniparticles.size_blocked"),true);});
        });}
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.tickCount%4!=0)return;
        boolean nativeBody=MorphSessions.current(p).nativeBody();
        String main=CombatHooks.main(p);
        String focus=nativeBody?"":SpecialSkills.hudFocus(p,main);
        var s=new State(MorphResources.available(p),MorphResources.mass(p),ElementSurplus.balance(p),ElementSurplus.stage(p),CrossFormChain.rank(p),
            CrossFormChain.remaining(p),focus,main,p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).getBoolean("omniparticles.surplus_compress"),
            SpecialSkills.lastOrgan(p),SpecialSkills.hudButtons(p,focus));
        var m=new Snapshot(p.level().dimension().location(),p.getId(),s);
        if(!m.equals(sent.put(p,m))) PacketDistributor.sendToPlayer(p, BUS.wrap(m));
    }
    @SubscribeEvent public static void out(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)sent.remove(p);}
    static void write(Snapshot m,FriendlyByteBuf b){var s=m.view;b.writeResourceLocation(m.dimension);b.writeVarInt(m.actor);b.writeVarInt(s.grains);b.writeVarInt(s.mass);b.writeVarInt(s.surplus);b.writeVarInt(s.stage);b.writeVarInt(s.rank);b.writeVarInt(s.chainLeft);b.writeUtf(s.focus,32);b.writeUtf(s.main,32);b.writeBoolean(s.compressed);b.writeUtf(s.lastOrgan,16);
        var a=s.buttons;b.writeUtf(a.phase,24);b.writeVarInt(a.primaryTicks);b.writeVarInt(a.secondaryTicks);b.writeVarInt(a.primaryTotal);b.writeVarInt(a.secondaryTotal);}
    static Snapshot read(FriendlyByteBuf b){return new Snapshot(b.readResourceLocation(),b.readVarInt(),new State(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readUtf(32),b.readUtf(32),b.readBoolean(),b.readUtf(16),new Buttons(b.readUtf(24),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt())));}
}
