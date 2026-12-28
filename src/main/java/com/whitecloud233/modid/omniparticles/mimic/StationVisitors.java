package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.settings.PlayerRelations;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The owner shares one locked station, never their player inventory or their private ender chest.
 * A visitor uses a native menu and the server rechecks the live grant throughout the session. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class StationVisitors {
    private record Grant(ServerPlayer owner, Level level, BlockPos pos, String kind) {}
    private record Lease(Grant grant, AbstractContainerMenu menu) {}
    private static final Map<ServerPlayer, Grant> GRANTS = new HashMap<>();
    private static final Map<ServerPlayer, Lease> VISITS = new HashMap<>();
    private static final Set<String> STATIONS = Set.of(
            "crafting_table","anvil","enchanting_table","stonecutter","loom","cartography_table",
            "grindstone","smithing_table","chest","barrel","ender_chest","shulker_box","chiseled_bookshelf",
            "hopper","dropper","dispenser","jukebox","cauldron","composter");
    private StationVisitors() {}

    static boolean supported(String kind) {
        return STATIONS.contains(kind) || MimicProcessors.KINDS.contains(kind);
    }

    static boolean toggle(ServerPlayer owner, String kind) {
        if (!owner.isShiftKeyDown() || !MimicForms.locked(owner) || !supported(kind)) return false;
        if (GRANTS.containsKey(owner)) {
            revoke(owner);
            MimicSampling.notify(owner,"mimic.omniparticles.station.closed");
        } else {
            GRANTS.put(owner,new Grant(owner,owner.level(),owner.blockPosition().immutable(),kind));
            MimicSampling.notify(owner,"mimic.omniparticles.station.open");
        }
        return true;
    }

    private static boolean permitted(ServerPlayer viewer, Grant grant) {
        if (grant==null) return false;
        var owner=grant.owner();
        return GRANTS.get(owner)==grant && owner!=viewer && !owner.hasDisconnected() && !viewer.hasDisconnected()
                && owner.isAlive() && !owner.isRemoved() && !owner.isSpectator()
                && viewer.isAlive() && !viewer.isRemoved() && !viewer.isSpectator()
                && viewer.level()==grant.level() && owner.level()==grant.level()
                && owner.blockPosition().equals(grant.pos()) && MimicForms.locked(owner)
                && viewer.distanceToSqr(owner)<=20.25 && PlayerRelations.sameTeam(owner,viewer)
                && grant.kind().equals(MimicBlockEffects.current(owner)) && viewer.hasLineOfSight(owner);
    }

    static boolean valid(Player player, ServerPlayer owner) {
        if (!(player instanceof ServerPlayer viewer)) return false;
        var lease=VISITS.get(viewer);
        return lease!=null && lease.grant().owner()==owner && lease.menu()==viewer.containerMenu
                && permitted(viewer,lease.grant());
    }

    @SubscribeEvent public static void visit(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand()!=InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer viewer)
                || !(event.getTarget() instanceof ServerPlayer owner) || viewer.containerMenu!=viewer.inventoryMenu) return;
        var grant=GRANTS.get(owner);
        if (!permitted(viewer,grant)) return;
        // A direct-use station consumes the visitor's item, not the owner's hand.
        if (!MimicBlockEffects.visit(viewer,owner,grant.kind())) {
            var block=MimicAppearance.block(MimicMemory.active(owner),false).getBlock();
            MimicStations.openStation(viewer,owner,block,grant.kind());
            if (viewer.containerMenu==viewer.inventoryMenu) return;
            VISITS.put(viewer,new Lease(grant,viewer.containerMenu));
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    static void revoke(ServerPlayer owner) {
        if (GRANTS.remove(owner)==null) return;
        for (var guest:List.copyOf(VISITS.keySet())) {
            var lease=VISITS.get(guest);
            if (lease!=null && lease.grant().owner()==owner) close(guest);
        }
    }

    private static void close(ServerPlayer viewer) {
        var lease=VISITS.remove(viewer);
        if (lease!=null && viewer.containerMenu==lease.menu() && !viewer.hasDisconnected()) viewer.closeContainer();
    }

    @SubscribeEvent public static void menuClosed(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer)) return;
        var lease=VISITS.get(viewer);
        if (lease!=null && lease.menu()==event.getContainer()) VISITS.remove(viewer);
        MimicStations.closed(viewer,event.getContainer());
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        var lease=VISITS.get(player);
        if (lease!=null && !valid(player,lease.grant().owner())) close(player);
        if (GRANTS.containsKey(player) && !MimicForms.locked(player)) revoke(player);
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) { revoke(p); VISITS.remove(p); }
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) { revoke(p); close(p); }
    }
    @SubscribeEvent public static void stop(ServerStoppingEvent event) { GRANTS.clear();VISITS.clear(); }
}
