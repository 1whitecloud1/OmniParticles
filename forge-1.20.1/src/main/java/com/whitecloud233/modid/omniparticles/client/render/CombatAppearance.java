package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.combat.CombatLook;
import com.whitecloud233.modid.omniparticles.combat.CombatLook.Payload;
import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Render-only gear meshes, bounded claim visibility, and sampled physical movement intentions. */
@Mod.EventBusSubscriber(modid="omniparticles", value=Dist.CLIENT)
public final class CombatAppearance {
    private record Seen(CombatLook.Snapshot snapshot,long received) {}
    private static final Map<UUID,Seen> GEAR = new HashMap<>();
    private static ClientLevel level;
    private static int lastBits, nextMotion;
    private static long clock;
    private CombatAppearance() {}

    public static void install() {
        MorphRenderer.registerGrainFilter((p,index) -> {
            var look=look(p);
            return look==null || !look.hidden().get(index); // alpha and chromatic ripple are authored in the disguise shader
        });
    }

    public static void accept(CombatLook.Snapshot snapshot) {
        var world=Minecraft.getInstance().level;
        observeLevel(world);
        if(world==null||!world.dimension().location().equals(snapshot.level()))return;
        GEAR.put(snapshot.owner(),new Seen(snapshot,clock));
        if(world.getEntity(snapshot.actor()) instanceof net.minecraft.client.player.AbstractClientPlayer p
                && p.getUUID().equals(snapshot.owner())) AttachedOrganRenderer.snapshot(p,snapshot.view());
    }

    public static Payload look(Player actor) {
        observeLevel(Minecraft.getInstance().level);
        if(actor.level()!=level)return null;
        Seen state=GEAR.get(actor.getUUID());
        if (state==null || state.snapshot.actor()!=actor.getId()
                || !state.snapshot.level().equals(actor.level().dimension().location())
                || ClientMorphs.current(actor).nativeBody()) return null;
        return state.snapshot.view();
    }

    @SubscribeEvent
    public static void input(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getInstance(); ++clock;
        observeLevel(mc.level);
        if(mc.player==null||mc.level==null) return;
        if(clock%20==0) GEAR.values().removeIf(seen -> seen.received+100<clock
                && mc.level.getEntity(seen.snapshot.actor())==null);
        Payload state=look(mc.player);
        boolean enabled=state!=null&&(state.wingOn()||state.mobilityOn());
        int bits=0;
        if(enabled&&mc.screen==null&&mc.isWindowActive()&&!mc.player.isPassenger()) {
            var controls=mc.options;
            if(controls.keyUp.isDown()) bits|=1;
            if(controls.keyDown.isDown()) bits|=2;
            if(controls.keyLeft.isDown()) bits|=4;
            if(controls.keyRight.isDown()) bits|=8;
            if(controls.keyJump.isDown()) bits|=16;
            if(controls.keyShift.isDown()) bits|=32;
        }
        if(bits!=lastBits || bits!=0&&++nextMotion>=5) {
            OmniInput.send("special_motion",Integer.toString(bits),OmniIntents.Phase.TAP);
            lastBits=bits; nextMotion=0;
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        level=null; GEAR.clear(); lastBits=nextMotion=0;
    }

    private static void observeLevel(ClientLevel current) {
        if (current==level) return;
        level=current; lastBits=nextMotion=0;
        GEAR.clear();
    }

    @SubscribeEvent
    public static void combatAppearanceUntrack(net.minecraftforge.event.entity.EntityLeaveLevelEvent event) {
        if(event.getLevel()!=level||!(event.getEntity() instanceof Player player))return;
        var seen=GEAR.get(player.getUUID());
        if(seen!=null&&seen.snapshot.actor()==player.getId())GEAR.remove(player.getUUID());
    }

    @SubscribeEvent(priority=EventPriority.LOW)
    public static void name(RenderNameTagEvent event) {
        if(event.getEntity() instanceof Player player) {
            Payload state=look(player);
            if(state!=null&&state.camouflaged()) event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent(priority=EventPriority.LOW)
    public static void body(RenderPlayerEvent.Pre event) {
        Player player=event.getEntity();
        Payload state=look(player);
        int drawn=AttachedOrganRenderer.world(event,state);
        if(state==null||!state.wingOn()&&!state.haloOn()&&!state.clawOn()
                || player.isInvisible()||player.isSpectator()||state.camouflaged()) return;
        float partial=event.getPartialTick(), age=player.tickCount+partial;
        float poseAge=player.level().getGameTime()-state.clawSince()+partial;
        float scale=Forms.effectiveScale(player,ClientMorphs.current(player));
        float height=player.getBbHeight()/Math.max(.1f,scale);
        float yaw=Mth.rotLerp(partial,player.yBodyRotO,player.yBodyRot);
        Element coat = Element.byShaderCode(state.element() + 1);
        int tone = coat == null ? 0xb499fb : coat.rgb();
        var stack=event.getPoseStack();
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180-yaw));
        stack.scale(scale,scale,scale*.94f);
        var v=event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(GrainMesh.WHITE));
        int light=event.getPackedLight();
        if((drawn&1)==0&&state.wingOn()&&state.wingCells()>0) wings(stack,v,state,age,height,tone,light);
        if((drawn&2)==0&&state.haloOn()&&state.haloCells()>0) halo(stack,v,state,age,height,tone,light);
        if((drawn&4)==0&&state.clawOn()&&state.clawCells()>0) claw(stack,v,state,poseAge,height,tone,light);
        stack.popPose();
    }

