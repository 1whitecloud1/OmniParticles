package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Projectile;

/** Server-thread combat lease only. Studies owns admission, payment and the shared exit cooldown. */
public final class Awakening {
    public static final int DURATION_SECONDS = CastClock.LENGTH / 20;
    private static final Map<ServerPlayer, FieldCombat> CASTS = new HashMap<>();
    private static final Map<ServerPlayer, Ward> AFTERGLOW = new HashMap<>();

    private Awakening() {}

    public static void begin(ServerPlayer p, String path, int stage) {
        if (p == null || path == null || active(p) || !p.isAlive() || p.isSpectator() || p.isRemoved()) return;
        FieldCombat cast = switch (path) {
            case "arms" -> new Gauntlet(p, stage);
            case "motion" -> new StarRiver(p, stage);
            case "law" -> new Lattice(p, stage);
            case "craft" -> new Construction(p, stage);
            case "bio" -> new Proliferation(p, stage);
            case "echo" -> new Hologram(p, stage);
            default -> null;
        };
        if (cast == null) return;
        CASTS.put(p, cast);
        cast.emit("begin");
    }

    public static boolean active(ServerPlayer p) { return CASTS.containsKey(p); }

    public static void input(ServerPlayer p, boolean primary, Phase phase) {
        FieldCombat cast = current(p);
        if (cast == null || phase == null) return;
        long now = cast.now();
        cast.perform(switch (phase) {
            case PRESS -> cast.clock.press(now, primary);
            case TAP -> cast.clock.tap(now, primary);
            case RELEASE, CANCEL -> cast.clock.release(now, primary, phase == Phase.CANCEL);
        });
    }

    public static void basic(ServerPlayer p, Phase phase) {
        FieldCombat cast = current(p);
        if (cast != null) cast.perform(cast.clock.basic(cast.now(), phase == Phase.PRESS || phase == Phase.TAP));
    }

    /** The caller ends the lease, including on the last (possibly post-expiry) settlement tick. */
    public static boolean tick(ServerPlayer p) {
        FieldCombat cast = CASTS.get(p);
        return cast == null || !cast.valid() || cast.tick();
    }

    public static void end(ServerPlayer p) {
        FieldCombat cast = CASTS.remove(p);
        if (cast == null) return;
        if (cast instanceof Construction && cast.ward.lingering()) AFTERGLOW.put(p, cast.ward);
        cast.close();
    }

    /** A session exit also removes this player as a beneficiary of other players' wards. */
    public static void forget(ServerPlayer p) {
        if (p == null) return;
        AFTERGLOW.remove(p);
        for (Ward ward : AFTERGLOW.values()) ward.forget(p);
        for (FieldCombat cast : CASTS.values()) if (cast.ward != null) cast.ward.forget(p);
    }

    public static void snapshot(ServerPlayer p, net.minecraft.nbt.CompoundTag view) {
        var cast = current(p);
        if (cast != null) cast.snapshot(view);
    }

    public static boolean intercept(ServerPlayer p, Projectile shot) {
        FieldCombat cast = current(p);
        return cast instanceof CaptureField field && shot != null && field.intercept(shot, shot.position());
    }

    static FieldCombat current(ServerPlayer p) {
        var cast = CASTS.get(p);
        return cast != null && cast.live() ? cast : null;
    }

    static List<FieldCombat> casts() { return List.copyOf(CASTS.values()); }
    static void expireWards() { AFTERGLOW.values().removeIf(ward -> !ward.lingering()); }

    static float absorb(ServerPlayer p, float amount) {
        for (var cast : CASTS.values()) {
            if (cast.ward != null && cast.live()) amount = cast.ward.absorb(p, amount);
            if (amount <= 0) return 0;
        }
        for (var ward : AFTERGLOW.values()) {
            if (ward.lingering()) amount = ward.absorb(p, amount);
            if (amount <= 0) return 0;
        }
        return amount;
    }
}
