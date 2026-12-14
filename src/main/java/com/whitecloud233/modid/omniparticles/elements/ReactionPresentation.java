package com.whitecloud233.modid.omniparticles.elements;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/** Presentation watches authoritative cast beats, with no gameplay writes. */
final class ReactionPresentation {
    private ReactionPresentation() {}

    static void cue(ReactionEffect e) {
        ReactionSounds.play(e);
        if (Boolean.getBoolean("omniparticles.nativeQa"))
            org.slf4j.LoggerFactory.getLogger("OmniNativeQA").info("OMNI_P5_REACTION id={} caster={}", e.reaction(), e.owner().getGameProfile().getName());
    }

    static void particles(ReactionEffect e, ParticleOptions p, Vec3 at, int count, double span) {
        e.level().sendParticles(p, at.x, at.y, at.z, count, span, .28, span, .08);
    }
}
