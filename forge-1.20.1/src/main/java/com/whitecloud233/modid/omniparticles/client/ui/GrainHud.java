package com.whitecloud233.modid.omniparticles.client.ui;

import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;

/** One small window onto numbered grain claims. Rendering never assigns or returns grain. */
final class GrainHud {
    private static final int EDGE=12;
    private static final int[] GROUPS=new int[EDGE*EDGE];
    private static java.lang.ref.WeakReference<Player> last=new java.lang.ref.WeakReference<>(null);
    private static int since=-5;

    private GrainHud() {}

    static void draw(GuiGraphics g,Player player,int x,int y) {
        if(last.get()!=player || player.tickCount-since>=4) {
            last=new java.lang.ref.WeakReference<>(player);
            since=player.tickCount;
            for(int group=0;group<GROUPS.length;group++) {
                int count=0;
                for(int d=0;d<12;d++) if(MorphRenderer.grainVisible(player,group*12+d)) count++;
                GROUPS[group]=count;
            }
        }
        g.fill(x-2,y-2,x+EDGE*2+2,y+EDGE*2+2,0x4B10223A);
        for(int i=0;i<GROUPS.length;i++) {
            int n=GROUPS[i];
            int shade=n==0?0x90344258:n==12?0xBA78C8E9:0xB8D99E70;
            int px=x+(i%EDGE)*2,py=y+(i/EDGE)*2;
            g.fill(px,py,px+1,py+1,shade);
        }
    }
}
