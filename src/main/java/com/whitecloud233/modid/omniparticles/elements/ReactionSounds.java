package com.whitecloud233.modid.omniparticles.elements;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Bedrock event layers mapped to the same Java vanilla sound families at source gain/pitch. */
final class ReactionSounds {
    record Voice(float volume,float pitch,String... layers) {}
    private ReactionSounds() {}
    static Voice voice(Reaction reaction) {
        return switch (reaction) {
            case FLASH_BOIL -> new Voice(.55f,1.15f,"block.fire.extinguish","block.campfire.crackle","entity.generic.explode");
            case OVERLOAD_ARC -> new Voice(.65f,1.35f,"entity.lightning_bolt.thunder","entity.firework_rocket.large_blast");
            case PISTON_BURST -> new Voice(.6f,1.05f,"block.piston.extend","entity.slime.squish","block.fire.extinguish");
            case PYRO_SPORE -> new Voice(.5f,1.25f,"entity.firework_rocket.twinkle","entity.blaze.shoot");
            case THERMAL_SHATTER -> new Voice(.7f,1.1f,"block.amethyst_cluster.break","block.glass.break");
            case ELECTRO_CONDUCT -> new Voice(.45f,1.5f,"entity.guardian.attack","entity.generic.splash");
            case HYDRO_HAMMER -> new Voice(.65f,.95f,"item.trident.riptide_2","entity.ravager.stunned");
            case VERDANT_BLOOM -> new Voice(.45f,1.3f,"entity.experience_orb.pickup","block.beehive.exit");
            case QUICKSAND_FREEZE -> new Voice(.55f,.85f,"block.mud.break","block.amethyst_block.chime");
            case RAILGUN_BOOST -> new Voice(.6f,1.45f,"entity.firework_rocket.launch","block.respawn_anchor.charge");
            case CATALYZE_SURGE -> new Voice(.5f,1.4f,"block.beacon.power_select","entity.player.levelup");
            case PIEZOELECTRIC -> new Voice(.5f,1.25f,"block.amethyst_block.chime","entity.guardian.attack");
            case SPORE_SCATTER -> new Voice(.45f,1.35f,"entity.slime.jump","block.beehive.work");
            case CRYSTAL_SHATTER -> new Voice(.7f,1.2f,"block.amethyst_block.break","block.anvil.land");
            case GILDED_COCOON -> new Voice(.5f,1.15f,"block.beehive.drip","block.beacon.activate");
        };
    }
    static void play(ReactionEffect cast) {
        var voice=voice(cast.reaction());
        float pitch=voice.pitch*(1f+.015f*((cast.level().getGameTime()+cast.owner().getId())%5-2));
        int sent=0;
        for(String layer:voice.layers) {
            var event=BuiltInRegistries.SOUND_EVENT.getOptional(ResourceLocation.fromNamespaceAndPath("minecraft",layer));
            if(event.isEmpty()) continue;
            cast.level().playSound(null,cast.at().x,cast.at().y,cast.at().z,event.get(),SoundSource.PLAYERS,voice.volume,pitch);
            sent++;
        }
        if(sent==0) cast.level().playSound(null,cast.at().x,cast.at().y,cast.at().z,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,voice.volume,pitch);
        if(Boolean.getBoolean("omniparticles.nativeQa"))
            org.slf4j.LoggerFactory.getLogger("OmniNativeQA").info("OMNI_P5_SOUND id={} layers={}/{}",cast.reaction(),sent,voice.layers.length);
    }
    static void ternary(ReactionEffect cast) {
        for (var sound : new net.minecraft.sounds.SoundEvent[]{SoundEvents.AMETHYST_BLOCK_CHIME,SoundEvents.FIREWORK_ROCKET_LARGE_BLAST,SoundEvents.BEACON_POWER_SELECT})
            cast.level().playSound(null,cast.at().x,cast.at().y,cast.at().z,sound,SoundSource.PLAYERS,.8f,1.15f);
    }
}
