package com.whitecloud233.modid.omniparticles.elements.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.whitecloud233.modid.omniparticles.elements.Reaction;
import com.whitecloud233.modid.omniparticles.elements.ReactionDrawCue;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** Camera-relative world batching. All geometry depth-tests against the ordinary Java scene. */
@net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class ReactionVisuals {
    private static final RenderType MATERIAL = RenderType.entityTranslucent(ResourceLocation.fromNamespaceAndPath("omniparticles","textures/grains/white.png"));
    private static final RenderType ICONS=RenderType.entityTranslucent(ResourceLocation.fromNamespaceAndPath(
            "omniparticles","textures/reactions/icons.png"));
    private static final List<Active> VISIBLE = new ArrayList<>();
    private static final int[][] FACES={{0,1,2,3},{4,7,6,5},{0,4,5,1},{3,2,6,7},{0,3,7,4},{1,5,6,2}};
    private static final float[][] NORMAL={{0,0,-1},{0,0,1},{0,-1,0},{0,1,0},{-1,0,0},{1,0,0}};
    private static final int[] XS={-1,1,1,-1,-1,1,1,-1},YS={-1,-1,1,1,-1,-1,1,1},ZS={-1,-1,-1,-1,1,1,1,1};
    private static final float[] US={0,1,1,0},VS={0,0,1,1};
    private static final MultiBufferSource.BufferSource BUFFER=MultiBufferSource.immediate(new ByteBufferBuilder(65536));
    private record Active(ReactionDrawCue cue,Reaction id,Reaction secondary,long born) {}
    private ReactionVisuals() {}

    public static void accept(ReactionDrawCue cue) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || !mc.level.dimension().location().equals(cue.dimension())
                || !Float.isFinite(cue.radius()) || cue.radius()<.25f || cue.radius()>16
                || !Float.isFinite(cue.strength()) || !Float.isFinite(cue.height()) || cue.height()<0 || cue.height()>32 || !Double.isFinite(cue.anchor().lengthSqr())
                || !Double.isFinite(cue.forward().lengthSqr())) return;
        try {
            Reaction id=Reaction.valueOf(cue.id()), secondary=cue.secondary().isEmpty()?null:Reaction.valueOf(cue.secondary());
            if(VISIBLE.size()>=16) VISIBLE.remove(0);
            VISIBLE.add(new Active(cue,id,secondary,mc.level.getGameTime()));
        } catch(IllegalArgumentException unknown) { /* a future version's unsupported cue */ }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc=Minecraft.getInstance();
        if (mc.level==null || VISIBLE.isEmpty()) return;
        double time=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var dim=mc.level.dimension().location();
        VISIBLE.removeIf(c -> !c.cue.dimension().equals(dim) || (time-c.born)/20 >
                Math.max(1.5,ReactionGeometry.span(c.id))+.08);
        if(VISIBLE.isEmpty()) return;

        Vec3 camera=event.getCamera().getPosition();
        var ordered=VISIBLE.stream().filter(c->c.cue.anchor().distanceToSqr(camera)<48*48)
            .sorted(Comparator.comparingDouble((Active c)->c.cue.anchor().distanceToSqr(camera))).limit(8).toList();
        if(ordered.isEmpty()) return;
        var stack=event.getPoseStack();
        // Retain the pre-port mesh only as an explicitly non-parity fallback if GL registration failed.
        if (!com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer.ready(24)) {
        var buffer=BUFFER.getBuffer(MATERIAL);
        for(var active:ordered) {
            Vec3 rp=active.cue.anchor().subtract(camera);
            boolean eye=mc.options.getCameraType()==CameraType.FIRST_PERSON && rp.lengthSqr()<4;
            double cameraScale=eye?.68:1;
            double alpha=eye?.62:1;
            double age=Math.max(0,(time-active.born)/20);
            stack.pushPose();
            stack.translate(rp.x,rp.y,rp.z);
            stack.scale((float)cameraScale,(float)cameraScale,(float)cameraScale);
            Vec3 forward=active.cue.forward();
            float yaw=(float)Math.atan2(forward.x,forward.z);
            stack.mulPose(com.mojang.math.Axis.YP.rotation(yaw));
            int limit=rp.lengthSqr()>900?96:256;
            if(age<ReactionGeometry.span(active.id)) {
                for(int index=0;index<limit;index++) {
                    int i=limit==96?(index*256)/96:index;
                    var cell=ReactionGeometry.sample(active.id,i,age,active.cue.radius());
                    if(cell!=null) draw(stack.last(),buffer,cell,alpha);
                }
            }
            if(active.secondary!=null) convergence(stack.last(),buffer,age,active.cue.radius(),alpha);
            stack.popPose();
        }
        BUFFER.endBatch(MATERIAL);
        }
        var icons=BUFFER.getBuffer(ICONS);
        var seen=new java.util.HashSet<java.util.UUID>();
        for (var active : ordered.stream().sorted(Comparator.comparingLong(Active::born).reversed()).toList()) {
            if (!seen.add(active.cue.targetId())) continue; // latest group at one target
            double sec=(time-active.born)/20;
            if (sec<0 || sec>=1.5) continue;
            drawIcons(mc,event,active,sec,icons);
        }
        BUFFER.endBatch(ICONS);
    }

    private static void drawIcons(Minecraft mc,RenderLevelStageEvent frame,Active effect,double time,VertexConsumer vertices) {
        var cue=effect.cue;
        var actor=mc.level.getEntity(cue.entity());
        Vec3 at=cue.anchor().add(0,cue.height()+.3,0);
        if (actor!=null && actor.getUUID().equals(cue.targetId())) {
            float pt=frame.getPartialTick().getGameTimeDeltaPartialTick(false);
            at=new Vec3(net.minecraft.util.Mth.lerp(pt,actor.xOld,actor.getX()),
                    net.minecraft.util.Mth.lerp(pt,actor.yOld,actor.getY())+actor.getBbHeight()+.3,
                    net.minecraft.util.Mth.lerp(pt,actor.zOld,actor.getZ()));
        }
        Vec3 relative=at.subtract(frame.getCamera().getPosition());
        double s=.8*Math.max(.6,Math.min(2,relative.length()/8));
        double x=Math.max(0,Math.min(1,time*7))-1;
        s*=1+x*x*(2.7*x+1.7);
        double alpha=Math.max(0,Math.min(1,(1.5-time)/.35));
        float left=(float)(-s*(effect.secondary==null?.5:.86));
        var pose=frame.getPoseStack();
        pose.pushPose();
        pose.translate(relative.x,relative.y+s*.16*(1-alpha),relative.z);
        pose.mulPose(frame.getCamera().rotation());
        textured(pose.last(),vertices,effect.id,left,(float)s,(float)alpha);
        if(effect.secondary!=null) textured(pose.last(),vertices,effect.secondary,left+(float)s*1.04f,(float)s*.68f,(float)alpha);
        pose.popPose();
    }

    private static void textured(PoseStack.Pose pose,VertexConsumer out,Reaction id,float min,float size,float alpha) {
        int tile = id.visual().id();
        float u=(tile%4)*.25f,v=(tile/4)*.25f;
        // Keep samples half a texel inside this source atlas tile.
        for(int index=0;index<4;index++) {
            float x=US[index],y=VS[index];
            out.addVertex(pose.pose(),min+x*size,y*size,0).setColor(255,255,255,(int)(255*alpha))
                .setUv(u+.001f+x*.248f,v+.001f+(1-y)*.248f).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose,0,0,1);
        }
    }

    private static void convergence(PoseStack.Pose pose,VertexConsumer b,double sec,double r,double alpha) {
        double t=Math.min(1,sec/1.45);
        double v=Math.min(1,t*1.65);
        if(t>=1) return;
        for(int i=0;i<112;i++) {
            double u=(i%28)/28d,band=i/28;
            double angle=u*Math.PI*2+(band%2==0?1:-1)*t*6.5;
            double outward=(.26+.76*v)*r*(.55+band*.14);
            double y=.28+.30*band+Math.sin(angle*3+sec*12)*.32*(1-t);
            draw(pose,b,new ReactionGeometry.Cell(Math.cos(angle)*outward,y,Math.sin(angle)*outward,
                    .075,.09,.08,band%2==0?0xA88EFF:0xFFEB90,(float)(1-t)),alpha);
        }
    }

    private static void draw(PoseStack.Pose matrix,VertexConsumer b,ReactionGeometry.Cell c,double alpha) {
        int color=c.ink();
        int red=(color>>16)&255,green=(color>>8)&255,blue=color&255;
        int opacity=(int)Math.max(0,Math.min(255,c.alpha()*255*alpha));
        for(int f=0;f<6;f++) {
            float[] n=NORMAL[f];
            for(int a=0;a<4;a++) {
                int v=FACES[f][a];
                b.addVertex(matrix.pose(),(float)(c.x()+XS[v]*c.width()),(float)(c.y()+YS[v]*c.height()),
                        (float)(c.z()+ZS[v]*c.depth())).setColor(red,green,blue,opacity).setUv(US[a],VS[a])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                    .setNormal(matrix,n[0],n[1],n[2]);
            }
        }
    }

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut e) { VISIBLE.clear(); }
}
