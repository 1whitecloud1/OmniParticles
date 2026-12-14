package com.whitecloud233.modid.omniparticles.mimic;

import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/** Decodes a private mimic item record without consuming an unreadable entry. */
final class MimicItemStorage {
    private static final int SOURCE_1201_DATA_VERSION = 3465;

    private MimicItemStorage() {}

    static Optional<ItemStack> read(HolderLookup.Provider registries, CompoundTag snapshot) {
        if (snapshot.isEmpty()) return Optional.of(ItemStack.EMPTY);
        Tag current = snapshot;
        if (snapshot.contains("id", Tag.TAG_STRING) && snapshot.contains("Count", Tag.TAG_ANY_NUMERIC)
                && !snapshot.contains("count")) {
            // A custom player tag is not visited by the vanilla player data fixer.
            // Upgrade only the stored item on a copy, never the owner's other NBT.
            current = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, snapshot.copy()),
                    SOURCE_1201_DATA_VERSION, SharedConstants.getCurrentVersion().getDataVersion().getVersion()).getValue();
        }
        return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), current).result();
    }
}
