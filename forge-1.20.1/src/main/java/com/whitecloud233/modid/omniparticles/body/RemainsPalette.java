package com.whitecloud233.modid.omniparticles.body;

import com.whitecloud233.modid.omniparticles.form.GrainArmor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DyeableLeatherItem;

/** Snapshot equipment before vanilla moves or drops it. Wire shape stays at four ints.
 * Low RGB remains compatible with earlier clients; high bits hold source material and optional dye. */
public final class RemainsPalette {
    private RemainsPalette() {}
    public static RemainsCue.Palette capture(Player player) {
        return new RemainsCue.Palette(capture(player,EquipmentSlot.HEAD),capture(player,EquipmentSlot.CHEST),
                capture(player,EquipmentSlot.LEGS),capture(player,EquipmentSlot.FEET));
    }
    private static int capture(Player p,EquipmentSlot slot) {
        var stack=p.getItemBySlot(slot);
        if(!(stack.getItem() instanceof ArmorItem item)) return -1;
        int code=ArmorAppearance.paletteIndex(item.getMaterial());
        boolean override=code==0 || item instanceof DyeableLeatherItem leather&&leather.hasCustomColor(stack);
        return (override?8:0)<<24 | (code==0?3:code)<<24 | (GrainArmor.color(p,slot)&0xffffff);
    }
    public static int material(int encoded) {
        if(encoded<0) return 0;
        int m=(encoded>>>24)&7;
        if(m!=0) return m;
        // A v2 peer predating this visual revision sent only the representative RGB.
        return switch(encoded) {case 0x9aa0aa->2;case 0xc1c6cc->3;case 0xecc258->4;case 0x38c9c3->5;
            case 0x4e4248->6;case 0x739e41->7;default->1;};
    }
    public static int dye(int encoded) {
        if(encoded<0) return -1;
        return (encoded&0x08000000)!=0 || (encoded>>>24)==0&&material(encoded)==1 ? encoded&0xffffff : -1;
    }
    public static int word(RemainsCue.Palette p) {
        return material(p.head()) | material(p.chest())<<3 | material(p.legs())<<6 | material(p.feet())<<9;
    }
}
