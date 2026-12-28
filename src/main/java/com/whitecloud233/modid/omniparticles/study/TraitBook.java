package com.whitecloud233.modid.omniparticles.study;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** Completed observations and selected IDs only; all live timers stay out of the study book. */
final class TraitBook {
    private TraitBook() {}

    static void learn(ServerPlayer p, Trait trait, String animal) {
        if (Trait.source(animal) != trait || StudyProgress.demo(p)) return;
        var book = StudyProgress.data(p);
        var learned = book.getCompound("traits");
        if (known(learned, trait)) return;
        learned.putString(trait.id, Trait.vanilla(animal));
        book.put("traits", learned);
    }

    private static boolean known(CompoundTag learned, Trait trait) {
        return trait != null && Trait.source(learned.getString(trait.id)) == trait;
    }

    static List<Trait> equipped(ServerPlayer p) {
        if (!StudyProgress.has(p, "bio", 2)) return List.of();
        var book = StudyProgress.data(p);
        var slots = book.getList("organs", Tag.TAG_STRING);
        var ids = new ArrayList<String>(2);
        for (int i = 0; i < Math.min(slots.size(), 2); i++) ids.add(slots.getString(i));
        return checked(book.getCompound("traits"), ids, StudyProgress.has(p, "bio", 4) ? 2 : 1);
    }

    static List<Trait> checked(CompoundTag learned, List<String> ids, int capacity) {
        var result = new ArrayList<Trait>(capacity);
        for (String id : ids) {
            if (result.size() == capacity) break;
            Trait trait = Trait.find(id);
            if (known(learned, trait) && !result.contains(trait)) result.add(trait);
        }
        return result;
    }

    static boolean equip(ServerPlayer p, String[] words) {
        int count = words.length - 1;
        if (!StudyProgress.has(p, "bio", 2) || count == 2 && !StudyProgress.has(p, "bio", 4)) {
            StudyMessages.tell(p, "bio.slots");
            return false;
        }
        var book = StudyProgress.data(p);
        var choice = checked(book.getCompound("traits"), List.of(words).subList(1, words.length), count);
        if (choice.size() != count) {
            StudyMessages.tell(p, "bio.distinct");
            return false;
        }
        var slots = new ListTag();
        for (Trait trait : choice) slots.add(StringTag.valueOf(trait.id));
        book.put("organs", slots);
        var label = StudyMessages.text("bio.organ." + choice.get(0).id).copy();
        if (count == 2) label.append(" / ").append(StudyMessages.text("bio.organ." + choice.get(1).id));
        StudyMessages.tell(p, "bio.equipped", label);
        return true;
    }
}
