package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** Server deadlines, independent of the release packet. Only the completed action spends its price. */
final class NativeCharge {
    static final int FUSE = 30, BURROW = 12, TNT = 80, RECOVERY = 40;
    private record Pending(ServerLevel level, MorphState body, long start, int ticks, String species,
                           NativeAnchor.Lock target) {
        boolean held() { return species.equals("silverfish") || species.equals("creeper"); }
    }
    private static final Map<ServerPlayer, Pending> ACTIVE = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> RECOVER = new WeakHashMap<>();

    private NativeCharge() {}

    static boolean active(ServerPlayer p) { return ACTIVE.containsKey(p) || recovering(p); }

    private static boolean recovering(ServerPlayer p) {
        Long until = RECOVER.get(p);
        return until != null && p.level().getGameTime() < until;
    }

    static boolean input(ServerPlayer p, boolean primary, OmniIntents.Phase phase) {
        var current = ACTIVE.get(p);
        if (phase == OmniIntents.Phase.CANCEL || phase == OmniIntents.Phase.RELEASE) {
            if (!primary || current == null || !current.held()) return false;
            if (phase == OmniIntents.Phase.CANCEL) cancel(p, false);
            else advance(p, current, true);
            return true;
        }
        if (recovering(p)) {
            MimicSampling.notify(p, "mimic.omniparticles.native.recover");
            return true;
        }
        var species = MimicHabitat.active(p);
        if (species == null) return false;
        boolean fish = species.id().equals("silverfish");
        if (!primary) {
            if (current != null && species.id().equals("creeper")) {
                MimicSampling.notify(p, "mimic.omniparticles.native.fuse.busy");
                return true;
            }
            return false;
        }
        if (!fish && !species.id().equals("creeper")) return false;
        if (current != null || !canHold(p)) return true;
        // A new press, never the trailing release of the completed hold. No exit cost or cooldown.
        if (fish && NativeAnchor.locked(p)) {
            NativeAnchor.release(p);
            p.playSound(SoundEvents.SILVERFISH_STEP, .9F, 1.2F);
            return true;
        }
        if (phase != OmniIntents.Phase.PRESS) {
            MimicSampling.notify(p, fish ? "mimic.omniparticles.native.burrow.aim" : "mimic.omniparticles.native.fuse.hold");
            return true;
        }
        String action = species.primary();
        if (MimicMemory.traits(p).getLong("cooldown/" + action) > p.level().getGameTime()) {
            MimicSampling.notify(p, "mimic.omniparticles.ability.cooldown");
            return true;
        }
        if (!RoomRules.party(p) && MorphResources.mass(p) < MimicEntityActions.price(action).mass()) {
            MimicSampling.notify(p, "mimic.omniparticles.ability.mass");
            return true;
        }
        NativeAnchor.Lock target = fish ? NativeAnchor.burrowTarget(p) : null;
        if (fish && target == null) {
            MimicSampling.notify(p, "mimic.omniparticles.native.burrow.aim");
            return true;
        }
        if (!fish && !gunpowder(p)) return true;
        begin(p, species.id(), fish ? BURROW : FUSE, target);
        MimicSampling.notify(p, fish ? "mimic.omniparticles.native.burrow.hold" : "mimic.omniparticles.native.fuse.hold");
        return true;
    }

    private static boolean canHold(ServerPlayer p) {
        return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !p.isChangingDimension() && !p.isSleeping()
            && !p.isPassenger() && !p.isVehicle() && p.containerMenu == p.inventoryMenu;
    }

    private static boolean gunpowder(ServerPlayer p) {
        if (RoomRules.party(p) || MimicItems.find(p, Items.GUNPOWDER) != null) return true;
        MimicSampling.notify(p, "mimic.omniparticles.native.fuse.powder");
        return false;
    }

    static void enteredTnt(ServerPlayer p) { begin(p, "tnt", TNT, null); }

    static boolean minecart(ServerPlayer p) {
        if (active(p)) return false;
        if (!RoomRules.party(p)) {
            var cost = MimicItems.find(p, Items.GUNPOWDER);
            if (cost == null) return false;
            cost.consume(p);
        }
        begin(p, "tnt_minecart", FUSE, null);
        return true;
    }

    private static void begin(ServerPlayer p, String species, int ticks, NativeAnchor.Lock target) {
        var level = p.serverLevel();
        ACTIVE.put(p, new Pending(level, MorphSessions.current(p), level.getGameTime(), ticks, species, target));
        NativePoses.gesture(p, "charge", ticks);
        if (target == null) level.playSound(null, p.blockPosition(), species.equals("creeper")
            ? SoundEvents.CREEPER_PRIMED : SoundEvents.TNT_PRIMED, SoundSource.PLAYERS, .8F, 1);
    }

    static void tick(ServerPlayer p) {
        var current = ACTIVE.get(p);
        if (current != null) advance(p, current, false);
        if (!recovering(p)) RECOVER.remove(p);
    }

    enum Step { WAIT, CANCEL, FIRE }

    static Step step(long elapsed, int duration, boolean release, boolean valid) {
        if (!valid || elapsed < 0 || elapsed > MimicSampling.MAX_HOLD_TICKS) return Step.CANCEL;
        if (elapsed >= duration) return Step.FIRE;
        return release ? Step.CANCEL : Step.WAIT;
    }

    private static void advance(ServerPlayer p, Pending row, boolean release) {
        long elapsed = p.level().getGameTime() - row.start;
        boolean valid = row.level == p.serverLevel() && row.body == MorphSessions.current(p)
            && p.isAlive() && !p.isRemoved() && !p.isSpectator() && !p.isChangingDimension()
            && (!row.held() || canHold(p)) && (row.target == null || row.target.equals(NativeAnchor.burrowTarget(p)));
        switch (step(elapsed, row.ticks, release, valid)) {
            case CANCEL -> cancel(p, row.held());
            case WAIT -> {
                if (row.target == null && elapsed % 4 == 0)
                    row.level.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + p.getBbHeight() * .8,
                        p.getZ(), 2, .15, .1, .15, .01);
            }
            case FIRE -> {
                // Remove before any inventory, teleport or damage callbacks: tick and release cannot both settle.
                if (!ACTIVE.remove(p, row)) return;
                NativePoses.endCharge(p);
                if (!row.held()) {
                    burst(p);
                } else if (row.target != null || gunpowder(p)) {
                    MimicEntityActions.invoke(p, MimicMemory.active(p), row.target == null ? "fuse" : "burrow", 1, row.target);
                }
            }
        }
    }

    private static void cancel(ServerPlayer p, boolean notice) {
        ACTIVE.remove(p);
        NativePoses.endCharge(p);
        if (notice) MimicSampling.notify(p, "mimic.omniparticles.ability.cancel");
    }

    static void recover(ServerPlayer p) {
        RECOVER.put(p, p.level().getGameTime() + RECOVERY);
        NativePoses.gesture(p, "burst", RECOVERY);
    }

    private static void burst(ServerPlayer p) {
        recover(p); // Establish the window first, including for chains between several crystal mimics.
        MimicEntityCombat.burst(p, "tnt", 4, 12, .85);
    }

    static void hurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getAmount() <= 0 || p.isSpectator()
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (recovering(p)) {
            event.setCanceled(true);
        } else if ("ender_crystal".equals(MimicAppearance.species(MimicMemory.active(p)))
                && MimicAppearance.ENTITY.equals(MorphSessions.current(p).form())) {
            event.setCanceled(true);
            burst(p);
        }
    }

    static void clear(ServerPlayer p) {
        ACTIVE.remove(p);
        RECOVER.remove(p);
    }
}
