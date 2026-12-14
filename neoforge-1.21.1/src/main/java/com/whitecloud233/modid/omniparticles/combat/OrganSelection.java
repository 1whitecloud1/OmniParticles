package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** Only equipped organ selection survives transport; no cooldown, motion, or skill state. */
final class OrganSelection {
    static final List<String> IDS = List.of("wings", "halo", "claw");
    private static final String KEY = "omniparticles:organ_selection";

    private OrganSelection() {}

    record Saved(int mask, String focus, String last, boolean suppressMain) {
        boolean worn(String id) {
            int bit = IDS.indexOf(id);
            return bit >= 0 && (mask & (1 << bit)) != 0;
        }
    }

    static Saved read(ServerPlayer player) {
        var tag = PlayerRecords.read(player).getCompound(KEY);
        return new Saved(tag.getInt("worn") & 7, tag.getString("focus"), tag.getString("last"),
                tag.getBoolean("suppressMain"));
    }

    static void write(ServerPlayer player, Saved selected) {
        if (selected.mask() == 0) {
            clear(player);
            return;
        }
        var tag = new CompoundTag();
        tag.putInt("worn", selected.mask());
        tag.putString("focus", selected.worn(selected.focus()) ? selected.focus() : "");
        tag.putString("last", selected.worn(selected.last()) ? selected.last() : "");
        tag.putBoolean("suppressMain", selected.suppressMain());
        PlayerRecords.edit(player).put(KEY, tag);
    }

    static void clear(ServerPlayer player) {
        PlayerRecords.read(player).remove(KEY);
    }
}
