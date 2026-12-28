package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import com.whitecloud233.modid.omniparticles.tuning.Tuning;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Lifetime and settlement of one cast. Individual routes own their moves and delayed work. */
abstract class FieldCombat {
    final ServerPlayer p;
    final ServerLevel world;
    final CastClock clock;
    final CastTargets targets;
    final StrikeFeedback feedback = new StrikeFeedback();
    private final CastStatus status = new CastStatus();
    private final String path, skill;
    private final AwakeningElements elements;
    private final StrikeBudget budget;
    private final Map<LivingEntity, Long> stunned = new HashMap<>();
    private final Map<LivingEntity, Long> propelled = new HashMap<>();
    private boolean closed;
    private LivingEntity striking, direct;
    private float assessed;
    private ElementBeat activeBeat, finalBeat;
    private int hand = -1;
    Ward ward;
    Vec3 goal;
    int load;
    long split;

    FieldCombat(ServerPlayer p, String path, int stage, boolean rite) {
        this.p = p;
        world = p.serverLevel();
        this.path = path;
        skill = "ascend_" + path;
        elements = AwakeningElements.forPath(StudyPath.find(path));
        targets = new CastTargets(p);
        budget = new StrikeBudget(stage);
        clock = new CastClock(now(), rite);
    }

    final long now() { return world.getGameTime(); }
    final int age() { return (int)(now() - clock.start); }
    final boolean valid() {
        return !closed && p.level() == world && p.isAlive() && !p.isRemoved() && !p.isSpectator()
                && !p.isChangingDimension() && now() >= clock.start;
    }
    // The last finisher can settle beyond the normal deadline. Its synchronous damage callbacks
    // must still find this cast after the clock consumes the windup.
    final boolean live() { return valid() && (activeBeat != null || !clock.expired(now())); }

    abstract double basicReach();
    abstract Vec3 basic();
    abstract boolean primary();
    abstract boolean secondary();
    abstract void prepare();
    void windup(int elapsed) {}
    abstract void settle();
    void update(int age) {}
    boolean needsUpdate(int age) { return false; }
    List<Vec3> points(String phase) { return List.of(); }
    List<AwakeningFx.Trace> traces() { return List.of(); }
    void details(CompoundTag view) {}

    final void snapshot(CompoundTag view) {
        status.write(p, targets, clock, view);
        details(view);
    }

    final void emit(String phase) { emit(phase, p.position(), goal); }
    final void emit(String phase, Vec3 start, Vec3 end) {
        if (closed || p.level() != world) return;
        AwakeningFx.emit(p, path, phase, start, end, points(phase), load, split > now(), feedback, traces());
    }

    private void strike(boolean burst) {
        if (burst || feedback.first() != null || feedback.hasLines()) {
            feedback.burst = burst;
            status.record(burst ? "burst" : "strike", feedback, now());
            emit("strike", p.position(), burst || feedback.first() == null ? goal : feedback.first());
        }
        feedback.clear();
    }

    final void perform(CastClock.Action action) {
        if (action == CastClock.Action.NONE || !live()) return;
        Vec3 origin = p.position();
        feedback.clear();
        var beat = new ElementBeat(p, elements, action);
        if (action == CastClock.Action.FINISH) {
            prepare();
            finalBeat = beat;
            emit("finish", origin, goal);
            return;
        }
        activeBeat = beat;
        try {
            if (action == CastClock.Action.BASIC) {
                direct = targets.ray(basicReach(), 0, true).target();
                Vec3 start = p.getEyePosition();
                Vec3 end = basic();
                status.record("basic", feedback, now());
                emit("basic", start, end);
                return;
            }
            boolean first = action == CastClock.Action.PRIMARY;
            if (!(first ? primary() : secondary())) {
                if (first) clock.refundSkill(); else clock.refundSecondary();
                p.displayClientMessage(Component.translatable("awakening.omniparticles.blocked"), true);
                return;
            }
            String phase = first ? "primary" : "secondary";
            status.record(phase, feedback, now());
            emit(phase, origin, goal);
        } finally {
            direct = null;
            activeBeat = null;
            feedback.clear();
        }
    }

