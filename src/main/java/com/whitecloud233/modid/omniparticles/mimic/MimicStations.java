package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import java.util.Map;
import java.util.WeakHashMap;

/** Portable stations are owned by the player. Never read a sampled BlockEntity. */
final class MimicStations {
    private static final Map<ServerPlayer, AbstractContainerMenu> OPEN = new WeakHashMap<>();
    private static final Map<ServerPlayer, Map<String,SimpleContainer>> OWNED = new WeakHashMap<>();
    private MimicStations() {}

    static void use(ServerPlayer player, String arg, OmniIntents.Phase phase) {
        if (phase != OmniIntents.Phase.TAP && phase != OmniIntents.Phase.PRESS) return;
        if (player.containerMenu != player.inventoryMenu || !player.isAlive()) return;
        var snapshot = MimicAppearance.block(MimicMemory.active(player), false);
        Block block = snapshot.getBlock();
        String kind = MimicBlockEffects.current(player);
        if (kind.isEmpty()) {
            MimicSampling.notify(player, MimicBlockKinds.of(snapshot).isEmpty()
                    ? "mimic.omniparticles.station.appearance" : "mimic.omniparticles.growth.facade");
            return;
        }
        if (MimicBlockEffects.act(player, kind, false)) return;
        openStation(player, block, kind);
    }

    static void secondary(ServerPlayer player, String arg, OmniIntents.Phase phase) {
        if ((phase != OmniIntents.Phase.PRESS && phase != OmniIntents.Phase.TAP) || player.containerMenu != player.inventoryMenu) return;
        var snapshot = MimicAppearance.block(MimicMemory.active(player), false);
        String kind = MimicBlockEffects.current(player);
        if (kind.isEmpty()) {
            MimicSampling.notify(player, MimicBlockKinds.of(snapshot).isEmpty()
                    ? "mimic.omniparticles.station.appearance" : "mimic.omniparticles.growth.facade");
            return;
        }
        if (StationVisitors.toggle(player,kind)) return;
        if (kind.equals("dropper") || kind.equals("dispenser")) openStation(player, snapshot.getBlock(),kind);
        else if (!MimicBlockEffects.act(player,kind,true)) MimicSampling.notify(player,"mimic.omniparticles.station.secondary");
    }

    static void openStation(ServerPlayer player, Block block, String kind) {
        openStation(player,player,block,kind);
    }

    static void openStation(ServerPlayer viewer, ServerPlayer player, Block block, String kind) {
        if (kind.isEmpty() || !kind.equals(MimicBlockEffects.current(player))) return;
        ContainerLevelAccess access = ContainerLevelAccess.create(player.serverLevel(), player.blockPosition());
        final ServerPlayer stationOwner = player;
        MenuConstructor factory;
        if (MimicProcessors.KINDS.contains(kind)) {
            factory = MimicProcessors.menu(player,kind);
        } else if (kind.equals("anvil")) {
            factory = (id, inv, owner) -> new AnvilMenu(id, inv, access) {
                @Override public boolean stillValid(Player viewer) { return available(viewer, stationOwner); }
            };
        } else if (block == Blocks.ENCHANTING_TABLE) {
            factory = (id, inv, owner) -> new EnchantmentMenu(id, inv, access) {
                @Override public boolean stillValid(Player viewer) { return available(viewer, stationOwner); }
            };
        } else if (block == Blocks.CHISELED_BOOKSHELF) {
            factory = limited(player,"chiseled_bookshelf",6,9,true);
        } else if (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST || block == Blocks.BARREL) {
            var container = owned(player, block == Blocks.BARREL ? "barrel" : "chest", 27);
            factory = (id, inv, owner) -> ChestMenu.threeRows(id, inv, container);
        } else if (block == Blocks.ENDER_CHEST) {
            factory = (id, inv, owner) -> new ChestMenu(MenuType.GENERIC_9x3,id,inv,viewer.getEnderChestInventory(),3) {
                @Override public boolean stillValid(Player user) { return available(user,stationOwner); }
            };
        } else if (block instanceof ShulkerBoxBlock) {
            var container = owned(player, "shulker_box", 27);
            factory = (id, inv, owner) -> new ShulkerBoxMenu(id, inv, container);
        } else if (block == Blocks.HOPPER) {
            var container = owned(player, "hopper", 5);
            factory = (id, inv, owner) -> new HopperMenu(id, inv, container);
        } else if (block == Blocks.DROPPER || block == Blocks.DISPENSER) {
            var container = owned(player, block == Blocks.DROPPER ? "dropper" : "dispenser", 9);
            factory = (id, inv, owner) -> new DispenserMenu(id, inv, container);
        } else if (block == Blocks.CRAFTING_TABLE) {
            factory = (id, inv, owner) -> new CraftingMenu(id, inv, access) {
                @Override public boolean stillValid(Player viewer) { return available(viewer, stationOwner); }
            };
        } else if (block == Blocks.STONECUTTER) {
            factory = (id, inv, owner) -> new StonecutterMenu(id, inv, access) {
                @Override public boolean stillValid(Player viewer) { return available(viewer, stationOwner); }
            };
        } else if (block == Blocks.LOOM) {
            factory = (id, inv, owner) -> new LoomMenu(id, inv, access) {
                @Override public boolean stillValid(Player viewer) { return available(viewer, stationOwner); }
            };
        } else if (block == Blocks.CARTOGRAPHY_TABLE) {
            factory = (id, inv, owner) -> new CartographyTableMenu(id, inv, access) {
                @Override public boolean stillValid(Player viewer) { return available(viewer, stationOwner); }
            };
        } else if (block == Blocks.GRINDSTONE) {
            factory = (id, inv, owner) -> new GrindstoneMenu(id, inv, access) {
                @Override public boolean stillValid(Player viewer) { return available(viewer, stationOwner); }
            };
        } else if (block == Blocks.SMITHING_TABLE) {
            factory = (id, inv, owner) -> new SmithingMenu(id, inv, access) {
                @Override public boolean stillValid(Player viewer) { return available(viewer, stationOwner); }
            };
        } else {
            MimicSampling.notify(player, "mimic.omniparticles.station.appearance");
            return;
        }
        open(viewer, factory, block.getName());
    }

