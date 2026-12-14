package com.whitecloud233.modid.omniparticles.client.ui;

import com.whitecloud233.modid.omniparticles.Config;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The client can pin a registered intent; it cannot persist invented server command arguments. */
final class WheelPinScreen extends Screen {
    private final Screen parent;
    private final String label;

    WheelPinScreen(Screen parent,String label) {
        super(Component.translatable("wheel.omniparticles.quick_title"));
        this.parent=parent;
        this.label=label;
    }

    @Override protected void init() {
        int x=width/2;
        for(int i=0;i<3;i++) {
            final int slot=i;
            int y=43+i*22;
            addRenderableWidget(Button.builder(Component.translatable("wheel.omniparticles.quick_slot",i+1,
                            MorphWheel.pinLabel(i)), b->{
                        Config.pin(slot,label);
                        onClose();
                    }).bounds(x-96,y,143,20).build());
            addRenderableWidget(Button.builder(Component.translatable("wheel.omniparticles.quick_clear"),b->{
                Config.pin(slot,"");
                rebuildWidgets();
            }).bounds(x+50,y,46,20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.back"),b->onClose())
                .bounds(x-36,height-28,72,20).build());
    }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial) {
        renderBackground(g);
        g.fillGradient(0,0,width,height,0xD2172640,0xEB101B2D);
        g.drawCenteredString(font,getTitle(),width/2,15,0xF3F7FF);
        g.drawCenteredString(font,Component.translatable(label),width/2,29,0x85D9EF);
        super.render(g,mouseX,mouseY,partial);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
