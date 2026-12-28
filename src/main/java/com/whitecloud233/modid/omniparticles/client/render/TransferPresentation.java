package com.whitecloud233.modid.omniparticles.client.render;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.combat.TransitWire;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;

/** Observer-local playback. Private aim can never create a viewer-visible ghost or move a player. */
@net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class TransferPresentation {
    private static TransitWire.Frame aim;private static long aimSession=-1;private static int aimVersion;
    private static final Map<UUID,TransitWire.Frame> scouts=new HashMap<>(),flights=new HashMap<>();
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static final int[] draws=new int[8];
    private TransferPresentation(){}
    private static void scope(){
        var current=Minecraft.getInstance().level;
        if(current==world)return;
        world=current;aim=null;aimSession=-1;aimVersion=0;scouts.clear();flights.clear();
    }
    public static boolean aiming(){scope();return aim!=null;}
    public static long session(){return aim==null?0:aim.session();}
    public static float distance(){return aim==null?-1:aim.distance();}
    public static boolean travelling(){scope();var p=Minecraft.getInstance().player;return p!=null&&flights.containsKey(p.getUUID());}
    public static Vec3 qaPoint(){return Boolean.getBoolean("omniparticles.nativeQa")&&aim!=null&&distance()>=0?aim.to():null;}
    public static void confirm(){reply(false);}
    public static void cancel(){reply(true);}
    private static void reply(boolean cancel){scope();var a=aim;if(a!=null)OmniInput.send(cancel?"transfer_cancel":"transfer_confirm",a.session()+":"+a.version(),Phase.TAP);}
    public static int draws(int lane){return lane>=0&&lane<draws.length?draws[lane]:0;}
    public static void accept(TransitWire.Frame f){
        scope();
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||!mc.level.dimension().location().equals(f.dim()))return;
        switch(f.mode()){
            case TransitWire.PREVIEW,TransitWire.PREVIEW_OFF->{if(!mc.player.getUUID().equals(f.owner())||f.session()<aimSession||
                f.session()==aimSession&&f.version()<=aimVersion)return;
                aimSession=f.session();aimVersion=f.version();aim=f.mode()==TransitWire.PREVIEW?f:null;}
            case TransitWire.SCOUT,TransitWire.REGATHER->scouts.put(f.owner(),f);
            case TransitWire.FLIGHT->flights.put(f.owner(),f);
            case TransitWire.SCOUT_STOP->scouts.computeIfPresent(f.owner(),(k,old)->old.session()==f.session()?null:old);
            case TransitWire.FLIGHT_STOP->flights.computeIfPresent(f.owner(),(k,old)->old.session()==f.session()?null:old);
            default->{}
        }
    }
    private static boolean compatible(AbstractClientPlayer p){
        var f=ClientMorphs.current(p).form();if(!Set.of("human","cube","swarm").contains(f))return false;
        var a=CombatAppearance.look(p);return a==null||a.hidden().cardinality()<=200&&!a.camouflaged();
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void replace(RenderPlayerEvent.Pre e){
        scope();
        if(!(e.getEntity() instanceof AbstractClientPlayer p)||p.level()!=world||p.isSpectator()||p.isInvisible())return;UUID id=p.getUUID();
        if(flights.containsKey(id)&&BodyCoatRenderer.linked()||scouts.containsKey(id)&&ScoutBodyDraw.ready()&&compatible(p))
            e.setCanceled(true);
    }
    @SubscribeEvent public static void hand(RenderHandEvent e){if(travelling()&&BodyCoatRenderer.linked())e.setCanceled(true);}
    @SubscribeEvent public static void movement(MovementInputUpdateEvent e){if(travelling()&&e.getEntity()==Minecraft.getInstance().player){
        var i=e.getInput();i.forwardImpulse=i.leftImpulse=0;i.up=i.down=i.left=i.right=i.jumping=i.shiftKeyDown=false;}}
    private static Matrix4f view(RenderLevelStageEvent e,Vec3 pos){var r=pos.subtract(e.getCamera().getPosition());return new Matrix4f(e.getModelViewMatrix()).translate((float)r.x,(float)r.y,(float)r.z);}
    static Vec3 model(Vec3 dir,float yaw){double y=Math.toRadians(yaw),c=Math.cos(y),s=Math.sin(y);
        return new Vec3(16*(c*dir.x+s*dir.z),16*dir.y,16*(s*dir.x-c*dir.z));}
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
        scope();
        float pt=e.getPartialTick().getGameTimeDeltaPartialTick(false);double now=mc.level.getGameTime()+pt;
        scouts.entrySet().removeIf(it->!it.getValue().dim().equals(mc.level.dimension().location())
            ||now-it.getValue().start()>(it.getValue().mode()==TransitWire.SCOUT?it.getValue().duration()+10:30));
        flights.entrySet().removeIf(it->!it.getValue().dim().equals(mc.level.dimension().location())||now-it.getValue().start()>it.getValue().duration()/1.5+4);
        if(aim!=null&&!aim.dim().equals(mc.level.dimension().location()))aim=null;
        if(aim!=null&&aim.distance()>=0&&BodyCoatRenderer.linked()&&drawPath(mc.player,e,aim,0,true))draws[0]++;
        for(var f:flights.values()){var entity=mc.level.getPlayerByUUID(f.owner());if(!(entity instanceof AbstractClientPlayer p)||p.isSpectator()||p.isInvisible())continue;
            float k=Mth.clamp((float)((now-f.start())*1.5/Math.max(1,f.duration())),0,1);
            if(drawPath(p,e,f,k,false))draws[k<.33?1:k<.67?2:3]++;}
        for(var f:scouts.values()){var entity=mc.level.getPlayerByUUID(f.owner());if(!(entity instanceof AbstractClientPlayer p)||!compatible(p)||p.isInvisible()||p.isSpectator())continue;
            float q=f.mode()==TransitWire.SCOUT?0:Mth.clamp((float)((now-f.start())/13.),0,1);
            Vec3 at=q<.692?f.from():f.to();float yaw=Mth.rotLerp(pt,p.yBodyRotO,p.yBodyRot);
            float size=Forms.effectiveScale(p,ClientMorphs.current(p));int light=LevelRenderer.getLightColor(p.level(),BlockPos.containing(at));
            if(ScoutBodyDraw.draw(p,view(e,at),e.getProjectionMatrix(),yaw,light,size,f.mode(),q,model(f.eye().subtract(at),yaw).scale(1./size),(mc.player.tickCount+pt)/20.,
                    p==mc.player&&f.mode()==TransitWire.REGATHER&&mc.options.getCameraType().isFirstPerson()))
                draws[f.mode()==TransitWire.SCOUT?4:q<.385?5:q<.692?6:7]++;
        }
    }
    private static boolean drawPath(AbstractClientPlayer p,RenderLevelStageEvent e,TransitWire.Frame f,float q,boolean ghost){
        if(p.isSpectator()||p.isInvisible())return false;var state=ClientMorphs.current(p);if(!state.form().equals("human")&&!state.form().equals("swarm"))return false;
        Vec3 pos=ghost?f.to():f.from().lerp(f.to(),q);float yaw=ghost?0:Mth.rotLerp(e.getPartialTick().getGameTimeDeltaPartialTick(false),p.yBodyRotO,p.yBodyRot);
        int light=LevelRenderer.getLightColor(p.level(),BlockPos.containing(pos));
        return BodyCoatRenderer.drawTransit(p,view(e,pos),e.getProjectionMatrix(),yaw,light,ghost||state.form().equals("human")?1:3,
            Forms.effectiveScale(p,state),(float)((p.level().getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(false))/20.%600),
            ghost?60:61,ghost?Vec3.ZERO:model(f.to().subtract(f.from()),yaw),Vec3.ZERO,0,q);
    }
    @SubscribeEvent public static void clear(ClientPlayerNetworkEvent.LoggingOut e){world=null;aim=null;aimSession=-1;aimVersion=0;scouts.clear();flights.clear();Arrays.fill(draws,0);}
    @SubscribeEvent public static void transitUntrack(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event){
        if(event.getLevel()!=world||!(event.getEntity() instanceof AbstractClientPlayer player))return;
        scouts.remove(player.getUUID());flights.remove(player.getUUID());
    }
}

