package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The detached original mode 1 / 7-2 proxy follows a body point until the source duration is over. */
@Mod.EventBusSubscriber(modid=Omniparticles.MODID)
public final class GrainHomeVisual {
    private static final int FIRST_SLOT=4120, BANK=8;
    private static final float UPDATE_TTL=.25f;
    private static final float[] EMPTY={0,0,0,0};
    private enum Route { STITCH, RECALL, SHATTER }
    private record Flight(int slot,ResourceKey<Level> dimension,Vec3 origin,Vec3 targetModel,float range,
                          int count,float palette,Route route,long since,long until) {}
    private static final Map<ServerPlayer,ArrayList<Flight>> RUNNING=new WeakHashMap<>();

    private GrainHomeVisual() {}

    static void returnTo(ServerPlayer owner,Vec3 origin,Vec3 targetModel,BitSet claim,boolean stitch) {
        start(owner,origin,targetModel,claim,stitch?Route.STITCH:Route.RECALL);
    }

    static void shatter(ServerPlayer owner,Vec3 origin,BitSet claim) {
        start(owner,origin,DetachedGrains.CHEST,claim,Route.SHATTER);
    }

    private static void start(ServerPlayer owner,Vec3 origin,Vec3 targetModel,BitSet claim,Route route) {
        if(!owner.isAlive()||owner.hasDisconnected()||owner.isChangingDimension()||origin.distanceToSqr(owner.position())>104*104)return;
        var rows=RUNNING.computeIfAbsent(owner,p->new ArrayList<>(BANK));
        if(rows.size()>=BANK) BedrockFxWire.stop(owner,rows.remove(0).slot);
        int index=0;
        for(int i=0;i<BANK;i++) {
            int candidate=FIRST_SLOT+i;
            if(rows.stream().noneMatch(row->row.slot==candidate)) {index=i;break;}
        }
        var now=owner.serverLevel().getGameTime();
        var duration=switch(route){case STITCH->13;case RECALL->8;case SHATTER->20;};
        var flight=new Flight(FIRST_SLOT+index,owner.level().dimension(),origin,targetModel,
            DetachedGrains.span(claim),DetachedGrains.moundCount(claim),DetachedGrains.palette(owner),route,now,now+duration);
        if(publish(owner,flight))rows.add(flight);
    }

    private static boolean publish(ServerPlayer p,Flight value) {
        Vec3 target=DetachedGrains.bodyPoint(p,value.targetModel);
        float[] colors={value.range,0,0,value.palette};
        if(value.route==Route.SHATTER)
            return BedrockFxWire.track(p,value.slot,7,2,value.origin,EMPTY,
                DetachedGrains.offset(target,value.origin,0),colors,UPDATE_TTL,false);
        return BedrockFxWire.track(p,value.slot,1,value.count,value.origin,
            DetachedGrains.offset(target,value.origin,.4f),
            new float[]{18,4,value.route==Route.STITCH?1:0,0},colors,UPDATE_TTL,false);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer owner))return;
        var rows=RUNNING.get(owner);
        if(rows==null)return;
        long now=owner.serverLevel().getGameTime();
        rows.removeIf(value->{
            if(value.dimension.equals(owner.level().dimension()) && now<value.until && owner.isAlive()
                    && (now<=value.since || (now-value.since)%2!=0 || publish(owner,value)))return false;
            if(value.dimension.equals(owner.level().dimension()))BedrockFxWire.stop(owner,value.slot);
            return true;
        });
        if(rows.isEmpty())RUNNING.remove(owner);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if(event.getEntity() instanceof ServerPlayer p) clear(p);
    }

    @SubscribeEvent public static void death(LivingDeathEvent event) {
        if(event.getEntity() instanceof ServerPlayer p) clear(p);
    }

    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if(event.getEntity() instanceof ServerPlayer p)clear(p);
    }

    private static void clear(ServerPlayer owner) {
        var rows=RUNNING.remove(owner);
        if(rows!=null)for(var value:rows)
            if(value.dimension.equals(owner.level().dimension()))BedrockFxWire.stop(owner,value.slot);
    }
}