    private static void wings(PoseStack stack,VertexConsumer v,Payload state,float age,float height,int tone,int light) {
        int max=state.wingMax();
        for(int side : new int[]{-1,1}) {
            stack.pushPose();
            stack.translate(side*.16,height*.69,.18);
            float flight=state.wingPose()==2?1:state.wingPose()==1?.7f:0;
            float angle=state.wingPose()==3?-48: 24-35*flight+10*Mth.sin(age*(flight>0?.63f:.16f));
            stack.mulPose(Axis.YP.rotationDegrees(side*angle));
            stack.mulPose(Axis.ZP.rotationDegrees(side*(angle*.30f)));
            var pose=stack.last();
            int spare= Math.min(28,4+state.wingCells()/8);
            for(int i=0;i<spare;i++) {
                float t=(i+.5f)/spare, x=side*(.03f+t*.83f);
                GrainMesh.solid(v,pose,x,t*(.38f-t*.2f),.11f*t,.023f,.018f,.019f,
                        GrainMesh.mix(0x2d1b52,tone,.44f+.5f*t),255,light);
            }
            for(int j=0;j<max;j++) {
                if((state.wings()&(1<<j))==0 || (j%2==0?1:-1)!=side) continue;
                float t=(j/2+.5f)/Math.max(1,max/2f);
                float longness=(.22f+.46f*t)*(.75f+.25f*flight);
                for(int k=0;k<=8;k++) {
                    float f=k/8f;
                    float x=side*(.10f+t*.78f+(f*.30f+.04f*f*f)*t);
                    float y=.10f+t*.20f-f*longness;
                    float z=(.06f+t*.10f)+f*(.2f+.16f*flight);
                    float half=.023f*(1-.43f*f);
                    GrainMesh.solid(v,pose,x,y,z,half,half*.92f,half,
                            GrainMesh.mix(tone,0xffdf94,.65f*f),255,light);
                    if(k<7) GrainMesh.solid(v,pose,x+side*.034f,y+.015f,z-.009f,half*.72f,half,half,
                            GrainMesh.mix(0x3d2d69,tone,.72f),255,light);
                }
            }
            stack.popPose();
        }
    }

    private static void halo(PoseStack stack,VertexConsumer v,Payload state,float age,float height,int tone,int light) {
        if(state.ringOut()) return;
        stack.pushPose();
        stack.translate(0,height*.86,.33);
        stack.mulPose(Axis.XP.rotationDegrees(18));
        var pose=stack.last();
        int ribbon= Math.min(38,Math.max(11,state.haloCells()/3));
        int color=state.guard()?0x80dbff:0xffd280;
        for(int i=0;i<ribbon;i++) {
            float a=i*Mth.TWO_PI/ribbon;
            GrainMesh.solid(v,pose,.52f*Mth.cos(a),.52f*Mth.sin(a),Mth.cos(a+age*.08f)*.026f,
                    .021f,.021f,.018f,GrainMesh.mix(color,tone,.32f),255,light);
        }
        for(int j=0;j<state.haloMax();j++) {
            if((state.halo()&(1<<j))==0) continue;
            float a=j*Mth.TWO_PI/Math.max(1,state.haloMax())+(state.guard()?age*.022f:-age*.038f);
            stack.pushPose();
            stack.translate(.63f*Mth.cos(a),.63f*Mth.sin(a),.035);
            stack.mulPose(Axis.ZP.rotation(a+.7854f));
            GrainMesh.solid(v,stack.last(),0,0,0,.055f,.055f,.043f,GrainMesh.mix(color,tone,.35f),255,light);
            GrainMesh.solid(v,stack.last(),0,0,-.058f,.027f,.027f,.014f,0xfffbeb,255,light);
            stack.popPose();
        }
        stack.popPose();
    }

    private static void claw(PoseStack stack,VertexConsumer v,Payload state,float age,float height,int tone,int light) {
        stack.pushPose();
        // HumanGrains flips its model X before drawing the native right arm.
        // This accessory uses unflipped world-local coordinates.
        stack.translate(.35,height*.74,.02);
        float wind=state.claw()==1?Math.min(1,age/12):0;
        float sweep=state.claw()==2?Math.max(0,1-age/7):0;
        float slam=state.claw()==3?Math.max(0,1-age/12):0;
        stack.mulPose(Axis.XP.rotationDegrees(-(wind*101+sweep*34+slam*125)));
        stack.mulPose(Axis.YP.rotationDegrees(-sweep * 94f));
        stack.scale(-1,1,1);
        var pose=stack.last();
        int density=Math.max(8,Math.min(23,state.clawCells()/5));
        for(int i=0;i<density;i++) {
            float t=(i+.5f)/density;
            GrainMesh.solid(v,pose,-t*.13f,-t*.61f,.03f+.12f*t,.09f+.03f*t,.032f,.076f+.04f*t,
                    GrainMesh.mix(0x3d2457,tone,.39f+.30f*t),255,light);
        }
        for(int i=0;i<4;i++) for(int j=0;j<=5;j++) {
            float t=j/5f,spread=i-1.5f;
            GrainMesh.solid(v,pose,-.145f+spread*(.060f+.027f*t),-.64f-.30f*t,.15f-.16f*t+t*t*.08f,
                    .025f*(1-.46f*t),.028f,.033f*(1-.57f*t),GrainMesh.mix(tone,0xfaf0ad,t*.72f),255,light);
        }
        stack.popPose();
    }
}
