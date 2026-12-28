package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class ElementLoadout {
    private static final String SHELL = "omniparticles.element_shell";
    private static final String CORE = "omniparticles.element_core";
    private static final String COAT = "omniparticles.element";
    private static final String PAIR = "omniparticles.element_pair";
    private ElementLoadout() {}

    public static Optional<Element> equipped(ServerPlayer player) {
        var record = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        String id = record.getString(COAT);
        if (!id.equals("free")) return Element.byId(id);
        String core = record.getString(CORE);
        if (core.isEmpty() || record.getString(SHELL).isEmpty()) return Optional.empty();
        String family = Element.materialFamily(core);
        for (Element preset : Element.values()) if (family.equals(preset.core())) return Optional.of(preset);
        return Optional.of(Element.AMBER);
    }

    public static boolean equip(ServerPlayer player, Element element) {
        return canEquip(player,element) && changeApplied(player, element.id(), presetPair(player, element));
    }

    static String presetPair(ServerPlayer p, Element e) {
        var data = PlayerRecords.read(p);
        if (e.id().equals(data.getString(COAT)) && data.contains(PAIR)) return data.getString(PAIR);
        return ingredient(p, e, true) + "|" + ingredient(p, e, false);
    }

    static String pair(ServerPlayer p) {
        var data = PlayerRecords.read(p);
        if (data.getString(COAT).isEmpty()) return "";
        if (data.contains(PAIR)) return data.getString(PAIR);
        // A pre-growth save has no pair marker. Recover the matching ingredients without buying it again.
        if (free(p)) return data.getString(SHELL) + "|" + data.getString(CORE);
        return equipped(p).map(e -> presetPair(p, e)).orElse("");
    }

    public static boolean free(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getString(COAT).equals("free");
    }

    public static String shellFamily(ServerPlayer player) {
        var record = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return free(player) ? Element.materialFamily(record.getString(SHELL))
                : equipped(player).map(Element::shell).orElse("");
    }

    static String visualMaterial(ServerPlayer player,Element preset,boolean shell) {
        var data=PlayerRecords.read(player);
        if(free(player))return data.getString(shell?SHELL:CORE);
        String pair = data.getString(PAIR);
        int edge = pair.indexOf('|');
        if (edge > 0) return shell ? pair.substring(0, edge) : pair.substring(edge + 1);
        return ingredient(player, preset, shell);
    }

    private static String ingredient(ServerPlayer player, Element preset, boolean shell) {
        var sample=PlayerRecords.read(player).getString(shell?SHELL:CORE);
        String family=shell?preset.shell():preset.core();
        if(Element.materialFamily(sample).equals(family))return sample;
        String learned=com.whitecloud233.modid.omniparticles.mimic.LearnedBlocks.first(player,id->Element.materialFamily(id).equals(family));
        if(!learned.isEmpty())return learned;
        for(int i=0;i<player.getInventory().getContainerSize();i++) {
            var stack=player.getInventory().getItem(i);
            if(stack.isEmpty())continue;
            var id=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if(Element.materialFamily(id).equals(family))return id;
        }
        return "minecraft:"+(family.equals("leaves")?"oak_leaves":family);
    }

    public static float strength(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getString(COAT).equals("free") ? .7f : 1f;
    }

    enum Sample { WAITING, UNCHANGED, APPLIED, REFUSED }

    static String recipe(String first, String second) {
        String outer = Element.materialFamily(first), inner = Element.materialFamily(second);
        for (var e : Element.values()) if (e.shell().equals(outer) && e.core().equals(inner)) return e.id();
        return "free";
    }

    static Sample setSample(ServerPlayer player, boolean shell, String blockId) {
        var data = PlayerRecords.edit(player);
        String first = shell ? blockId : data.getString(SHELL), second = shell ? data.getString(CORE) : blockId;
        if (first.isEmpty() || second.isEmpty()) {
            data.putString(shell ? SHELL : CORE, blockId);
            return Sample.WAITING;
        }
        String pair = first + "|" + second, next = recipe(first, second);
        boolean changed = !pair.equals(pair(player)) || !next.equals(applied(player));
        // Do not overwrite either half of a working mixture before payment succeeds.
        if (changed && !changeApplied(player, next, pair)) return Sample.REFUSED;
        data.putString(shell ? SHELL : CORE, blockId);
        return changed ? Sample.APPLIED : Sample.UNCHANGED;
    }

    public static void clear(ServerPlayer player) {
        var record = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        record.remove(COAT);
        record.remove(PAIR);
        record.remove(SHELL);
        record.remove(CORE);
    }

    static boolean canEquip(ServerPlayer p,Element e) {
        return com.whitecloud233.modid.omniparticles.settings.RoomRules.party(p)
                ||knownOrCarried(p,e.shell())&&knownOrCarried(p,e.core());
    }

    static boolean knownOrCarried(ServerPlayer player,String family) {
        return carries(player,family) || !com.whitecloud233.modid.omniparticles.mimic.LearnedBlocks.first(player,id->Element.materialFamily(id).equals(family)).isEmpty();
    }

    static String applied(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getString(COAT);
    }

    /** Clearing a preset isn't deleting the player's two journal sample selections. */
    static boolean changeApplied(ServerPlayer player, String id, String pair) {
        boolean changed = !pair.isEmpty() && !pair.equals(pair(player));
        return Growth.coating(player, changed ? pair : "", () -> {
            var record = PlayerRecords.edit(player);
            if (id.isEmpty()) { record.remove(COAT); record.remove(PAIR); }
            else { record.putString(COAT, id); record.putString(PAIR, pair); }
            return true;
        });
    }

    static boolean carries(ServerPlayer player, String family) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && Element.materialFamily(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()).equals(family)) {
                return true;
            }
        }
        return false;
    }
}