    static boolean entityCargo(ServerPlayer player, CompoundTag form, MimicDefinitions.Species definition) {
        return JournalCargo.open(player,player,true);
    }

    private static MenuConstructor limited(ServerPlayer owner,String kind,int limit,int size,boolean booksOnly) {
        var storage=owned(owner,kind,size);
        return (id, inv, player) -> {
            ChestMenu menu = switch (size) {
                case 9 -> new ChestMenu(MenuType.GENERIC_9x1,id,inv,storage,1);
                case 18 -> new ChestMenu(MenuType.GENERIC_9x2,id,inv,storage,2);
                default -> ChestMenu.threeRows(id,inv,storage);
            };
            for (int i=0;i<size;i++) {
                if (i<limit&&!booksOnly) continue;
                Slot old=menu.getSlot(i);
                final boolean allowed=i<limit;
                Slot replacement=new Slot(storage,i,old.x,old.y) {
                    @Override public boolean mayPlace(ItemStack item) {
                        return allowed && (!booksOnly || item.is(net.minecraft.tags.ItemTags.BOOKSHELF_BOOKS));
                    }
                    @Override public boolean mayPickup(Player p) { return allowed || hasItem(); }
                    @Override public boolean isActive() { return allowed || hasItem(); }
                };
                replacement.index=old.index;
                menu.slots.set(i,replacement);
            }
            return menu;
        };
    }

    static boolean open(ServerPlayer player,MenuConstructor factory,net.minecraft.network.chat.Component label) {
        if (player.openMenu(new SimpleMenuProvider(factory,label)).isEmpty()) return false;
        OPEN.put(player,player.containerMenu);
        return true;
    }

    private static boolean available(Player viewer, ServerPlayer owner) {
        if (viewer!=owner) return StationVisitors.valid(viewer,owner);
        return owner.isAlive() && !owner.isSpectator() && !MimicBlockEffects.current(owner).isEmpty();
    }

    static SimpleContainer owned(ServerPlayer player, String kind, int size) {
        return OWNED.computeIfAbsent(player, p->new java.util.HashMap<>()).computeIfAbsent(kind+":"+size,
            id->load(player,kind,size));
    }

    private static SimpleContainer load(ServerPlayer player, String kind, int size) {
        var data = MimicMemory.stores(player);
        final ServerPlayer stationOwner = player;
        var inventory = new SimpleContainer(size) {
            @Override public boolean stillValid(Player viewer) { return available(viewer, stationOwner); }
        };
        var slots = NonNullList.withSize(size, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(data.getCompound(kind), slots, player.registryAccess());
        for (int i = 0; i < size; i++) inventory.setItem(i, slots.get(i));
        inventory.addListener(changed -> {
            for (int i = 0; i < size; i++) slots.set(i, changed.getItem(i));
            data.put(kind, ContainerHelper.saveAllItems(new CompoundTag(), slots, player.registryAccess()));
        });
        return inventory;
    }

    static void closed(ServerPlayer player, AbstractContainerMenu menu) { OPEN.remove(player,menu); }

    static void release(ServerPlayer player) {
        StationVisitors.revoke(player);
        JournalCargo.release(player);
        if (OPEN.remove(player) == player.containerMenu && !player.hasDisconnected())
            player.closeContainer();
    }

    static void logout(ServerPlayer player) { OWNED.remove(player); }
}
