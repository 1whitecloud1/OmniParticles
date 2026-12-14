package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.combat.MobParticleSpecies;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.DyeColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Native JVM species/variant contract. Transient instances never enter the level;
 * actual attack packets and GPU visibility belong to MobAssimilationSteps. */
public final class MobSpeciesChecks {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static final int BABY=1<<20;
    public record Result(int total,int failed,String details) {
        public boolean passed(){return total>0 && failed==0;}
    }
    private int total;
    private final ArrayList<String> failed=new ArrayList<>();
    private MobSpeciesChecks(){}

    public static Result run(ServerPlayer player) {
        var q=new MobSpeciesChecks();
        var l=player.serverLevel();

        var zombie=EntityType.ZOMBIE.create(l);
        q.color("adult_zombie",zombie,51,1f,0x678350);
        zombie.setBaby(true); q.body("baby_zombie",zombie,BABY+51,.5f);
        q.color("cow",EntityType.COW.create(l),1,1f,0x685044);
        q.color("java_piglin_alias",EntityType.ZOMBIFIED_PIGLIN.create(l),68,1f,0xac7a72);
        var sheep=EntityType.SHEEP.create(l);
        sheep.setColor(DyeColor.RED);
        q.color("red_sheep",sheep,3+14*256,1f,0xf3323d);
        sheep.setBaby(true); q.body("baby_red_sheep",sheep,BABY+3+14*256,.5f);
        q.check("unnamed_sheep_not_rainbow",!MobParticleSpecies.rainbow(sheep),"");
        sheep.setCustomName(Component.literal("jeb_"));
        q.check("jeb_sheep_rainbow",MobParticleSpecies.rainbow(sheep),"");
        zombie.setCustomName(Component.literal("jeb_"));
        q.check("jeb_zombie_not_rainbow",!MobParticleSpecies.rainbow(zombie),"");

        var rabbit=EntityType.RABBIT.create(l);
        rabbit.setVariant(Rabbit.Variant.GOLD);
        q.body("gold_rabbit",rabbit,5+4*256,1);
        rabbit.setCustomName(Component.literal("Toast")); rabbit.setBaby(true);
        q.body("baby_Toast_override",rabbit,BABY+5+6*256,2f/3f);
        var turtle=EntityType.TURTLE.create(l);
        turtle.setBaby(true); q.body("tiny_baby_turtle",turtle,BABY+27,.16f);
        var axolotl=EntityType.AXOLOTL.create(l);
        axolotl.setVariant(Axolotl.Variant.WILD); q.body("wild_axolotl",axolotl,28+3*256,1);
        axolotl.setVariant(Axolotl.Variant.CYAN); q.body("cyan_axolotl",axolotl,28+256,1);
        var parrot=EntityType.PARROT.create(l);
        parrot.setVariant(Parrot.Variant.GRAY); q.body("gray_parrot",parrot,18+4*256,1);
        var panda=EntityType.PANDA.create(l);
        panda.setMainGene(Panda.Gene.BROWN); panda.setHiddenGene(Panda.Gene.BROWN);
        q.body("brown_panda",panda,42+4*256,1);
        var llama=EntityType.LLAMA.create(l);
        var llamaData=new CompoundTag(); llama.addAdditionalSaveData(llamaData);
        llamaData.putInt("Strength",4); llama.readAdditionalSaveData(llamaData); llama.setVariant(Llama.Variant.GRAY);
        q.body("gray_llama_strength_4",llama,43+18*256,1);
        var villager=EntityType.VILLAGER.create(l);
        villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.LIBRARIAN));
        q.body("librarian",villager,35+5*256,1);
        var shulker=EntityType.SHULKER.create(l);
        shulker.setVariant(Optional.empty()); q.body("undyed_shulker",shulker,75+16*256,1);
        shulker.setVariant(Optional.of(DyeColor.WHITE)); q.body("white_shulker",shulker,75+15*256,1);
        shulker.setVariant(Optional.of(DyeColor.BLACK)); q.body("black_shulker",shulker,75,1);

        var fish=EntityType.TROPICAL_FISH.create(l);
        TropicalFish.Pattern[] patterns={TropicalFish.Pattern.KOB,TropicalFish.Pattern.DASHER,TropicalFish.Pattern.FLOPPER,TropicalFish.Pattern.CLAYFISH};
        int[] look={0,3,6,11};
        for(int i=0;i<patterns.length;i++) {
            var data=new CompoundTag();
            data.putInt("Variant",new TropicalFish.Variant(patterns[i],DyeColor.CYAN,DyeColor.YELLOW).getPackedId());
            fish.readAdditionalSaveData(data);
            q.body("tropical_fish_"+patterns[i],fish,24+256*(256*look[i]+16*4+9),1);
        }
        var slime=EntityType.SLIME.create(l);
        slime.setSize(1,false); q.body("small_slime",slime,61+256,1);
        slime.setSize(2,false); q.body("medium_slime",slime,61,1);
        slime.setSize(4,false); q.body("large_slime",slime,61+512,1);
        q.check("player_excluded",MobParticleSpecies.sample(player)==null,"");
        q.check("armor_stand_excluded",MobParticleSpecies.sample(EntityType.ARMOR_STAND.create(l))==null,"");
        LOG.info("OMNI_MOB_SPECIES_SUMMARY checks={} failures={} names={}",q.total,q.failed.size(),q.failed);
        return new Result(q.total,q.failed.size(),String.join(";",q.failed));
    }

    private void body(String name,LivingEntity actor,int tile,float scale) {
        color(name,actor,tile,scale,-1);
    }

    private void color(String name,LivingEntity actor,int tile,float scale,int tint) {
        var actual=MobParticleSpecies.sample(actor);
        boolean ok=actual!=null && actual.tile()==tile && Math.abs(actual.scale()-scale)<.0001f && (tint<0||actual.tint()==tint);
        check(name,ok,"expected="+tile+"/"+scale+" actual="+actual);
    }

    private void check(String name,boolean pass,String detail) {
        total++; if(!pass) failed.add(name+" "+detail);
        LOG.info("OMNI_MOB_SPECIES_CHECK {} pass={} {}",name,pass,detail);
    }
}
