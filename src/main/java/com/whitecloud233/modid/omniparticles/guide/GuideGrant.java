package com.whitecloud233.modid.omniparticles.guide;

import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.WeakHashMap;

/** On first join, verify possession before consuming the one-time grant. */
public final class GuideGrant {
    private static final String KEY = "omniparticles:guide_seen";
    private static final int SETTLE_TICKS = 2;
    private static final int ATTEMPTS = 3;
    private static final Map<ServerPlayer, Pending> PENDING = new WeakHashMap<>();

    private GuideGrant() {}

    public static void joined(ServerPlayer player) {
        if (!PlayerRecords.read(player).getBoolean(KEY)) {
            PENDING.putIfAbsent(player, new Pending(player.serverLevel().getGameTime() + SETTLE_TICKS, 0));
        }
    }

    public static void left(ServerPlayer player) {
        PENDING.remove(player);
    }

    public static void tick(ServerPlayer player) {
        Pending check = PENDING.get(player);
        long now = player.serverLevel().getGameTime();
        if (check == null || now < check.at()) {
            return;
        }
        if (PlayerRecords.read(player).getBoolean(KEY)) {
            left(player);
            return;
        }
        Inventory inventory = player.getInventory();
        if (inventory.items.stream().anyMatch(GuideGrant::guide)
                || inventory.offhand.stream().anyMatch(GuideGrant::guide)) {
            PlayerRecords.edit(player).putBoolean(KEY, true);
            left(player);
            return;
        }
        if (check.attempt() >= ATTEMPTS) {
            left(player);
            return;
        }
        int slot = emptySlot(inventory);
        if (slot < 0) {
            // Do not reserve a token for an item that never reached the inventory.
            left(player);
            return;
        }
        inventory.setItem(slot, new ItemStack(GuideItems.HANDBOOK.get()));
        player.inventoryMenu.broadcastChanges();
        PENDING.put(player, new Pending(now + SETTLE_TICKS, check.attempt() + 1));
    }

    private static boolean guide(ItemStack stack) {
        return !stack.isEmpty() && stack.is(GuideItems.HANDBOOK.get());
    }

    private static int emptySlot(Inventory inventory) {
        for (int slot = 8; slot >= 1; slot--) {
            if (inventory.items.get(slot).isEmpty()) {
                return slot;
            }
        }
        for (int slot = 9; slot < inventory.items.size(); slot++) {
            if (inventory.items.get(slot).isEmpty()) {
                return slot;
            }
        }
        return -1;
    }

    private record Pending(long at, int attempt) {}
}
