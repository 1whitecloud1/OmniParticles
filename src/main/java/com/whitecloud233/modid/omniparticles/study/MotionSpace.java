package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.combat.Mobility;
import com.whitecloud233.modid.omniparticles.combat.PointTransfer;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Physical evidence and short, collision-checked impulses shared by the two movement studies. */
final class MotionSpace {
    private MotionSpace() {}

    static boolean mobile(ServerPlayer p) {
        return !p.isPassenger() && !p.isSleeping() && !p.isChangingDimension() && !p.isFallFlying()
                && !p.getAbilities().flying && !Forms.transiting(p) && !Forms.externalMotion(p)
                && !PointTransfer.flying(p) && !Mobility.scouting(p);
    }

    static Vec3 flat(Vec3 v) {
        return v.horizontalDistanceSqr() > 1e-6 ? new Vec3(v.x, 0, v.z).normalize() : Vec3.ZERO;
    }

    static Vec3 tangent(Vec3 sample, Vec3 look) {
        Vec3 direction = flat(sample), aim = flat(look);
        if (direction == Vec3.ZERO || aim == Vec3.ZERO) return Vec3.ZERO;
        Vec3 side = new Vec3(-direction.z, 0, direction.x);
        return side.dot(aim) < 0 ? side.reverse() : side;
    }

    static boolean swept(ServerPlayer p, Vec3 velocity) {
        double length = velocity.length();
        if (!Double.isFinite(length) || length > 4) return false;
        int count = Math.max(1, (int)Math.ceil(length / .18));
        AABB box = p.getBoundingBox();
        for (int i = 1; i <= count; i++)
            if (!StudySpace.clear(p, box.move(velocity.scale(i / (double)count)))) return false;
        return true;
    }

    static boolean push(ServerPlayer p, Vec3 velocity) {
        if (!swept(p, velocity)) return false;
        p.setDeltaMovement(velocity);
        p.hurtMarked = true;
        return true;
    }

    private static boolean solid(ServerPlayer p, AABB box) {
        return CombatWorld.loaded(p, new Vec3(box.minX, box.minY, box.minZ), new Vec3(box.maxX, box.maxY, box.maxZ))
                && p.serverLevel().getBlockCollisions(p, box.deflate(.0001)).iterator().hasNext();
    }

    static boolean grounded(ServerPlayer p) {
        if (!p.onGround()) return false;
        AABB box = p.getBoundingBox();
        return solid(p, new AABB(box.minX, box.minY - .14, box.minZ, box.maxX, box.minY, box.maxZ));
    }

    static boolean tunnel(ServerPlayer p) {
        if (!grounded(p)) return false;
        Vec3 at = p.position();
        // The source checks a standard standing body above the cube, not an adjacent wall.
        return solid(p, new AABB(at.x - .275, at.y + .85, at.z - .275, at.x + .275, at.y + 1.8, at.z + .275));
    }

    static boolean ballFits(ServerPlayer p) {
        var ball = new MorphState("ball", MorphSessions.current(p).scale(), "", 0);
        return StudySpace.clear(p, Forms.dimensions(p, ball, Pose.STANDING).makeBoundingBox(p.position()));
    }

    /** Confirm the same horizontal contact used by SurfaceMotion; a pose alone isn't a wall. */
    static Direction wall(ServerPlayer p) {
        var state = MorphSessions.current(p);
        boolean paper = state.form().equals("paper");
        Vec3 from = p.position().add(0, paper ? .65 * Forms.effectiveScale(p, state) : p.getBbHeight() * .55, 0);
        double reach = paper ? .85 * Math.max(1, Forms.effectiveScale(p, state)) : p.getBbWidth() * .5 + .26;
        Direction nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Direction face : Direction.Plane.HORIZONTAL) {
            Vec3 end = from.add(Vec3.atLowerCornerOf(face.getNormal()).scale(reach));
            if (!CombatWorld.loaded(p, from, end)) continue;
            var hit = CombatWorld.blockClip(p, from, end);
            if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != face.getOpposite()) continue;
            double distance = from.distanceToSqr(hit.getLocation());
            if (distance < best) { best = distance; nearest = face; }
        }
        return nearest;
    }
}
