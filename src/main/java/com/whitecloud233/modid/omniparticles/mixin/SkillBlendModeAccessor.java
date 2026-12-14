package com.whitecloud233.modid.omniparticles.mixin;

import com.mojang.blaze3d.shaders.BlendMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BlendMode.class)
public interface SkillBlendModeAccessor {
    @Accessor("lastApplied")
    static BlendMode omni$getLastApplied() { throw new AssertionError(); }

    @Accessor("lastApplied")
    static void omni$setLastApplied(BlendMode value) { throw new AssertionError(); }
}
