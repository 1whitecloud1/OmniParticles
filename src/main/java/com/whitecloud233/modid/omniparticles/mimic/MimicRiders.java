package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.settings.AutoPreferences;
import com.whitecloud233.modid.omniparticles.settings.PlayerRelations;
import com.whitecloud233.modid.omniparticles.coop.RescueTether;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Cooperative transport uses the native passenger relationship, not teleporting online strangers. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class MimicRiders {
    private static final Set<String> TRAITS = Set.of("pig_ride","camel_ride","equine","llama_ride","strider_ride",
        "ravager_ride","boat_transport","rail_ride","happy_ride","nautilus_ride");
    private static final Map<ServerPlayer,Boolean> OPEN = new WeakHashMap<>();
    private static final Map<ServerPlayer,Entity> BOARDING = new WeakHashMap<>();
    private static final Map<ServerPlayer,String> CONVOY = new WeakHashMap<>();
    private MimicRiders() {}
    public static boolean lockedPassenger(ServerPlayer p){return MimicForms.locked(p);}

    static boolean toggle(ServerPlayer owner) {
        boolean enabled = !acceptsRiders(owner);
        OPEN.put(owner, enabled);
        if (!enabled) {
            owner.ejectPassengers();
            MimicSampling.notify(owner,"mimic.omniparticles.ride.off");
        } else {
            MimicSampling.notify(owner,"mimic.omniparticles.ride.on");
        }
        return true;
    }

    static boolean visit(ServerPlayer owner,ServerPlayer visitor,MimicDefinitions.Species definition) {
        if (visitor==owner||visitor.level()!=owner.level()||!visitor.isAlive()||!owner.isAlive()||owner.isSpectator()
                ||visitor.isPassenger()||visitor.isVehicle()||owner.isPassenger()||owner.isVehicle()||visitor.isSpectator()
                || visitor.distanceToSqr(owner)>20.25 || !visitor.hasLineOfSight(owner)
                || (definition.traits().stream().noneMatch(TRAITS::contains)
                &&!("dolphin".equals(definition.id())&&owner.isInWater()))) return false;
        if (!PlayerRelations.friendly(owner,visitor)||!acceptsRiders(owner)) return false;
        return visitor.startRiding(owner,true);
    }

    /** The trident is the Java counterpart of the source's spear interaction. */
    public static boolean action(ServerPlayer guest,String arg,OmniIntents.Phase phase) {
        if(!arg.isEmpty()||(phase!=OmniIntents.Phase.PRESS&&phase!=OmniIntents.Phase.TAP)
                ||!guest.getMainHandItem().is(Items.TRIDENT)||guest.isPassenger()||guest.isVehicle())return false;
        ServerPlayer owner=RescueTether.aimedPlayer(guest,4.5);
        if(owner==null||!owner.isAlive()||owner.isSpectator()||!PlayerRelations.friendly(owner,guest)
                ||!AutoPreferences.enabled(owner,"work")||!AutoPreferences.enabled(owner,"board")
                ||owner.isPassenger()||owner.isVehicle()||!guest.hasLineOfSight(owner))return false;
        var state=MorphSessions.current(owner);
        if("entity".equals(state.form())){
            var definition=MimicDefinitions.species(MimicAppearance.species(MimicMemory.active(owner)));
            return definition!=null&&visit(owner,guest,definition);
        }
        if(!"human".equals(state.form())||state.scale()!=1f||!AutoEcology.shoreReady(owner)
                ||Forms.transiting(owner)||!acceptsRiders(owner)||owner.distanceToSqr(guest)>20.25||!owner.hasLineOfSight(guest))return false;
        // The exact Bedrock Nautilus entity does not exist in Java 1.20.1.
        String biome=owner.level().getBiome(owner.blockPosition()).unwrapKey()
                .map(k->k.location().getPath()).orElse("");
        String[] choices=owner.isInWater()?new String[]{"dolphin"}:
                (biome.contains("desert")||biome.contains("badlands"))?
                new String[]{"camel","horse"}:new String[]{"horse","camel"};
        for(String key:choices){
            var look=AutoEcology.look(owner,key,false);
            if(look==null||!MimicAppearance.usable(look))continue;
            var definition=MimicDefinitions.species(key);
            if(definition==null||!definition.present())continue;
            boolean committed = Growth.mimic(owner,
                    MimicGrowth.target(look), MimicGrowth.kind(look), true, () -> {
                        if (!MimicForms.enter(owner, look)) return false;
                        // A denied native mount that rolls back to human must not spend the owner's mass.
                        if (!visit(owner, guest, definition) && Forms.select(owner, "human")) return false;
                        CONVOY.put(owner, key);
                        return true;
                    });
            if (committed) return guest.getVehicle() == owner;
        }
        return false;
    }

    @SubscribeEvent public static void retireEmptyConvoy(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer owner))return;
        String key=CONVOY.get(owner);
        if(key==null)return;
        if(!key.equals(MimicAppearance.species(MimicMemory.active(owner)))){CONVOY.remove(owner);return;}
        if(owner.isVehicle()&&acceptsRiders(owner))return;
        if(owner.isVehicle())owner.ejectPassengers();
        if(Forms.select(owner,"human"))CONVOY.remove(owner);
    }

    private static boolean acceptsRiders(ServerPlayer owner) {
        return com.whitecloud233.modid.omniparticles.settings.BoardingPolicy.allows(OPEN.get(owner),false,
                AutoPreferences.enabled(owner,"work"),AutoPreferences.enabled(owner,"board"));
    }

    static boolean shoulder(ServerPlayer parrot) {
        Entity current=BOARDING.get(parrot);
        if (current!=null) {
            clear(parrot); return true;
        }
        var host=parrot.serverLevel().getEntitiesOfClass(ServerPlayer.class,parrot.getBoundingBox().inflate(3.5D),
            other -> other!=parrot && other.isAlive()&&!other.isSpectator()
                    && PlayerRelations.friendly(parrot,other)&&acceptsRiders(other)).stream()
            .min(java.util.Comparator.comparingDouble(parrot::distanceToSqr)).orElse(null);
        if (host!=null
                && !host.isPassenger() && !host.isVehicle() && parrot.hasLineOfSight(host)
                && parrot.startRiding(host,true)) {
            BOARDING.put(parrot,host);
            return true;
        }
        return false;
    }

    static void clear(ServerPlayer owner) {
        CONVOY.remove(owner);
        if (OPEN.remove(owner)!=null || owner.getPassengers().stream().anyMatch(p -> p instanceof ServerPlayer))
            owner.ejectPassengers();
        Entity host=BOARDING.remove(owner);
        if (host!=null && owner.getVehicle()==host) owner.stopRiding();
    }
}
