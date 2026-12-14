package com.whitecloud233.modid.omniparticles.elements.client;

import com.whitecloud233.modid.omniparticles.elements.Reaction;

public final class ReactionGeometryCheck {
    public static void main(String[] args) {
        int cells=0;
        for (var reaction : Reaction.values()) {
            int count=0;
            for(int radius : new int[]{1,4,6,10}) for(int frame=1;frame<18;frame++) {
                for(int id=0;id<256;id++) {
                    var a=ReactionGeometry.sample(reaction,id,frame*ReactionGeometry.span(reaction)/18,radius);
                    if(a==null)continue;
                    if(!Double.isFinite(a.x()+a.y()+a.z()+a.width()+a.height()+a.depth()) ||
                            a.width()<0 || a.height()<0 || a.depth()<0 || a.alpha()<=0 || a.alpha()>1.001f
                            || Math.max(Math.abs(a.x()),Math.max(Math.abs(a.y()),Math.abs(a.z())))>18)
                        throw new AssertionError("Invalid screen effect geometry: "+reaction+" "+a);
                    count++;
                }
            }
            if(count<1024)throw new AssertionError("Sparse reaction: "+reaction);
            cells+=count;
        }
        System.out.println("OmniParticles P5 reaction geometry: "+cells+" finite visible cells across 15 effects");
    }
}
