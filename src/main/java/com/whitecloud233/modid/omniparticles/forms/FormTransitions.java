package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Validates the whole transition at the current position before changing form or spending resources. */
final class FormTransitions {
    private FormTransitions() {}

    static boolean nativeForm(ServerPlayer player, MorphState before, MorphState next) {
        if (next.scale() != 1f || !next.style().isEmpty()) return false;
        if (!player.isAlive() || before.nativeBody()) return true;
        if (player.isPassenger() && !(player.getVehicle() instanceof ParticleBoat)) return true;
        // Never force the standing box into a one-block opening. The requested
        // exit remains available as soon as the player reaches safe clearance.
        return FormDimensions.clear(player, next);
    }

    static boolean base(ServerPlayer player, MorphState before, MorphState next) {
        BaseForm form = BaseForm.byId(next.form());
        return form != null && BaseForm.MANUAL_SIZES.contains(next.scale()) && form.acceptsStyle(next.style())
                && (!player.isPassenger() || player.getVehicle() == FormBoats.boat(player))
                && FormDimensions.clear(player, next);
    }

    static boolean boat(ServerPlayer player, MorphState before, MorphState next) {
        return next.scale() == 1f && next.style().isEmpty()
                && FormBoats.boat(player) != null && player.getVehicle() == FormBoats.boat(player);
    }

    static boolean leave(ServerPlayer player, MorphState before, MorphState next) {
        if (FormMotion.transiting(player) && !next.nativeBody()
                && (!before.form().equals(next.form()) || before.scale() != next.scale())) return false;
        if (before.form().equals(next.form())) return true;
        if (Forms.BOAT.equals(before.form()) && !FormBoats.mayLeave(player)) return false;
        return !player.isRemoved();
    }

    static boolean select(ServerPlayer player, String id) {
        MorphState state = MorphSessions.current(player);
        if (state.form().equals(id)) return true;
        if (Forms.BOAT.equals(id)) {
            if (!FormBoats.spawn(player)) {
                Forms.notice(player, "boat_needs_water");
                return false;
            }
            if (MorphSessions.transition(player, id, 1f, "")) return true;
            FormBoats.release(player);
            return false;
        }

        BaseForm form = BaseForm.byId(id);
        if (form == null || !Growth.require(player, id)) return false;
        float manual = BaseForm.byId(state.form()) != null ? state.scale() : 1f;
        int charge = 0;
        if (form == BaseForm.PUDDLE) {
            if (player.level().dimension() == Level.NETHER) {
                Forms.notice(player, "puddle_hot");
                return false;
            }
            // Expanded survival includes dry film in its single body quote. Legacy still buys film only.
            if (!Growth.enabled(player) && !RoomRules.party(player) && !freePuddle(player)) charge = 4;
        }
        boolean wasBoat = Forms.BOAT.equals(state.form());
        if (wasBoat && !FormBoats.mayLeave(player)) {
            Forms.notice(player, "boat_wait_passenger");
            return false;
        }
        MorphState requested = new MorphState(id, manual, form.initialStyle(), state.since());
        if (!base(player, state, requested)) {
            Forms.notice(player, "no_room");
            return false;
        }
        if (charge != 0 && !MorphResources.spend(player, charge)) {
            Forms.notice(player, "puddle_mass");
            return false;
        }
        try {
            if (MorphSessions.transition(player, id, manual, form.initialStyle())) return true;
        } catch (RuntimeException failure) {
            // Once the authoritative body is committed, do not refund merely
            // because an observer's update raised an exception.
            if (!MorphSessions.current(player).form().equals(id) && charge != 0) MorphResources.refund(player, charge);
            throw failure;
        }
        if (charge != 0) MorphResources.refund(player, charge);
        return false;
    }

    static boolean style(ServerPlayer player, String style) {
        MorphState current = MorphSessions.current(player);
        if (current.style().equals(style)) return true;
        return MorphSessions.transition(player, current.form(), current.scale(), style);
    }

    static void cycle(ServerPlayer player) {
        MorphState current = MorphSessions.current(player);
        if (BaseForm.byId(current.form()) == null) {
            Forms.notice(player, "size_base_only");
            return;
        }
        int index = BaseForm.MANUAL_SIZES.indexOf(current.scale());
        float next = BaseForm.MANUAL_SIZES.get((index + 1) % BaseForm.MANUAL_SIZES.size());
        if (next != 1f && !Growth.known(player, next < 1f ? "small" : "big")) {
            if (next < 1f && Growth.known(player, "big")) next = 2f;
            else if (current.scale() != 1f) next = 1f;
            else { Growth.require(player, next < 1f ? "small" : "big"); return; }
        }
        if (!Growth.resize(player, next)) return;
        if (!MorphSessions.transition(player, current.form(), next, current.style())) {
            Forms.notice(player, "no_room");
        }
    }

    static boolean freePuddle(ServerPlayer player) {
        Level level = player.level();
        BlockPos point = player.blockPosition();
        if (player.isCreative() || level.isRainingAt(point)) return true;
        if (water(level, point) || water(level, point.below())) return true;
        for (Direction face : Direction.Plane.HORIZONTAL) {
            if (water(level, point.relative(face))) return true;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var item = player.getInventory().getItem(i);
            if (item.is(Items.WATER_BUCKET) || item.is(Items.POTION) && item.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) {
                return true;
            }
        }
        return false;
    }

    private static boolean water(Level level, BlockPos at) {
        return level.hasChunkAt(at) && level.getFluidState(at).is(FluidTags.WATER);
    }

    static void place(ServerPlayer player, Vec3 point) {
        player.teleportTo(point.x, point.y, point.z);
        FormPhysics.motion(player, Vec3.ZERO);
    }
}
