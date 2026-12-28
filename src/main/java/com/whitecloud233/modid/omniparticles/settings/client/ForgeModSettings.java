package com.whitecloud233.modid.omniparticles.settings.client;

import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.settings.AutoPreferences;
import com.whitecloud233.modid.omniparticles.settings.LayoutChoices;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.*;

/** Engine-owned Bedrock RegisterSettingInst -> native Forge Mods/Config: headings, toggle and direct
 * drop-down choices backed by exactly the same sources as the custom wheel. Never edits vanilla options. */
@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class ForgeModSettings extends Screen {
    @SubscribeEvent public static void register(FMLClientSetupEvent event){
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,()->
            new ConfigScreenHandler.ConfigScreenFactory((mc,screen)->new ForgeModSettings(screen)));
    }
    private record Row(String label, Supplier<String> value, BooleanSupplier active, Runnable toggle,
                       List<String> captions, IntSupplier selected, IntConsumer select) {
        private Row(String label, Supplier<String> value, BooleanSupplier active, Runnable toggle) {
            this(label, value, active, toggle, null, null, null);
        }
    }
    private final Screen parent;private final List<Row> rows=new ArrayList<>();
    private final List<Button> buttons=new ArrayList<>();private int first,count,choice=-1,choiceOffset;
    private boolean lastHost;
    private ForgeModSettings(Screen parent){super(Component.translatable("wheel.omniparticles.name"));this.parent=parent;}
    @Override protected void init(){RoomView.request();rebuild();}
    private static Row heading(String key) { return new Row(key, null, null, null); }
    private static String state(boolean enabled) {
        return Component.translatable(enabled ? "drawer.omniparticles.settings.7" : "drawer.omniparticles.settings.8").getString();
    }
    private void personalOptions(String group, String title) {
        rows.add(heading(title));
        for (var r : AutoPreferences.ROWS) {
            if (!r.group().equals(group)) continue;
            rows.add(new Row(r.label(), () -> RoomView.ready() ? state(RoomView.auto(r.id())) : "…",
                    RoomView::writable, () -> RoomView.toggleAuto(r.id())));
        }
    }

    private void collect() {
        rows.clear();
        lastHost = RoomView.host();
        rows.add(heading("settings.omniparticles.device"));
        for (var r : LayoutChoices.ROWS) {
            boolean toggle = r.initial().equals("true") || r.initial().equals("false");
            rows.add(new Row(r.label(), () -> LayoutPrefs.caption(r.id()), () -> true,
                    toggle ? () -> LayoutPrefs.cycle(r.id(), 1) : null, toggle ? null : r.captions(),
                    toggle ? null : () -> r.values().indexOf(Config.device(r.id())),
                    toggle ? null : i -> Config.device(r.id(), r.values().get(i))));
        }
        personalOptions("", "settings.omniparticles.auto");
        personalOptions("coop", "drawer.omniparticles.settings.coop");
        if (!lastHost) return;
        rows.add(heading("settings.omniparticles.room"));
        rows.add(new Row("settings.omniparticles.mode", RoomView::modeLabel, RoomView::host, null,
                RoomRules.MODES.stream().map(mode -> "drawer.omniparticles.room_mode." + mode).toList(),
                () -> RoomRules.MODES.indexOf(RoomView.mode()), i -> RoomView.setMode(RoomRules.MODES.get(i))));
        rows.add(new Row("drawer.omniparticles.decay", RoomView::decayLabel, RoomView::host, () -> RoomView.toggle("swell_decay")));
        rows.add(new Row("settings.omniparticles.terrain", () -> state(RoomView.terrain()), RoomView::host, () -> RoomView.toggle("terrain")));
        rows.add(new Row("settings.omniparticles.friendly", () -> state(RoomView.friendly()), RoomView::host, () -> RoomView.toggle("friendly_damage")));
        rows.add(new Row("drawer.omniparticles.absorb", () -> state(RoomView.absorb()), RoomView::host, () -> RoomView.toggle("absorb_breaks_blocks")));
    }
    private void rebuild(){
        collect();clearWidgets();buttons.clear();count=Math.max(1,(height-65)/22);first=Math.max(0,Math.min(first,Math.max(0,rows.size()-count)));
        int w=Math.min(300,width-40),left=(width-w)/2;
        if(choice>=0&&choice<rows.size()&&rows.get(choice).captions!=null){
            Row pick=rows.get(choice);int visible=Math.min(count,pick.captions.size());
            choiceOffset=Math.max(0,Math.min(choiceOffset,pick.captions.size()-visible));
            for(int n=0;n<visible;n++){final int index=n+choiceOffset;String caption=LayoutPrefs.captionText(pick.captions.get(index));
                addRenderableWidget(Button.builder(Component.literal((pick.selected.getAsInt()==index?"● ":"")+caption),b->{pick.select.accept(index);choice=-1;rebuild();}).bounds(left,31+22*n,w,20).build());}
            arrows(pick.captions.size()>visible,()->{choiceOffset--;rebuild();},()->{choiceOffset++;rebuild();},choiceOffset,Math.max(0,pick.captions.size()-visible));
        }else {
            choice=-1;int visible=Math.min(count,rows.size()-first);
            for(int n=0;n<visible;n++){int index=n+first;Row r=rows.get(index);
                if(r.value==null){buttons.add(null);continue;}
                var b=addRenderableWidget(Button.builder(Component.empty(),ignored->{if(r.toggle!=null)r.toggle.run();else{choice=index;choiceOffset=0;rebuild();}})
                    .bounds(left,31+22*n,w,20).build());buttons.add(b);}
            arrows(rows.size()>count,()->{first-=count;rebuild();},()->{first+=count;rebuild();},first,Math.max(0,rows.size()-count));
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.back"),b->{if(choice>=0){choice=-1;rebuild();}else onClose();}).bounds(width/2-42,height-26,84,20).build());
    }
    private void arrows(boolean show,Runnable up,Runnable down,int pos,int max){
        if(!show)return;
        addRenderableWidget(Button.builder(Component.literal("▲"),b->up.run()).bounds(width/2-90,height-26,40,20).build()).active=pos>0;
        addRenderableWidget(Button.builder(Component.literal("▼"),b->down.run()).bounds(width/2+50,height-26,40,20).build()).active=pos<max;
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){
        if(delta==0)return false;int amount=delta>0?-1:1;if(choice>=0)choiceOffset+=amount;else first+=amount;rebuild();return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mask){if(key==256&&choice>=0){choice=-1;rebuild();return true;}return super.keyPressed(key,scan,mask);}
    @Override public void render(GuiGraphics g,int x,int y,float partial){if(lastHost!=RoomView.host())rebuild();
        renderBackground(g);g.drawCenteredString(font,choice>=0?Component.translatable(rows.get(choice).label):title,width/2,10,0xffffff);
        if(choice<0){for(int i=0;i<buttons.size();i++){Row r=rows.get(i+first);var b=buttons.get(i);
            if(b==null)g.drawString(font,Component.translatable(r.label),(width-Math.min(300,width-40))/2,37+22*i,0xffead292,false);
            else{b.setMessage(Component.translatable("settings.omniparticles.option", Component.translatable(r.label), r.value.get()).append(r.captions==null?"":" ▾"));b.active=r.active.getAsBoolean();}}}
        super.render(g,x,y,partial);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
