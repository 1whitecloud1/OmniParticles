package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Server-visible baseline cues. This adapter owns no damage or duration rules. */
final class CombatFx {
    static final DustParticleOptions PURPLE = dust(0xbb98ff, 1.2f), DARK = dust(0x251139, 1.5f),
            GOLD = dust(0xffc76b, 1.1f), EDGE = dust(0x9463ff, 1.0f);
    private CombatFx() {}

    static DustParticleOptions dust(int rgb, float scale) {
        return new DustParticleOptions(new Vector3f((rgb >> 16) / 255f, (rgb >> 8 & 255) / 255f,
                (rgb & 255) / 255f), scale);
    }

    static ParticleOptions block(BlockState state) {
        return new BlockParticleOption(ParticleTypes.BLOCK, state);
    }

    static void sound(ServerPlayer caster, Vec3 at, SoundEvent effect, float volume, float pitch) {
        caster.serverLevel().playSound(null, at.x, at.y, at.z, effect, SoundSource.PLAYERS, volume, pitch);
    }

    static void sound(ServerPlayer caster, Vec3 at, Holder<SoundEvent> effect, float volume, float pitch) {
        sound(caster, at, effect.value(), volume, pitch);
    }

    static void puff(ServerPlayer caster, ParticleOptions particle, Vec3 at, int count, double spread) {
        caster.serverLevel().sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, .005);
    }

    static void line(ServerPlayer caster, ParticleOptions particle, Vec3 start, Vec3 end) {
        int steps = Math.min(24, Math.max(1, (int) Math.ceil(start.distanceTo(end) * 2.5)));
        for (int i = 1; i <= steps; i++) puff(caster, particle, start.lerp(end, i / (double) steps), 1, .012);
    }
}
