package com.whitecloud233.modid.omniparticles.client.render;

import java.util.BitSet;

/** 1,728 authoritative particle IDs, packed to exactly representable 24-bit float words. */
public final class ShaderGrainMask {
    public static final int WORDS=72, CAPACITY=1728;
    private ShaderGrainMask() {}
    public static float[] words(BitSet mask) {
        float[] result=new float[WORDS];
        for(int i=mask.nextSetBit(0);i>=0&&i<CAPACITY;i=mask.nextSetBit(i+1))
            result[i/24]+=(1<<(i%24));
        return result;
    }
}
