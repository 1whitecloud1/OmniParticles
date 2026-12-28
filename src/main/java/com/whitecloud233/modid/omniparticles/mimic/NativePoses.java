package com.whitecloud233.modid.omniparticles.mimic;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** Transient action state for the existing mimic hooks. Never persisted in a learned appearance. */
final class NativePoses {
    private record Gesture(String name, long until) {}
    private static final Map<ServerPlayer, Gesture> GESTURES = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> STANDS = new WeakHashMap<>();

    private NativePoses() {}

    static void gesture(ServerPlayer p, String name, int ticks) {
        GESTURES.put(p, new Gesture(name, p.level().getGameTime() + ticks));
        publish(p);
    }

    static boolean showing(ServerPlayer p, String name) {
        Gesture active = GESTURES.get(p);
        return active != null && active.name.equals(name) && p.level().getGameTime() < active.until;
    }

    static void performed(ServerPlayer p, CompoundTag shape, String action) {
        if (MimicEntityCombat.ATTACKS.contains(action) || MimicProjectiles.SHOTS.contains(action))
            gesture(p, "attack", 11);
    }

    static void endCharge(ServerPlayer p) {
        if (showing(p, "charge")) {
            GESTURES.remove(p);
            publish(p);
        }
    }

    static void tick(ServerPlayer p) {
        Gesture active = GESTURES.get(p);
        if (active != null && p.level().getGameTime() >= active.until) {
            GESTURES.remove(p);
            publish(p);
        }
    }

    static int nextStand(ServerPlayer p) {
        int pose = STANDS.compute(p, (key, last) -> last == null ? 0 : (last + 1) % 13);
        publish(p);
        return pose;
    }

    static void decorate(ServerPlayer p, CompoundTag visible) {
        if (!MimicAppearance.ENTITY.equals(MimicAppearance.form(visible))) return;
        var visual = new CompoundTag();
        NativeAnchor.decorate(p, MimicAppearance.species(visible), visual);
        Gesture action = GESTURES.get(p);
        if (action != null && showing(p, action.name)) visual.putString("Gesture", action.name);
        if (STANDS.containsKey(p)) visual.putInt("Stand", STANDS.get(p));
        if (!visual.isEmpty()) visible.put("Native", visual);
    }

    static void publish(ServerPlayer p) {
        MimicSync.publish(p, MimicMemory.active(p));
    }

    static void clear(ServerPlayer p) {
        GESTURES.remove(p);
        STANDS.remove(p);
    }
}
