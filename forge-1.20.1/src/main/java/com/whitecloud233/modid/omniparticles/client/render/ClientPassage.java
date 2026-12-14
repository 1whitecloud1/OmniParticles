package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.forms.SqueezeTripWire;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Only the visual proxy travels. The server retains its safe start until the lane is rechecked. */
@Mod.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT)
public final class ClientPassage {
    private record Trip(SqueezeTripWire.Cue v,double born) {}
    private static final Map<UUID,Trip> LIVE=new HashMap<>();
    private static ClientLevel level;
    private static int witnessed;
    private static float lastProgress;
    private ClientPassage(){}
    public static void accept(SqueezeTripWire.Cue v) {
        var world=Minecraft.getInstance().level;
        sync(world);
        if(world==null||!world.dimension().location().equals(v.dim()))return;
        Trip old=LIVE.get(v.owner());
        if(old!=null && (old.v.sequence()>v.sequence() || old.v.sequence()==v.sequence() && v.duration()>0))return;
        if(v.duration()==0){LIVE.remove(v.owner());return;}
        if(v.duration()!=24 || v.elapsed()<0||v.elapsed()>=v.duration()||!Float.isFinite(v.depth())||v.depth()<=0||
                v.start().distanceToSqr(v.end())<1e-6 || v.start().distanceToSqr(v.end())>144)return;
        LIVE.put(v.owner(),new Trip(v,world.getGameTime()-v.elapsed()));
    }
    private static void sync(ClientLevel l){if(l!=level){LIVE.clear();level=l;witnessed=0;lastProgress=-1;}}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){sync(null);}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        sync(Minecraft.getInstance().level);
        if(level!=null)LIVE.values().removeIf(t->level.getGameTime()-t.born>t.v.duration()+4);
    }
    private static Trip get(AbstractClientPlayer p) {
        if(!p.isAlive() || p.isSpectator() || p.isRemoved() || p.level()!=level || !ClientMorphs.current(p).style().equals("squeeze"))return null;
        var t=LIVE.get(p.getUUID());
        return t!=null && t.v.actor()==p.getId() ? t:null;
    }
    public static boolean active(AbstractClientPlayer p){return get(p)!=null && BodyCoatRenderer.linked();}
    private static float progress(Trip t,float partial){return Mth.clamp((float)((level.getGameTime()+partial-t.born)/t.v.duration()),0,1);}
    private static Vec3 local(Vec3 world,float yaw) {
        double rad=Math.toRadians(yaw),c=Math.cos(rad),s=Math.sin(rad);
        return new Vec3(16*(world.x*c+world.z*s),16*world.y,16*(world.x*s-world.z*c));
    }
    public static Vec3 cameraShift(Entity p,float partial) {
        if(!(p instanceof AbstractClientPlayer a)||p!=Minecraft.getInstance().player)return Vec3.ZERO;
        Trip t=get(a);if(t==null)return Vec3.ZERO;
        double q=Mth.clamp((progress(t,partial)-.22)/.78,0,1);
        return t.v.start().lerp(t.v.end(),q*q*(3-2*q)).subtract(a.getPosition(partial));
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || level==null || LIVE.isEmpty())return;
        Vec3 eye=e.getCamera().getPosition();
        float pt=e.getPartialTick();
        for(var p:level.players()) {
            Trip t=get(p);
            if(t==null || p.isInvisible() || !BodyCoatRenderer.linked())continue;
            var s=ClientMorphs.current(p);
            float prog=progress(t,pt),yaw=Mth.rotLerp(pt,p.yBodyRotO,p.yBodyRot);
            var v=t.v;Vec3 route=v.end().subtract(v.start()),origin=v.start().lerp(v.end(),prog),at=origin.subtract(eye);
            if(at.lengthSqr()>128*128)continue;
            var mv=new Matrix4f(e.getPoseStack().last().pose()).translate((float)at.x,(float)at.y,(float)at.z);
            int light=LevelRenderer.getLightColor(level,BlockPos.containing(origin.add(0,p.getBbHeight()*.5,0)));
            if(BodyCoatRenderer.drawTransit(p,mv,e.getProjectionMatrix(),yaw,light,s.form().equals("swarm")?3:1,
                    Forms.effectiveScale(p,s),(float)(((level.getGameTime()+pt)/20.)%512),62,
                    local(route,yaw),local(v.aperture().subtract(v.start()),yaw),16*v.depth(),prog)
                    && Boolean.getBoolean("omniparticles.nativeQa") && p==Minecraft.getInstance().player){
                witnessed++;lastProgress=prog;
            }
        }
    }
    public static int witnessed(){return witnessed;}
    public static float lastProgress(){return lastProgress;}
}