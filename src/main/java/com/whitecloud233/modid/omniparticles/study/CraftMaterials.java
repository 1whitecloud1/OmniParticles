package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.item.ItemTossEvent;

/** The whole experimental stack belongs to the player's real save, never the demo book. */
final class CraftMaterials {
    private static final String SLOT = "omniparticles:study_stash";
    private CraftMaterials() {}

    static String name(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }

    static boolean ordinary(ItemStack stack) {
        if (stack.isEmpty() || stack.getCount() > stack.getMaxStackSize() || stack.hasTag()) return false;
        String id = name(stack);
        return id.startsWith("minecraft:") && !id.endsWith("shulker_box") && !id.endsWith("_bucket")
                && !id.endsWith("spawn_egg") && !id.endsWith("command_block") && !id.endsWith("bundle")
                && !id.endsWith("written_book") && !id.endsWith("filled_map")
                && !stack.save(new CompoundTag()).contains("ForgeCaps");
    }

    static boolean stored(ServerPlayer p) { return PlayerRecords.read(p).contains(SLOT); }

    static void stash(ServerPlayer p) {
        if (StudyProgress.demo(p) || StudyMarkers.practice(p)) { StudyMessages.tell(p, "craft.physical"); return; }
        if (!Growth.function(p, "minecraft:chest") || !Growth.function(p, "minecraft:crafting_table")) {
            StudyMessages.tell(p, "craft.functions");
            return;
        }
        if (stored(p)) { StudyMessages.tell(p, "craft.occupied"); return; }
        var inventory = p.getInventory();
        var held = p.getMainHandItem();
        if (!ordinary(held)) { StudyMessages.tell(p, "craft.ordinary"); return; }
        CompoundTag value = held.save(new CompoundTag());
        inventory.setItem(inventory.selected, ItemStack.EMPTY);
        PlayerRecords.edit(p).put(SLOT, value);
        inventory.setChanged();
        p.inventoryMenu.broadcastChanges();
        StudyMessages.tell(p, "craft.stored");
        StudyFacts.object(p, "stored", name(held));
    }

    static void take(ServerPlayer p) {
        // Recovery remains available if the room subsequently disables growth.
        if (!p.isAlive() || p.isRemoved() || p.isSpectator() || StudySpace.busy(p)) {
            StudyMessages.tell(p, "busy"); return;
        }
        if (StudyProgress.demo(p) || StudyMarkers.practice(p)) { StudyMessages.tell(p, "craft.physical"); return; }
        var root = PlayerRecords.read(p);
        ItemStack value = ItemStack.of(root.getCompound(SLOT));
        if (!ordinary(value)) { StudyMessages.tell(p, "craft.empty"); return; }
        int slot = p.getInventory().getFreeSlot();
        if (slot < 0) { StudyMessages.tell(p, "craft.full"); return; }
        // No partial Inventory.add: the only destination is a verified empty slot.
        root.remove(SLOT);
        p.getInventory().setItem(slot, value);
        p.getInventory().setChanged();
        p.inventoryMenu.broadcastChanges();
        StudyMessages.tell(p, "craft.withdrawn");
        StudyFacts.object(p, "withdrawn", name(value));
    }

    static void toss(ServerPlayer p) {
        if (StudyMarkers.practice(p) || StudyProgress.demo(p) && !p.isCreative()) {
            StudyMessages.tell(p, "craft.use_feed"); return;
        }
        if (StudyParcels.full(p)) { StudyMessages.tell(p, "craft.limit"); return; }
        ItemStack held = p.getMainHandItem();
        if (!ordinary(held) || !held.onDroppedByPlayer(p)) { StudyMessages.tell(p, "craft.ordinary"); return; }
        Vec3 at = p.position().add(0, .55, 0);
        if (!StudyParcels.clear(p, at, at)) { StudyMessages.tell(p, "craft.blocked"); return; }
        var inventory = p.getInventory();
        int slot = inventory.selected;
        int before = inventory.countItem(held.getItem());
        ItemStack one = inventory.removeItem(slot, 1);
        if (one.isEmpty()) return;
        boolean prime = StudyOffers.primed(p);
        var item = new ItemEntity(p.level(), at.x, at.y, at.z, one, 0, prime ? .25 : 0, prime ? .12 : 0);
        item.setThrower(p.getUUID());
        item.setPickUpDelay(12);
        // The same server toss event admits both this deliberate feed and normal Q drops.
        // Registration or transport failure after a spawn must NEVER trigger a refund.
        boolean spawned = !MinecraftForge.EVENT_BUS.post(new ItemTossEvent(item, p)) && p.serverLevel().addFreshEntity(item);
        if (!spawned && !item.isAddedToWorld() && !item.isRemoved() && item.getItem() == one
                && !one.isEmpty() && inventory.countItem(one.getItem()) < before) {
            inventory.add(one);
            StudyMessages.tell(p, "craft.toss_failed");
        }
        inventory.setChanged();
        p.inventoryMenu.broadcastChanges();
    }
}
