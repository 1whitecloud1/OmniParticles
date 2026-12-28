package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** Only completed tiers and chosen upgrades belong to a save; demo choices never touch it. */
public final class StudyProgress {
    private static final String KEY = "omniparticles:study";
    private static final Map<ServerPlayer, CompoundTag> DEMOS = new WeakHashMap<>();
    private StudyProgress() {}

    public static boolean demo(ServerPlayer p) {
        return p.isCreative() || RoomRules.growth(p) && RoomRules.party(p);
    }

    public static boolean active(ServerPlayer p) {
        if (!p.isAlive() || p.isRemoved() || p.isSpectator()) return false;
        if (demo(p)) return true;
        if (!Growth.enabled(p)) return false;
        var root = PlayerRecords.read(p);
        return !root.contains(KEY) || root.contains(KEY, Tag.TAG_COMPOUND) && root.getCompound(KEY).getInt("version") == 1;
    }

    private static CompoundTag newBook(boolean demo) {
        var book = new CompoundTag();
        book.putInt("version", 1);
        book.putBoolean("show", true);
        if (demo) {
            for (String id : StudyPath.IDS) book.putInt(id, 5);
            book.putString("main", "arms");
            var traits = new CompoundTag();
            traits.putString("glide", "chicken");
            traits.putString("swim", "cod");
            traits.putString("leap", "rabbit");
            book.put("traits", traits);
            var organs = new ListTag();
            organs.add(StringTag.valueOf("glide"));
            organs.add(StringTag.valueOf("swim"));
            book.put("organs", organs);
        }
        return book;
    }

    public static CompoundTag data(ServerPlayer p) {
        if (demo(p)) return DEMOS.computeIfAbsent(p, ignored -> newBook(true));
        var root = PlayerRecords.edit(p);
        if (!root.contains(KEY)) root.put(KEY, newBook(false));
        return root.getCompound(KEY);
    }

    static void forget(ServerPlayer p) { DEMOS.remove(p); }

    public static int rank(ServerPlayer p, String path) {
        if (!StudyPath.IDS.contains(path)) return 0;
        int rank = data(p).getInt(path);
        return rank >= 0 && rank <= 5 ? rank : 0;
    }

    public static String main(ServerPlayer p) {
        String id = data(p).getString("main");
        return rank(p, id) > 0 ? id : "";
    }

    public static boolean has(ServerPlayer p, String path, int level) {
        return active(p) && rank(p, path) >= level && (level < 3 || main(p).equals(path));
    }

    static void advance(ServerPlayer p, StudyPath path, int rank) {
        if (demo(p) || rank != rank(p, path.id()) + 1 || rank > 5 || rank >= 4 && !main(p).equals(path.id())) return;
        var book = data(p);
        book.putInt(path.id(), rank);
        if (rank == 3) Growth.unlock(p, "third");
        if (path == StudyPath.BIO && rank == 2) {
            var slots = new ListTag();
            book.getCompound("traits").getAllKeys().stream().sorted().findFirst()
                    .ifPresent(trait -> slots.add(StringTag.valueOf(trait)));
            book.put("organs", slots);
        }
        StudyMessages.tell(p, "learned", StudyMessages.text("path." + path.id()), rank,
                StudyMessages.text("reward." + path.id() + "." + rank));
        StudyWire.refresh(p);
    }
}
