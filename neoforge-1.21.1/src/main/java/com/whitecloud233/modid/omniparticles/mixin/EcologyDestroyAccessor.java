package com.whitecloud233.modid.omniparticles.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerPlayerGameMode.class)
public interface EcologyDestroyAccessor {
    @Accessor("isDestroyingBlock") boolean omni$isDestroyingBlock();
    @Accessor("destroyPos") BlockPos omni$destroyPos();
    @Accessor("destroyProgressStart") int omni$destroyProgressStart();
    @Accessor("gameTicks") int omni$gameTicks();
}
