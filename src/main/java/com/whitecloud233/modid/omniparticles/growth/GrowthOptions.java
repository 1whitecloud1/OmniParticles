package com.whitecloud233.modid.omniparticles.growth;

import com.whitecloud233.modid.omniparticles.combat.Mobility;
import com.whitecloud233.modid.omniparticles.combat.PointTransfer;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The UI can propose a slot or item type, never an inventory stack, catalog entry or fact. */
final class GrowthOptions {
    private record HandIn(String key, int slot, ItemStack before, long until) {}
    private record Preparation(List<String> slots, Vec3 point, ResourceKey<Level> dim, long due) {}
    private HandIn confirm;
    private Preparation pending;
    private int goal;
    private long restedAt;

    void fought(long now) { restedAt = now + GrowthRules.COMBAT_TICKS; }
    boolean rested(long now) { return now >= restedAt; }

    boolean command(ServerPlayer p, GrowthProfile profile, String[] words) {
        if (words.length == 0) return false;
        String key = words[0];
        String value = words.length > 1 ? words[1] : "";
        switch (key) {
            case "handin" -> {
                if (words.length != 2) return false;
                Item item = switch (value) {
                    case "paper" -> Items.PAPER;
                    case "ribbon" -> Items.STRING;
                    case "cobble" -> Items.COBBLESTONE;
                    default -> null;
                };
                if (item == null) return false;
                handIn(p, profile, value, item, item == Items.COBBLESTONE ? 4 : 1);
            }
            case "exhibit" -> {
                if (words.length != 1) return false;
                exhibit(p, profile);
            }
            case "slot" -> {
                if (words.length != 3 || value.length() != 1 || "123".indexOf(value) < 0) return false;
                choose(p, profile, value.charAt(0) - '1', words[2].equals("off") ? "" : words[2]);
            }
            case "reserve" -> {
                if (words.length != 2 || value.length() > 2) return false;
                int reserve;
                try { reserve = Integer.parseInt(value); }
                catch (NumberFormatException invalid) { return false; }
                if (!GrowthRules.RESERVES.contains(reserve) || !value.equals(Integer.toString(reserve))) return false;
                profile.data.putInt(key, reserve);
                Growth.tell(p, "saved");
            }
            case "allow_auto", "manual_function", "scan_only" -> {
                if (words.length != 2 || !value.equals("on") && !value.equals("off")) return false;
                profile.data.putBoolean(key, value.equals("on"));
                Growth.tell(p, "saved");
            }
            case "goal" -> {
                if (words.length != 1) return false;
                for (int i = 0; i < GrowthRules.GOALS.size(); i++) {
                    String next = GrowthRules.GOALS.get(goal);
                    goal = (goal + 1) % GrowthRules.GOALS.size();
                    if (!profile.known(next)) {
                        Growth.tell(p, "require." + next);
                        return true;
                    }
                }
                Growth.tell(p, "complete");
            }
            default -> { return false; }
        }
        return true;
    }

    private void handIn(ServerPlayer p, GrowthProfile profile, String key, Item item, int amount) {
        HandIn previous = confirm;
        confirm = null;
        if (profile.known(key)) { Growth.tell(p, "handin.done"); return; }
        int slot = p.getInventory().selected;
        ItemStack held = p.getMainHandItem();
        if (slot < 0 || slot >= 9 || !held.is(item) || held.getCount() < amount || p.containerMenu != p.inventoryMenu) {
            Growth.tell(p, "handin.hold", amount, item.getDescription());
            return;
        }
        long now = p.level().getGameTime();
        if (previous == null || now >= previous.until || slot != previous.slot || !key.equals(previous.key)
                || !ItemStack.matches(previous.before, held)) {
            confirm = new HandIn(key, slot, held.copy(), now + GrowthRules.CONFIRM_TICKS);
            Growth.tell(p, "handin.confirm", amount, item.getDescription());
            return;
        }
        // Player inventory and PlayerPersisted are serialized in the same save. No second store or
        // asynchronous write can interleave the debit and fact on the server thread.
        held.shrink(amount);
        p.getInventory().setChanged();
        profile.record(p, key);
        if (key.equals("cobble") && !profile.known("stone") && !profile.known("wall_hit")) Growth.tell(p, "handin.accepted");
        p.inventoryMenu.broadcastChanges();
    }

    private void exhibit(ServerPlayer p, GrowthProfile profile) {
        ItemStack held = p.getMainHandItem();
        String id = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        var contents = held.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        if (held.is(Items.WATER_BUCKET) || held.is(Items.POTION) && contents.is(Potions.WATER)) {
            if (profile.known("puddle")) Growth.tell(p, "handin.done");
            else profile.record(p, "puddle");
        } else if (!held.isEmpty() && profile.observed.getBoolean(id)) {
            profile.functions.putBoolean(id, true);
            Growth.tell(p, "exhibit.function", held.getHoverName());
        } else if (!held.isEmpty() && GrowthRules.plant(id)) {
            Growth.tell(p, "exhibit.plant");
            profile.record(p, "plant");
        } else Growth.tell(p, "exhibit.invalid");
    }

    private String blocked(ServerPlayer p, long now) {
        var state = MorphSessions.current(p);
        if (!(state.nativeBody() || state.form().equals("human")) || state.scale() != 1f) return "slot.human";
        if (!rested(now) || p.isPassenger() || p.isVehicle() || p.isSleeping() || p.isChangingDimension()
                || Forms.transiting(p) || Forms.externalMotion(p) || Mobility.scouting(p)
                || PointTransfer.flying(p) || PointTransfer.aiming(p)) return "slot.busy";
        return GrowthMotion.grounded(p) ? "" : "slot.ground";
    }

    private void choose(ServerPlayer p, GrowthProfile profile, int index, String target) {
        long now = p.level().getGameTime();
        String issue = blocked(p, now);
        if (!issue.isEmpty()) { Growth.tell(p, issue); return; }
        if (!GrowthRules.validSlot(target) || !target.isEmpty() && !profile.choices(p).contains(target)) {
            Growth.tell(p, "slot.locked");
            return;
        }
        var slots = GrowthRules.swap(pending == null ? profile.slots() : pending.slots, index, target);
        if (slots.equals(profile.slots())) { pending = null; Growth.tell(p, "slot.unchanged"); return; }
        pending = new Preparation(slots, p.position(), p.level().dimension(), now + GrowthRules.PREPARE_TICKS);
        Growth.tell(p, "slot.wait");
    }

    void tick(ServerPlayer p, GrowthProfile profile, long now) {
        if (confirm != null && now >= confirm.until) confirm = null;
        if (pending == null) return;
        String issue = blocked(p, now);
        if (pending.dim != p.level().dimension() || p.position().distanceToSqr(pending.point) > .01) issue = "slot.moved";
        if (issue.isEmpty() && now < pending.due) return;
        var slots = pending.slots;
        pending = null;
        if (!issue.isEmpty()) { Growth.tell(p, issue); return; }
        var allowed = profile.choices(p);
        if (slots.stream().anyMatch(s -> !s.isEmpty() && !allowed.contains(s))) {
            Growth.tell(p, "slot.locked");
            return;
        }
        profile.prepare(slots);
        Growth.tell(p, "slot.prepared");
    }
}
