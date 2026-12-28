package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** Server-only saved data. Appearance snapshots are not inventories. */
final class MimicMemory {
    private static final String ROOT = "omniparticles:mimic_v1";
    static final int MAX_ENTRIES = 1024;
    enum Discovery { NEW, KNOWN, FULL }

    private MimicMemory() {}

    private static CompoundTag root(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(ROOT, Tag.TAG_COMPOUND)) data.put(ROOT, new CompoundTag());
        return data.getCompound(ROOT);
    }

    static String ecologyOrigin(ServerPlayer p){return root(p).getString("AutoEcologyOrigin");}
    static void ecologyOrigin(ServerPlayer p,String key){if(key.isEmpty())root(p).remove("AutoEcologyOrigin");else root(p).putString("AutoEcologyOrigin",key);}

    static CompoundTag active(ServerPlayer player) {
        return root(player).getCompound("Appearance");
    }

    static void select(ServerPlayer player, CompoundTag appearance) {
        if (appearance.isEmpty()) root(player).remove("Appearance");
        else root(player).put("Appearance", appearance.copy());
    }

    static boolean learn(ServerPlayer player, CompoundTag appearance) {
        return record(player, appearance) != Discovery.FULL;
    }

    // Return the prior identity in the same pass that replaces a variant's growth stage and size.
    static Discovery record(ServerPlayer player, CompoundTag appearance) {
        if (!MimicAppearance.bounded(appearance)) return Discovery.FULL;
        CompoundTag data = root(player);
        ListTag list = data.getList("Catalog", Tag.TAG_COMPOUND);
        if (list.size() > MAX_ENTRIES) return Discovery.FULL;
        String key = MimicAppearance.key(appearance);
        for (int i = 0; i < list.size(); i++) {
            var saved = list.getCompound(i);
            if (MimicAppearance.bounded(saved) && MimicAppearance.key(saved).equals(key)) {
                list.set(i, appearance.copy());
                return Discovery.KNOWN;
            }
        }
        if (list.size() >= MAX_ENTRIES) return Discovery.FULL;
        list.add(appearance.copy());
        data.put("Catalog", list);
        return Discovery.NEW;
    }

    static ListTag catalog(ServerPlayer player) {
        ListTag saved = root(player).getList("Catalog", Tag.TAG_COMPOUND);
        return saved.size() > MAX_ENTRIES ? new ListTag() : saved;
    }

    static CompoundTag traits(ServerPlayer player) {
        var data = root(player);
        if (!data.contains("Traits",Tag.TAG_COMPOUND)) data.put("Traits",new CompoundTag());
        return data.getCompound("Traits");
    }

    static CompoundTag stores(ServerPlayer player) {
        CompoundTag data = root(player);
        if (!data.contains("Stores", Tag.TAG_COMPOUND)) data.put("Stores", new CompoundTag());
        return data.getCompound("Stores");
    }

    static void clone(ServerPlayer source, ServerPlayer target, boolean died) {
        if (!source.getPersistentData().contains(ROOT, Tag.TAG_COMPOUND)) return;
        CompoundTag copy = root(source).copy();
        if (died){copy.remove("Appearance");copy.remove("AutoEcologyOrigin");}
        target.getPersistentData().put(ROOT, copy);
    }
}
