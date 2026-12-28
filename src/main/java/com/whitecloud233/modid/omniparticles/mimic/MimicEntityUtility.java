package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Map;
import java.util.Set;

final class MimicEntityUtility {
    static final Set<String> SUPPORT = Set.of("rootcrops","bellow","graze","lay_egg","scute","dig_seed","sniff","echo","cargo",
        "collect_filter","carry_item","carry_block","profession","barter","stand_pose","brew","bait","alarm","dolphin_sense",
        "firework_color","mount_toggle","shoulder","break_door","panda_move","stronghold","llama_decoy");
    private static final Map<String, String> PROFESSIONS = Map.ofEntries(
        Map.entry("composter","farmer"),Map.entry("barrel","fisherman"),Map.entry("loom","shepherd"),
        Map.entry("fletching_table","fletcher"),Map.entry("lectern","librarian"),Map.entry("cartography_table","cartographer"),
        Map.entry("brewing_stand","cleric"),Map.entry("blast_furnace","armorer"),Map.entry("grindstone","weaponsmith"),
        Map.entry("smithing_table","toolsmith"),Map.entry("smoker","butcher"),Map.entry("cauldron","leatherworker"),
        Map.entry("stonecutter","mason"));
    private static final net.minecraft.world.item.Item[] BARTER =
        {Items.QUARTZ,Items.GRAVEL,Items.CRYING_OBSIDIAN,Items.BLACKSTONE,Items.FIRE_CHARGE,Items.SOUL_SAND,Items.ENDER_PEARL};

    private MimicEntityUtility() {}

