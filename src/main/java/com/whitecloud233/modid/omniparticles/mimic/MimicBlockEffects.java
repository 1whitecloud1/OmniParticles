package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.RecordItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Portable block reactions, independent of the source machine and the geometric guise. */
final class MimicBlockEffects {
    private static final Map<ServerPlayer,Run> RUN=new WeakHashMap<>();
    private record Run(String kind,long fuse,long saw,boolean closed,int beacon) {}
    private static final Set<String> PASSIVE_CONTACT=Set.of("magma","cactus","sweet_berry_bush","powder_snow","web","honey_block","slime",
        "stonecutter","pointed_dripstone","campfire","soul_campfire","hay_block","anvil");

    private MimicBlockEffects() {}

    static String current(ServerPlayer p) {
        if (!MimicAppearance.BLOCK.equals(MorphSessions.current(p).form())) return "";
        var look = MimicMemory.active(p);
        if (look.getBoolean(MimicGrowth.APPEARANCE_ONLY)) return "";
        var state = MimicAppearance.block(look, false);
        String kind = MimicBlockKinds.of(state);
        return !kind.isEmpty() && Growth.function(p, MimicGrowth.blockId(state)) ? kind : "";
    }

    static boolean act(ServerPlayer p,String kind,boolean alt) {
        if (alt && (kind.equals("lodestone") || kind.equals("respawn_anchor"))) {
            MimicNavigation.toggleShared(p,kind);
            return true;
        }
        if(MimicCircuits.act(p,kind,alt))return true;
        var now=p.serverLevel().getGameTime();
        var row=RUN.getOrDefault(p,new Run(kind,0,0,false,0));
        var memory=MimicMemory.traits(p);
        switch(kind) {
            case "tnt" -> {
                if(row.fuse>now) return true;
                if(!p.getMainHandItem().is(Items.FLINT_AND_STEEL)
                  && !net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(p.level(),p)) {
                    MimicSampling.notify(p,"mimic.omniparticles.block.ignite"); return true;
                }
                if(!p.getAbilities().instabuild && p.getMainHandItem().is(Items.FLINT_AND_STEEL))
                    p.getMainHandItem().hurtAndBreak(1,p,actor->actor.broadcastBreakEvent(InteractionHand.MAIN_HAND));
                p.playSound(SoundEvents.TNT_PRIMED,1,1);
                RUN.put(p,new Run(kind,now+80,0,false,0));
            }
            case "hay_block" -> {
                if(!alt && memory.getLong("HayAfter")<=now && p.getFoodData().needsFood()) {
                    p.getFoodData().eat(1,.15F);memory.putLong("HayAfter",now+200);
                } else if(alt) {
                    for(var animal:p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class,
                            p.getBoundingBox().inflate(3), a->a.getAge()==0&&!a.isInLove()&&p.hasLineOfSight(a)).stream().limit(2).toList())
                        animal.setInLove(p);
                }
            }
            case "scaffolding" -> {
                if(!alt) MimicMobility.launch(p,new Vec3(0,.65,0)); else p.setDeltaMovement(Vec3.ZERO);
            }
            case "sponge" -> {
                if(!alt&&memory.getInt("SpongeWet")>0) {
                    p.serverLevel().sendParticles(ParticleTypes.SPLASH,p.getX(),p.getY()+.4,p.getZ(),28,.55,.30,.55,.06);
                    memory.putInt("SpongeWet",0); p.playSound(SoundEvents.BUCKET_EMPTY,.9F,1);
                } else MimicSampling.notify(p,"mimic.omniparticles.block.sponge");
            }
            case "magma" -> { MimicMobility.launch(p,new Vec3(0,alt?-.36:.53,0)); }
            case "dropper","dispenser" -> {
                var storage=MimicStations.owned(p,kind,9);
                for(int i=0;i<9;i++){
                    if(storage.getItem(i).isEmpty())continue;
                    var item=storage.getItem(i).copyWithCount(1);
                    var direction=p.getLookAngle();
                    var drop=new ItemEntity(p.level(),p.getX()+direction.x*.7,p.getEyeY()+direction.y*.7,p.getZ()+direction.z*.7,item);
                    drop.setDeltaMovement(direction.scale(.42));
                    if(p.serverLevel().addFreshEntity(drop))storage.removeItem(i,1);
                    p.playSound(SoundEvents.DISPENSER_DISPENSE,.9F,1);
                    return true;
                }
                p.playSound(SoundEvents.DISPENSER_FAIL,.8F,1);
                MimicSampling.notify(p,"mimic.omniparticles.block.container");
            }
            case "stonecutter" -> {
                if(!alt)return false;
                RUN.put(p,new Run(kind,0,now+30,false,0));
                p.playSound(SoundEvents.UI_STONECUTTER_TAKE_RESULT,.8F,1);
            }
            case "shulker_box" -> {
                if(!alt)return false;
                RUN.put(p,new Run(kind,0,0,!row.closed,0));
                p.playSound(row.closed?SoundEvents.SHULKER_OPEN:SoundEvents.SHULKER_CLOSE,.8F,1);
            }
            case "pointed_dripstone" -> {
                if(!p.onGround())MimicMobility.launch(p,new Vec3(0,-1.5,0));
                else MimicSampling.notify(p,"mimic.omniparticles.block.spikes");
            }
            case "beacon" -> {
                int mode=(row.beacon+1)%3;
                RUN.put(p,new Run(kind,0,0,false,mode));
                MimicSampling.notify(p,switch (mode) {case 0 -> "mimic.omniparticles.block.beacon.speed";case 1 -> "mimic.omniparticles.block.beacon.haste";default -> "mimic.omniparticles.block.beacon.night_vision";});
            }
            case "conduit" -> { if(p.isInWater())MimicHabitat.grant(p,MobEffects.CONDUIT_POWER,240,0); }
            case "bell" -> {
                p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,1,1);
                for(var mob:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(24),
                    m->m.getType().is(net.minecraft.tags.EntityTypeTags.RAIDERS)).stream().limit(20).toList())
                    mob.addEffect(new MobEffectInstance(MobEffects.GLOWING,60),p);
            }
            case "jukebox" -> disc(p,p,memory);
            case "composter" -> compost(p,memory);
            case "cauldron" -> cauldron(p,memory);
            case "lodestone" -> {
                if(!p.getMainHandItem().is(Items.COMPASS)){MimicSampling.notify(p,"mimic.omniparticles.block.compass");break;}
                var tag=p.getMainHandItem().getOrCreateTag();
                tag.put("LodestonePos",net.minecraft.nbt.NbtUtils.writeBlockPos(p.blockPosition()));
                tag.putString("LodestoneDimension",p.level().dimension().location().toString());
                tag.putBoolean("LodestoneTracked",false);
                p.playSound(SoundEvents.LODESTONE_COMPASS_LOCK,.8F,1);
            }
            case "bed" -> {
                if(!p.level().dimensionType().bedWorks()){MimicSampling.notify(p,"mimic.omniparticles.block.bed");break;}
                if(!p.onGround()){MimicSampling.notify(p,"mimic.omniparticles.block.ground");break;}
                p.setRespawnPosition(p.level().dimension(),p.blockPosition(),p.getYRot(),true,true);
                if (alt) MimicSampling.notify(p,"mimic.omniparticles.block.respawn");
            }
            case "respawn_anchor" -> anchor(p,memory);
            case "mob_spawner" -> spawn(p,memory);
            default -> { return false; }
        }
        return true;
    }

    static void tick(ServerPlayer p) {
        String kind=current(p);
        if(kind.isEmpty())return;
        var level=p.serverLevel();
        long now=level.getGameTime();
        MimicCircuits.tick(p,kind);
        MimicProcessors.tick(p,kind);
        var row=RUN.get(p);
        if(row!=null&&row.fuse>0&&now>=row.fuse&&row.kind.equals(kind)) {
            RUN.remove(p);
            MimicEntityCombat.burst(p,"tnt",4,12,.85); // Intentionally leave ordinary terrain and other players' property alone.
        }
        if(p.fallDistance>.4F&&p.getDeltaMovement().y<-.08) {
            if(kind.equals("honey_block")||kind.equals("scaffolding")) {
                p.setDeltaMovement(p.getDeltaMovement().multiply(1,0,1).add(0,kind.equals("honey_block")?-.09:-.08,0));
                p.fallDistance=0;
            }
        }
        if(now%20!=0)return;
        if(kind.equals("sponge") && MimicMemory.traits(p).getInt("SpongeWet")==0) absorb(p);
        if(kind.equals("hopper")) collect(p);
        if(kind.equals("beacon")&&MimicForms.locked(p)&&beaconBase(p)) {
            var effect=row==null||row.beacon==0?MobEffects.MOVEMENT_SPEED:row.beacon==1?MobEffects.DIG_SPEED:MobEffects.NIGHT_VISION;
            for(var target:level.getEntitiesOfClass(ServerPlayer.class,p.getBoundingBox().inflate(16),
                    q->q==p||com.whitecloud233.modid.omniparticles.settings.PlayerRelations.friendly(p,q)))
                MimicHabitat.grant(target,effect,45,0);
        }
        if(kind.equals("conduit")&&p.isInWater()) MimicHabitat.grant(p,MobEffects.CONDUIT_POWER,45,0);
        if(PASSIVE_CONTACT.contains(kind)) {
            for(var actor:level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(.38,.15,.38),
                q->q instanceof Enemy&&MimicEntityCombat.allowed(p,q)).stream().limit(7).toList()) {
                switch(kind) {
                    case "magma","cactus","sweet_berry_bush","campfire","soul_campfire" ->
                        MimicEntityCombat.hit(p,actor,kind,kind.equals("soul_campfire")?2:1,0,p.damageSources().playerAttack(p));
                    case "stonecutter" -> { if(row!=null&&row.saw>now)MimicEntityCombat.hit(p,actor,kind,3,.15,p.damageSources().playerAttack(p)); }
                    case "powder_snow","web","honey_block" -> actor.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,40,kind.equals("web")?2:1),p);
                    case "slime" -> {actor.setDeltaMovement(actor.getDeltaMovement().add(0,.45,0));actor.hurtMarked=true;}
                }
            }
        }
    }

    static void hurt(LivingHurtEvent event) {
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        String kind=current(p);
        var cause=event.getSource();
        if (kind.equals("slime")&&cause.is(DamageTypeTags.IS_FALL)) {
            event.setCanceled(true);
            MimicMobility.launch(p,new Vec3(p.getDeltaMovement().x,Math.min(.96,.36+event.getAmount()*.06),p.getDeltaMovement().z));
        }
        else if (cause.is(DamageTypeTags.IS_FALL)) {
            float factor=switch(kind){case "hay_block","honey_block","pointed_dripstone","anvil"->.2F;case "scaffolding"->0;default->1;};
            event.setAmount(event.getAmount()*factor);
        }
        if (cause.is(DamageTypeTags.IS_FIRE)&&kind.equals("magma")
                ||cause.is(DamageTypeTags.IS_FREEZING)&&Set.of("campfire","soul_campfire","powder_snow").contains(kind)
                ||cause.is(DamageTypes.CACTUS)&&kind.equals("cactus"))event.setCanceled(true);
        if(kind.equals("lightning_rod")&&cause.is(DamageTypes.LIGHTNING_BOLT)){
            event.setCanceled(true);MimicCircuits.receive(p,15);
        }
        if(kind.equals("target")&&cause.is(DamageTypeTags.IS_PROJECTILE))MimicCircuits.receive(p,12);
        var row=RUN.get(p);
        if(kind.equals("shulker_box")&&row!=null&&row.closed)event.setAmount(event.getAmount()*.2F);
    }

    static void clear(ServerPlayer p){ RUN.remove(p);MimicCircuits.release(p);MimicNavigation.clearSharing(p); }

    private static void collect(ServerPlayer p) {
        var inv=MimicStations.owned(p,"hopper",5);
        for(var entity:p.serverLevel().getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(1.3),
            q->q.isAlive()&&!q.hasPickUpDelay()&&q.getOwner()==null&&p.hasLineOfSight(q))) {
            var rest=inv.addItem(entity.getItem().copy());
            if(rest.getCount()==entity.getItem().getCount())continue;
            if(rest.isEmpty())entity.discard();else entity.setItem(rest);
            return;
        }
    }

    private static boolean beaconBase(ServerPlayer p) {
        var y=p.blockPosition().below();
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++) {
            var pos=y.offset(x,0,z);
            if(!p.level().hasChunkAt(pos)||!p.level().getBlockState(pos).is(BlockTags.BEACON_BASE_BLOCKS))return false;
        }
        return true;
    }

    private static void absorb(ServerPlayer p) {
        var level=p.serverLevel();
        for(var direction:Direction.values()){
            var pos=p.blockPosition().relative(direction);
            if(!level.hasChunkAt(pos)||!level.getBlockState(pos).is(Blocks.WATER)
                ||!level.getFluidState(pos).isSource()||!MimicEntityUtility.mayChange(p,pos))continue;
            if(level.removeBlock(pos,false)){
                MimicMemory.traits(p).putInt("SpongeWet",1);
                p.playSound(SoundEvents.BUCKET_FILL,.8F,1);
                break;
            }
        }
    }

    private static void compost(ServerPlayer p,CompoundTag memo) {
        int fill=memo.getInt("Compost");
        if(fill>=7){if(MimicItems.give(p,new ItemStack(Items.BONE_MEAL)))memo.putInt("Compost",0);return;}
        var held=p.getMainHandItem();
        float chance=ComposterBlock.COMPOSTABLES.getFloat(held.getItem());
        if(chance<=0){MimicSampling.notify(p,"mimic.omniparticles.block.compost");return;}
        if(!p.isCreative())held.shrink(1);
        if(fill==0||p.getRandom().nextFloat()<chance)memo.putInt("Compost",fill+1);
        p.playSound(SoundEvents.COMPOSTER_FILL,.9F,1);
    }

    private static void cauldron(ServerPlayer p,CompoundTag memo) {
        int fill=memo.getInt("Cauldron");
        var hand=InteractionHand.MAIN_HAND;
        if(fill==0&&MimicItems.exchange(p,hand,Items.WATER_BUCKET,new ItemStack(Items.BUCKET)))memo.putInt("Cauldron",3);
        else if(fill==3&&MimicItems.exchange(p,hand,Items.BUCKET,new ItemStack(Items.WATER_BUCKET)))memo.putInt("Cauldron",0);
        else if(fill>0&&MimicItems.exchange(p,hand,Items.GLASS_BOTTLE,net.minecraft.world.item.alchemy.PotionUtils.setPotion(
                new ItemStack(Items.POTION),net.minecraft.world.item.alchemy.Potions.WATER)))memo.putInt("Cauldron",fill-1);
        else MimicSampling.notify(p,"mimic.omniparticles.block.water");
    }

    static boolean visit(ServerPlayer viewer,ServerPlayer station,String kind) {
        switch(kind) {
            case "jukebox" -> disc(viewer,station,MimicMemory.traits(station));
            case "cauldron" -> cauldron(viewer,MimicMemory.traits(station));
            case "composter" -> compost(viewer,MimicMemory.traits(station));
            default -> {return false;}
        }
        return true;
    }

    private static void disc(ServerPlayer p,ServerPlayer station,CompoundTag memo) {
        if(memo.contains("MusicDisc")) {
            var disc=ItemStack.of(memo.getCompound("MusicDisc"));
            if(!MimicItems.give(p,disc))return;
            memo.remove("MusicDisc");
            station.serverLevel().levelEvent(1011,station.blockPosition(),0);
            return;
        }
        var held=p.getMainHandItem();
        if(!(held.getItem() instanceof RecordItem)){MimicSampling.notify(p,"mimic.omniparticles.block.disc");return;}
        int record=net.minecraft.world.item.Item.getId(held.getItem());
        memo.put("MusicDisc",held.copyWithCount(1).save(new CompoundTag()));
        if(!p.isCreative())held.shrink(1);else memo.remove("MusicDisc");
        station.serverLevel().levelEvent(1010,station.blockPosition(),record);
    }

    private static void anchor(ServerPlayer p,CompoundTag memo) {
        if(!p.level().dimensionType().respawnAnchorWorks()){MimicSampling.notify(p,"mimic.omniparticles.block.anchor");return;}
        var held=p.getMainHandItem();
        int charge=memo.getInt("Anchor");
        if(charge<4&&held.is(Items.GLOWSTONE)){if(!p.isCreative())held.shrink(1);memo.putInt("Anchor",charge+1);return;}
        if(charge>0&&p.onGround()){
            p.setRespawnPosition(p.level().dimension(),p.blockPosition(),p.getYRot(),true,true);
            memo.putInt("Anchor",charge-1);
        }
    }

    private static void spawn(ServerPlayer p,CompoundTag memo) {
        var held=p.getMainHandItem();
        if(!(held.getItem() instanceof SpawnEggItem egg)){MimicSampling.notify(p,"mimic.omniparticles.block.egg");return;}
        var level=p.serverLevel();
        long now=level.getGameTime();
        if(memo.getLong("SpawnerAfter")>now||!p.getAbilities().mayBuild)return;
        var type=egg.getType(null);
        if(level.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL&&type.getCategory()==net.minecraft.world.entity.MobCategory.MONSTER)return;
        var point=p.blockPosition().relative(p.getDirection(),2);
        if(!level.hasChunkAt(point)||!level.mayInteract(p,point)||!level.isEmptyBlock(point))return;
        var born=type.spawn(level,(ItemStack)null,p,point,MobSpawnType.SPAWN_EGG,false,false);
        if(born!=null){if(!p.isCreative())held.shrink(1);memo.putLong("SpawnerAfter",now+100);}
    }
}
