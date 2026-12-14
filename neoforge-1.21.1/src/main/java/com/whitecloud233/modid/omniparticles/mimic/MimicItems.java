package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Inventory operations use exact vanilla stacks, never copies of the sampled actor's inventory. */
final class MimicItems {
    record Cost(int slot, ItemStack stack) {
        ItemStack one() { return stack.copyWithCount(1); }
        void consume(ServerPlayer p) {
            if (!p.getAbilities().instabuild) {
                var inventory = p.getInventory();
                if (inventory.getItem(slot) == stack && stack.getCount() > 0) inventory.removeItem(slot, 1);
            }
        }
    }

    private MimicItems() {}

    static Cost find(ServerPlayer p, Item... choices) {
        var inv = p.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inv.getItem(slot);
            for (Item item : choices) if (stack.is(item)) return new Cost(slot, stack);
        }
        return p.getAbilities().instabuild && choices.length > 0 ? new Cost(-1,new ItemStack(choices[0])) : null;
    }

    static boolean give(ServerPlayer p, ItemStack reward) {
        if (reward.isEmpty()) return false;
        var inventory = p.getInventory();
        int required=reward.getCount();
        for(int slot=0;slot<36&&required>0;slot++) {
            var here=inventory.getItem(slot);
            if(here.isEmpty())required-=reward.getMaxStackSize();
            else if(ItemStack.isSameItemSameComponents(here,reward))required-=Math.max(0,here.getMaxStackSize()-here.getCount());
        }
        if(required>0)return false;
        return inventory.add(reward);
    }

    static boolean exchange(ServerPlayer p, InteractionHand hand, Item input, ItemStack reward) {
        ItemStack held = p.getItemInHand(hand);
        if (!held.is(input) || reward.isEmpty()) return false;
        if (!p.getAbilities().instabuild && held.getCount() == 1) {
            p.setItemInHand(hand, reward);
            return true;
        }
        if (!give(p, reward)) return false;
        if (!p.getAbilities().instabuild) held.shrink(1);
        return true;
    }
}
