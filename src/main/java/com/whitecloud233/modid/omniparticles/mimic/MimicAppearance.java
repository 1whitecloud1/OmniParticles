package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.VariantHolder;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/** Only allow-listed visual properties cross the wire. No source block/entity NBT. */
public final class MimicAppearance {
    static final String BLOCK = "block", ENTITY = "entity";
    static final String VISITOR_ARMOR = "HorseArmor";
    private MimicAppearance() {}

    /** Equipment is a cosmetic overlay, not part of the authoritative morph-style identity. */
    public static String visualVersion(CompoundTag tag) {
        if (!tag.contains(VISITOR_ARMOR)) return Integer.toHexString(tag.hashCode());
        var identity = tag.copy();
        identity.remove(VISITOR_ARMOR);
        return Integer.toHexString(identity.hashCode());
    }

    public static String form(CompoundTag tag) {
        return tag.getString("Form");
    }

    public static BlockState block(CompoundTag tag, boolean upper) {
        return NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),
            tag.getCompound(upper ? "Upper" : "Lower"));
    }

    public static EntityType<?> type(CompoundTag tag) {
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("Type"));
        return id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
    }

    static CompoundTag block(BlockState lower, BlockState upper, float width, float height) {
        CompoundTag tag = make(BLOCK, width, height, height * .86F);
        tag.put("Lower", NbtUtils.writeBlockState(lower));
        if (upper != null) tag.put("Upper", NbtUtils.writeBlockState(upper));
        return tag;
    }

    public static String species(CompoundTag tag) {
        if (tag.contains("Species", Tag.TAG_STRING)) return tag.getString("Species");
        var id = ResourceLocation.tryParse(tag.getString("Type"));
        var definition = id == null ? null : MimicDefinitions.byType(id);
        return definition != null ? definition.id() : tag.getString("Type");
    }

    public static String posture(CompoundTag tag) { return tag.getString("Pose"); }

    static CompoundTag item(MimicDefinitions.Species definition, ItemStack item) {
        var tag = make(ENTITY, definition.width(), definition.height(), definition.eye());
        tag.putString("Type", definition.type().toString());
        tag.putString("Species", definition.id());
        tag.putBoolean("ItemSource", true);
        itemAppearance(tag, item);
        return tag;
    }

    static CompoundTag moving(BlockState moved) {
        var definition = MimicDefinitions.species("moving_block");
        var tag = make(ENTITY, definition.width(), definition.height(), definition.eye());
        tag.putString("Type", definition.type().toString());
        tag.putString("Species", definition.id());
        tag.put("VisualBlock", NbtUtils.writeBlockState(moved));
        return tag;
    }

    public static net.minecraft.network.chat.Component label(CompoundTag tag) {
        if (BLOCK.equals(form(tag))) return block(tag, false).getBlock().getName();
        var definition = MimicDefinitions.species(species(tag));
        if (definition != null && (definition.id().equals("shield") || definition.id().equals("moving_block")
                || definition.id().equals("killer_rabbit") || definition.id().endsWith("_dangerous")))
            return definition.title();
        var type = type(tag);
        return type == null ? net.minecraft.network.chat.Component.literal(species(tag)) : type.getDescription();
    }

    public static BlockState visualBlock(CompoundTag tag) {
        return NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("VisualBlock"));
    }

    public static ItemStack visualItem(CompoundTag tag) {
        var id = ResourceLocation.tryParse(tag.getString("VisualItem"));
        var item = id == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
        var stack = new ItemStack(item);
        if (stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)) {
            var potion = ResourceLocation.tryParse(tag.getString("Potion"));
            if (potion != null) BuiltInRegistries.POTION.getHolder(ResourceKey.create(Registries.POTION, potion))
                    .ifPresent(value -> stack.set(DataComponents.POTION_CONTENTS, new PotionContents(value)));
        }
        return stack;
    }

    private static void itemAppearance(CompoundTag tag, ItemStack item) {
        if (item.isEmpty()) return;
        tag.putString("VisualItem", BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
        if (item.is(Items.SPLASH_POTION) || item.is(Items.LINGERING_POTION))
            item.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).potion()
                    .flatMap(net.minecraft.core.Holder::unwrapKey)
                    .ifPresent(key -> tag.putString("Potion", key.location().toString()));
    }

    static CompoundTag entity(Entity entity) {
        var definition = MimicDefinitions.species(entity);
        boolean useAuthored = definition != null && (!(entity instanceof LivingEntity)
            || entity.getType() == EntityType.ENDER_DRAGON || entity.getType() == EntityType.PUFFERFISH);
        CompoundTag tag = useAuthored ? make(ENTITY, definition.width(), definition.height(), definition.eye())
            : make(ENTITY, entity.getBbWidth(), entity.getBbHeight(), entity.getEyeHeight());
        tag.putString("Type", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        if (definition != null) tag.putString("Species", definition.id());
        if (entity instanceof LivingEntity living) tag.putBoolean("Baby", living.isBaby());
        if (entity instanceof Sheep sheep) {
            tag.putInt("Wool", sheep.getColor().getId());
            tag.putBoolean("Sheared", sheep.isSheared());
        }
        if (entity instanceof Slime slime) tag.putInt("Slime", slime.getSize());
        if (entity instanceof Llama llama) tag.putInt("Strength", llama.getStrength());
        if (entity instanceof net.minecraft.world.entity.animal.horse.Horse h) tag.putString("Markings",h.getMarkings().name());
        if (entity instanceof Cat cat)
            cat.getVariant().unwrapKey().ifPresent(key -> tag.putString("Cat", key.location().toString()));
        else if (entity instanceof Frog frog)
            frog.getVariant().unwrapKey().ifPresent(key -> tag.putString("Frog", key.location().toString()));
        else if (entity instanceof Boat boat)
            tag.putString("Coat", boat.getVariant().getName());
        else if (entity instanceof VariantHolder<?> variant && variant.getVariant() instanceof Enum<?> value)
            tag.putString("Coat", value.name());
        if (entity instanceof TropicalFish fish) {
            tag.putInt("BaseColor", fish.getBaseColor().getId());
            tag.putInt("PatternColor", fish.getPatternColor().getId());
        }
        if (entity instanceof Pufferfish fish) tag.putInt("Puff", fish.getPuffState());
        if (entity instanceof Panda panda) tag.putString("Gene", panda.getVariant().name());
        if (entity instanceof SnowGolem snow) tag.putBoolean("Pumpkin", snow.hasPumpkin());
        if (entity instanceof Creeper creeper) tag.putBoolean("Charged", creeper.isPowered());
        if (entity instanceof Shulker shulker)
            tag.putInt("Dye", shulker.getColor() == null ? -1 : shulker.getColor().getId());
        if (entity instanceof VillagerDataHolder villager) {
            var data = villager.getVillagerData();
            tag.putString("Profession", BuiltInRegistries.VILLAGER_PROFESSION.getKey(data.getProfession()).toString());
            tag.putString("VillageType", BuiltInRegistries.VILLAGER_TYPE.getKey(data.getType()).toString());
        }
        if (entity instanceof WitherSkull skull) tag.putBoolean("Dangerous", skull.isDangerous());
        if (entity instanceof EnderMan enderman && enderman.getCarriedBlock() != null)
            tag.put("Carried", NbtUtils.writeBlockState(enderman.getCarriedBlock()));
        if (entity instanceof FallingBlockEntity falling) tag.put("VisualBlock", NbtUtils.writeBlockState(falling.getBlockState()));
        if (entity instanceof Painting painting) painting.getVariant().unwrapKey()
            .ifPresent(variant -> tag.putString("Painting", variant.location().toString()));
        if (entity instanceof ItemFrame frame) {
            itemAppearance(tag, frame.getItem());
            tag.putInt("Rotation", frame.getRotation());
        } else if (entity instanceof ItemSupplier item) itemAppearance(tag, item.getItem());
        if (entity instanceof AreaEffectCloud cloud) tag.putInt("CloudColor", cloudColor(cloud));
        return tag;
    }

    static int cloudColor(AreaEffectCloud cloud) {
        var particle = cloud.getParticle();
        if (particle instanceof ColorParticleOption color)
            return Math.round(color.getRed()*255) << 16 | Math.round(color.getGreen()*255) << 8 | Math.round(color.getBlue()*255);
        return particle.getType() == net.minecraft.core.particles.ParticleTypes.DRAGON_BREATH
                ? net.minecraft.world.effect.MobEffects.HARM.value().getColor() : 0;
    }

    static CompoundTag make(String form, float width, float height, float eye) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Form", form);
        tag.putFloat("Width", width);
        tag.putFloat("Height", height);
        tag.putFloat("Eye", Math.min(height * .96F, Math.max(.1F, eye)));
        return tag;
    }

    /** Apply a cosmetic snapshot to an unspawned client-side proxy, not the sampled creature. */
    public static void style(Entity proxy, CompoundTag tag) {
        if (proxy instanceof Mob mob && tag.getBoolean("Baby")) mob.setBaby(true);
        if (proxy instanceof Sheep sheep) {
            sheep.setColor(DyeColor.byId(tag.getInt("Wool")));
            sheep.setSheared(tag.getBoolean("Sheared"));
        }
        if (proxy instanceof Slime slime && tag.contains("Slime"))
            slime.setSize(Math.max(1, Math.min(tag.getInt("Slime"), 32)), false);
        ResourceLocation catId = ResourceLocation.tryParse(tag.getString("Cat"));
        ResourceLocation frogId = ResourceLocation.tryParse(tag.getString("Frog"));
        if (proxy instanceof Cat cat && catId != null)
            BuiltInRegistries.CAT_VARIANT.getHolder(ResourceKey.create(Registries.CAT_VARIANT,catId)).ifPresent(cat::setVariant);
        else if (proxy instanceof Frog frog && frogId != null)
            BuiltInRegistries.FROG_VARIANT.getHolder(ResourceKey.create(Registries.FROG_VARIANT,frogId)).ifPresent(frog::setVariant);
        else if (proxy instanceof Boat boat && tag.contains("Coat"))
            boat.setVariant(Boat.Type.byName(tag.getString("Coat")));
        else if (proxy instanceof VariantHolder<?> variant && tag.contains("Coat"))
            setVariant(variant, tag.getString("Coat"));
        if(proxy instanceof net.minecraft.world.entity.animal.horse.Horse h && tag.contains("Markings")) for(var marking:net.minecraft.world.entity.animal.horse.Markings.values()) if(marking.name().equals(tag.getString("Markings"))) { var data=new CompoundTag(); h.addAdditionalSaveData(data); data.putInt("Variant",h.getVariant().getId()|(marking.getId()<<8));h.readAdditionalSaveData(data);break; }
        if(proxy instanceof Creeper c && tag.getBoolean("Charged") && !c.isPowered()){ var data=new CompoundTag(); c.addAdditionalSaveData(data);data.putBoolean("powered",true);c.readAdditionalSaveData(data); }
        if (proxy instanceof net.minecraft.world.entity.animal.horse.Horse horse) MimicVisitorArmor.style(horse, tag);
        if (proxy instanceof TropicalFish fish && tag.contains("BaseColor") && tag.contains("PatternColor")) {
            var colors = new CompoundTag();
            colors.putInt("Variant",new TropicalFish.Variant(fish.getVariant(),DyeColor.byId(tag.getInt("BaseColor")),
                DyeColor.byId(tag.getInt("PatternColor"))).getPackedId());
            // Java 1.20.1 has no public packed-color setter. Read only the reconstructed cosmetic key on the unspawned proxy.
            fish.readAdditionalSaveData(colors);
        }
        if (proxy instanceof Pufferfish fish) {
            int posture = switch (posture(tag)) { case "alert" -> 1; case "shell" -> 2; default -> tag.getInt("Puff"); };
            fish.setPuffState(Math.max(0, Math.min(2, posture)));
        }
        if (proxy instanceof Panda panda)
            for (var gene : Panda.Gene.values()) if (gene.name().equals(tag.getString("Gene"))) {
                panda.setMainGene(gene);
                panda.setHiddenGene(gene);
            }
        if (proxy instanceof SnowGolem snow && tag.contains("Pumpkin")) snow.setPumpkin(tag.getBoolean("Pumpkin"));
        if (proxy instanceof WitherSkull skull) skull.setDangerous(tag.getBoolean("Dangerous"));
        if (proxy instanceof Shulker shulker && tag.contains("Dye")) {
            int color = tag.getInt("Dye");
            shulker.setVariant(color < 0 ? java.util.Optional.empty() : java.util.Optional.of(DyeColor.byId(color)));
        }
        if (proxy instanceof VillagerDataHolder villager) {
            var profession = ResourceLocation.tryParse(tag.getString("Profession"));
            var biome = ResourceLocation.tryParse(tag.getString("VillageType"));
            var data = villager.getVillagerData();
            if (profession != null) data = data.setProfession(BuiltInRegistries.VILLAGER_PROFESSION.getOptional(profession).orElse(data.getProfession()));
            if (biome != null) data = data.setType(BuiltInRegistries.VILLAGER_TYPE.getOptional(biome).orElse(data.getType()));
            villager.setVillagerData(data);
        }
        if (proxy instanceof EnderMan enderman && tag.contains("Carried"))
            enderman.setCarriedBlock(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("Carried")));
        if (proxy instanceof Painting painting) {
            var key = ResourceLocation.tryParse(tag.getString("Painting"));
            if (key != null) proxy.registryAccess().registryOrThrow(Registries.PAINTING_VARIANT)
                .getHolder(ResourceKey.create(Registries.PAINTING_VARIANT, key)).ifPresent(painting::setVariant);
        }
        if (proxy instanceof ItemFrame frame) {
            frame.setItem(visualItem(tag), false);
            frame.setRotation(tag.getInt("Rotation"));
        } else if (proxy instanceof ItemEntity item) item.setItem(visualItem(tag));
        else if (proxy instanceof ThrowableItemProjectile shot && !visualItem(tag).isEmpty()) shot.setItem(visualItem(tag));
    }

    private static <T> void setVariant(VariantHolder<T> holder, String name) {
        T current = holder.getVariant();
        if (!(current instanceof Enum<?>)) return;
        for (T candidate : enumValues(current)) {
            if (((Enum<?>)candidate).name().equals(name)) {
                holder.setVariant(candidate);
                break;
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T[] enumValues(T example) {
        return (T[]) ((Enum<?>) example).getDeclaringClass().getEnumConstants();
    }

    static EntityDimensions dimensions(CompoundTag tag) {
        float width = tag.getFloat("Width"), height = tag.getFloat("Height");
        String pose = posture(tag), species = species(tag);
        if ("rest".equals(pose) && java.util.Set.of("cat","panda","camel","turtle").contains(species)) height *= .66F;
        else if ("split".equals(pose) && ("slime".equals(species) || "magma_cube".equals(species))) {
            width *= .65F; height *= .65F;
        } else if ("pufferfish".equals(species)) {
            int puff = switch (pose) { case "alert" -> 1; case "shell" -> 2; default -> tag.getInt("Puff"); };
            float scale = puff == 2 ? 2.5F : puff == 1 ? 1.55F : 1;
            width *= scale; height *= scale;
        }
        return EntityDimensions.fixed(width, height);
    }

    static boolean bounded(CompoundTag tag) {
        return tag.size() <= 40 && tag.sizeInBytes() <= 16_384;
    }

    static boolean usable(CompoundTag tag) {
        if (!bounded(tag)) return false;
        float width = tag.getFloat("Width"), height = tag.getFloat("Height"), eye = tag.getFloat("Eye");
        if (!(width >= .05F && width <= 16 && height >= .05F && height <= 16 && eye > 0 && eye <= height)) return false;
        if (BLOCK.equals(form(tag))) {
            BlockState state = block(tag, false);
            if (state.isAir() || state.getRenderShape() == RenderShape.INVISIBLE) return false;
            return !tag.contains("Upper", Tag.TAG_COMPOUND) || block(tag, true).is(state.getBlock());
        }
        EntityType<?> type = type(tag);
        return ENTITY.equals(form(tag)) && type != null && type != EntityType.PLAYER;
    }

    static String key(CompoundTag tag) {
        if (BLOCK.equals(form(tag))) return "block/" + tag.get("Lower") + "/" + tag.get("Upper");
        StringBuilder key = new StringBuilder("entity/").append(species(tag));
        for (String field : new String[]{"Coat", "Wool", "Slime", "Strength", "Cat", "Frog", "Puff",
                "Gene", "Dye", "Profession", "VillageType", "Painting", "VisualItem", "VisualBlock",
                "BaseColor", "PatternColor", "Potion", "Charged", "CloudColor", "Markings"}) {
            if (tag.contains(field)) key.append('/').append(field).append('=').append(tag.get(field));
        }
        return key.toString();
    }
}
