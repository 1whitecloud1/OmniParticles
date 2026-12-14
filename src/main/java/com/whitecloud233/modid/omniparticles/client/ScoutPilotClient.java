package com.whitecloud233.modid.omniparticles.client;

import com.whitecloud233.modid.omniparticles.combat.ScoutWire;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** An untracked client camera anchor. Never calls ServerPlayer#setCamera, switches gamemode,
 * moves the survival player or saves options. End, world-switch, stale lease and logout restore the prior view. */
@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class ScoutPilotClient {
    private static Entity eye,prior;
    private static CameraType priorPerspective; private static float priorYaw,priorPitch,priorBody,priorHead;
    private static ClientLevel world;
    private static UUID lease;private static long last=-99;
    private static boolean valid;private static int phase, hudBits, remainingTicks;
    private ScoutPilotClient(){}
    public static boolean active(){return eye!=null&&Minecraft.getInstance().level==world;}
    public static boolean validLanding(){return active()&&valid;}
    public static int phase(){return active()?phase:0;}
    public static int remainingTicks(){return active()?remainingTicks:0;}
    public static double distance(){var p=Minecraft.getInstance().player;return active()&&p!=null?p.position().distanceTo(eye.position()):0;}
    public static void hudInput(int bits){hudBits=active()?bits&63:0;}
    public static Vec3 eyePosition(){return active()?eye.position():null;}
    public static UUID currentLease(){return active()?lease:null;}
    public static void accept(ScoutWire.View m){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||!m.owner().equals(mc.player.getUUID())||!m.dim().equals(mc.level.dimension().location()))return;
        if(m.phase()==0){if(m.lease().equals(lease))reset(mc);return;}
        if(!m.lease().equals(lease)||mc.level!=world){
            reset(mc);world=mc.level;lease=m.lease();prior=mc.getCameraEntity();
            eye=EntityType.MARKER.create(world);if(eye==null){reset(mc);return;}
            priorPerspective=mc.options.getCameraType();priorYaw=mc.player.getYRot();priorPitch=mc.player.getXRot();
            priorBody=mc.player.yBodyRot;priorHead=mc.player.yHeadRot;
            // As in LocalCamera._follow: temporarily use eye perspective, without saving Options.
            if(priorPerspective!=CameraType.FIRST_PERSON)mc.options.setCameraType(CameraType.FIRST_PERSON);
            eye.noPhysics=true;eye.setPos(m.eye());eye.setOldPosAndRot();
            eye.setYRot(mc.player.getYRot());eye.setXRot(mc.player.getXRot());eye.yRotO=eye.getYRot();eye.xRotO=eye.getXRot();
            mc.setCameraEntity(eye);
        }
        last=world.getGameTime();valid=m.landing();phase=m.phase();remainingTicks=m.left();
        eye.setOldPosAndRot();eye.setPos(m.eye());angle(mc);
    }
    private static void angle(Minecraft mc){
        if(eye==null||mc.player==null)return;
        eye.yRotO=mc.player.yRotO;eye.xRotO=mc.player.xRotO;
        eye.setYRot(mc.player.getYRot());eye.setXRot(mc.player.getXRot());
    }
    private static void reset(Minecraft mc){
        if(eye!=null&&mc.getCameraEntity()==eye)mc.setCameraEntity(prior!=null&&prior.level()==mc.level&&!prior.isRemoved()?prior:mc.player);
        if(priorPerspective!=null){
            mc.options.setCameraType(priorPerspective);
            if(mc.player!=null&&mc.player.level()==world){mc.player.setYRot(priorYaw);mc.player.yRotO=priorYaw;
                mc.player.setXRot(priorPitch);mc.player.xRotO=priorPitch;mc.player.yBodyRot=mc.player.yBodyRotO=priorBody;
                mc.player.yHeadRot=mc.player.yHeadRotO=priorHead;}
        }
        priorPerspective=null;
        eye=prior=null;lease=null;world=null;last=-99;valid=false;phase=hudBits=remainingTicks=0;
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END||eye==null)return;var mc=Minecraft.getInstance();
        if(mc.level!=world||mc.player==null||mc.player.isRemoved()||!mc.player.isAlive()||world.getGameTime()-last>14){reset(mc);return;}
        angle(mc);
        // Same physical controls as the source; keep even a zero-input heartbeat/heading.
        int bits=0;if(mc.screen==null&&mc.isWindowActive()){
            var o=mc.options;
            if(o.keyUp.isDown())bits|=1;if(o.keyDown.isDown())bits|=2;
            if(o.keyLeft.isDown())bits|=4;if(o.keyRight.isDown())bits|=8;
            if(o.keyJump.isDown())bits|=16;if(o.keyShift.isDown())bits|=32;
        }
        if(mc.screen instanceof com.whitecloud233.modid.omniparticles.client.ui.MorphHud.Pointer && mc.isWindowActive()) bits=hudBits;
        else hudBits=0;
        if(phase==1)ScoutWire.steer(lease,bits,mc.player.getYRot());
    }
    @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e){
        if(eye!=null&&e.phase==TickEvent.Phase.START)angle(Minecraft.getInstance());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void bodyKeys(MovementInputUpdateEvent e){
        if(!active())return;
        var i=e.getInput();i.forwardImpulse=i.leftImpulse=0;i.up=i.down=i.left=i.right=i.jumping=i.shiftKeyDown=false;
    }
    @SubscribeEvent public static void hand(RenderHandEvent e){if(active())e.setCanceled(true);}
    @SubscribeEvent public static void interact(InputEvent.InteractionKeyMappingTriggered e){
        if(active()){e.setSwingHand(false);e.setCanceled(true);}
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){reset(Minecraft.getInstance());}
}
