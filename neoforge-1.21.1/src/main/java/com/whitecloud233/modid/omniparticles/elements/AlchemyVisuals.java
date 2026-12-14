package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Authoritative 27 ALCHEMY_STYLES wire write, not gameplay or terrain ownership. */
final class AlchemyVisuals {
    enum Style { BLOOM_FRUIT, QUICKSAND_MIRE, STORM_CLOUD, STEAM_WALL, SANDSTORM_VORTEX, ENCHANTED_RAIL }
    private AlchemyVisuals() {}

    static boolean send(ServerPlayer owner,int slot,Style style,Vec3 start,Vec3 point,
                        Vec3 javaVelocity,Element recipe,double radius,long remainingTicks) {
        if(remainingTicks<=0)return false;
        boolean rail=style==Style.ENCHANTED_RAIL;
        Vec3 origin=rail?start.lerp(point,.5):point;
        Vec3 from=rail?ReactionShader.modelOffset(start,origin):Vec3.ZERO;
        Vec3 sourceMotion=javaVelocity.scale(2d/3d);
        float secs=remainingTicks/20f;
        return BedrockFxWire.track(owner,slot,27,style.ordinal(),origin,
                ReactionShader.vec(from,(float)(16*radius)),
                new float[]{(float)sourceMotion.x,(float)sourceMotion.y,(float)-sourceMotion.z,ReactionShader.code(recipe)},
                new float[]{secs,0,0,0},Math.min(.35f,secs),true);
    }

    static void stop(ServerPlayer owner,int slot) { BedrockFxWire.stop(owner,slot); }
}
