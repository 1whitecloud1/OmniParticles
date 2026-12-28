package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.settings.PlayerRelations;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.SubscribeEvent;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Consent and server-side navigation for a moving block-form station. */
@net.neoforged.fml.common.EventBusSubscriber(modid = "omniparticles")
public final class MimicNavigation {
    private static final String LODESTONE = "lodestone", ANCHOR = "respawn_anchor";
    private static final String COMPASS = "omniparticles:mobile_compass", BINDING = "omniparticles:mobile_anchor";
    private static final Map<ServerPlayer,String> SHARED = new WeakHashMap<>();
    private static final Map<ServerPlayer,UUID> RESPAWNING = new WeakHashMap<>();

    private MimicNavigation() {}

    static void toggleShared(ServerPlayer owner, String kind) {
        if (!kind.equals(MimicBlockEffects.current(owner))) return;
        boolean enable = !kind.equals(SHARED.get(owner));
        if (enable) SHARED.put(owner, kind); else SHARED.remove(owner);
        MimicSampling.notify(owner, enable ? "mimic.omniparticles.station.share" : "mimic.omniparticles.station.private");
    }

    static void clearSharing(ServerPlayer owner) {
        SHARED.remove(owner);
    }

    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clearSharing(player);
    }

    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clearSharing(player);
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer owner
                && visit(viewer,owner,event.getHand())) {
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    static boolean visit(ServerPlayer viewer, ServerPlayer owner, InteractionHand hand) {
        if (owner == viewer || !viewer.isAlive() || viewer.distanceToSqr(owner) > 16
                || viewer.serverLevel() != owner.serverLevel() || !viewer.hasLineOfSight(owner)) return false;
        String kind = SHARED.get(owner);
        if (kind == null || !eligible(owner,viewer,kind) || hand != InteractionHand.MAIN_HAND) return false;
        if (kind.equals(LODESTONE) && viewer.getItemInHand(hand).is(Items.COMPASS)) {
            bindCompass(viewer,owner,hand);
            return true;
        }
        if (kind.equals(ANCHOR) && viewer.isShiftKeyDown() && viewer.getMainHandItem().isEmpty()
                && viewer.getOffhandItem().isEmpty()) {
            bindAnchor(viewer,owner);
            return true;
        }
        return false;
    }

    private static boolean eligible(ServerPlayer owner, ServerPlayer viewer, String kind) {
        return owner != null && owner.isAlive() && kind.equals(MimicBlockEffects.current(owner))
                && owner != viewer && !owner.getUUID().equals(viewer.getUUID())
                && !owner.isSpectator() && !viewer.isSpectator() && !owner.isRemoved() && !viewer.isRemoved()
                && kind.equals(SHARED.get(owner)) && PlayerRelations.sameTeam(owner,viewer);
    }

    private static void bindCompass(ServerPlayer viewer, ServerPlayer owner, InteractionHand hand) {
        ItemStack compass = viewer.getItemInHand(hand);
        if (!compass.is(Items.COMPASS) || compass.getCount()!=1) {
            MimicSampling.notify(viewer,"mimic.omniparticles.compass.single");
            return;
        }
        if (compass.has(DataComponents.LODESTONE_TRACKER)) {
            MimicSampling.notify(viewer,"mimic.omniparticles.compass.bound");
            return;
        }
        if (!owner.serverLevel().hasChunkAt(owner.blockPosition())) return;
        var data=new CompoundTag();
        data.putUUID("Owner",owner.getUUID());
        data.putUUID("Viewer",viewer.getUUID());
        data.putString("Dimension",owner.level().dimension().location().toString());
        CustomData.update(DataComponents.CUSTOM_DATA, compass, tag -> tag.put(COMPASS, data));
        MimicSampling.notify(viewer,"mimic.omniparticles.compass.success");
    }

    private static final String[] BEARINGS={"↑","↗","→","↘","↓","↙","←","↖"};

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer)
                || viewer.tickCount%10!=0 || showBearing(viewer,viewer.getMainHandItem())) return;
        showBearing(viewer,viewer.getOffhandItem());
    }

    /** The compass never stores the owner's coordinates; only the approved player sees a live bearing. */
    private static boolean showBearing(ServerPlayer viewer, ItemStack compass) {
        if (!compass.is(Items.COMPASS)) return false;
        var item=compass.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!item.contains(COMPASS,Tag.TAG_COMPOUND)) return false;
        if (compass.has(DataComponents.LODESTONE_TRACKER)) {
            CustomData.update(DataComponents.CUSTOM_DATA, compass, tag -> tag.remove(COMPASS));  // A later, explicit vanilla binding takes precedence.
            return false;
        }
        var data=item.getCompound(COMPASS);
        if (!data.hasUUID("Owner") || !data.hasUUID("Viewer") || !data.getUUID("Viewer").equals(viewer.getUUID())) return false;
        var owner=viewer.serverLevel().getServer().getPlayerList().getPlayer(data.getUUID("Owner"));
        if (!eligible(owner,viewer,LODESTONE) || owner.serverLevel()!=viewer.serverLevel()
                || !owner.level().dimension().location().toString().equals(data.getString("Dimension"))
                || !owner.serverLevel().hasChunkAt(owner.blockPosition())) {
            if (viewer.tickCount%40==0) viewer.displayClientMessage(Component.translatable("mimic.omniparticles.compass.unavailable"),true);
            return true;
        }
        double x=owner.getX()-viewer.getX(), z=owner.getZ()-viewer.getZ();
        double bearing=Math.toDegrees(Math.atan2(-x,z))-viewer.getYRot();
        var arrow=x*x+z*z<1 ? "◆" : BEARINGS[(int)Math.floorMod(Math.round(bearing/45),8L)];
        viewer.displayClientMessage(Component.translatable("mimic.omniparticles.compass.bearing", arrow),true);
        return true;
    }

    @SubscribeEvent
    public static void unbindCompass(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown()) return;
        var stack = event.getItemStack();
        if (stack.is(Items.COMPASS) && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(COMPASS)) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(COMPASS));
            MimicSampling.notify(p,"mimic.omniparticles.compass.clear");
        }
    }

    private static CompoundTag bindings(ServerPlayer p) {
        var data = p.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG,Tag.TAG_COMPOUND))
            data.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }

    private static CompoundTag existingBindings(ServerPlayer p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }

    private static void bindAnchor(ServerPlayer viewer, ServerPlayer owner) {
        if (!owner.serverLevel().dimensionType().respawnAnchorWorks() || MimicMemory.traits(owner).getInt("Anchor") < 1
                || safeLanding(viewer,owner) == null) {
            MimicSampling.notify(viewer,"mimic.omniparticles.anchor.charge");
            return;
        }
        var mark = new CompoundTag();
        mark.putUUID("Owner",owner.getUUID());
        mark.putString("Dimension",owner.level().dimension().location().toString());
        bindings(viewer).put(BINDING,mark);
        MimicSampling.notify(viewer,"mimic.omniparticles.anchor.success");
    }

    @SubscribeEvent
    public static void unbindAnchor(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("omni_unbind_anchor").executes(ctx -> {
            var viewer = ctx.getSource().getPlayerOrException();
            existingBindings(viewer).remove(BINDING);
            RESPAWNING.remove(viewer);
            MimicSampling.notify(viewer,"mimic.omniparticles.anchor.clear");
            return 1;
        }));
    }

    @SubscribeEvent
    public static void captureAnchor(PlayerEvent.Clone event) {
        if (!event.isWasDeath() || !(event.getOriginal() instanceof ServerPlayer original)
                || !(event.getEntity() instanceof ServerPlayer viewer)) return;
        // Vanilla may already have used up one charge at the original checkpoint.
        BlockPos checkpoint=original.getRespawnPosition();
        ServerLevel checkpointLevel=original.serverLevel().getServer().getLevel(original.getRespawnDimension());
        if (checkpoint!=null && checkpointLevel!=null && checkpointLevel.hasChunkAt(checkpoint)
                && checkpointLevel.getBlockState(checkpoint).is(Blocks.RESPAWN_ANCHOR)) return;
        var mark = existingBindings(original).getCompound(BINDING);
        if (mark.hasUUID("Owner") && original.level().dimension().location().toString().equals(mark.getString("Dimension")))
            RESPAWNING.put(viewer,mark.getUUID("Owner"));
    }

    @SubscribeEvent
    public static void arriveAtAnchor(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer)) return;
        UUID id=RESPAWNING.remove(viewer);
        if (id==null || event.isEndConquered()) return;
        var mark=existingBindings(viewer).getCompound(BINDING);
        var owner=viewer.serverLevel().getServer().getPlayerList().getPlayer(id);
        if (!mark.hasUUID("Owner") || !mark.getUUID("Owner").equals(id) || !eligible(owner,viewer,ANCHOR)
                || !owner.level().dimension().location().toString().equals(mark.getString("Dimension"))
                || !owner.serverLevel().dimensionType().respawnAnchorWorks()) return;
        var memo=MimicMemory.traits(owner);
        int charge=memo.getInt("Anchor");
        if (charge<1) return;
        BlockPos dest=safeLanding(viewer,owner);
        if (dest==null) return;
        viewer.teleportTo(owner.serverLevel(),dest.getX()+.5,dest.getY(),dest.getZ()+.5,viewer.getYRot(),viewer.getXRot());
        if (viewer.serverLevel()==owner.serverLevel() && viewer.blockPosition().equals(dest))
            memo.putInt("Anchor", Math.max(0,memo.getInt("Anchor")-1));
    }

    private static BlockPos safeLanding(ServerPlayer viewer,ServerPlayer owner) {
        ServerLevel level=owner.serverLevel();
        BlockPos center=owner.blockPosition();
        if (!owner.onGround() || !level.hasChunkAt(center)) return null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p=center.relative(d), below=p.below();
            if (level.isOutsideBuildHeight(below) || level.isOutsideBuildHeight(p.above()) || !level.hasChunkAt(p)
                    || !level.getWorldBorder().isWithinBounds(p) || !level.mayInteract(viewer,p)
                    || !level.isEmptyBlock(p) || !level.isEmptyBlock(p.above())) continue;
            var ground=level.getBlockState(below);
            if (!ground.isFaceSturdy(level,below,Direction.UP) || ground.is(Blocks.MAGMA_BLOCK)
                    || ground.is(Blocks.CACTUS) || !ground.getFluidState().isEmpty()) continue;
            var box=new AABB(p.getX()+.2,p.getY(),p.getZ()+.2,p.getX()+.8,p.getY()+1.8,p.getZ()+.8);
            if (level.noCollision(viewer,box)) return p;
        }
        return null;
    }
}
