package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Original Bedrock combat uniform coordinate and word packing. */
final class CombatShaderPayload {
    private CombatShaderPayload() {}

    static float[] offset(Vec3 point, Vec3 origin, float word) {
        Vec3 delta=point.subtract(origin);
        return new float[]{(float)(16*delta.x),(float)(16*delta.y),(float)(-16*delta.z),word};
    }

    static float[] heading(Vec3 vector, float word) {
        return new float[]{(float)vector.x,(float)vector.y,(float)-vector.z,word};
    }

    static float scale(ServerPlayer owner) {
        return Forms.effectiveScale(owner,MorphSessions.current(owner));
    }

    static Vec3 chest(ServerPlayer owner) {
        return owner.position().add(0,18.*scale(owner)/16.,0);
    }

    static boolean near(ServerPlayer owner, Vec3 at) {
        return owner.getEyePosition().distanceToSqr(at)<25;
    }

    static int word(CombatTuning coat) { return word(coat,false); }

    static int word(CombatTuning coat, boolean empowered) {
        return (coat.element()==null?0:coat.element().shaderCode())+(coat.overdrive()?8:0)
                +(coat.strength()<1f?16:0)+(empowered?32:0);
    }
}
