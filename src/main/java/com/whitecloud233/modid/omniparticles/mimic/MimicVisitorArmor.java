package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.settings.PlayerRelations;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.HorseArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import java.util.IdentityHashMap;
import java.util.Map;

/** Active horse armor borrows a real item from one consenting visitor; the item stays on that visitor's private ledger. */
final class MimicVisitorArmor {
    private static final String SLOT = "VisitorHorseArmor";
    private static final String VISUAL = MimicAppearance.VISITOR_ARMOR;
    private static final Map<ServerPlayer, Loan> ARMOR = new IdentityHashMap<>();
    private static final Map<ServerPlayer, ServerPlayer> BORROWERS = new IdentityHashMap<>();
    private static final class Loan {
        final ServerPlayer giver;
        final ServerLevel world;
        final CompoundTag visual;
        int wear = 64;
        Loan(ServerPlayer giver, ServerLevel world, ItemStack item) {
            this.giver = giver;
            this.world = world;
            this.visual = new CompoundTag();
            visual.putString("Item", BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
            if (item.getItem() instanceof DyeableLeatherItem dye && dye.hasCustomColor(item))
                visual.putInt("Color", dye.getColor(item));
        }
    }

    private MimicVisitorArmor() {}

    static boolean visit(ServerPlayer owner, ServerPlayer visitor, InteractionHand hand, MimicDefinitions.Species species) {
        if (!species.has("horse_armor")) return false;
        var held = visitor.getItemInHand(hand);
        var loan = ARMOR.get(owner);
        if (loan != null) {
            if (loan.giver != visitor || (!visitor.isShiftKeyDown() && !(held.getItem() instanceof HorseArmorItem)))
                return false;
            release(owner, false);
            refund(visitor);
            return true;
        }
        if (!(held.getItem() instanceof HorseArmorItem) || BORROWERS.containsKey(visitor)
                || MimicMemory.traits(visitor).contains(SLOT)) return false;
        var copy = held.copyWithCount(1);
        if (!visitor.getAbilities().instabuild)
            MimicMemory.traits(visitor).put(SLOT, held.split(1).save(new CompoundTag()));
        ARMOR.put(owner, new Loan(visitor, owner.serverLevel(), copy));
        BORROWERS.put(visitor, owner);
        MimicSync.publish(owner, MimicMemory.active(owner));
        return true;
    }

    static void tick(ServerPlayer player) {
        refund(player);
        var recipient = BORROWERS.get(player);
        if (recipient != null) validate(recipient);
        validate(player);
    }

    private static void validate(ServerPlayer owner) {
        var loan = ARMOR.get(owner);
        if (loan == null) return;
        var current = MimicHabitat.active(owner);
        if (!owner.isAlive() || owner.isSpectator() || !loan.giver.isAlive() || loan.giver.isSpectator() || current == null || !current.has("horse_armor")
                || owner.serverLevel() != loan.world || loan.giver.serverLevel() != loan.world
                || !PlayerRelations.friendly(owner, loan.giver)) release(owner, false);
    }

    static void clear(ServerPlayer player) {
        var recipient = BORROWERS.get(player);
        if (recipient != null) release(recipient, false);
        release(player, false);
    }

    static void hurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer owner) || event.getAmount() <= 0
                || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR)) return;
        validate(owner);
        var loan = ARMOR.get(owner);
        if (loan == null) return;
        loan.wear -= Math.max(1, (int) event.getAmount());
        event.setAmount(event.getAmount() * .45F);
        if (loan.wear <= 0) release(owner, true);
    }

    private static void release(ServerPlayer owner, boolean broken) {
        var loan = ARMOR.remove(owner);
        if (loan == null) return;
        BORROWERS.remove(loan.giver);
        if (broken) MimicMemory.traits(loan.giver).remove(SLOT);
        var current = MimicHabitat.active(owner);
        if (current != null) MimicSync.publish(owner, MimicMemory.active(owner));
    }

    private static void refund(ServerPlayer giver) {
        if (!giver.isAlive() || BORROWERS.containsKey(giver)) return;
        var data = MimicMemory.traits(giver);
        if (!data.contains(SLOT)) return;
        var armor = ItemStack.of(data.getCompound(SLOT));
        if (armor.isEmpty() || MimicItems.give(giver, armor)) data.remove(SLOT);
    }

    static void decorate(ServerPlayer owner, CompoundTag outgoing) {
        var loan = ARMOR.get(owner);
        if (loan != null && "horse".equals(MimicAppearance.species(outgoing)))
            outgoing.put(VISUAL, loan.visual.copy());
    }

    static void style(Horse proxy, CompoundTag appearance) {
        var visual = appearance.getCompound(VISUAL);
        var id = ResourceLocation.tryParse(visual.getString("Item"));
        if (id == null) return;
        var item = BuiltInRegistries.ITEM.get(id);
        if (!(item instanceof HorseArmorItem)) return;
        var armor = new ItemStack(item);
        if (visual.contains("Color") && item instanceof DyeableLeatherItem dye) dye.setColor(armor, visual.getInt("Color"));
        var state = new CompoundTag();
        proxy.addAdditionalSaveData(state);
        state.put("ArmorItem", armor.save(new CompoundTag()));
        proxy.readAdditionalSaveData(state);
    }
}
