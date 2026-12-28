package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.tuning.Tuning;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The rope owns its anchor, collision-limited travel and finite body lease. */
final class Tether {
    private static final String LEASE = "combat:tether";
    private double reach;
    private final TetherVisual visual=new TetherVisual();
    private ResourceKey<Level> dimension;
    private Vec3 anchor, offset;
    private BlockHitResult face;
    private BlockState block;
    private Entity attached;
    private double length, tension;
    private boolean reel, zip, jumpWasDown;
    private long start, obscured = -1, safeUntil;

    boolean active() { return anchor != null; }
    String hudPhase(){return !active()?"ready":zip?"zip":
            attached!=null && !(attached instanceof LivingEntity body && body.getMaxHealth()>=50)?"pull":"swing";}

    void cast(ServerPlayer p) {
        if (active() || !mayDrive(p)) return;
        reach = Tuning.number(p, "tether_reach");
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(reach));
        if (!CombatWorld.loaded(p, eye, end)) {
            // Shorten only to the loaded interval. Do not inspect or load remote chunks.
            for (int d = (int) reach - 1; d > 0 && !CombatWorld.loaded(p, eye, end); d--)
                end = eye.add(p.getLookAngle().scale(d));
        }
        if (!CombatWorld.loaded(p, eye, end)) return;
        var hit = p.serverLevel().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 limit = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : end;
        Entity picked = null;
        Vec3 contact = limit;
        double distance = eye.distanceToSqr(limit);
        for (Entity entity : p.serverLevel().getEntities(p, new AABB(eye, limit).inflate(.3), e -> towable(p, e))) {
            var entry = entity.getBoundingBox().inflate(.12).clip(eye, limit);
            if (entry.isEmpty() || eye.distanceToSqr(entry.get()) >= distance
                    || !CombatWorld.clear(p, eye, entity.getBoundingBox().getCenter())) continue;
            picked = entity;
            contact = entry.get();
            distance = eye.distanceToSqr(contact);
        }
        if (picked == null && hit.getType() != HitResult.Type.BLOCK) {
            CombatCooldowns.notice(p, "tuning.omniparticles.no_anchor", (int) reach);
            return;
        }
        var before=DetachedGrains.claims(p);
        if (!MorphResources.borrow(p, LEASE, 160, GrainRegions.FOREARM)) {
            CombatCooldowns.notice(p, "combat.omniparticles.particles.low");
            return;
        }
        visual.claim(DetachedGrains.acquired(p,before));
        dimension = p.level().dimension();
        attached = picked;
        anchor = contact;
        if (picked == null) {
            face = hit;
            block = p.level().getBlockState(hit.getBlockPos());
        } else offset = anchor.subtract(picked.position());
        length = Math.max(2.5, eye.distanceTo(anchor));
        start = p.level().getGameTime();
        safeUntil = 0;
        visual.refresh(p,anchor,length,0,face==null?6:face.getDirection().get3DDataValue());
        CombatFx.sound(p, eye, SoundEvents.FISHING_BOBBER_THROW, .7f, 1.2f);
    }

    void reel(boolean enabled) { reel = active() && enabled; }

    void tick(ServerPlayer p, long now, int bits) {
        boolean jump = (bits & 16) != 0;
        boolean pressed = jump && !jumpWasDown;
        jumpWasDown = jump;
        if (!active()) return;
        if (!mayDrive(p) || p.level().dimension() != dimension) { stop(p); return; }
        if (attached != null) {
            if (!towable(p, attached)) { stop(p); return; }
            anchor = attached.position().add(offset);
        } else if (!p.level().hasChunkAt(face.getBlockPos()) || p.level().getBlockState(face.getBlockPos()) != block) {
            stop(p);
            return;
        }
        Vec3 eye = p.getEyePosition();
        double distance = eye.distanceTo(anchor);
        if (distance > reach + 8 || !CombatWorld.loaded(p, eye, anchor)) { stop(p); return; }
        Vec3 radial = eye.subtract(anchor).normalize();
        if (!CombatWorld.clear(p, eye, anchor.add(radial.scale(.10)))) {
            if (obscured < 0) obscured = now;
            if (now - obscured > 10) { stop(p); return; }
        } else obscured = -1;
        if (reel) length = Math.max(2.5, length - .21);
        tension = Math.max(0, Math.min(1, (distance - length + .15) * .65));
        boolean pulling = attached != null && !(attached instanceof LivingEntity body && body.getMaxHealth() >= 50);
        if (pressed) {
            Vec3 velocity = p.getDeltaMovement();
            Vec3 tangent = velocity.subtract(radial.scale(velocity.dot(radial)));
            if (!pulling && radial.y < -.15 && tension > 0 && tangent.length() > .18) {
                boolean light = MorphSessions.current(p).scale() < 1;
                drive(p, limit(tangent.scale(light ? 1.6 : 1.38).add(0, light ? .76 : .48, 0), light ? 2.1 : 1.7));
                safeUntil = now + 240;
            }
            stop(p);
            return;
        }
        zip |= (bits & 1) != 0;
        if ((now - start) % 20 == 0 && (reel || zip || pulling)
                && !MorphResources.spend(p, pulling && !zip && attached instanceof LivingEntity ? 2 : 1)) {
            stop(p);
            return;
        }
        if ((now & 1) == 0)
            visual.refresh(p,anchor,length,tension,face==null?6:face.getDirection().get3DDataValue());
        if (zip) {
            Vec3 goal = zipGoal(p);
            Vec3 delta = goal.subtract(p.position());
            double reach = delta.length();
            if (reach <= .30) {
                drive(p, Vec3.ZERO);
                safeUntil = now + 240;
                stop(p);
                return;
            }
            Vec3 velocity = limit(delta, Math.min(2.4, Math.max(.3, reach * .55)));
            Vec3 swept = sweep(p, p, velocity);
            if (velocity.y < 0 && swept.distanceToSqr(velocity) > .01 && p.onGround()
                    && velocity.horizontalDistanceSqr() > .001) swept = sweep(p, p, velocity.multiply(1, 0, 1));
            drive(p, swept);
            if (swept.lengthSqr() < .001) stop(p);
        } else if (pulling) {
            Vec3 goal = eye.add(p.getLookAngle().scale(2));
            Vec3 delta = goal.subtract(attached.position());
            drive(attached, sweep(p, attached, limit(delta, Math.min(attached instanceof LivingEntity ? .52 : .85, distance * .12))));
        } else {
            Vec3 forward = p.getLookAngle().multiply(1, 0, 1).normalize();
            Vec3 right = new Vec3(-forward.z, 0, forward.x);
            Vec3 force = forward.scale(((bits & 1) != 0 ? .055 : 0) - ((bits & 2) != 0 ? .055 : 0))
                    .add(right.scale(((bits & 8) != 0 ? .055 : 0) - ((bits & 4) != 0 ? .055 : 0)));
            Vec3 velocity = p.getDeltaMovement();
            if (distance >= length - .08) {
                velocity = velocity.subtract(radial.scale(Math.max(0, velocity.dot(radial))
                        + Math.min(.55, Math.max(0, distance - length) * .25)));
                force = force.subtract(radial.scale(force.dot(radial)));
            }
            boolean light = MorphSessions.current(p).scale() < 1;
            drive(p, sweep(p, p, limit(velocity.add(force.scale(light ? 1.65 : 1)), light ? 1.9 : 1.5)));
        }
    }

    private Vec3 zipGoal(ServerPlayer p) {
        if (face == null) {
            Vec3 away = p.position().subtract(attached.position()).multiply(1, 0, 1).normalize();
            double gap = (p.getBbWidth() + attached.getBbWidth()) * .5 + .08;
            return attached.position().add(away.scale(gap))
                    .add(0, Math.max(0, anchor.y - attached.getY() - p.getBbHeight() * .5), 0);
        }
        var normal = face.getDirection().getNormal();
        if (normal.getY() != 0) return anchor.add(0, normal.getY() > 0 ? .03 : -p.getBbHeight() - .03, 0);
        double gap = p.getBbWidth() * .5 + .06;
        return new Vec3(anchor.x + normal.getX() * gap,
                Math.max(face.getBlockPos().getY(), anchor.y - p.getBbHeight() * .5), anchor.z + normal.getZ() * gap);
    }

    private static Vec3 sweep(ServerPlayer p, Entity mover, Vec3 motion) {
        Vec3 previous = Vec3.ZERO;
        int steps = Math.max(1, (int)Math.ceil(motion.length() / .16));
        for (int i = 1; i <= steps; i++) {
            Vec3 delta = motion.scale(i / (double) steps);
            var box = mover.getBoundingBox().move(delta).deflate(.0001);
            if (!CombatWorld.loaded(p, new Vec3(box.minX, box.minY, box.minZ), new Vec3(box.maxX, box.maxY, box.maxZ))
                    || !p.level().getWorldBorder().isWithinBounds(box)
                    || p.level().getBlockCollisions(mover, box).iterator().hasNext()) break;
            previous = delta;
        }
        return previous;
    }

    private static void drive(Entity entity, Vec3 velocity) {
        entity.setDeltaMovement(velocity);
        entity.hurtMarked = true;
    }

    private static Vec3 limit(Vec3 delta, double cap) {
        return delta.lengthSqr() <= cap * cap ? delta : delta.normalize().scale(cap);
    }

    private static boolean towable(ServerPlayer p, Entity entity) {
        // Java currently provides no party consent receipt; never tow players implicitly.
        return entity != p && entity.isAlive() && entity.level() == p.level() && !entity.isPassenger()
                && (entity instanceof ItemEntity || entity instanceof ExperienceOrb
                || entity instanceof LivingEntity body && !(body instanceof Player) && CombatWorld.canHit(p, body, true));
    }

    private static boolean mayDrive(ServerPlayer p) {
        var form = MorphSessions.current(p);
        return !form.nativeBody() && !p.isPassenger() && !p.getAbilities().flying && !p.isFallFlying()
                && !p.isSleeping() && !p.isChangingDimension() && !form.style().equals("braced")
                && !form.style().equals("wall") && !form.style().equals("locked");
    }

    void stop(ServerPlayer p) {
        visual.stop(p,true);
        reset(p);
    }

    private void reset(ServerPlayer p) {
        if (anchor != null) MorphResources.release(p, LEASE);
        anchor = offset = null;
        attached = null;
        face = null;
        block = null;
        reel = zip = false;
        obscured = -1;
        tension = 0;
    }

    void clear(ServerPlayer p) {
        visual.stop(p,false);
        reset(p);
        jumpWasDown = false;
        safeUntil = 0;
    }

    boolean safeFall(ServerPlayer p, long now) {
        if (p.level().dimension() != dimension || safeUntil == 0 || now > safeUntil) return false;
        safeUntil = 0;
        return true;
    }
}
