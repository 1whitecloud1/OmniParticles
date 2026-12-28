package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** Native Java movement, safe destination lookup, and per-form stances. */
final class MimicMobility {
    static final Set<String> MOVES = Set.of("dash", "hop", "mount_jump", "pounce", "dive", "phase_dash", "blink",
        "tuck", "rest", "curl", "inflate", "split", "climb", "rail_dash", "fuel_rail", "riptide", "vanish",
        "feign", "burrow", "drop_weight", "reel", "leash_anchor", "push_cell");

    private MimicMobility() {}

    static boolean perform(ServerPlayer p, CompoundTag state, String action, float charge) {
        String species = MimicAppearance.species(state);
        Vec3 aim = p.getLookAngle(), forward = new Vec3(aim.x, 0, aim.z).normalize();
        return switch (action) {
            case "dash" -> {
                boolean water = Set.of("cod","salmon","tropicalfish","dolphin","tadpole","nautilus","zombie_nautilus").contains(species);
                if (water && !p.isInWater()) yield false;
                yield launch(p, water ? aim.scale(1.27) : forward.scale(1.06).add(0,.22,0));
            }
            case "hop" -> launch(p, forward.scale("rabbit".equals(species) ? .84 : .55)
                .add(0, "breeze".equals(species) ? 1.23 : "goat".equals(species) ? .86 : .50, 0));
            case "pounce" -> "creaking".equals(species) ? MimicCreaking.pounce(p, forward)
                : launch(p, forward.scale(.84).add(0,"fox".equals(species) ? .85 : .52,0));
            case "dive" -> !p.onGround() && launch(p, forward.scale(1.5).add(0,-.55,0));
            case "mount_jump" -> p.onGround() && launch(p, forward.scale(.55+.45*charge).add(0,.46+.54*charge,0));
            case "blink" -> blink(p, state, "enderman".equals(species) ? 32 : 12, false);
            case "phase_dash" -> blink(p, state, 6, true);
            case "climb" -> p.horizontalCollision && launch(p, new Vec3(0,.28,0));
            case "rail_dash" -> onRail(p) && launch(p, forward.scale(1.1));
            case "fuel_rail" -> {
                if (!onRail(p)) yield false;
                var cost = MimicItems.find(p, Items.COAL, Items.CHARCOAL);
                if (cost == null || !launch(p, forward.scale(1.6))) yield false;
                cost.consume(p);
                yield true;
            }
            case "riptide" -> p.isInWaterOrRain() && launch(p, aim.scale(1.8));
            case "rest" -> "camel_husk".equals(species) && !p.onGround() && !"rest".equals(MimicAppearance.posture(state))
                ? false : toggle(p, state, "rest");
            case "curl" -> MimicLaterTraits.curl(p, state);
            case "tuck", "feign" -> toggle(p, state, "shell");
            case "split" -> toggle(p, state, "split");
            case "inflate" -> stance(p, state, switch (MimicAppearance.posture(state)) {
                case "alert" -> "shell"; case "shell" -> ""; default -> "alert";
            });
            case "vanish" -> p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 160, 0, false, false));
            case "burrow" -> p.onGround() && p.level().getBlockState(p.blockPosition().below()).is(BlockTags.BASE_STONE_OVERWORLD)
                && toggle(p, state, "shell");
            case "drop_weight" -> !p.onGround() && launch(p, new Vec3(0,-1.35,0));
            case "reel" -> MimicFlights.reel(p);
            case "push_cell" -> {
                var at=p.position().add(Vec3.atLowerCornerOf(p.getDirection().getNormal()));
                if(!MimicForms.fits(p,state,at))yield false;
                p.connection.teleport(at.x,at.y,at.z,p.getYRot(),p.getXRot());
                yield true;
            }
            case "leash_anchor" -> p.onGround() && p.level().getBlockState(p.blockPosition().below()).is(BlockTags.FENCES)
                && toggle(p, state, "rest");
            default -> false;
        };
    }

    static boolean launch(ServerPlayer p, Vec3 v) {
        if (v.lengthSqr() < 1e-6 || p.isPassenger() || p.isVehicle()) return false;
        p.setDeltaMovement(v);
        p.hurtMarked = true;
        p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY()+.18, p.getZ(), 8, .25,.10,.25,.01);
        return true;
    }

    static boolean stance(ServerPlayer p, CompoundTag tag, String next) {
        if (MimicAppearance.posture(tag).equals(next)) return false;
        var copy = tag.copy();
        if (next.isEmpty()) copy.remove("Pose"); else copy.putString("Pose", next);
        return MimicForms.enter(p, copy);
    }

    private static boolean toggle(ServerPlayer p, CompoundTag tag, String stance) {
        return stance(p, tag, stance.equals(MimicAppearance.posture(tag)) ? "" : stance);
    }

    private static boolean onRail(ServerPlayer p) {
        return p.level().getBlockState(p.blockPosition()).is(BlockTags.RAILS)
            || p.level().getBlockState(p.blockPosition().below()).is(BlockTags.RAILS);
    }

    static boolean blink(ServerPlayer p, CompoundTag tag, int maxDistance, boolean phase) {
        var level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), origin = p.position();
        int limit = maxDistance;
        for (int i = 1; i <= maxDistance; i++) {
            if (!level.hasChunkAt(BlockPos.containing(origin.add(look.scale(i))))) { limit = i - 1; break; }
        }
        Vec3 end = eye.add(look.scale(limit));
        if (!phase) {
            var wall = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (wall.getType() == HitResult.Type.BLOCK)
                limit = (int) Math.floor(eye.distanceTo(wall.getLocation()) - p.getBbWidth() * .5);
        }
        for (int step = limit * 2; step >= 2; step--) {
            var next = origin.add(look.scale(step * .5));
            var pos = BlockPos.containing(next);
            if (pos.getY() < level.getMinBuildHeight() + 1 || pos.getY() + p.getBbHeight() >= level.getMaxBuildHeight()
                    || !level.getFluidState(pos).isEmpty() || !MimicForms.fits(p, tag, next)) continue;
            level.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY()+.4, p.getZ(), 18, .35,.35,.35,.08);
            p.connection.teleport(next.x, next.y, next.z, p.getYRot(), p.getXRot());
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
            p.playSound(SoundEvents.ENDERMAN_TELEPORT, .75F, 1F);
            return true;
        }
        return false;
    }
}
