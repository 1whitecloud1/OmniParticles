package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** Law and craft consume hostile shots once and steer server-only missiles through clear space. */
abstract class CaptureField extends FieldCombat {
    private static final Set<EntityType<?>> SHOTS = Set.of(EntityType.ARROW, EntityType.SPECTRAL_ARROW,
            EntityType.SMALL_FIREBALL, EntityType.FIREBALL, EntityType.WITHER_SKULL, EntityType.SHULKER_BULLET,
            EntityType.SNOWBALL, EntityType.LLAMA_SPIT, EntityType.DRAGON_FIREBALL);
    record Missile(Vec3 at, LivingEntity target, int life) {}
    final List<Missile> missiles = new ArrayList<>();
    private final int radius, limit;
    private int caught;

    CaptureField(ServerPlayer p, String path, int stage, boolean rite, int radius, int limit) {
        super(p, path, stage, rite);
        this.radius = radius;
        this.limit = limit;
    }

    abstract void captured(Vec3 point);
    boolean open() { return caught < limit; }

    final boolean intercept(Projectile shot, Vec3 point) {
        if (!open() || !live() || shot.level() != world || !shot.isAlive() || !SHOTS.contains(shot.getType())
                || point.distanceToSqr(p.position()) > radius * radius || !(shot.getOwner() instanceof LivingEntity shooter)
                || !can(shooter) || !CombatWorld.loaded(p, point, point)) return false;
        shot.discard();
        caught++;
        captured(point);
        return true;
    }

    final void scan() {
        if (!open()) return;
        int checked = 0;
        for (var shot : world.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(radius))) {
            if (++checked > 96 || !open()) break;
            // Do not convert embedded arrows or suspended study objects into ammunition.
            if (shot.getDeltaMovement().lengthSqr() > 1e-6) intercept(shot, shot.position());
        }
    }

    final void seek(int age, double reach, double step, double contactSq, int power) {
        for (int turn = 0; turn < CastClock.steps(age) && !missiles.isEmpty(); turn++) {
            var pending = List.copyOf(missiles);
            missiles.clear();
            for (var shot : pending) {
                var actor = shot.target;
                if (shot.life <= 0 || !can(actor)) continue;
                Vec3 goal = actor.getEyePosition();
                double d = goal.distanceToSqr(shot.at);
                if (d > reach * reach || !CombatWorld.clear(p, shot.at, goal)) continue;
                if (d <= contactSq) hit(actor, power);
                else if (shot.life > 1) missiles.add(new Missile(shot.at.add(goal.subtract(shot.at).normalize().scale(step)),
                        actor, shot.life - 1));
            }
        }
    }
}
