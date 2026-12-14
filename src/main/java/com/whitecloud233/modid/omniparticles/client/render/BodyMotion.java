package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/** Client-side impulse readback only; dust never moves the actual player. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT)
public final class BodyMotion {
    private static final Map<Player, Trail> TRACKS = new WeakHashMap<>();

    private BodyMotion() {}

    static Trail get(Player player) {
        return TRACKS.get(player);
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var level = Minecraft.getInstance().level;
        if (level == null) {
            TRACKS.clear();
            return;
        }
        TRACKS.keySet().removeIf(p -> p.level() != level || p.isRemoved() || ClientMorphs.current(p).nativeBody());
        for (Player player : level.players()) {
            if (ClientMorphs.current(player).nativeBody()) continue;
            TRACKS.computeIfAbsent(player, Trail::new).tick(player);
        }
    }

    static final class Trail {
        private Vec3 position;
        private Vec3 previous = Vec3.ZERO;
        private Vec3 direction = Vec3.ZERO;
        private boolean grounded, water;
        private int time;
        private float duration = 24;
        private float strength;
        private float lift;

        Trail(Player p) {
            position = p.position();
            grounded = p.onGround();
            water = p.isInWater();
        }

        void tick(Player p) {
            Vec3 velocity = p.position().subtract(position);
            position = p.position();
            boolean ground = p.onGround();
            boolean wet = p.isInWater();
            if (velocity.lengthSqr() > 16) {
                time = 0;
            } else if (!water && wet && previous.y < -.18) {
                impulse(previous, Math.min(.7f, (float) -previous.y), .37f);
            } else if (!grounded && ground && previous.y < -.22) {
                impulse(previous, Math.min(.94f, (float) -previous.y * 1.35f), .12f);
            } else if (previous.horizontalDistanceSqr() > .018 && velocity.horizontalDistanceSqr()
                    < previous.horizontalDistanceSqr() * .18 && (ground || p.horizontalCollision)) {
                impulse(previous, p.horizontalCollision ? .4f : .23f, .09f);
            }
            if (time > 0) time--;
            if (time == 24) {
                var floor = p.level().getBlockState(p.getOnPos());
                float scale = ClientMorphs.current(p).scale();
                duration = (floor.is(BlockTags.ICE) ? 31f : floor.is(Blocks.HONEY_BLOCK) ? 15f : 24f)
                        * Mth.clamp((float) Math.sqrt(scale), .76f, 1.32f);
                time = (int) duration;
            }
            grounded = ground;
            water = wet;
            previous = velocity;
        }

        void impulse(Vec3 motion, float power, float rise) {
            float yaw = (float) Math.atan2(motion.x, motion.z);
            double side = motion.horizontalDistanceSqr() > .005 ? .8 : 0;
            direction = new Vec3(Math.sin(yaw)*side, 0, Math.cos(yaw)*side);
            time = 25;
            duration = 24f;
            strength = power;
            lift = rise;
        }

        float spread(float partial) {
            return time <= 0 ? 0f : strength * Mth.clamp((time - partial) / duration, 0f, 1f);
        }
        float airborne() {
            return grounded ? 0f : Mth.clamp((float) -previous.y - .25f, 0f, .6f);
        }
        float up() { return lift; }
        Vec3 direction() { return direction; }
    }
}
