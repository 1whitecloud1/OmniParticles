package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Authored FX 28, independent of damage or the combo ledger. */
final class ComboShader {
    static final List<String> FORMS = List.of("human","cube","ball","swarm","puddle","ribbon","paper","sand","shell");
    private static final float[] RADIUS = {4f,2.5f,2f,2f,3.5f,3f,2.2f,2.6f,2f,3f};
    private ComboShader() {}
    static boolean entry(ServerPlayer player,String form) {
        int index=FORMS.indexOf(form);
        return index>=0&&emit(player,index,.45f,ElementLoadout.equipped(player).orElse(null));
    }
    static boolean climax(ServerPlayer player) { return emit(player,FORMS.size(),1.2f,null); }
    private static boolean emit(ServerPlayer player,int param,float seconds,Element element) {
        Vec3 aim=player.getLookAngle();
        if(param!=FORMS.size()) aim=aim.multiply(1,0,1);
        if(aim.lengthSqr()<.000001) aim=Vec3.directionFromRotation(0,player.getYRot());
        aim=aim.normalize();
        float reach=16f*Math.max(.25f,Math.min(12f,RADIUS[param]*Forms.effectiveScale(player,MorphSessions.current(player))));
        return BedrockFxWire.send(player,28,param,player.position(),new float[]{(float)aim.x,(float)aim.y,(float)-aim.z,reach},
            new float[]{seconds,ReactionShader.code(element),0,0},new float[4],seconds,true);
    }
}
