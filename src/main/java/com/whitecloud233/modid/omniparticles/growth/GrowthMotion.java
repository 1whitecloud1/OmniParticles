package com.whitecloud233.modid.omniparticles.growth;

import com.whitecloud233.modid.omniparticles.combat.Mobility;
import com.whitecloud233.modid.omniparticles.combat.PointTransfer;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Short-lived, server-observed paths. No carry-over across bodies, teleports or interrupted poses. */
final class GrowthMotion {
    private Vec3 last, path, relay, wall, buried;
    private long tick, shallowSince = -1, sandSince = -1, stillSince = -1;
    private String soil = "";
    private boolean land;

    void reset() {
        last = path = relay = wall = buried = null;
        shallowSince = sandSince = stillSince = -1;
        soil = "";
        land = false;
    }

    static boolean mobile(ServerPlayer p) {
        return !p.isPassenger() && !p.isSleeping() && !p.isFallFlying() && !p.getAbilities().flying
                && !Forms.externalMotion(p) && !Forms.transiting(p) && !PointTransfer.flying(p) && !Mobility.scouting(p);
    }

    static boolean grounded(ServerPlayer p) {
        return solid(p, box(p.position(), .16, -.09, 0));
    }

    private static AABB box(Vec3 pos, double r, double low, double high) {
        return new AABB(pos.x - r, pos.y + low, pos.z - r, pos.x + r, pos.y + high, pos.z + r);
    }

    private static boolean solid(ServerPlayer p, AABB box) {
        return p.level().hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                && p.level().getBlockCollisions(p, box.deflate(.00001)).iterator().hasNext();
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        double x = a.x - b.x, z = a.z - b.z;
        return x*x + z*z;
    }

    void step(ServerPlayer p, GrowthProfile profile, MorphState state, long now) {
        if (!mobile(p)) { reset(); return; }
        Vec3 pos = p.position();
        if (last != null && (now - tick > 4 || last.distanceToSqr(pos) > 16)) reset();
        last = pos;
        tick = now;
        switch (state.form()) {
            case "cube" -> {
                boolean ground = grounded(p);
                if (!ground || profile.known("ball")) path = null;
                else if (path == null) path = pos;
                else if (horizontal(path, pos) >= 4) profile.record(p, "ball");
                boolean tunnel = ground && solid(p, box(pos, .275, .85, 1.8));
                if (reached(p, "cube", pos, tunnel)) {
                    profile.record(p, "ball");
                    profile.record(p, "small");
                }
            }
            case "ribbon" -> {
                boolean grip = state.style().equals("climb") || state.style().equals("ceiling");
                if (grip && !profile.known("tether")) profile.record(p, "tether");
                reached(p, "ribbon", pos, grip);
            }
            case "paper" -> {
                boolean glide = state.style().equals("glide") && !p.onGround() && !p.isInWater();
                reached(p, "paper", pos, glide);
                if (glide) {
                    if (path == null) path = pos;
                    if (horizontal(path, pos) >= 64) land = true;
                } else {
                    if (path != null && grounded(p) && (land || horizontal(path, pos) >= 64)) profile.record(p, "wings");
                    path = null;
                    land = false;
                }
                if (!state.style().equals("wall")) { wall = null; stillSince = -1; }
                else if (wall == null || wall.distanceToSqr(pos) >= .01) { wall = pos; stillSince = now; }
                else if (now - stillSince >= 40) profile.record(p, "camouflage");
            }
            case "sand" -> {
                if (state.style().equals("buried")) {
                    if (buried == null) buried = pos;
                } else if (buried != null) {
                    if (buried.distanceToSqr(pos) >= 1) Growth.relay(p, "sand");
                    buried = null;
                }
            }
            case "native", "human" -> observeHuman(p, profile, state, pos, now);
            default -> reset();
        }
    }

    private boolean reached(ServerPlayer p, String form, Vec3 pos, boolean valid) {
        if (!valid) { relay = null; return false; }
        if (relay == null) relay = pos;
        boolean enough = form.equals("ribbon") ? pos.y - relay.y >= 3 : horizontal(relay, pos) >= (form.equals("paper") ? 16 : 4);
        if (enough) { Growth.relay(p, form); relay = pos; }
        return enough;
    }

    private void observeHuman(ServerPlayer p, GrowthProfile profile, MorphState state, Vec3 pos, long now) {
        if (!profile.known("puddle")) {
            boolean shallow = !state.nativeBody() && state.scale() == 1f && p.level().getFluidState(p.blockPosition()).is(FluidTags.WATER)
                    && !p.level().getFluidState(BlockPos.containing(pos.add(0, 1.4, 0))).is(FluidTags.WATER);
            if (!shallow) shallowSince = -1;
            else if (shallowSince < 0) shallowSince = now;
            else if (now - shallowSince >= 60) profile.record(p, "puddle");
        }
        if (!profile.known("sand")) {
            String floor = "";
            if (p.isShiftKeyDown() && grounded(p)) {
                var at = BlockPos.containing(pos.add(0, -.12, 0));
                String id = BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(at).getBlock()).toString();
                String material = GrowthRules.material(id);
                if (material.startsWith("soil|") && profile.known(material)) floor = material;
            }
            if (!soil.equals(floor)) { sandSince = now; soil = floor; }
            if (!soil.isEmpty() && now - sandSince >= 40) profile.record(p, "sand");
        }
        if (profile.known("vine") && !profile.known("ribbon")) {
            if (!solid(p, box(pos, .45, .5, .7))) path = null;
            else if (path == null) path = pos;
            else if (horizontal(path, pos) >= 9) profile.record(p, "ribbon");
        }
    }
}
