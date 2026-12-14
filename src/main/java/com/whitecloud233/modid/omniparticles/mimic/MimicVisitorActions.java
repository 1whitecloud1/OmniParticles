package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.tags.ItemTags;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Server-side harvest, recipes and delayed form conversions initiated by a visitor. */
final class MimicVisitorActions {
    private static final String APPLE = "VisitorCureApple";
    private record Cure(ServerPlayer visitor, ServerLevel level, long due) {}
    private static final Map<ServerPlayer, Cure> CURING = new IdentityHashMap<>();
    private static final Map<ServerPlayer, ServerPlayer> SPONSORS = new IdentityHashMap<>();

    private MimicVisitorActions() {}

    static boolean visit(ServerPlayer owner, ServerPlayer visitor, InteractionHand hand,
                         CompoundTag shape, MimicDefinitions.Species species) {
        var held = visitor.getItemInHand(hand);
        if (species.has("snow_pumpkin") && held.getItem() instanceof ShearsItem
                && (!shape.contains("Pumpkin") || shape.getBoolean("Pumpkin"))
                && !MimicMemory.traits(owner).getBoolean("PumpkinSheared")) {
            var next = shape.copy();
            next.putBoolean("Pumpkin", false);
            if (!MimicForms.enter(owner, next)) return false;
            if (!MimicItems.give(visitor, new ItemStack(Items.CARVED_PUMPKIN))) {
                MimicForms.enter(owner, shape);
                return false;
            }
            MimicMemory.traits(owner).putBoolean("PumpkinSheared", true);
            if (!visitor.getAbilities().instabuild) held.hurtAndBreak(1, visitor, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
            return true;
        }
        if (species.has("stew")) return stew(owner, visitor, hand, shape);
        if (species.has("cure") && held.is(Items.GOLDEN_APPLE) && owner.hasEffect(MobEffects.WEAKNESS)
                && !CURING.containsKey(owner) && !SPONSORS.containsKey(visitor)
                && !MimicMemory.traits(visitor).contains(APPLE)) {
            if (!visitor.getAbilities().instabuild)
                MimicMemory.traits(visitor).put(APPLE, held.split(1).saveOptional(visitor.registryAccess()));
            SPONSORS.put(visitor, owner);
            CURING.put(owner, new Cure(visitor, owner.serverLevel(), owner.serverLevel().getGameTime() + 160));
            owner.level().playSound(null, owner.blockPosition(), net.minecraft.sounds.SoundEvents.ZOMBIE_VILLAGER_CURE,
                    net.minecraft.sounds.SoundSource.PLAYERS, .75F, 1F);
            return true;
        }
        return false;
    }

    private static boolean stew(ServerPlayer owner, ServerPlayer visitor, InteractionHand hand, CompoundTag shape) {
        var held = visitor.getItemInHand(hand);
        var traits = MimicMemory.traits(owner);
        boolean brown = "BROWN".equals(shape.getString("Coat"));
        if (brown && held.is(ItemTags.SMALL_FLOWERS) && held.getItem() instanceof BlockItem item
                && item.getBlock() instanceof FlowerBlock flower) {
            if (traits.contains("StewEffect")) return false;
            var effects = flower.getSuspiciousEffects().effects();
            if (effects.isEmpty()) return false;
            var first = effects.getFirst();
            var key = first.effect().unwrapKey().orElse(null);
            if (key == null) return false;
            traits.putString("StewEffect", key.location().toString());
            traits.putInt("StewDuration", first.duration());
            if (!visitor.getAbilities().instabuild) held.shrink(1);
            return true;
        }
        if (!held.is(Items.BOWL)) return false;
        var key = ResourceLocation.tryParse(traits.getString("StewEffect"));
        var effect = brown && key != null ? BuiltInRegistries.MOB_EFFECT.getHolder(ResourceKey.create(Registries.MOB_EFFECT, key)).orElse(null) : null;
        var reward = new ItemStack(effect != null ? Items.SUSPICIOUS_STEW : Items.MUSHROOM_STEW);
        if (effect != null) reward.set(DataComponents.SUSPICIOUS_STEW_EFFECTS,
                new SuspiciousStewEffects(List.of(new SuspiciousStewEffects.Entry(effect, Math.max(1, traits.getInt("StewDuration"))))));
        if (!MimicItems.exchange(visitor, hand, Items.BOWL, reward)) return false;
        if (effect != null) {
            traits.remove("StewEffect");
            traits.remove("StewDuration");
        }
        return true;
    }

    static void tick(ServerPlayer owner) {
        refundIfIdle(owner);
        var pending = CURING.get(owner);
        if (pending == null) return;
        var shape = MimicMemory.active(owner);
        if (!owner.isAlive() || !pending.visitor().isAlive() || owner.serverLevel() != pending.level()
                || pending.visitor().serverLevel() != pending.level()
                || !com.whitecloud233.modid.omniparticles.settings.PlayerRelations.friendly(owner, pending.visitor())
                || MimicHabitat.active(owner) == null || MimicAppearance.type(shape) != EntityType.ZOMBIE_VILLAGER) {
            finish(owner, pending, false);
            return;
        }
        if (pending.level().getGameTime() < pending.due()) return;
        var villager = EntityType.VILLAGER.create(pending.level());
        if (villager != null) {
            MimicAppearance.style(villager, shape);
            var next = MimicAppearance.entity(villager);
            if (MimicForms.enter(owner, next)) {
                MimicMemory.learn(owner, next);
                owner.removeEffect(MobEffects.WEAKNESS);
                pending.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, owner.getX(), owner.getY() + 1, owner.getZ(),
                        12, .4, .4, .4, .06);
                finish(owner, pending, true);
                return;
            }
        }
        finish(owner, pending, false);
    }

    static void clear(ServerPlayer player) {
        for (var owner : List.copyOf(CURING.keySet())) {
            var pending = CURING.get(owner);
            if (owner != player && pending.visitor() != player) continue;
            finish(owner, pending, false);
        }
    }

    private static void finish(ServerPlayer owner, Cure pending, boolean success) {
        CURING.remove(owner);
        SPONSORS.remove(pending.visitor());
        if (success) MimicMemory.traits(pending.visitor()).remove(APPLE);
    }

    private static void refundIfIdle(ServerPlayer visitor) {
        if (!visitor.isAlive() || SPONSORS.containsKey(visitor)) return;
        var traits = MimicMemory.traits(visitor);
        if (!traits.contains(APPLE)) return;
        // A failed or interrupted conversion never puts another player's item on the ground.
        MimicItemStorage.read(visitor.registryAccess(), traits.getCompound(APPLE)).ifPresent(apple -> {
            if (apple.isEmpty() || MimicItems.give(visitor, apple)) traits.remove(APPLE);
        });
    }
}
