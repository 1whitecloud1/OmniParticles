package com.whitecloud233.modid.omniparticles.coop;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.mimic.MimicRiders;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.settings.AutoPreferences;
import com.whitecloud233.modid.omniparticles.settings.PlayerRelations;
import java.util.HashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Server-owned offer and consensual rescue. No positions or player IDs are supplied by packets. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class RescueTether {
    private static final HashMap<UUID,Link> LINKS=new HashMap<>();
    private record Link(UUID owner,long expiry,boolean accepted) {}
    private RescueTether(){}

    @Mod.EventBusSubscriber(modid="omniparticles",bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class RescueRegistration {
        @SubscribeEvent public static void registerRescueIntent(FMLCommonSetupEvent e) {
            e.enqueueWork(()->OmniIntents.register("coop_tow",(p,arg,phase)->{
                action(p,arg,phase);
            }));
        }
    }

    private static boolean permitted(ServerPlayer owner) {
        return owner.isShiftKeyDown()&&!MorphSessions.current(owner).nativeBody()
                &&AutoPreferences.enabled(owner,"work")&&AutoPreferences.enabled(owner,"tow");
    }

    private static boolean canTow(ServerPlayer owner,ServerPlayer guest,boolean joining) {
        return owner!=null&&owner!=guest&&owner.isAlive()&&guest.isAlive()
                &&!owner.isRemoved()&&!guest.isRemoved()&&!owner.isSpectator()&&!guest.isSpectator()
                &&!owner.isPassenger()&&!owner.isVehicle()&&!guest.isPassenger()&&!guest.isVehicle()
                &&!Forms.transiting(guest)&&!Forms.externalMotion(guest)&&!MimicRiders.lockedPassenger(guest)
                &&owner.level()==guest.level()&&PlayerRelations.friendly(owner,guest)
                &&permitted(owner)&&owner.distanceToSqr(guest)<=144&&owner.hasLineOfSight(guest)
                && (!joining||owner.getY()-guest.getY()>.8);
    }

    public static boolean primary(ServerPlayer p,String arg,OmniIntents.Phase phase) {
        if(!arg.isEmpty()||(phase!=OmniIntents.Phase.TAP&&phase!=OmniIntents.Phase.PRESS))return false;
        if(LINKS.containsKey(p.getUUID()))return action(p,arg,phase);
        var form=MorphSessions.current(p);
        if("entity".equals(form.form())||Forms.transiting(p)||Forms.externalMotion(p)
                ||!"human".equals(form.form())&&Forms.baseIds().contains(form.form()))return false;
        return MimicRiders.action(p,arg,phase)||action(p,arg,phase);
    }

    public static boolean action(ServerPlayer p,String arg,OmniIntents.Phase phase) {
        if(!arg.isEmpty()||(phase!=OmniIntents.Phase.TAP&&phase!=OmniIntents.Phase.PRESS))return false;
        long now=p.getServer().getTickCount();
        var offered=LINKS.get(p.getUUID());
        if(offered!=null) {
            LINKS.remove(p.getUUID());
            if(!offered.accepted()&&now<offered.expiry()
                    &&canTow(p.getServer().getPlayerList().getPlayer(offered.owner()),p,true)){
                LINKS.put(p.getUUID(),new Link(offered.owner(),now+100,true));
                tell(p,"coop.omniparticles.rescue.accepted",Component.keybind("key.omniparticles.coop_tow"));
            } else tell(p,"coop.omniparticles.rescue.cancelled");
            return true;
        }
        if(!permitted(p))return false;
        ServerPlayer target=aimedPlayer(p,12);
        if(target==null||!canTow(p,target,true)||LINKS.containsKey(target.getUUID())
                ||LINKS.values().stream().anyMatch(l->l.owner().equals(p.getUUID())))return false;
        LINKS.put(target.getUUID(),new Link(p.getUUID(),now+80,false));
        tell(target,"coop.omniparticles.rescue.offered",p.getScoreboardName(),
                Component.keybind("key.omniparticles.primary"),Component.keybind("key.omniparticles.coop_tow"));
        return true;
    }

    public static ServerPlayer aimedPlayer(ServerPlayer p,double reach) {
        Vec3 eye=p.getEyePosition(), end=eye.add(p.getLookAngle().scale(reach));
        var block=p.level().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        double nearest=block.getType()==HitResult.Type.MISS?reach*reach:eye.distanceToSqr(block.getLocation());
        ServerPlayer target=null;
        for(var other:p.serverLevel().players()){
            if(other==p||!other.isAlive()||other.isSpectator())continue;
            var hit=other.getBoundingBox().inflate(.12).clip(eye,end);
            if(hit.isPresent()&&eye.distanceToSqr(hit.get())<nearest){nearest=eye.distanceToSqr(hit.get());target=other;}
        }
        return target;
    }

    @SubscribeEvent public static void tickRescue(TickEvent.PlayerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer guest))return;
        var link=LINKS.get(guest.getUUID());
        if(link==null)return;
        var owner=guest.getServer().getPlayerList().getPlayer(link.owner());
        if(guest.getServer().getTickCount()>=link.expiry()||!canTow(owner,guest,!link.accepted())
                ||link.accepted()&&!RescueLanding.advance(guest,owner)) {
            LINKS.remove(guest.getUUID());
            tell(guest,"coop.omniparticles.rescue.ended");
        }
    }

    private static void forget(UUID id){LINKS.entrySet().removeIf(e->e.getKey().equals(id)||e.getValue().owner().equals(id));}
    @SubscribeEvent public static void rescueLogout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)forget(p.getUUID());}
    @SubscribeEvent public static void rescueDimension(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)forget(p.getUUID());}
    @SubscribeEvent public static void rescueRespawn(PlayerEvent.PlayerRespawnEvent e){if(e.getEntity() instanceof ServerPlayer p)forget(p.getUUID());}
    @SubscribeEvent public static void stopRescue(ServerStoppedEvent e){LINKS.clear();}
    private static void tell(ServerPlayer player,String key,Object... args) {
        player.displayClientMessage(Component.translatable(key,args),true);
    }
}
