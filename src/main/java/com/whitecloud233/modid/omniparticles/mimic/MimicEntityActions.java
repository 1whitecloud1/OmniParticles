package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Exact H/J bindings from the source manifest; server-side charge, mass, cooldown and fallback. */
final class MimicEntityActions {
    private enum Slot { PRIMARY, SECONDARY }
    private record Hold(String action,String species,ServerLevel level,long time) {}
    record Price(int mass,int ticks) {}
    private static final Map<ServerPlayer,Map<Slot,Hold>> HELD = new WeakHashMap<>();

    private MimicEntityActions() {}

    static void primary(ServerPlayer p,String arg,OmniIntents.Phase phase) { input(p,Slot.PRIMARY,phase); }
    static void secondary(ServerPlayer p,String arg,OmniIntents.Phase phase) { input(p,Slot.SECONDARY,phase); }

    static void posture(ServerPlayer p,String arg,OmniIntents.Phase phase) {
        if (phase!=OmniIntents.Phase.PRESS&&phase!=OmniIntents.Phase.TAP)return;
        var species=MimicHabitat.active(p);
        if(species==null || MimicLaterTraits.pinned(p) || NativeAnchor.posture(p,species.id()))return;
        if(species.has("stand_lock")||species.has("cat_nap")||species.has("surface")||species.has("ceiling"))
            MimicMobility.stance(p,MimicMemory.active(p),
                "rest".equals(MimicAppearance.posture(MimicMemory.active(p)))?"":"rest");
    }

    private static void input(ServerPlayer p,Slot slot,OmniIntents.Phase phase) {
        if (NativeCharge.input(p,slot==Slot.PRIMARY,phase)) return;
        var all=HELD.computeIfAbsent(p,k->new EnumMap<>(Slot.class));
        if (phase==OmniIntents.Phase.CANCEL) {if(all.remove(slot)!=null)NativePoses.endCharge(p);return;}
        var species=MimicHabitat.active(p);
        if (species==null || p.containerMenu!=p.inventoryMenu || p.isPassenger() || !p.isAlive()) {all.remove(slot);return;}
        CompoundTag shape=MimicMemory.active(p);
        String action=slot==Slot.PRIMARY?species.primary():species.secondary();
        if(action.isEmpty())return;
        long now=p.serverLevel().getGameTime();
        int charge=chargeTicks(action);
        if(phase==OmniIntents.Phase.PRESS&&charge>0) {
            all.put(slot,new Hold(action,species.id(),p.serverLevel(),now));
            NativePoses.gesture(p,"charge",action.equals("mount_jump")?160:charge);
        } else if(phase==OmniIntents.Phase.RELEASE) {
            var held=all.remove(slot);
            if(held!=null)NativePoses.endCharge(p);
            if(held!=null&&held.level==p.serverLevel()&&held.species.equals(species.id())&&held.action.equals(action)) {
                long elapsed=now-held.time;
                if(elapsed>=charge&&elapsed<=160||action.equals("mount_jump")&&elapsed>=0&&elapsed<=160)
                    invoke(p,shape,action,Math.min(1F,elapsed/(float)charge));
                else MimicSampling.notify(p,"mimic.omniparticles.ability.cancel");
            }
        } else if(phase==OmniIntents.Phase.PRESS||phase==OmniIntents.Phase.TAP) {
            if(charge==0)invoke(p,shape,action,1);
            else MimicSampling.notify(p,"mimic.omniparticles.ability.charge");
        }
    }

    private static int chargeTicks(String action) {
        return switch(action){case "mount_jump"->20;case "sonic","laser"->40;default->0;};
    }

