package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Sampling opens a short watch on one real actor; only movement of a committed mimic teaches a trait. */
final class BioObservation {
    private record Watch(UUID id, String animal, Vec3 start, long until) {}
    private Watch watch;
    private String current;
    private Vec3 last;
    private TraitMotion move;

    static boolean common(LivingEntity actor) {
        return !(actor instanceof Player) && Trait.observable(animal(actor));
    }

    private static String animal(LivingEntity actor) {
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType());
        return id.getNamespace().equals("minecraft") ? id.getPath() : "";
    }

    private static boolean visible(ServerPlayer p, LivingEntity actor, double reach) {
        if (actor.level() != p.level() || !actor.isAlive() || actor.isRemoved() || actor.isInvisibleTo(p)
                || actor.getPersistentData().hasUUID("omniparticles:mimic_owner")) return false;
        Vec3 eye = p.getEyePosition(), target = actor.getEyePosition();
        return eye.distanceToSqr(target) <= reach * reach && CombatWorld.clear(p, eye, target);
    }

    void sample(ServerPlayer p, LivingEntity actor) {
        if (!common(actor) || !visible(p, actor, 8)) return;
        String key = animal(actor);
        watch = new Watch(actor.getUUID(), key, actor.position(), p.level().getGameTime() + 300);
        if (StudyProgress.has(p, "bio", 1)) hint(p, key);
        else StudyMessages.tell(p, "bio.watch");
    }

    void wounded(LivingEntity actor) {
        if (watch != null && watch.id.equals(actor.getUUID())) watch = null;
    }

    void reset() { watch = null; current = null; move = null; last = null; }

    private static void hint(ServerPlayer p, String key) {
        Trait trait = Trait.source(key);
        StudyMessages.tell(p, "bio.hint." + (trait == null ? "none" : trait.id));
    }

    void watch(ServerPlayer p, long now) {
        if (watch == null) return;
        if (now >= watch.until || !(p.serverLevel().getEntity(watch.id) instanceof LivingEntity actor)
                || !watch.animal.equals(animal(actor)) || !visible(p, actor, 10)) {
            watch = null;
            return;
        }
        double d = watch.start.distanceToSqr(actor.position());
        if (d > 25) { watch = null; return; }
        if (d < .16) return;
        String key = watch.animal;
        watch = null;
        StudyFacts.record(p, "watched");
        if (StudyProgress.has(p, "bio", 1)) hint(p, key);
    }

    void mimic(ServerPlayer p, String species) {
        String key = Trait.vanilla(species);
        Trait trait = Trait.source(key);
        if (trait == null) { current = null; move = null; return; }
        Vec3 at = p.position();
        if (!key.equals(current) || last.distanceToSqr(at) > 16) {
            current = key;
            last = at;
            move = new TraitMotion(trait, at);
        }
        double dy = at.y - last.y;
        last = at;
        if (move == null || !move.reproduced(at, p.isInWaterOrBubble(), p.onGround(), dy)) return;
        move = null; // Only one demonstration per continuous animal form.
        TraitBook.learn(p, trait, key);
        StudyFacts.trait(p, "animal", trait.id);
        StudyMessages.tell(p, "bio.learned", net.minecraft.network.chat.Component.translatable("entity.minecraft." + key),
                StudyMessages.text("bio.organ." + trait.id));
    }
}
