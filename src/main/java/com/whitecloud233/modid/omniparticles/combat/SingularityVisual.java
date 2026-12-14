package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;

/** Bedrock mode 22 and 23/2..4. Sampling is read-only and never changes pull settlement. */
final class SingularityVisual {
    private static final int SLOT=22000;
    private static final int DEFAULT_INK=0x9275ba;
    private static final float TTL=.4f;
    private final ArrayDeque<Integer> inks=new ArrayDeque<>(6);
    private boolean showing;

    void begin() { inks.clear(); }

    void addInk(int rgb) {
        inks.remove(rgb);
        inks.addFirst(rgb);
        while(inks.size()>6)inks.removeLast();
    }

    void track(ServerPlayer owner,Vec3 at,Vec3 velocity,boolean pulling,double radius,CombatTuning cast) {
        int[] pair=palette();
        showing=BedrockFxWire.track(owner,SLOT,22,0,at,
                CombatShaderPayload.heading(velocity,pulling?1:0),
                new float[]{pair[0],cast.stage(),(float)radius,CombatShaderPayload.word(cast)},
                new float[]{pair[1],0,0,0},TTL,CombatShaderPayload.near(owner,at))||showing;
    }

    void open(ServerPlayer owner,Vec3 at,double radius,CombatTuning cast) {
        stop(owner); // Flight does not contribute age to the expanding pull stage.
        track(owner,at,Vec3.ZERO,true,radius,cast);
    }

    void stop(ServerPlayer owner) {
        if(showing)BedrockFxWire.stop(owner,SLOT);
        showing=false;
    }

    void terminal(ServerPlayer owner,Vec3 at,double radius,boolean absorb,CombatTuning cast) {
        int[] pair=palette();
        BedrockFxWire.send(owner,23,absorb?3:2,at,
                new float[]{(float)(16*radius),pair[0],pair[1],CombatShaderPayload.word(cast)},
                absorb?CombatShaderPayload.offset(CombatShaderPayload.chest(owner),at,0):new float[4],
                new float[4],absorb?1f:1.4f,CombatShaderPayload.near(owner,at));
    }

    static void wave(ServerPlayer owner,Vec3 at,double radius,CombatTuning cast) {
        BedrockFxWire.send(owner,23,4,at,new float[]{(float)(16*radius),CombatShaderPayload.word(cast),0,0},
                new float[4],new float[4],1f,true);
    }

    private int[] palette() {
        Integer[] values=inks.toArray(Integer[]::new);
        if(values.length==0) values=new Integer[]{DEFAULT_INK};
        return new int[]{pair(values[0],values[1%values.length]),
                pair(values[2%values.length],values[3%values.length])};
    }

    private static int pair(int a,int b) { return fourBit(a)+4096*fourBit(b); }

    private static int fourBit(int rgb) {
        return ((((rgb>>16&255)+8)/17)<<8)|((((rgb>>8&255)+8)/17)<<4)|((rgb&255)+8)/17;
    }
}
