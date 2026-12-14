package com.whitecloud233.modid.omniparticles.client.ui;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ScoutPilotClient;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.combat.GrainDecoy;
import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** Bedrock touch_gestures.py: ray-aim drags, eight hub directions, four focus directions.
 * The Java pointer owns one mouse contact, never the movement joystick or OS pointer. */
public final class HudGestures {
    private static final double SWIPE=16,CANCEL=26;
    private static final int DOUBLE_MS=267; // 8 source ticks at 30 Hz
    private String path="";private double x0,y0,lastX,lastY;private boolean doubleTap,aim,cancelled,hadFocus,allowRelease;
    private long pendingTap=-1;
    private static void send(String id,String arg){OmniInput.send(id,arg,Phase.TAP);}
    public void down(String path,double x,double y){
        this.path=path.startsWith("/")?path.substring(1):path;x0=lastX=x;y0=lastY=y;
        cancelled=hadFocus=allowRelease=false;long now=Util.getMillis();
        doubleTap=this.path.equals("panel/toggle")&&pendingTap>=now;if(doubleTap)pendingTap=-1;
        aim=aimed(this.path);
    }
    private static boolean aimed(String path){
        if(path.equals("panel/morph"))return true;
        var mc=Minecraft.getInstance();if(mc.player==null)return false;
        boolean primary=path.equals("panel/primary");if(!primary&&!path.equals("panel/secondary"))return false;
        if(TransferControls.aiming())return primary;
        String f=ClientMorphs.current(mc.player).form(),look=HudStatus.client().focus();
        var gear=CombatAppearance.look(mc.player);
        if(f.equals("native"))return !primary;
        if(!look.equals("claw")&&!look.equals("halo")&&!look.equals("wings")&&switch(f){case "cube","ball","ribbon","paper","sand","shell","swarm","puddle"->true;default->false;})return true;
        return switch(look){
            case "deconstruct","cannon","claw","mixture"->true;
            case "wings"->primary||(gear!=null&&gear.wingPose()!=2);
            case "halo","singularity","tether"->primary;
            case "decoy","camouflage"->false;
            case "scout"->!primary&&ScoutPilotClient.phase()==1;
            default->!f.equals("block")&&!f.equals("entity")||primary;
        };
    }
    /** True once for a non-aim contact that crossed the 26-unit cancellation radius. */
    public boolean move(double x,double y){
        if(path.isEmpty()||cancelled)return false;
        double dx=x-lastX,dy=y-lastY;lastX=x;lastY=y;double dist=Math.hypot(x-x0,y-y0);
        if(path.equals("panel/focus")){if(dist>=SWIPE)hadFocus=true;return false;}
        double gain=LayoutPrefs.number("sensitivity");var mc=Minecraft.getInstance();
        if(aim&&gain>0&&mc.player!=null){if(dx!=0||dy!=0){
            var p=mc.player;p.setXRot((float)Mth.clamp(p.getXRot()+dy*gain,-89.9,89.9));p.setYRot((float)Mth.wrapDegrees(p.getYRot()+dx*gain));
        }return false;}
        if(!path.equals("panel/toggle")&&dist>CANCEL){cancelled=true;return true;}
        return false;
    }
    public boolean acceptsOutside(){return allowRelease&&!cancelled;}
    public boolean cancelled(){return cancelled;}
    public boolean up(double x,double y){
        move(x,y);String key=path;path="";boolean outside=!MorphHud.canvas.hit(x,y).equals(key);
        double dx=x-x0,dy=y-y0,dist=Math.hypot(dx,dy);
        if(key.equals("panel/toggle")){
            if(dist>=SWIPE&&LayoutPrefs.enabled("swipes")){pendingTap=-1;int i=sector(dx,dy,8);
                switch(i){case 0->send("become_human","");case 1->send("become_swarm","");case 2->MorphWheel.triggerPin(0);
                    case 3->send("become_cube","");case 4->send("hud_previous","");case 5->send("cycle_size","");
                    case 6->send("restore","");case 7->send("toggle_boat","");}
            }else if(!outside){
                if(doubleTap){pendingTap=-1;emergency();}
                else pendingTap=Util.getMillis()+DOUBLE_MS;
            }return true;
        }
        if(key.equals("panel/focus")){
            if(dist>=SWIPE)send("focus_skill",switch(sector(dx,dy,4)){case 0->"wings";case 1->"claw";case 2->"body";default->"halo";});
            else if(!outside&&!hadFocus)send("focus_skill","next");return true;
        }
        // Let Pointer deliver the original server RELEASE/CANCEL using its captured input route.
        allowRelease=aim&&LayoutPrefs.number("sensitivity")>0;return false;
    }
    private static int sector(double dx,double dy,int count){return Math.floorMod((int)Math.floor(Math.atan2(dx,-dy)*count/(2*Math.PI)+.5),count);}
    private static void emergency(){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        var gear=CombatAppearance.look(mc.player);var focus=HudStatus.client().focus();
        boolean decoy=focus.equals("decoy")&&!mc.player.level().getEntitiesOfClass(GrainDecoy.class,mc.player.getBoundingBox().inflate(128),
                e->mc.player.getUUID().equals(e.getOwnerUUID())&&e.isAlive()).isEmpty();
        if(decoy||ScoutPilotClient.active()||gear!=null&&gear.ringOut())send("special_recall","");
        else send("restore","");
    }
    public void tick(){if(pendingTap>=0&&Util.getMillis()>=pendingTap){
        pendingTap=-1;var mc=Minecraft.getInstance();if(mc.player!=null&&mc.screen instanceof MorphHud.Pointer)mc.setScreen(new MorphWheel());
    }}
    public void cancel(){pendingTap=-1;path="";doubleTap=aim=cancelled=hadFocus=allowRelease=false;}
}
