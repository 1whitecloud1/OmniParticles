package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.elements.AuraLedger;
import com.whitecloud233.modid.omniparticles.elements.ElementCombat;
import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Owner-only feedback, never sent with public actor geometry. Reading a reticle cannot spend an aura. */
final class CastStatus {
    private LivingEntity lastVictim;
    private String action = "";
    private int hits;
    private boolean heavy;
    private long until;

    void victim(LivingEntity target) { lastVictim = target; }

    void record(String phase, StrikeFeedback feedback, long now) {
        action = phase;
        hits = feedback.count();
        heavy = feedback.heavy;
        until = now + CastClock.ticks(19);
    }

    void write(ServerPlayer p, CastTargets targets, CastClock clock, CompoundTag view) {
        long now = p.level().getGameTime();
        view.putInt("remaining", clock.remaining(now));
        view.putInt("ultimate", clock.ultimateLeft(now));
        view.putInt("finishDelay", clock.finishDelay());
        view.putBoolean("finishing", clock.finishing());
        view.putInt("skill", clock.skillLeft(now));
        view.putInt("secondary", clock.secondaryLeft(now));
        view.putInt("combo", clock.combo(now) ? 1 : 0);
        if (now < until) {
            view.putString("result", action);
            view.putInt("hits", hits);
            view.putBoolean("heavy", heavy);
            view.putLong("resultUntil", until);
        }
        ElementLoadout.equipped(p).ifPresent(element -> view.putString("coat", element.id()));
        LivingEntity actor = targets.ray(16, 0, false).target();
        if (actor != null && view.getString("cast").equals("bio"))
            view.putString("sampleOrgan", Proliferation.organ(actor));
        if (actor == null) actor = lastVictim;
        if (!targets.eligible(actor, false) || actor.distanceToSqr(p) > 24 * 24) return;
        AuraLedger.Reading auras = ElementCombat.reading(actor);
        if (auras.slots().isEmpty()) return;
        view.putString("aura", auras.slots().get(0).id());
        if (auras.slots().size() == 2) view.putString("aura2", auras.slots().get(1).id());
        view.putLong("auraReady", (auras.recovery() + 2) / 3);
        view.putLong("auraUntil", (auras.until() + 2) / 3);
    }
}
