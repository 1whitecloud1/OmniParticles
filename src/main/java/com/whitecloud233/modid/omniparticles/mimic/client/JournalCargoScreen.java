package com.whitecloud233.modid.omniparticles.mimic.client;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import net.minecraft.client.resources.language.I18n;
import com.whitecloud233.modid.omniparticles.client.ui.BedrockUiScene;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.mimic.JournalCargo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class JournalCargoScreen extends Screen{
    private static final String[] GEAR={"head","chest","legs","feet","right","left"};
    private String pressed="";
    public double[] controlBounds(String id){return scene.bounds(id);}
    public boolean controlShown(String id){return scene.shown(id);}
    private JournalCargo.View view;private BedrockUiScene scene;
    private JournalCargoScreen(JournalCargo.View view){super(Component.translatable("mimic.omniparticles.cargo.title"));this.view=view;}
    public static void receive(JournalCargo.View v){var mc=Minecraft.getInstance();
        if(v.open()){mc.setScreen(new JournalCargoScreen(v));return;}if(mc.screen instanceof JournalCargoScreen screen)screen.view=v;}
    public JournalCargo.View visibleCargo(){return view;}
    @Override protected void init(){scene=new BedrockUiScene("entity_cargo");}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        scene.text("cargo/title",I18n.get("mimic.omniparticles.cargo.heading", I18n.exists(view.title()) ? I18n.get(view.title()) : view.title()));
        var grid = CargoGrid.of(view.capacity());
        int used = (int)view.slots().stream().filter(s -> s.count()>0).count();
        scene.text("cargo/usage",I18n.get("mimic.omniparticles.cargo.usage",used,view.capacity()));
        scene.clip("cargo/fill",1-used/(double)view.capacity());
        for(int i=0;i<27;i++){
            String slot="cargo/slot"+i;
            scene.visible(slot,i<view.capacity());
            if(i>=view.capacity())continue;
            grid.place(scene,slot,i,view.capacity());
            var s=view.slots().get(i);
            String mark=view.species().equals("armor_stand")&&i<6?I18n.get("mimic.omniparticles.cargo."+GEAR[i]):
                    String.format(java.util.Locale.ROOT,"%02d",i+1);
            scene.text(slot+"/mark",mark);
            scene.text(slot+"/count",s.count()>1?String.valueOf(s.count()):"");
            scene.visible(slot+"/empty",s.count()==0);
            scene.visible(slot+"/item",s.count()>0);
            String name=s.item().getString().split("\\n",2)[0].strip();
            int limit=grid.width()==32?6:12;
            if(name.codePointCount(0,name.length())>limit)name=name.substring(0,name.offsetByCodePoints(0,limit-1))+"…";
            scene.text(slot+"/caption",name);
        }
        scene.render(g,width,height,mx,my);
        for (int i=0; i<view.capacity(); i++) {
            var s=view.slots().get(i);
            if (s.count()==0) continue;
            var icon=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(s.icon());
            var box=scene.bounds("cargo/slot"+i+"/item");
            float scale=(float)box[2]/16;
            g.pose().pushPose();
            g.pose().translate(box[0],box[1],0);
            g.pose().scale(scale,scale,1);
            g.renderItem(icon.getDefaultInstance(),0,0);
            g.pose().popPose();
        }
    }
    @Override public boolean mouseClicked(double x,double y,int b){if(b!=0)return false;pressed=scene.hit(x,y);scene.pressed(pressed);return !pressed.isEmpty();}
    @Override public boolean mouseReleased(double x,double y,int b){if(b!=0||pressed.isEmpty())return false;String hit=pressed;pressed="";scene.pressed("");if(!hit.equals(scene.hit(x,y)))return true;if(hit.equals("cargo/close")){onClose();return true;}
        if(!hit.matches("cargo/slot[0-9]{1,2}"))return false;int i=Integer.parseInt(hit.substring(10));if(i>=view.capacity())return false;
        var s=view.slots().get(i);OmniInput.send("mimic_cargo",view.token()+"/"+(s.count()==0?"deposit":"withdraw")+"/"+i,OmniIntents.Phase.TAP);return true;}
    @Override public void removed(){OmniInput.send("mimic_cargo",view.token()+"/close",OmniIntents.Phase.TAP);super.removed();}
}
