package com.whitecloud233.modid.omniparticles.study;

import net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

/** Native harvest provenance. One broken block can fund one worker pickup OR one paid replant. */
@net.neoforged.fml.common.EventBusSubscriber(modid = "omniparticles")
public final class StudyHarvest {
    private static final Set<ServerPlayer> FARMS = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Map<BlockPos, Batch>> BREAKS = new WeakHashMap<>();
    private static final Map<ItemEntity, Drop> DROPS = new WeakHashMap<>();
    private static final int LIMIT = 256;
    private StudyHarvest() {}

    private record Crop(Item seed, Item produce) {}
    private static Crop crop(Block block) {
        if (block == Blocks.WHEAT) return new Crop(Items.WHEAT_SEEDS, Items.WHEAT);
        if (block == Blocks.BEETROOTS) return new Crop(Items.BEETROOT_SEEDS, Items.BEETROOT);
        if (block == Blocks.CARROTS) return new Crop(Items.CARROT, Items.CARROT);
        if (block == Blocks.POTATOES) return new Crop(Items.POTATO, Items.POTATO);
        return null;
    }

    /** Per-dimension flags survive a save/reload between acceleration and harvest. */
    static final class Accelerated extends SavedData {
        private final Set<Long> cells = new HashSet<>();
        static Accelerated load(CompoundTag tag, HolderLookup.Provider registries) {
            var data = new Accelerated();
            for (long key : tag.getLongArray("cells")) data.cells.add(key);
            return data;
        }
        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putLongArray("cells", cells.stream().mapToLong(Long::longValue).toArray());
            return tag;
        }
        boolean contains(BlockPos at) { return cells.contains(at.asLong()); }
        void flag(BlockPos at, boolean forced) {
            if (forced ? cells.add(at.asLong()) : cells.remove(at.asLong())) setDirty();
        }
    }
    private static Accelerated flags(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Accelerated::new, Accelerated::load), "omniparticles_accelerated_crops");
    }
    public static void accelerated(ServerLevel level, BlockPos at) {
        if (level.hasChunkAt(at) && crop(level.getBlockState(at).getBlock()) != null) flags(level).flag(at, true);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void assisted(BonemealEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getStack().is(Items.BONE_MEAL)
                && event.getState().getBlock() instanceof CropBlock plant && !plant.isMaxAge(event.getState())) {
            accelerated(level, event.getPos());
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void planted(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && crop(event.getPlacedBlock().getBlock()) != null
                && event.getBlockSnapshot().getState().isAir()) flags(level).flag(event.getPos(), false);
    }

    static final class Receipt {
        private final boolean replant;
        private boolean settled;
        Receipt(boolean replant) { this.replant = replant; }
        boolean claim(boolean planting) {
            if (settled || replant != planting) return false;
            settled = true;
            return true;
        }
    }

    private static final class Batch {
        final UUID owner;
        final BlockPos at;
        final Block block;
        final Crop crop;
        final long birth, until;
        final Receipt receipt;
        int drops;
        boolean verified;
        Batch(ServerPlayer p, BlockPos pos, Block block, Crop crop, boolean eligible) {
            owner = p.getUUID();
            at = pos.immutable();
            this.block = block;
            this.crop = crop;
            birth = p.level().getGameTime();
            until = birth + (crop == null ? 200 : 80);
            receipt = eligible ? new Receipt(crop != null && enabled(p)) : null;
        }
    }
    private static final class Drop {
        final Batch batch;
        final ItemStack stack;
        long picked = -1;
        Drop(Batch batch, ItemStack stack) { this.batch = batch; this.stack = stack.copy(); }
    }

    static boolean enabled(ServerPlayer p) { return FARMS.contains(p); }
    static void enable(ServerPlayer p, boolean on) {
        if (on) FARMS.add(p); else FARMS.remove(p);
        StudyMessages.tell(p, on ? "craft.farm_on" : "craft.farm_off");
    }
    static void clear(ServerPlayer p) {
        FARMS.remove(p);
        DROPS.values().removeIf(drop -> drop.batch.owner.equals(p.getUUID()));
        for (var rows : BREAKS.values()) rows.values().removeIf(batch -> batch.owner.equals(p.getUUID()));
    }

    private static boolean allowed(ServerPlayer p, BlockPos at) {
        var level = p.serverLevel();
        return StudyProgress.active(p) && !StudyProgress.demo(p) && !StudyMarkers.practice(p) && StudySpace.micro(p)
                && p.getAbilities().mayBuild && RoomRules.editTerrain(p) && p.position().distanceToSqr(Vec3.atCenterOf(at)) <= 36
                && level.hasChunkAt(at) && level.getWorldBorder().isWithinBounds(at)
                && level.mayInteract(p, at) && level.mayInteract(p, at.below());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void mined(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || event.getLevel() != p.serverLevel()) return;
        BlockPos at = event.getPos();
        Block block = event.getState().getBlock();
        Crop crop = crop(block);
        boolean forced = crop != null && flags(p.serverLevel()).contains(at);
        boolean eligible = !forced && (crop == null ? StudyProgress.active(p) && !StudyProgress.demo(p)
                && !StudyMarkers.practice(p) && StudySpace.micro(p) : ((CropBlock) block).isMaxAge(event.getState()) && allowed(p, at));
        if (!eligible && !forced) return;
        var rows = BREAKS.computeIfAbsent(p.serverLevel(), key -> new HashMap<>());
        if (rows.size() < LIMIT) rows.put(at.immutable(), new Batch(p, at, block, crop, eligible));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void spawned(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ItemEntity item)
                || event.loadedFromDisk() || DROPS.size() >= LIMIT) return;
        var rows = BREAKS.get(level);
        if (rows == null) return;
        Batch batch = rows.get(item.blockPosition());
        // 1.20.1 has no BlockDropsEvent. Match fresh Block.popResource spawns to this
        // exact block and game tick, then independently require a completed block removal.
        if (batch == null || batch.receipt == null || batch.birth != level.getGameTime()
                || item.getOwner() != null || !item.hasPickUpDelay() || item.getAge() != 0
                || batch.drops >= (batch.crop == null ? 12 : 8) || item.getItem().isEmpty()) return;
        Vec3 offset = item.getBoundingBox().getCenter().subtract(Vec3.atCenterOf(batch.at));
        if (Math.abs(offset.x) > .25 || Math.abs(offset.y) > .25 || Math.abs(offset.z) > .25) return;
        batch.drops++;
        DROPS.put(item, new Drop(batch, item.getItem()));
    }

    @SubscribeEvent
    public static void verify(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var rows = BREAKS.remove(level);
        if (rows != null) for (Batch batch : rows.values()) {
            if (!level.hasChunkAt(batch.at) || level.getBlockState(batch.at).is(batch.block)) continue;
            batch.verified = true;
            if (batch.crop != null) flags(level).flag(batch.at, false);
        }
        if (level.getGameTime() % 20 == 0) DROPS.entrySet().removeIf(e -> e.getKey().level() == level
                && (level.getGameTime() >= e.getValue().batch.until || !e.getValue().batch.verified));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void picked(ItemEntityPickupEvent.Post event) {
        if (!(event.getPlayer() instanceof ServerPlayer p)) return;
        ItemEntity actor = event.getItemEntity();
        Drop drop = DROPS.get(actor);
        if (drop == null) return;
        Batch batch = drop.batch;
        // The pickup event fires after adding to the inventory. A partial transfer,
        // merge or pickup by someone else permanently invalidates this actor.
        if (!batch.verified || !batch.owner.equals(p.getUUID()) || actor.level() != p.level()
                || p.level().getGameTime() >= batch.until || !actor.getItem().isEmpty()
                || !ItemStack.matches(event.getOriginalStack(), drop.stack)) {
            DROPS.remove(actor);
            return;
        }
        drop.picked = p.level().getGameTime();
    }

    /** Called after the worker's native playerTouch, not for unrelated scouting unlocks. */
    public static boolean workerCredit(ServerPlayer p, ItemEntity actor) {
        if (!StudyProgress.active(p)) return true;
        Drop drop = DROPS.get(actor);
        if (drop == null || drop.picked != p.level().getGameTime() || actor.isAlive() || actor.level() != p.level()
                || !drop.batch.owner.equals(p.getUUID()) || StudyProgress.demo(p) || StudyMarkers.practice(p)) return false;
        if (!drop.batch.receipt.claim(false)) return false;
        DROPS.remove(actor);
        return true;
    }

    static void tick(ServerPlayer p) {
        if (!enabled(p) || DROPS.isEmpty()) return;
        long now = p.level().getGameTime();
        var picked = new java.util.ArrayList<Batch>();
        DROPS.entrySet().removeIf(entry -> {
            Drop drop = entry.getValue();
            Batch batch = drop.batch;
            if (drop.picked < 0 || !batch.owner.equals(p.getUUID())) return false;
            ItemEntity actor = entry.getKey();
            if (batch.crop != null && drop.stack.is(batch.crop.produce) && actor.level() == p.level()
                    && actor.isRemoved() && now <= drop.picked + 2 && now < batch.until && batch.receipt.claim(true)) picked.add(batch);
            return true;
        });
        for (var batch : picked) replant(p, batch);
    }

    private static void replant(ServerPlayer p, Batch batch) {
        BlockPos at = batch.at;
        var level = p.serverLevel();
        if (!enabled(p) || !allowed(p, at) || !level.getBlockState(at).isAir()
                || !level.getBlockState(at.below()).is(Blocks.FARMLAND) || level.captureBlockSnapshots) return;
        for (ItemStack stack : p.getInventory().items) {
            if (!stack.is(batch.crop.seed) || !CraftMaterials.ordinary(stack)) continue;
            int before = stack.getCount();
            var hit = new BlockHitResult(Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false);
            // ItemStack.useOn consumes the real seed and runs Forge's place/cancel/rollback path.
            var result = stack.useOn(new UseOnContext(level, p, InteractionHand.MAIN_HAND, stack, hit));
            if (!result.consumesAction() || stack.getCount() != before - 1 || !level.getBlockState(at).is(batch.block)) return;
            p.getInventory().setChanged();
            p.inventoryMenu.broadcastChanges();
            int gained = ElementSurplus.creditAmbient(p, 20);
            StudyMessages.tell(p, "craft.replanted", gained);
            return;
        }
    }
}