    final boolean tick() {
        long now = now();
        if (!clock.advance(now)) return clock.expired(now);
        if (clock.settle(now)) {
            activeBeat = finalBeat;
            finalBeat = null;
            try { settle(); } finally { activeBeat = null; }
            strike(true);
        } else if (clock.finishing()) {
            windup(clock.windupAge(now));
            strike(false);
        }
        if (now >= clock.until) return !clock.finishing();
        perform(clock.held(now));
        if (!valid()) return true;
        update(age());
        restrain();
        strike(false);
        if (!clock.finishing() && (age() % 8 == 0 || needsUpdate(age()))) emit("live");
        return !valid();
    }

    final void close() {
        if (p.level() == world) AwakeningFx.emit(p, path, "cancel", p.position(), null, List.of(), 0, false);
        closed = true;
        stunned.clear();
        propelled.clear();
    }

    final boolean can(LivingEntity target) { return valid() && targets.eligible(target, target == direct); }
    final boolean mobile(LivingEntity target) { return can(target) && CastTargets.movable(target); }
    final ElementBeat beat() { return activeBeat; }
    final void ground(Vec3 end) { if (activeBeat != null) activeBeat.ground(end); }
    final boolean displaced(LivingEntity actor) { return activeBeat != null && activeBeat.moved(actor); }

    final boolean hit(LivingEntity target, float base) { return hit(target, base, activeBeat); }

    final boolean hit(LivingEntity target, float base, ElementBeat beat) {
        if (!can(target)) return false;
        UUID player = target instanceof Player ? target.getUUID() : null;
        float amount = budget.amount(player, (float)(base * Tuning.number(p, "damage")));
        if (amount <= 0) return false;
        Vec3 at = CombatWorld.center(target);
        striking = target;
        assessed = amount;
        try {
            if (!CombatWorld.pricedSegment(p, target, skill, amount, at, target == direct)) return false;
            budget.confirm(player, assessed);
        } finally {
            striking = null;
            assessed = 0;
        }
        feedback.hit(at);
        if (beat != null) {
            status.victim(target);
            beat.confirmed(target, at, feedback.heavy, target == direct);
            if (beat.moved(target)) propelled.put(target, now() + 2);
        }
        return true;
    }

    final float limitDirect(Player target, float damage) {
        // Status effects may amplify the priced hit. Debit the confirmed price including amplification.
        float capped = budget.limit(target.getUUID(), damage);
        assessed = Math.max(assessed, capped);
        return capped;
    }
    final float limitReaction(Player target, float damage) { return budget.reaction(target.getUUID(), damage); }
    final boolean striking(LivingEntity actor) { return actor == striking; }
    final boolean stunned(LivingEntity actor) { return stunned.getOrDefault(actor, 0L) > now() && can(actor); }
    final void interrupt(LivingEntity actor, int sourceTicks) {
        if (!can(actor) || !budget.control(actor instanceof Player ? actor.getUUID() : null)) return;
        stunned.merge(actor, now() + CastClock.ticks(sourceTicks), Math::max);
        if (actor instanceof Mob mob) mob.getNavigation().stop();
    }

    final void shove(LivingEntity actor, Vec3 origin, double power, double lift) {
        if (!mobile(actor) || displaced(actor)) return;
        Vec3 dir = actor.position().subtract(origin).normalize().scale(power);
        CastTravel.velocity(actor, new Vec3(dir.x, lift, dir.z));
        propelled.put(actor, now() + 2);
    }

    private void restrain() {
        propelled.values().removeIf(until -> until <= now());
        stunned.entrySet().removeIf(e -> e.getValue() <= now() || !can(e.getKey()));
        for (var actor : stunned.keySet()) {
            if (!propelled.containsKey(actor))
                CastTravel.velocity(actor, new Vec3(0, Math.min(0, actor.getDeltaMovement().y), 0));
        }
    }

    final Vec3 forward() {
        double yaw = Math.toRadians(p.getYRot());
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    final List<LivingEntity> melee(Vec3 end, double reach, double width) {
        feedback.hand = hand = -hand;
        return targets.melee(end, reach, width, direct);
    }
}
