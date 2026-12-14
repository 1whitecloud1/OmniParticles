package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Geometry is the source's modes 6/9/11. Never broadcast a target coordinate or screen frame. */
final class ScoutVisual {
    private static final float[] NIL={0,0,0,0};
    private ScoutVisual(){}
    static void flying(ServerPlayer p,Vec3 at,Vec3 velocity,float skin,float gear,boolean legal,float transfer){
        // Source EYE receives blocks/source-tick in (x,y,-z), not the Java 20 Hz delta.
        BedrockFxWire.track(p,61000,6,0,at,new float[]{(float)velocity.x,(float)velocity.y,(float)-velocity.z,0},
            NIL,new float[]{skin,0,0,gear},.65f,false);
        BedrockFxWire.trackPrivate(p,61001,11,0,at,new float[]{1,(float)Math.min(1,velocity.length()/.35),legal||transfer>=0?1:2,0},
            new float[]{Math.max(0,transfer),0,0,0},NIL,.65f);
    }
    static void stop(ServerPlayer p,boolean hurt){
        if(p.isRemoved()||p.serverLevel().getServer().isStopped())return;
        BedrockFxWire.stop(p,61000);BedrockFxWire.stopPrivate(p,61001);
        if(hurt)BedrockFxWire.trackPrivate(p,61001,11,0,p.getEyePosition(),new float[]{1,0,0,1},NIL,NIL,2);
    }
}
