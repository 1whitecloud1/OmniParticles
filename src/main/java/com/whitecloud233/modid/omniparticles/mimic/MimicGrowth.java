package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.persistence.MorphRecord;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** Server-owned identities shared by growth migration, preparation and the actual purchase. */
public final class MimicGrowth {
    static final String APPEARANCE_ONLY = "AppearanceOnly";

    private MimicGrowth() {}

    public static ListTag catalog(ServerPlayer p) {
        var saved = MimicMemory.catalog(p);
        var result = new ListTag();
        for (int i = 0; i < Math.min(saved.size(), MimicMemory.MAX_ENTRIES); i++) {
            var look = saved.getCompound(i);
            if (MimicAppearance.usable(look)) result.add(look.copy());
        }
        return result;
    }

    public static CompoundTag active(ServerPlayer p) {
        var state = MorphSessions.current(p);
        String form = state.nativeBody() ? MorphRecord.read(p).form() : state.form();
        if (!MimicForms.mimic(form)) return new CompoundTag();
        var look = MimicMemory.active(p);
        return form.equals(MimicAppearance.form(look)) && MimicAppearance.usable(look) ? look.copy() : new CompoundTag();
    }

    public static String target(CompoundTag look) {
        return switch (MimicAppearance.form(look)) {
            case "block" -> "block|" + look.getCompound("Lower").getString("Name");
            case "entity" -> "entity|" + look.getString("Type") + "|" + variant(look);
            default -> "";
        };
    }

    public static String kind(CompoundTag look) {
        return switch (MimicAppearance.form(look)) {
            case "block" -> look.getBoolean(APPEARANCE_ONLY) || MimicBlockKinds.of(MimicAppearance.block(look, false)).isEmpty()
                    ? "block" : "functional";
            case "entity" -> switch (drain(MimicDefinitions.species(MimicAppearance.species(look)))) {
                case 2 -> "boss";
                case 1 -> "large";
                default -> "entity";
            };
            default -> "";
        };
    }

    static int drain(MimicDefinitions.Species species) {
        return species == null ? 0 : species.has("boss") ? 2 : species.has("large") ? 1 : 0;
    }

    static String blockId(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    // Match the atlas for native numeric looks. Other Java-only composites use the journal's
    // stable cosmetic key, never a transient pose, baby size, inventory or catalog row number.
    private static int variant(CompoundTag look) {
        String species = MimicAppearance.species(look);
        return switch (species) {
            case "sheep" -> look.getInt("Wool") & 15;
            case "creeper" -> look.getBoolean("Charged") ? 1 : 0;
            case "pufferfish" -> Math.max(0, Math.min(2, look.getInt("Puff")));
            case "fox" -> "SNOW".equals(look.getString("Coat")) ? 1 : 0;
            case "slime", "magma_cube" -> switch (look.getInt("Slime")) {
                case 1 -> 1;
                case 4 -> 2;
                default -> 0;
            };
            case "frog" -> switch (look.getString("Frog")) {
                case "minecraft:warm" -> 1;
                case "minecraft:cold" -> 2;
                default -> 0;
            };
            case "wither_skull_dangerous" -> 1;
            case "horse" -> {
                int coat = List.of("WHITE", "CREAMY", "CHESTNUT", "BROWN", "BLACK", "GRAY", "DARK_BROWN").indexOf(look.getString("Coat"));
                int mark = List.of("NONE", "WHITE", "WHITE_FIELD", "WHITE_DOTS", "BLACK_DOTS").indexOf(look.getString("Markings"));
                yield Math.max(0, coat) + 7 * Math.max(0, mark);
            }
            case "tropicalfish" -> {
                int shape = List.of("KOB", "SUNSTREAK", "SNOOPER", "DASHER", "BRINELY", "SPOTTY",
                        "FLOPPER", "STRIPEY", "GLITTER", "BLOCKFISH", "BETTY", "CLAYFISH").indexOf(look.getString("Coat"));
                yield Math.max(0, shape) * 256 + (look.getInt("PatternColor") & 15) * 16 + (look.getInt("BaseColor") & 15);
            }
            default -> {
                String key = MimicAppearance.key(look);
                yield key.equals("entity/" + species) ? 0 : 4096 + Math.floorMod(key.hashCode(), Integer.MAX_VALUE - 4096);
            }
        };
    }

    static CompoundTag permitted(ServerPlayer p, CompoundTag look) {
        if (!MimicAppearance.BLOCK.equals(MimicAppearance.form(look)) || look.getBoolean(APPEARANCE_ONLY)) return look;
        var state = MimicAppearance.block(look, false);
        if (MimicBlockKinds.of(state).isEmpty() || Growth.function(p, blockId(state))) return look;
        var copy = look.copy();
        copy.putBoolean(APPEARANCE_ONLY, true);
        return copy;
    }

    /** The previous look must still be installed when Growth quotes the change. */
    static boolean change(ServerPlayer p, CompoundTag sample, boolean automatic) {
        if (!MimicAppearance.usable(sample)) return false;
        var look = permitted(p, sample);
        return Growth.mimic(p, target(look), kind(look), automatic, () -> {
            boolean accepted = MimicForms.enter(p, look);
            if (!accepted && !automatic && Growth.enabled(p)) MimicSampling.notify(p, "mimic.omniparticles.form.location");
            return accepted;
        });
    }
}
