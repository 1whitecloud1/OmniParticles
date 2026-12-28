package com.whitecloud233.modid.omniparticles.growth;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;

/** Server-thread boundary for the survival account. Demo actions never write survival evidence. */
public final class Growth {
    private static final Map<ServerPlayer, Session> LIVE = new WeakHashMap<>();
    private static final class Session {
        final GrowthProfile profile;
        final GrowthOptions options = new GrowthOptions();
        final GrowthMotion motion = new GrowthMotion();
        final GrowthUpkeep upkeep = new GrowthUpkeep();
        final GrowthOrders orders;
        boolean reconciling;

        Session(ServerPlayer player) {
            profile = GrowthProfile.open(player);
            orders = new GrowthOrders(profile);
            if (profile == null) tell(player, "unreadable");
        }
    }

    private Growth() {}

    public static void install() {
        var forge = MinecraftForge.EVENT_BUS;
        forge.addListener(Growth::joined);
        forge.addListener(EventPriority.HIGHEST, Growth::start);
        forge.addListener(EventPriority.LOWEST, Growth::end);
        forge.addListener(EventPriority.LOWEST, Growth::fought);
        forge.addListener(Growth::leave);
        forge.addListener(Growth::dimension);
        forge.addListener(Growth::stop);
        MorphSessions.listen(change -> {
            var session = LIVE.get(change.player());
            if (session != null && !change.before().form().equals(change.after().form())) {
                session.motion.reset();
                session.orders.changed();
            }
        });
    }

