package com.whitecloud233.modid.omniparticles.mimic.client;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ui.BedrockUiScene;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.mimic.JournalCargo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class JournalCargoScreen extends Screen{
    private static final String[] GEAR={"头部","胸部","腿部","脚部","右手","左手"};
    private String pressed="";
    public double[] controlBounds(String id){return scene.bounds(id);}
    public boolean controlShown(String id){return scene.shown(id);}
    private JournalCargo.View view;private BedrockUiScene scene;
    private JournalCargoScreen(JournalCargo.View view){super(Component.literal("货仓"));this.view=view;}
    public static void receive(JournalCargo.View v){var mc=Minecraft.getInstance();
        if(v.open()){mc.setScreen(new JournalCargoScreen(v));return;}if(mc.screen instanceof JournalCargoScreen screen)screen.view=v;}
    public JournalCargo.View visibleCargo(){return view;}
    @Override protected void init(){scene=new BedrockUiScene("entity_cargo");}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        scene.text("cargo/title",view.title()+" · 货仓");
        for(int i=0;i<27;i++){String slot="cargo/slot"+i;scene.visible(slot,i<view.capacity());if(i>=view.capacity())continue;
            var s=view.slots().get(i);String item=s.item().getString();
            String caption=s.count()<=0?(view.species().equals("armor_stand")&&i<6?GEAR[i]:String.format(java.util.Locale.ROOT,"%02d  空",i+1)):
                item.substring(0,item.offsetByCodePoints(0,Math.min(13,item.codePointCount(0,item.length()))))+" ×"+s.count();
            scene.text(slot+"/caption",caption);}
        scene.render(g,width,height,mx,my);
    }
    @Override public boolean mouseClicked(double x,double y,int b){if(b!=0)return false;pressed=scene.hit(x,y);scene.pressed(pressed);return !pressed.isEmpty();}
    @Override public boolean mouseReleased(double x,double y,int b){if(b!=0||pressed.isEmpty())return false;String hit=pressed;pressed="";scene.pressed("");if(!hit.equals(scene.hit(x,y)))return true;if(hit.equals("cargo/close")){onClose();return true;}
        if(!hit.matches("cargo/slot[0-9]{1,2}"))return false;int i=Integer.parseInt(hit.substring(10));if(i>=view.capacity())return false;
        var s=view.slots().get(i);OmniInput.send("mimic_cargo",view.token()+"/"+(s.count()==0?"deposit":"withdraw")+"/"+i,OmniIntents.Phase.TAP);return true;}
    @Override public void removed(){OmniInput.send("mimic_cargo",view.token()+"/close",OmniIntents.Phase.TAP);super.removed();}
}
