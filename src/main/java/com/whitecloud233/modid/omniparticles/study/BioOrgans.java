package com.whitecloud233.modid.omniparticles.study;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** A successful impulse starts a four-second evidence window; the impulse itself earns no credit. */
final class BioOrgans {
    private static final int COOLDOWN = 40, DURATION = 80, PREPARE = 160;
    private long readyAt, preparedUntil, relayUntil, activeUntil;
    private Trait relay;
    private TraitMotion action;
    private Vec3 previous;

    void cancel() {
        preparedUntil = relayUntil = activeUntil = 0;
        relay = null;
        action = null;
        previous = null;
    }

    boolean swimming(long now) {
        return action != null && action.trait == Trait.SWIM && now < activeUntil;
    }

    void prepare(ServerPlayer p) {
        if (!TraitBook.equipped(p).contains(Trait.GLIDE)) { StudyMessages.tell(p, "bio.prepare.requires"); return; }
        preparedUntil = p.level().getGameTime() + PREPARE;
        StudyMessages.tell(p, "bio.prepare");
    }

    // Vanilla walking packets need not populate server velocity. Keep native displacement as evidence too.
    private double descent(ServerPlayer p) {
        double vy = p.getDeltaMovement().y;
        return previous == null ? vy : Math.min(vy, p.getY() - previous.y);
    }

    void activate(ServerPlayer p, String name) {
        List<Trait> choices = TraitBook.equipped(p);
        Trait trait = name == null && !choices.isEmpty() ? choices.get(0) : Trait.find(name);
        if (trait == null || !choices.contains(trait)) { StudyMessages.tell(p, "bio.required"); return; }
        long now = p.level().getGameTime();
        if (now < readyAt) { StudyMessages.tell(p, "bio.cooldown"); return; }
        if (trait == Trait.SWIM && !p.isInWaterOrBubble() || trait == Trait.LEAP && !MotionSpace.grounded(p)) {
            StudyMessages.tell(p, "bio.terrain");
            return;
        }
        if (trait == Trait.GLIDE && (MotionSpace.grounded(p) || descent(p) >= -.05)) {
            StudyMessages.tell(p, "bio.fall");
            return;
        }
        Vec3 heading = MotionSpace.flat(p.getLookAngle());
        if (trait != Trait.GLIDE && heading == Vec3.ZERO) { StudyMessages.tell(p, "bio.aim"); return; }
        StudySamples.Sample pending = StudySamples.pending(p, "bio");
        if (pending != null && pending.amount() == 3 && choices.size() < 2) {
            StudyMessages.tell(p, "bio.pair");
            return;
        }
        boolean stance = relay == trait && now < relayUntil;
        boolean moved = pending == null ? apply(p, trait, heading, stance)
                : StudySamples.use(p, "bio", data -> apply(p, trait, heading, stance || !data.training()));
        if (!moved) {
            StudyMessages.tell(p, pending == null ? "bio.blocked" : "bio.retry");
            return;
        }
        cancel();
        readyAt = now + COOLDOWN;
        activeUntil = now + DURATION;
        action = new TraitMotion(trait, p.position());
        if (pending != null && !pending.training() && pending.amount() == 3) {
            relay = choices.get(0) == trait ? choices.get(1) : choices.get(0);
            relayUntil = activeUntil;
            StudyMessages.tell(p, "bio.relay", StudyMessages.text("bio.organ." + relay.id));
        }
    }

    private boolean apply(ServerPlayer p, Trait trait, Vec3 heading, boolean boosted) {
        Vec3 v = p.getDeltaMovement();
        if (trait == Trait.GLIDE) v = new Vec3(v.x, descent(p), v.z);
        if (!MotionSpace.push(p, TraitMotion.velocity(trait, heading, v, boosted))) return false;
        if (trait == Trait.GLIDE) p.resetFallDistance();
        return true;
    }

    void tick(ServerPlayer p, long now) {
        if (preparedUntil != 0) {
            if (now >= preparedUntil) preparedUntil = 0;
            else if (now >= readyAt && descent(p) < -.05 && !MotionSpace.grounded(p)) {
                preparedUntil = 0;
                activate(p, "glide");
            }
        }
        double dy = descent(p);
        previous = p.position();
        if (action == null) return;
        boolean wet = p.isInWaterOrBubble();
        if (now >= activeUntil || action.trait == Trait.SWIM && !wet) { action = null; return; }
        boolean ground = action.trait != Trait.SWIM && MotionSpace.grounded(p);
        if (action.trait == Trait.GLIDE && !ground && dy < -.11) {
            Vec3 v = p.getDeltaMovement();
            if (MotionSpace.push(p, new Vec3(v.x, -.09, v.z))) p.resetFallDistance();
        }
        if (action.adapted(p.position(), wet, ground)) {
            Trait trait = action.trait;
            action = null;
            StudyFacts.trait(p, "adapted", trait.id);
        }
    }
}
