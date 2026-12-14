package com.whitecloud233.modid.omniparticles.form;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import com.whitecloud233.modid.omniparticles.body.ArmorAppearance;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.component.DyedItemColor;

/** Equipment tint represents exactly the four slots; no rendering dependency. */
public final class GrainArmor {
    private GrainArmor() {}

    public static int color(Player player, EquipmentSlot slot) {
        var stack = player.getItemBySlot(slot);
        if (!(stack.getItem() instanceof ArmorItem item)) return -1;
        if (stack.is(ItemTags.DYEABLE)) return DyedItemColor.getOrDefault(stack, 0xa06540) & 0xffffff;
        return switch (ArmorAppearance.paletteIndex(item.getMaterial())) {
            case 1 -> 0xa06540;
            case 2 -> 0x9aa0aa;
            case 4 -> 0xecc258;
            case 5 -> 0x38c9c3;
            case 6 -> 0x4e4248;
            case 7 -> 0x739e41;
            default -> 0xc1c6cc;
        };
    }
}
