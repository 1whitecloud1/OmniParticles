package com.whitecloud233.modid.omniparticles.client.ui;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/** Uses the source add-on artwork; layout and hitboxes are independent of the images. */
final class WheelArt {
    private static final Map<String,ResourceLocation> ICONS=Map.of(
            "forms",texture("icon_human"),"mimic",texture("icon_block"),"combat",texture("icon_deconstruct"),
            "mobility",texture("icon_tether"),"organs",texture("icon_wings"),"elements",texture("icon_mixture"),
            "automation",texture("icon_auto"),"guide",texture("icon_book"));
    private static final ResourceLocation CUBE=texture("wheel_body");

    private WheelArt() {}

    private static ResourceLocation texture(String id) {
        return new ResourceLocation(Omniparticles.MODID,"textures/ui/"+id+".png");
    }

    static void ring(GuiGraphics g, int width,int height,List<String> pages) {
        int cx=width/2,cy=height/2+6;
        int rx=Math.min(130,(width-100)/2),ry=Math.min(74,(height-70)/2);
        if (ry<34||rx<60) return;
        for (int i=0;i<pages.size();i++) {
            double angle=-Math.PI/2+Math.PI/4*i;
            int x=cx+(int)Math.round(Math.cos(angle)*(rx*.64))-9;
            int y=cy+(int)Math.round(Math.sin(angle)*(ry*.67))-9;
            var icon=ICONS.get(pages.get(i));
            if(icon!=null) g.blit(icon,x,y,18,18,0,0,52,52,52,52);
        }
        g.blit(CUBE,cx-15,cy-44,30,35,0,0,146,169,146,169);
    }
}
