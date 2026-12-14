package com.whitecloud233.modid.omniparticles.elements;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Tick-owned per dimension, never serializes live effects or keeps unloaded worlds alive. */
final class ReactionTimeline {
    private static final int LIMIT = 512;
    private final List<Beat> beats = new ArrayList<>();
    private final List<Watch> watches = new ArrayList<>();

    private record Beat(long due, ReactionEffect effect, Consumer<ReactionEffect> action) {}
    private record Watch(long expires, ReactionEffect effect, Frame frame) {}
    @FunctionalInterface interface Frame { boolean tick(ReactionEffect effect, long remaining); }

    void after(ReactionEffect effect, int ticks, Consumer<ReactionEffect> action) {
        if (beats.size() < LIMIT) beats.add(new Beat(effect.level().getGameTime() + ticks, effect, action));
    }

    void watch(ReactionEffect effect, int ticks, Frame rule) {
        if (watches.size() < LIMIT) watches.add(new Watch(effect.level().getGameTime() + ticks, effect, rule));
    }

    void tick(ServerLevel level) {
        long now = level.getGameTime();
        for (var beat : List.copyOf(beats)) {
            if (!beat.effect.valid()) beats.remove(beat);
            else if (now >= beat.due && beats.remove(beat)) beat.action.accept(beat.effect);
        }
        for (var watch : List.copyOf(watches)) {
            if (!watch.effect.valid() || now > watch.expires
                    || !watch.frame.tick(watch.effect, watch.expires-now) || now == watch.expires) watches.remove(watch);
        }
    }

    void launchCollision(ReactionEffect e) {
        watch(e, 20, new Frame() {
            private boolean airborne;
            @Override public boolean tick(ReactionEffect x, long remaining) {
                boolean onGround = x.target().onGround();
                boolean landed = onGround && airborne;
                if (!onGround) airborne = true;
                Vec3 forward = x.aim().scale(.32);
                boolean blocked = x.endClear(x.target(), forward).distanceToSqr(x.target().position()) < .08;
                if (landed || blocked) x.hit(x.target(), 3.5f);
                return !landed && !blocked && remaining > 0;
            }
        });
    }
}
