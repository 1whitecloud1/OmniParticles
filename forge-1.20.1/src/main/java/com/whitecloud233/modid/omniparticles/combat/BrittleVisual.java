package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Mode 19, combat_kinds.Brittle. The source shader owns every marked-body glyph. */
final class BrittleVisual {
    private static final int MODE=19;
    private static final float TTL=.4f;
    private BrittleVisual() {}

    static void show(ServerPlayer owner,LivingEntity target,int slot,int stacks) {
        var cast=CombatTuning.now(owner);
        double eye=target.getEyeY()-target.getY();
        float height=(float)(16*(eye>.1?Math.max(.6,Math.min(3,eye*1.1)):1.8));
        int word=CombatShaderPayload.word(cast);
        BedrockFxWire.track(owner,slot,MODE,0,target.position(),new float[]{stacks,height,word,0},
                new float[4],new float[4],TTL,owner.getEyePosition().distanceToSqr(target.position())<25);
    }

    static void stop(ServerPlayer owner,int slot) { BedrockFxWire.stop(owner,slot); }
}
