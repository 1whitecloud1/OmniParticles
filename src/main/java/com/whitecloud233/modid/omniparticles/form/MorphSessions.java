package com.whitecloud233.modid.omniparticles.form;

import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.network.OmniNetwork;
import com.whitecloud233.modid.omniparticles.persistence.MorphRecord;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

/** Owns the server's live form and persistence boundary. All calls run on the server thread. */
public final class MorphSessions {
    private static final Map<ServerPlayer, Live> LIVE = new WeakHashMap<>();
    private static final Map<String, TransitionRule> RULES = new HashMap<>();
    private static final ArrayList<TransitionRule> GUARDS = new ArrayList<>();
    private static final ArrayList<Consumer<Change>> LISTENERS = new ArrayList<>();

    static {
        registerRule("native", (player, before, candidate) -> candidate.scale() == 1f);
        registerRule("human", (player, before, candidate) ->
                candidate.scale() == 1f || candidate.scale() == .35f || candidate.scale() == 2f);
    }

    private MorphSessions() {}

    @FunctionalInterface
    public interface TransitionRule {
        boolean allow(ServerPlayer player, MorphState before, MorphState candidate);
    }

    public record Change(ServerPlayer player, MorphState before, MorphState after) {}

    public static void registerRule(String form, TransitionRule rule) {
        RULES.put(form, rule);
    }

    public static void registerGuard(TransitionRule rule) {
        GUARDS.add(rule);
    }

    public static void listen(Consumer<Change> listener) {
        LISTENERS.add(listener);
    }

    public static MorphState current(ServerPlayer player) {
        Live row = LIVE.get(player);
        return row == null ? MorphState.DEFAULT : row.value;
    }

    public static boolean transition(ServerPlayer player, String form, float scale, String style) {
        if (!MorphState.valid(form, scale, style)) {
            return false;
        }
        Live row = LIVE.computeIfAbsent(player, p -> new Live());
        MorphState candidate = new MorphState(form, scale, style, player.serverLevel().getGameTime());
        if (!allowed(player, row.value, candidate)) {
            return false;
        }
        return Growth.change(player, row.value, candidate, () -> {
            row.restoreAt = -1;
            MorphRecord.write(player, candidate);
            update(player, row, candidate);
            return true;
        });
    }

    public static void joined(ServerPlayer player) {
        Live row = LIVE.computeIfAbsent(player, p -> new Live());
        row.restoreAt = player.serverLevel().getGameTime() + 2;
        syncTo(player, player);
    }

    public static void arrived(ServerPlayer player) {
        OmniIntents.newContext(player);
        Live row = LIVE.computeIfAbsent(player, p -> new Live());
        update(player, row, MorphState.DEFAULT);
        joined(player);
    }

    public static void died(ServerPlayer player) {
        OmniIntents.cancelHeld(player);
        MorphRecord.died(player);
        Live row = LIVE.get(player);
        if (row != null) {
            row.restoreAt = -1;
            update(player, row, MorphState.DEFAULT);
        }
    }

    public static void disconnected(ServerPlayer player) {
        OmniIntents.disconnected(player);
        Live row = LIVE.remove(player);
        if (row != null && !row.value.nativeBody()) {
            Change change = new Change(player, row.value, MorphState.DEFAULT);
            LISTENERS.forEach(listener -> listener.accept(change));
        }
    }

    public static void tick(ServerPlayer player) {
        Live row = LIVE.get(player);
        long tick = player.serverLevel().getGameTime();
        if (row == null || row.restoreAt < 0 || tick < row.restoreAt || !player.isAlive()) {
            return;
        }
        MorphState record = MorphRecord.read(player);
        if (record.nativeBody()) {
            row.restoreAt = -1;
            return;
        }
        MorphState permitted = Growth.resume(player, record);
        MorphState candidate = new MorphState(permitted.form(), permitted.scale(), permitted.style(), tick);
        if (allowed(player, row.value, candidate)) {
            row.restoreAt = -1;
            if (permitted != record) MorphRecord.write(player, permitted);
            update(player, row, candidate);
        } else {
            // At a cramped destination or with a missing content extension, preserve the
            // requested shape without moving the player, loading chunks or overriding items.
            row.restoreAt = tick + 20;
        }
    }

    public static void tracking(ServerPlayer watcher, Entity entity) {
        if (entity instanceof ServerPlayer player) {
            syncTo(watcher, player);
        }
    }

    private static boolean allowed(ServerPlayer player, MorphState before, MorphState candidate) {
        if (player.isRemoved() || (!candidate.nativeBody() && (!player.isAlive() || player.isSpectator()))) {
            return false;
        }
        TransitionRule rule = RULES.get(candidate.form());
        return rule != null && rule.allow(player, before, candidate)
                && GUARDS.stream().allMatch(guard -> guard.allow(player, before, candidate));
    }

    private static void update(ServerPlayer player, Live row, MorphState candidate) {
        MorphState before = row.value;
        if (before.samePose(candidate)) {
            return;
        }
        row.value = candidate;
        row.revision++;
        player.refreshDimensions();
        Change change = new Change(player, before, candidate);
        LISTENERS.forEach(listener -> listener.accept(change));
        OmniNetwork.broadcast(player, row.value, row.revision);
    }

    private static void syncTo(ServerPlayer watcher, ServerPlayer player) {
        Live row = LIVE.get(player);
        OmniNetwork.sendState(watcher, player, row == null ? MorphState.DEFAULT : row.value,
                row == null ? 0L : row.revision);
    }

    private static final class Live {
        private MorphState value = MorphState.DEFAULT;
        private long revision;
        private long restoreAt = -1;
    }
}
