package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Pure presentation of occupied orbit slots and paid projectile paths, per combat_fx.py. */
final class CannonVisual {
    private static final float TTL=.4f;
    private CannonVisual() {}

    static Vec3 slot(ServerPlayer owner,double turn,long javaTick) {
        double size=CombatShaderPayload.scale(owner), a=turn*2*Math.PI+(javaTick%100000)*.18;
        return owner.position().add(Math.cos(a)*1.25*size,1.15*size,Math.sin(a)*1.25*size);
    }

    static void orbit(ServerPlayer owner,int slot,Vec3 where,double turn,CannonMaterial block,CombatTuning coat) {
        Vec3 feet=owner.position(), facing=Vec3.directionFromRotation(0,owner.yBodyRot);
        float scale=CombatShaderPayload.scale(owner);
        Vec3 back=feet.add(0,21.*scale/16.,0).subtract(facing.scale(2.5*scale/16.));
        BedrockFxWire.track(owner,slot,20,0,feet,CombatShaderPayload.offset(where,feet,block.tile()),
                CombatShaderPayload.offset(back,feet,block.ink()),
                new float[]{6.4f*Math.min(2,scale),(float)turn,
                        CombatShaderPayload.word(coat,block.matches(coat.element())),0},TTL,true);
    }

    static void shot(ServerPlayer owner,int slot,Vec3 where,Vec3 velocity,int merged,CannonMaterial block,
                     CombatTuning coat,boolean powered) {
        float size=7f*(merged>=2?Math.min(2.6f,1.8f+.2f*(merged-2)):1f);
        BedrockFxWire.track(owner,slot,21,0,where,CombatShaderPayload.heading(velocity,merged),
                new float[]{block.tile(),block.ink(),block.category(),size},
                new float[]{CombatShaderPayload.word(coat,powered),0,0,0},TTL,CombatShaderPayload.near(owner,where));
    }

    static void lift(ServerPlayer owner,Vec3 foot,Vec3 destination,CannonMaterial block) {
        BedrockFxWire.send(owner,23,8,foot,new float[]{0,block.ink(),block.tile(),0},
                CombatShaderPayload.offset(destination,foot,0),new float[4],.35f,true);
    }

    static void devour(ServerPlayer owner,Vec3 from,double turn,CannonMaterial block) {
        BedrockFxWire.send(owner,23,9,from,new float[]{0,block.ink(),block.tile(),(float)turn},
                CombatShaderPayload.offset(CombatShaderPayload.chest(owner),from,0),
                new float[4],.45f,CombatShaderPayload.near(owner,from));
    }

    static void muzzle(ServerPlayer owner,Vec3 origin,Vec3 aim,int merged,CannonMaterial block,
                       CombatTuning coat,boolean powered) {
        BedrockFxWire.send(owner,23,10,origin,new float[]{0,block.ink(),block.category(),merged},
                CombatShaderPayload.heading(aim,CombatShaderPayload.word(coat,powered)),
                new float[4],.25f,CombatShaderPayload.near(owner,origin));
    }

    static void impact(ServerPlayer owner,Vec3 contact,Vec3 aim,int merged,double radius,CannonMaterial block,
                       CombatTuning coat,boolean powered) {
        BedrockFxWire.send(owner,23,1,contact,new float[]{(float)(16*radius),block.ink(),block.category(),merged},
                CombatShaderPayload.heading(aim,CombatShaderPayload.word(coat,powered)),
                new float[4],merged>1?1.4f:.9f,CombatShaderPayload.near(owner,contact));
    }

    static void stop(ServerPlayer owner,int slot) { BedrockFxWire.stop(owner,slot); }
}