    static void tell(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable("growth.omniparticles." + key, args), true);
    }

    private static Session session(ServerPlayer p) { return LIVE.computeIfAbsent(p, Session::new); }

    public static boolean enabled(ServerPlayer p) {
        return RoomRules.growth(p) && !RoomRules.party(p) && session(p).profile != null;
    }

    public static boolean known(ServerPlayer p, String key) {
        return key == null || !enabled(p) || session(p).profile.known(key);
    }

    public static boolean require(ServerPlayer p, String key) {
        if (known(p, key)) return true;
        tell(p, "require." + (GrowthRules.GOALS.contains(key) ? key : key.startsWith("boss|") ? "boss" : "unknown"));
        return false;
    }

    public static void unlock(ServerPlayer p, String key) {
        if (key == null || key.isEmpty() || !enabled(p) || p.isSpectator()) return;
        var s = session(p);
        if (!s.reconciling && usable(p, MorphSessions.current(p))) s.profile.record(p, key);
    }

    public static int organLimit(ServerPlayer p) {
        return enabled(p) ? GrowthRules.organs(session(p).profile.known()) : 3;
    }

    public static boolean command(ServerPlayer p, String[] words) {
        if (!enabled(p) || !p.isAlive() || p.isRemoved() || p.isSpectator()) return false;
        var s = session(p);
        return s.options.command(p, s.profile, words);
    }

    public static CompoundTag snapshot(ServerPlayer p) {
        return enabled(p) ? session(p).profile.snapshot() : new CompoundTag();
    }

    /** Only for an explicit owner request, never for a HUD tick. */
    public static List<String> choices(ServerPlayer p) {
        return enabled(p) ? session(p).profile.choices(p) : List.of();
    }

    public static void scannedBlock(ServerPlayer p, BlockState state, boolean functional) {
        if (!enabled(p) || state.isAir()) return;
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if (functional) session(p).profile.observed.putBoolean(id, true);
        unlock(p, GrowthRules.material(id));
    }

    public static boolean function(ServerPlayer p, String fullBlockId) {
        return !enabled(p) || session(p).profile.function(fullBlockId);
    }

    public static boolean scanOnly(ServerPlayer p) {
        return enabled(p) && session(p).profile.data.getBoolean("scan_only");
    }

    public static boolean inherited(ServerPlayer p, String target) {
        return enabled(p) && session(p).profile.inherited.getBoolean(target);
    }

    public static boolean canMimic(ServerPlayer p, String target, String kind) {
        return !enabled(p) || GrowthRules.validMimic(target, kind) && session(p).profile.missing(target, kind).isEmpty();
    }

    public static int entry(String kind) { return GrowthRules.entry(kind); }

    public static int preview(ServerPlayer p, String form) {
        return enabled(p) ? session(p).orders.preview(p, form) : 0;
    }

    public static boolean resize(ServerPlayer p, float scale) {
        if (!enabled(p) || scale == 1f) return true;
        return require(p, scale < 1f ? "small" : "big") && session(p).orders.resize(p, scale);
    }

    public static boolean preflight(ServerPlayer p, String form, boolean coating) {
        return !enabled(p) || session(p).orders.preflight(p, form, coating);
    }

    /** Called after physical and transport guards only; restores use resume(), not this boundary. */
    public static boolean change(ServerPlayer p, MorphState before, MorphState next, BooleanSupplier apply) {
        if (before.form().equals(next.form()) && before.scale() == next.scale()
                || BaseForm.byId(next.form()) == null || !enabled(p)) return apply.getAsBoolean();
        var s = session(p);
        if (s.reconciling) return apply.getAsBoolean();
        return s.orders.change(p, before, next, apply);
    }

    public static boolean coating(ServerPlayer p, String pair, BooleanSupplier apply) {
        if (pair.isEmpty() || !enabled(p)) return apply.getAsBoolean();
        return session(p).orders.coat(p, pair, apply);
    }

    public static boolean allowAuto(ServerPlayer p, String target, int price) {
        return !enabled(p) || session(p).orders.allowAuto(p, target, price);
    }

    /** Marks the successful convenience event; the order has already paid its entry price. */
    public static void spendAuto(ServerPlayer p, String target) {
        if (enabled(p)) session(p).orders.spendAuto(p, target);
    }

    public static boolean mimic(ServerPlayer p, String target, String kind, boolean automatic, BooleanSupplier change) {
        if (!enabled(p)) return change.getAsBoolean();
        return session(p).orders.mimic(p, target, kind, automatic, change);
    }

    public static void relay(ServerPlayer p, String form) {
        if (enabled(p) && MorphSessions.current(p).form().equals(form)) session(p).orders.relay(form, p.level().getGameTime());
    }

    public static boolean canFly(ServerPlayer p) { return !enabled(p) || session(p).upkeep.available(p); }
    public static boolean power(ServerPlayer p) {
        if (!enabled(p)) return true;
        var s = session(p);
        return s.upkeep.power(p, s.profile);
    }
    public static boolean refill(ServerPlayer p) {
        return !enabled(p) || session(p).upkeep.refill(p.level().getGameTime());
    }

    /** A trial body can temporarily remain physically fitted under a low ceiling, but cannot act. */
    public static boolean usable(ServerPlayer p, MorphState state) {
        return BaseForm.byId(state.form()) == null || !enabled(p) || permitted(session(p).profile, state);
    }

    private static boolean permitted(GrowthProfile profile, MorphState state) {
        return profile.known(state.form()) && (state.scale() == 1f || profile.known(state.scale() < 1f ? "small" : "big"));
    }

    /** Sanitize a resumable base body without granting evidence or billing the restore. */
    public static MorphState resume(ServerPlayer p, MorphState state) {
        if (usable(p, state)) return state;
        var profile = session(p).profile;
        if (!profile.known(state.form())) return new MorphState("human", 1f, "", state.since());
        return new MorphState(state.form(), 1f, state.style(), state.since());
    }

    private static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !RoomRules.growth(p)) return;
        // Freeze a migrated player's old evidence before any trial scans or body choices.
        if (!RoomRules.party(p) || RoomRules.migrated(p)) session(p);
    }

    private static void start(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !(event.player instanceof ServerPlayer p)) return;
        if (RoomRules.growth(p) && RoomRules.migrated(p) && !LIVE.containsKey(p)
                && !p.isRemoved() && p.isAlive() && RoomRules.party(p)) {
            // A player in creative at live migration must not turn later demo scans into old evidence.
            GrowthProfile.freeze(p);
        }
        if (!p.isAlive() || p.isRemoved() || p.isSpectator() || !RoomRules.growth(p) || RoomRules.party(p)) {
            LIVE.remove(p);
            return;
        }
        var s = session(p);
        if (s.profile == null || p.isChangingDimension()) return;
        var current = MorphSessions.current(p);
        var allowed = resume(p, current);
        if (allowed == current) return;
        // Let the regular collision checks retry in a cramped space. Never force a bigger box.
        s.reconciling = true;
        try {
            if (MorphSessions.transition(p, allowed.form(), allowed.scale(), allowed.style())) tell(p, "restored");
        } finally {
            s.reconciling = false;
        }
    }

    private static void end(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)
                || !p.isAlive() || p.isRemoved() || p.isSpectator() || p.isChangingDimension() || !enabled(p)) return;
        var s = session(p);
        long now = p.level().getGameTime();
        s.options.tick(p, s.profile, now);
        if ((now & 1) != 0) return;
        var state = MorphSessions.current(p);
        if (!usable(p, state)) return;
        s.motion.step(p, s.profile, state, now);
        s.upkeep.tick(p, state, now, s.options.rested(now));
    }

    private static void fought(LivingDamageEvent event) {
        if (event.getAmount() <= 0) return;
        if (event.getEntity() instanceof ServerPlayer p && enabled(p)) session(p).options.fought(p.level().getGameTime());
        if (event.getSource().getEntity() instanceof ServerPlayer p && enabled(p)) session(p).options.fought(p.level().getGameTime());
    }

    private static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) LIVE.remove(p);
    }
    private static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) LIVE.remove(p);
    }
    private static void stop(ServerStoppedEvent event) { LIVE.clear(); }
}
