package com.whitecloud233.modid.omniparticles.persistence;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

/** Forge persisted player storage; callers own only their individual keys. */
public final class PlayerRecords {
    private PlayerRecords() {}

    public static CompoundTag read(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static CompoundTag edit(Player player) {
        CompoundTag forge = player.getPersistentData();
        if (!forge.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
            forge.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return forge.getCompound(Player.PERSISTED_NBT_TAG);
    }
}
