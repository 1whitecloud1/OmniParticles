package com.whitecloud233.modid.omniparticles.coop;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.settings.AutoPreferences;
import com.whitecloud233.modid.omniparticles.settings.PlayerRelations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.entity.animal.horse.Mule;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The short-range source cooperation pulse; only active with explicit work mode. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class CooperativeWater {
    private CooperativeWater(){}
    @SubscribeEvent public static void cooperateWater(TickEvent.PlayerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p)||p.tickCount%4!=0
                ||!p.isAlive()||p.isSpectator()||MorphSessions.current(p).nativeBody()
                ||!AutoPreferences.enabled(p,"work"))return;
        var world=p.serverLevel();
        for(var guest:world.getEntitiesOfClass(ServerPlayer.class,p.getBoundingBox().inflate(.35),g->
                g!=p&&g.isAlive()&&!g.isSpectator()&&g.isOnFire()&&PlayerRelations.friendly(p,g)&&p.hasLineOfSight(g))){
            guest.clearFire();
            world.sendParticles(ParticleTypes.SPLASH,guest.getX(),guest.getY()+.2,guest.getZ(),6,.2,.12,.2,.04);
        }
        var animal=p.getVehicle();
        if(!(animal instanceof Horse||animal instanceof Donkey||animal instanceof Mule)||!animal.isInWater())return;
        var bottom=BlockPos.containing(animal.position().add(0,-.9,0));
        if(!world.hasChunkAt(bottom)||!world.getFluidState(bottom).is(FluidTags.WATER))return;
        var v=animal.getDeltaMovement();
        if(v.y<.08){
            animal.setDeltaMovement(v.x,.09,v.z);
            animal.hurtMarked=true;
            if(p.tickCount%12==0)world.sendParticles(ParticleTypes.BUBBLE,animal.getX(),animal.getY()+.1,animal.getZ(),4,.2,.14,.2,.03);
        }
    }
}
