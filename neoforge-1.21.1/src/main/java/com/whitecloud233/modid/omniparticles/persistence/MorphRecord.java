package com.whitecloud233.modid.omniparticles.persistence;

import com.whitecloud233.modid.omniparticles.form.MorphState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** Saves a resumable descriptor, never a camera, projectiles, or held actions. */
public final class MorphRecord {
    private static final String KEY = "omniparticles:form";
    private static final int VERSION = 1;

    private MorphRecord() {}

    public static MorphState read(ServerPlayer player) {
        CompoundTag tag = PlayerRecords.read(player).getCompound(KEY);
        if (tag.getInt("version") != VERSION || !tag.contains("scale", Tag.TAG_ANY_NUMERIC)) {
            return MorphState.DEFAULT;
        }
        String form = tag.getString("form");
        float scale = tag.getFloat("scale");
        if (!MorphState.valid(form, scale, "")) {
            return MorphState.DEFAULT;
        }
        return new MorphState(form, scale, "", 0L);
    }

    public static void write(ServerPlayer player, MorphState state) {
        CompoundTag records = PlayerRecords.edit(player);
        if (state.nativeBody()) {
            records.remove(KEY);
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.putInt("version", VERSION);
        tag.putString("form", state.form().equals("boat") ? "human" : state.form());
        tag.putFloat("scale", state.scale());
        records.put(KEY, tag);
    }

    public static void died(ServerPlayer player) {
        write(player, MorphState.DEFAULT);
    }
}
