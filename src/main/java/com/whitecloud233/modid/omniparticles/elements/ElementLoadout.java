package com.whitecloud233.modid.omniparticles.elements;

import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class ElementLoadout {
    private static final String SHELL = "omniparticles.element_shell";
    private static final String CORE = "omniparticles.element_core";
    private static final String COAT = "omniparticles.element";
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
        if (!canEquip(player,element)) return false;
        var persistent = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persistent.putString(COAT, element.id());
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persistent);
        return true;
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
        var data=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        var sample=data.getString(shell?SHELL:CORE);
        if(free(player))return sample;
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

    static boolean setSample(ServerPlayer player, boolean shell, String blockId) {
        var data = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        data.putString(shell ? SHELL : CORE, blockId);
        String first = data.getString(SHELL), second = data.getString(CORE);
        boolean ready = !first.isEmpty() && !second.isEmpty();
        if (ready) {
            String shellFamily = Element.materialFamily(first), coreFamily = Element.materialFamily(second);
            Element exact = java.util.Arrays.stream(Element.values())
                    .filter(preset -> preset.shell().equals(shellFamily) && preset.core().equals(coreFamily))
                    .findFirst().orElse(null);
            data.putString(COAT, exact == null ? "free" : exact.id());
        }
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
        return ready;
    }

    public static void clear(ServerPlayer player) {
        var record = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        record.remove(COAT);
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
    static void changeApplied(ServerPlayer player,String id) {
        var record = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if(id.isEmpty())record.remove(COAT); else record.putString(COAT,id);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG,record);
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
