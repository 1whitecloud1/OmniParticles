package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.form.GrainBodyLayout.Part;
import com.whitecloud233.modid.omniparticles.form.GrainArmor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;

/** Selects live skin/outer-layer UVs and independent colors for head, chest, legs and feet. */
final class BodyMaterial {
    static final int SILVER = 0x9fa6ad;

    private BodyMaterial() {}

    static ResourceLocation skin(AbstractClientPlayer p) {
        var texture = p.getSkinTextureLocation();
        return texture == null ? DefaultPlayerSkin.getDefaultSkin(p.getUUID()) : texture;
    }

    static int armor(AbstractClientPlayer p, Part part, float alongY) {
        EquipmentSlot slot = switch (part) {
            case HEAD -> EquipmentSlot.HEAD;
            case LEFT_ARM, RIGHT_ARM -> alongY < .46f ? EquipmentSlot.CHEST : null;
            case BODY -> alongY >= .79f && !p.getItemBySlot(EquipmentSlot.LEGS).isEmpty() ?
                    EquipmentSlot.LEGS : EquipmentSlot.CHEST;
            case LEFT_LEG, RIGHT_LEG -> alongY < .67f ? EquipmentSlot.LEGS : EquipmentSlot.FEET;
        };
        return slot == null ? -1 : GrainArmor.color(p,slot);
    }

    static boolean outer(AbstractClientPlayer p, Part part) {
        return p.isModelPartShown(switch (part) {
            case HEAD -> PlayerModelPart.HAT;
            case BODY -> PlayerModelPart.JACKET;
            case RIGHT_ARM -> PlayerModelPart.RIGHT_SLEEVE;
            case LEFT_ARM -> PlayerModelPart.LEFT_SLEEVE;
            case RIGHT_LEG -> PlayerModelPart.RIGHT_PANTS_LEG;
            case LEFT_LEG -> PlayerModelPart.LEFT_PANTS_LEG;
        });
    }

    static int uv(Part part, boolean outside, int face, float x, float y, float z,
                  int width, int height, int depth) {
        int baseU, baseV;
        switch (part) {
            case HEAD -> { baseU = outside ? 32 : 0; baseV = 0; }
            case BODY -> { baseU = 16; baseV = outside ? 32 : 16; }
            case RIGHT_ARM -> { baseU = 40; baseV = outside ? 32 : 16; }
            case LEFT_ARM -> { baseU = outside ? 48 : 32; baseV = 48; }
            case RIGHT_LEG -> { baseU = 0; baseV = outside ? 32 : 16; }
            case LEFT_LEG -> { baseU = outside ? 0 : 16; baseV = 48; }
            default -> throw new IllegalStateException();
        }
        int px = Math.min(width-1, (int) (x*width));
        int py = Math.min(height-1, (int) (y*height));
        int pz = Math.min(depth-1, (int) (z*depth));
        int u, v;
        switch (face) {
            case 0 -> { u = baseU + depth + px; v = baseV + depth + py; }
            case 1 -> { u = baseU + depth * 2 + width + width - 1 - px; v = baseV + depth + py; }
            case 2 -> { u = baseU + depth - 1 - pz; v = baseV + depth + py; }
            case 3 -> { u = baseU + depth + width + pz; v = baseV + depth + py; }
            case 4 -> { u = baseU + depth + px; v = baseV + depth - 1 - pz; }
            default -> {
                u = baseU + depth + width + px;
                // Vanilla arm cubes reverse V on both end caps, including the hand.
                v = baseV + ((part==Part.LEFT_ARM || part==Part.RIGHT_ARM) ? depth-1-pz : pz);
            }
        }
        return v*64 + u;
    }
}
