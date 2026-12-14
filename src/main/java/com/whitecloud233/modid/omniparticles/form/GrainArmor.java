package com.whitecloud233.modid.omniparticles.form;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DyeableLeatherItem;

/** Equipment tint represents exactly the four slots; no rendering dependency. */
public final class GrainArmor {
    private GrainArmor() {}

    public static int color(Player player, EquipmentSlot slot) {
        var stack = player.getItemBySlot(slot);
        if (stack.getItem() instanceof DyeableLeatherItem dyed) return dyed.getColor(stack);
        if (!(stack.getItem() instanceof ArmorItem item)) return -1;
        String material = item.getMaterial().getName();
        return switch (material.substring(material.lastIndexOf(':')+1)) {
            case "gold" -> 0xecc258;
            case "diamond" -> 0x38c9c3;
            case "netherite" -> 0x4e4248;
            case "chainmail" -> 0x9aa0aa;
            case "turtle" -> 0x739e41;
            default -> 0xc1c6cc;
        };
    }
}
