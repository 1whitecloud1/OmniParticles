package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.combat.DetachedGrains;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.util.BitSet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** Bedrock's two 250-grain bands. Owns no targeting, damage, duration or loan. */
final class SwarmWrapVisual {
    private static final int FIRST_SLOT=4140;
    private static final float[] EMPTY={0,0,0,0};
    private static final float TTL=.30f;
    private ResourceKey<Level> dimension;
    private float width,height,claim;
    private boolean visible;

    void begin(ServerPlayer p,LivingEntity target,BitSet ids) {
        float colors=ids.isEmpty()&&visible?claim:DetachedGrains.span(ids);
        clear(p);
        claim=colors;
        width=target.getBbWidth();
        height=target.getBbHeight();
        update(p,target);
    }

    void update(ServerPlayer p,LivingEntity target) {
        if(target.level()!=p.level())return;
        float[] a={width,height,0,0};
        float[] c={claim,0,0,DetachedGrains.palette(p)};
        boolean low=BedrockFxWire.track(p,FIRST_SLOT,12,0,target.position(),a,EMPTY,c,TTL,false);
        boolean high=BedrockFxWire.track(p,FIRST_SLOT+1,12,1,target.position(),a,EMPTY,c,TTL,false);
        if(low||high){visible=true;dimension=p.level().dimension();}
    }

    void clear(ServerPlayer p) {
        if(visible&&p.level().dimension().equals(dimension)) {
            BedrockFxWire.stop(p,FIRST_SLOT);
            BedrockFxWire.stop(p,FIRST_SLOT+1);
        }
        visible=false;
        dimension=null;
    }
}