    static Price price(String action) {
        if(action.equals("break_door")||action.equals("ominous_drop"))return new Price(10,160);
        if(action.equals("rest"))return new Price(0,20);
        if(Set.of("lay_egg","scute","dig_seed").contains(action))return new Price(0,600);
        if(Set.of("sonic","wither_volley","dragon_shot","fatigue","strike").contains(action))return new Price(25,400);
        if(Set.of("fake_fuse","scatter","curl","inflate","split","feign","carry_block","vanish").contains(action)
                ||MimicMobility.MOVES.contains(action)||MimicFlights.supports(action))return new Price(4,80);
        if(MimicProjectiles.SHOTS.contains(action)||MimicEntityCombat.ATTACKS.contains(action)||action.equals("llama_decoy"))
            return new Price(10,160);
        return new Price(0,20);
    }

    private static void invoke(ServerPlayer p,CompoundTag shape,String action,float charge) {
        invoke(p,shape,action,charge,null);
    }

    static void invoke(ServerPlayer p,CompoundTag shape,String action,float charge,NativeAnchor.Lock burrow) {
        var rates=MimicMemory.traits(p);
        long now=p.serverLevel().getGameTime();
        String key="cooldown/"+action;
        if(rates.getLong(key)>now) {MimicSampling.notify(p,"mimic.omniparticles.ability.cooldown");return;}
        var price=price(action);
        int mass=com.whitecloud233.modid.omniparticles.settings.RoomRules.party(p)?0:price.mass;
        if(!MorphResources.spend(p,mass)) {MimicSampling.notify(p,"mimic.omniparticles.ability.mass");return;}
        boolean success=false;
        boolean implemented=true;
        try {
            if(action.equals("burrow"))success=burrow!=null&&NativeAnchor.attach(p,burrow);
            else if(action.equals("fuse")&&"tnt_minecart".equals(MimicAppearance.species(shape)))success=NativeCharge.minecart(p);
            else if(MimicMobility.MOVES.contains(action))success=MimicMobility.perform(p,shape,action,charge);
            else if(MimicEntityUtility.SUPPORT.contains(action))success=MimicEntityUtility.perform(p,shape,action);
            else if(MimicProjectiles.SHOTS.contains(action))success=MimicProjectiles.fire(p,shape,action);
            else if(MimicFlights.supports(action))success=MimicFlights.start(p,shape,action);
            else if(action.equals("fatigue")&&"elder_guardian_ghost".equals(MimicAppearance.species(shape)))success=MimicLaterTraits.fatigue(p);
            else if(MimicEntityCombat.ATTACKS.contains(action))success=MimicEntityCombat.perform(p,shape,action);
            else implemented=false;
        } finally {
            if(!success)MorphResources.refund(p,mass);
        }
        if(success){
            rates.putLong(key,now+price.ticks);
            NativePoses.performed(p,shape,action);
        }
        else if (implemented) MimicSampling.notify(p,action.equals("break_door")?NativeDoorBash.requirement(p):"mimic.omniparticles.ability.conditions");
        else MimicSampling.notify(p,"mimic.omniparticles.ability.unsupported",
            net.minecraft.network.chat.Component.translatable("mimic.omniparticles.action." + action));
    }

    static void tick(ServerPlayer p) {
        MimicOminousDrop.tick(p);
        if(!MimicAppearance.ENTITY.equals(MorphSessions.current(p).form()))return;
        NativeDoorBash.tick(p);
        NativeCharge.tick(p);
        NativeAnchor.tick(p);
        NativePoses.tick(p);
        MimicFlights.tick(p);
        MimicProjectiles.tick(p);
        MimicLlamaDecoys.tick(p);
        MimicHabitat.tick(p);
    }

    static boolean using(ServerPlayer p){
        var h=HELD.get(p);
        return h!=null&&!h.isEmpty()||NativeCharge.active(p)||NativeDoorBash.active(p)||NativeAnchor.locked(p);
    }

    static void clear(ServerPlayer p) {
        MimicLaterTraits.clear(p);
        NativeDoorBash.clear(p);
        NativeCharge.clear(p);
        NativeAnchor.clear(p);
        NativePoses.clear(p);
        HELD.remove(p);MimicFlights.clear(p);MimicProjectiles.clear(p);MimicRiders.clear(p);
        MimicLlamaDecoys.clear(p);
    }
}
