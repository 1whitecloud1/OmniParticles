package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Source combat_kinds._shatter and combat_fx.shatter, mode 23 / param 0. */
final class DeconstructShatterVisual {
    private DeconstructShatterVisual() {}

    static void landed(ServerPlayer owner,Vec3 feet,int rgb,Vec3 aim,CombatTuning cast) {
        double scale=CombatShaderPayload.scale(owner);
        double radius=3.5*scale;
        if(cast.is(Element.LANTERN))radius=7*scale*cast.strength();
        else if(cast.is(Element.WATER))radius=4.5*scale*cast.strength();
        else if(cast.is(Element.AMBER))radius=(cast.overdrive()?6.5:5.)*scale*cast.strength();
        BedrockFxWire.send(owner,23,0,feet,
                new float[]{(float)(16*radius),rgb,CombatShaderPayload.word(cast),0},
                CombatShaderPayload.offset(CombatShaderPayload.chest(owner),feet,0),
                CombatShaderPayload.heading(aim.normalize(),0),1.3f,CombatShaderPayload.near(owner,feet));
    }
}