    static boolean perform(ServerPlayer p, CompoundTag form, String action) {
        var level = p.serverLevel();
        var floor = p.blockPosition().below();
        String species = MimicAppearance.species(form);
        var definition = MimicDefinitions.species(species);
        return switch (action) {
            case "graze" -> {
                if (!level.getBlockState(floor).is(Blocks.GRASS_BLOCK)) yield false;
                if (form.getBoolean("Sheared") || MimicMemory.traits(p).getBoolean("Sheared")) {
                    var next = form.copy();
                    next.putBoolean("Sheared",false);
                    if (!MimicForms.enter(p,next)) yield false;
                    MimicMemory.traits(p).putBoolean("Sheared",false);
                }
                p.heal(2);
                p.playSound(SoundEvents.SHEEP_AMBIENT,.8F,1);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+.25,p.getZ(),8,.24,.15,.24,.02);
                yield true;
            }
            case "lay_egg" -> MimicItems.give(p,new ItemStack(Items.EGG));
            case "scute" -> MimicItems.give(p,new ItemStack(Items.TURTLE_SCUTE));
            case "dig_seed" -> {
                var ground = level.getBlockState(floor);
                if (!(ground.is(Blocks.GRASS_BLOCK)||ground.is(Blocks.DIRT)||ground.is(Blocks.MOSS_BLOCK)||ground.is(Blocks.MUD)))
                    yield false;
                yield MimicItems.give(p,new ItemStack(p.getRandom().nextBoolean()?Items.TORCHFLOWER_SEEDS:Items.PITCHER_POD));
            }
            case "sniff" -> {
                p.playSound(SoundEvents.SNIFFER_SNIFFING,.9F,1);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+.25,p.getZ(),7,.4,.12,.4,.02);
                yield true;
            }
            case "bellow" -> {
                p.playSound(Set.of("cow","mooshroom").contains(species)?SoundEvents.COW_AMBIENT:SoundEvents.ZOMBIE_AMBIENT,1,1);
                yield true;
            }
            case "echo","alarm","dolphin_sense","stronghold" -> MimicSenses.sense(p, action);
            case "bait" -> MimicMobility.stance(p,form,"bait".equals(MimicAppearance.posture(form))?"":"bait");
            case "cargo" -> definition != null && MimicStations.entityCargo(p, form, definition);
            case "collect_filter" -> {
                var held = p.getMainHandItem();
                var data = MimicMemory.traits(p);
                if (held.isEmpty()) data.remove("AllayFilter");
                else data.putString("AllayFilter",BuiltInRegistries.ITEM.getKey(held.getItem()).toString());
                MimicSampling.notify(p,held.isEmpty()?"mimic.omniparticles.filter.clear":"mimic.omniparticles.filter.hold");
                yield true;
            }
            case "carry_item" -> carryItem(p);
            case "carry_block" -> carryBlock(p,form);
            case "profession" -> {
                if (!(p.getMainHandItem().getItem() instanceof BlockItem item)) yield false;
                String profession=PROFESSIONS.get(BuiltInRegistries.BLOCK.getKey(item.getBlock()).getPath());
                if (profession==null || form.getString("Profession").equals("minecraft:"+profession)) yield false;
                var next=form.copy(); next.putString("Profession","minecraft:"+profession);
                if (!MimicForms.enter(p,next)) yield false;
                MimicMemory.learn(p,next);
                yield true;
            }
            case "barter" -> MimicItems.exchange(p,InteractionHand.MAIN_HAND,Items.GOLD_INGOT,
                new ItemStack(BARTER[p.getRandom().nextInt(BARTER.length)]));
            case "stand_pose" -> MimicMobility.stance(p,form,"rest".equals(MimicAppearance.posture(form))?"":"rest");
            case "brew" -> {
                if (p.isInWater()) p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,300));
                else if (p.isOnFire()) p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,300));
                else if (p.getHealth()<p.getMaxHealth()*.8F) p.heal(6);
                else p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,60));
                p.playSound(SoundEvents.WITCH_DRINK, .8F, 1);
                yield true;
            }
            case "firework_color" -> {
                var color = MimicMemory.traits(p).getInt("FireworkColor");
                color = (color+1)%16;
                MimicMemory.traits(p).putInt("FireworkColor",color);
                MimicSampling.notify(p,"mimic.omniparticles.firework.color", net.minecraft.network.chat.Component.translatable("mimic.omniparticles.color." + DyeColor.byId(color).getName()));
                yield true;
            }
            case "llama_decoy" -> MimicLlamaDecoys.cast(p,form);
            case "mount_toggle" -> MimicRiders.toggle(p);
            case "shoulder" -> MimicRiders.shoulder(p);
            case "break_door" -> breakDoor(p);
            case "rootcrops" -> crop(p);
            case "panda_move" -> p.onGround() && MimicMobility.launch(p,p.getLookAngle().multiply(.7,.15,.7).add(0,.30,0));
            default -> false;
        };
    }

    private static boolean crop(ServerPlayer p) {
        var hit=MimicSampling.aimedBlock(p);
        if (hit==null) return false;
        var pos=hit.getBlockPos();
        var state=p.level().getBlockState(pos);
        if (!(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state) || !mayChange(p,pos)) return false;
        var food=state.is(Blocks.CARROTS)?Items.CARROT:state.is(Blocks.POTATOES)?Items.POTATO:
            state.is(Blocks.BEETROOTS)?Items.BEETROOT:null;
        if (food==null || !MimicItems.give(p,new ItemStack(food))) return false;
        p.serverLevel().setBlock(pos,crop.getStateForAge(0),3);
        return true;
    }

    static boolean mayChange(ServerPlayer p, BlockPos pos) {
        return com.whitecloud233.modid.omniparticles.settings.RoomRules.terrain(p) && p.getAbilities().mayBuild && p.serverLevel().hasChunkAt(pos) && p.serverLevel().mayInteract(p,pos)
            && net.neoforged.neoforge.event.EventHooks.canEntityGrief(p.level(),p)
            && !net.neoforged.neoforge.common.CommonHooks.fireBlockBreak(p.level(), p.gameMode.getGameModeForPlayer(), p, pos, p.level().getBlockState(pos)).isCanceled();
    }

    private static boolean breakDoor(ServerPlayer p) {
        if (p.level().getDifficulty()!=net.minecraft.world.Difficulty.HARD) return false;
        var hit=MimicSampling.aimedBlock(p);
        if (hit==null || p.getEyePosition().distanceToSqr(hit.getLocation())>16) return false;
        BlockPos pos=hit.getBlockPos();
        var door=p.level().getBlockState(pos);
        if (!(door.getBlock() instanceof DoorBlock) || door.is(Blocks.IRON_DOOR)
                || door.getValue(BlockStateProperties.OPEN)) return false;
        if (door.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)==net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)
            pos=pos.below();
        if (!mayChange(p,pos)||!mayChange(p,pos.above())) return false;
        return p.serverLevel().destroyBlock(pos,true,p);
    }

    private static boolean carryItem(ServerPlayer p) {
        var data=MimicMemory.traits(p);
        if (data.contains("FoxMouth")) {
            var stack=ItemStack.parseOptional(p.registryAccess(), data.getCompound("FoxMouth"));
            if (!MimicItems.give(p,stack)) return false;
            data.remove("FoxMouth");
            return true;
        }
        var near=p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
            p.getBoundingBox().inflate(3), e->e.isAlive() && !e.hasPickUpDelay() && e.getOwner()==null);
        if (near.isEmpty()) return false;
        var dropped=near.get(0);
        if (!p.hasLineOfSight(dropped)) return false;
        data.put("FoxMouth",dropped.getItem().saveOptional(p.registryAccess()));
        dropped.discard();
        return true;
    }

    private static boolean carryBlock(ServerPlayer p, CompoundTag tag) {
        var hit=MimicSampling.aimedBlock(p);
        if (hit==null || p.getEyePosition().distanceToSqr(hit.getLocation())>25) return false;
        var from=hit.getBlockPos();
        var level=p.serverLevel();
        var data=MimicMemory.traits(p);
        if (data.contains("Carried")) {
            var at=from.relative(hit.getDirection());
            var block=NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),data.getCompound("Carried"));
            if (!com.whitecloud233.modid.omniparticles.settings.RoomRules.terrain(p) || !level.hasChunkAt(at) || !level.mayInteract(p,at) || !level.isEmptyBlock(at) || block.isAir()
                    || !p.getAbilities().mayBuild || !net.neoforged.neoforge.event.EventHooks.canEntityGrief(level,p)) return false;
            if (!level.isUnobstructed(block,at,net.minecraft.world.phys.shapes.CollisionContext.empty())) return false;
            if (net.neoforged.neoforge.event.EventHooks.onBlockPlace(p,
                    net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(),level,at),hit.getDirection())) return false;
            if (!level.setBlock(at,block,3)) return false;
            data.remove("Carried");
            var next=tag.copy(); next.remove("Carried"); MimicForms.enter(p,next);
            return true;
        }
        var block=level.getBlockState(from);
        if (!(block.is(Blocks.DIRT)||block.is(Blocks.GRASS_BLOCK)||block.is(Blocks.TNT))
                || !mayChange(p,from) || !level.removeBlock(from,false)) return false;
        var carry=NbtUtils.writeBlockState(block);
        data.put("Carried",carry);
        var next=tag.copy(); next.put("Carried",carry); MimicForms.enter(p,next);
        return true;
    }

    static boolean visit(ServerPlayer owner, ServerPlayer visitor, InteractionHand hand, CompoundTag shape, MimicDefinitions.Species definition) {
        if (owner == visitor || !owner.isAlive() || visitor.isSpectator()) return false;
        var item=visitor.getItemInHand(hand);
        if (MimicVisitorArmor.visit(owner, visitor, hand, definition)) return true;
        if (definition.has("milk") && MimicItems.exchange(visitor,hand,Items.BUCKET,new ItemStack(Items.MILK_BUCKET))) return true;
        if (MimicVisitorActions.visit(owner, visitor, hand, shape, definition)) return true;
        if (definition.has("iron_repair") && item.is(Items.IRON_INGOT) && owner.getHealth()<owner.getMaxHealth()) {
            float health = owner.getHealth();
            owner.heal(15);
            if (owner.getHealth() <= health) return false;
            if (!visitor.getAbilities().instabuild) item.shrink(1);
            return true;
        }
        if (definition.has("wool") && item.getItem() instanceof ShearsItem && !shape.getBoolean("Sheared")
                && !MimicMemory.traits(owner).getBoolean("Sheared")) {
            var wool=BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("minecraft",DyeColor.byId(shape.getInt("Wool")).getName()+"_wool"));
            var next=shape.copy(); next.putBoolean("Sheared",true);
            if (!MimicForms.enter(owner,next)) return false;
            if (!MimicItems.give(visitor,new ItemStack(wool))) {
                MimicForms.enter(owner,shape); return false;
            }
            MimicMemory.traits(owner).putBoolean("Sheared",true);
            if (!visitor.getAbilities().instabuild) item.hurtAndBreak(1, visitor, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
            return true;
        }
        if ((definition.has("display_gear")||definition.has("display_frame"))
                && ("rest".equals(MimicAppearance.posture(shape))||MimicForms.locked(owner))
                && JournalCargo.open(visitor,owner,true)) return true;
        if(visitor.isShiftKeyDown()&&owner.isAlliedTo(visitor)&&JournalCargo.open(visitor,owner,true))return true;
        return MimicRiders.visit(owner,visitor,definition);
    }
}
