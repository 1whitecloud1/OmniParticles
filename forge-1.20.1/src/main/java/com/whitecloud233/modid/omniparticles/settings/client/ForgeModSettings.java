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
    private record Row(String label,Supplier<String> value,BooleanSupplier active,Runnable toggle,List<String> captions,IntConsumer select){}
    private final Screen parent;private final List<Row> rows=new ArrayList<>();
    private final List<Button> buttons=new ArrayList<>();private int first,count,choice=-1,choiceOffset;
    private boolean lastHost;
    private ForgeModSettings(Screen parent){super(Component.literal("万象微粒"));this.parent=parent;}
    @Override protected void init(){RoomView.request();rebuild();}
    private static Row heading(String s){return new Row(s,null,null,null,null,null);}
    private void collect(){
        rows.clear();lastHost=RoomView.host();rows.add(heading("操作与画面（本机）"));
        for(var r:LayoutChoices.ROWS){boolean toggle=r.initial().equals("true")||r.initial().equals("false");
            rows.add(new Row(Component.translatable(r.label()).getString(),()->LayoutPrefs.caption(r.id()),()->true,
                    toggle?()->LayoutPrefs.cycle(r.id(),1):null,toggle?null:r.captions(),
                    toggle?null:i->Config.device(r.id(),r.values().get(i))));}
        rows.add(heading("自动形变（当前存档）"));
        for(var r:AutoPreferences.ROWS)rows.add(new Row(Component.translatable(r.label()).getString(),()->!RoomView.ready()?"…":Component.translatable(RoomView.auto(r.id())?"drawer.omniparticles.settings.7":"drawer.omniparticles.settings.8").getString(),
                RoomView::writable,()->RoomView.toggleAuto(r.id()),null,null));
        if(lastHost){
            rows.add(heading("房间规则（仅房主）"));
            rows.add(new Row("拟态模式",RoomView::modeLabel,RoomView::host,null,List.of("自动","拍片","生存"),i->RoomView.setMode(RoomRules.MODES.get(i))));
            rows.add(new Row("盈余自然衰减",RoomView::decayLabel,RoomView::host,()->RoomView.toggle("swell_decay"),null,null));
            for(String r:List.of("terrain","friendly_damage","absorb_breaks_blocks")){String label=switch(r){case "terrain"->"允许影响地形";case "friendly_damage"->"允许友伤";default->"吸块时破坏方块";};
                rows.add(new Row(label,()->(r.equals("terrain")?RoomView.terrain():r.equals("friendly_damage")?RoomView.friendly():RoomView.absorb())?"开":"关",RoomView::host,()->RoomView.toggle(r),null,null));}
        }
    }
    private void rebuild(){
        collect();clearWidgets();buttons.clear();count=Math.max(1,(height-65)/22);first=Math.max(0,Math.min(first,Math.max(0,rows.size()-count)));
        int w=Math.min(300,width-40),left=(width-w)/2;
        if(choice>=0&&choice<rows.size()&&rows.get(choice).captions!=null){
            Row pick=rows.get(choice);int visible=Math.min(count,pick.captions.size());
            choiceOffset=Math.max(0,Math.min(choiceOffset,pick.captions.size()-visible));
            for(int n=0;n<visible;n++){final int index=n+choiceOffset;String caption=pick.captions.get(index);
                addRenderableWidget(Button.builder(Component.literal((pick.value.get().equals(caption)?"● ":"")+caption),b->{pick.select.accept(index);choice=-1;rebuild();}).bounds(left,31+22*n,w,20).build());}
            arrows(pick.captions.size()>visible,()->{choiceOffset--;rebuild();},()->{choiceOffset++;rebuild();},choiceOffset,Math.max(0,pick.captions.size()-visible));
        }else {
            choice=-1;int visible=Math.min(count,rows.size()-first);
            for(int n=0;n<visible;n++){int index=n+first;Row r=rows.get(index);
                if(r.value==null){buttons.add(null);continue;}
                var b=addRenderableWidget(Button.builder(Component.empty(),ignored->{if(r.toggle!=null)r.toggle.run();else{choice=index;choiceOffset=0;rebuild();}})
                    .bounds(left,31+22*n,w,20).build());buttons.add(b);}
            arrows(rows.size()>count,()->{first-=count;rebuild();},()->{first+=count;rebuild();},first,Math.max(0,rows.size()-count));
        }
        addRenderableWidget(Button.builder(Component.literal("返回"),b->{if(choice>=0){choice=-1;rebuild();}else onClose();}).bounds(width/2-42,height-26,84,20).build());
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
        renderBackground(g);g.drawCenteredString(font,choice>=0?rows.get(choice).label:title.getString(),width/2,10,0xffffff);
        if(choice<0){for(int i=0;i<buttons.size();i++){Row r=rows.get(i+first);var b=buttons.get(i);
            if(b==null)g.drawString(font,r.label,(width-Math.min(300,width-40))/2,37+22*i,0xffead292,false);
            else{b.setMessage(Component.literal(r.label+"： "+r.value.get()+(r.captions==null?"":" ▾")));b.active=r.active.getAsBoolean();}}}
        super.render(g,x,y,partial);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
