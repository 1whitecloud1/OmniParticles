package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.whitecloud233.modid.omniparticles.render.bedrock.BodyFxFrame;
import com.whitecloud233.modid.omniparticles.study.StudyScenery.Scene;
import com.whitecloud233.modid.omniparticles.study.StudyScenery.Shape;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** Low-poly world markers for the leased screens, workshop and stand-ins. */
@net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class StudyDeviceRenderer {
    private record Key(UUID owner, boolean practice) {}
    private record Visible(Scene scene, long ttl) {}
    private static final Map<Key,Visible> SEEN = new LinkedHashMap<>();
    private static ClientLevel level;
    private StudyDeviceRenderer() {}

    public static void receive(Scene scene) {
        var world = Minecraft.getInstance().level;
        if (level!=world) { SEEN.clear(); level=world; }
        if (world==null || !scene.dimension().equals(world.dimension().location())) return;
        var key = new Key(scene.owner(),scene.practice());
        if (scene.shapes().isEmpty()) SEEN.remove(key);
        else SEEN.put(key,new Visible(scene,world.getGameTime()+35));
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { SEEN.clear(); level=null; }
    @SubscribeEvent public static void drawDevices(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || SEEN.isEmpty() || level==null
                || level!=Minecraft.getInstance().level || BodyFxFrame.shadowPass()) return;
        long now=level.getGameTime();
        SEEN.values().removeIf(v -> v.ttl < now);
        Vec3 eye=e.getCamera().getPosition();
        var sink=Minecraft.getInstance().renderBuffers().bufferSource();
        var type=RenderType.entityCutoutNoCull(GrainMesh.WHITE);
        var pose=e.getPoseStack();
        int rendered=0;
        for (var view : SEEN.values()) for (var shape : view.scene.shapes()) {
            if (rendered>=16 || shape.until()<=now || eye.distanceToSqr(shape.point())>48*48) continue;
            rendered++;
            var offset=shape.point().subtract(eye);
            pose.pushPose();
            pose.translate(offset.x,offset.y,offset.z);
            pose.mulPose(Axis.YP.rotation((float)Math.atan2(shape.heading().x,shape.heading().z)));
            draw(pose.last(),sink.getBuffer(type),shape,(now%400+e.getPartialTick().getGameTimeDeltaPartialTick(false))*.15f,view.scene.practice());
            pose.popPose();
        }
        if (rendered>0) sink.endBatch(type);
    }
    private static void draw(PoseStack.Pose pose, VertexConsumer out, Shape d, float t, boolean drill) {
        boolean screen = d.kind().equals("screen"), workshop = d.kind().equals("workshop");
        int color=d.paused()?0x808699:drill?0x8bbad8:screen?0x3be9da:workshop?0xffb65a:0xb298ff;
        float radius=screen?.55f:workshop?.65f:.43f;
        for (int j=0;j<32;j++) {
            double a=Math.PI*j/16;
            cell(out,pose,(float)Math.sin(a)*radius,.055f,(float)Math.cos(a)*radius,.023f,j%4==0?0xffeabc:color);
        }
        if (screen || workshop) {
            for (int y=0;y<10;y++) for (int x=-5;x<=5;x++) {
                boolean edge = y==0 || y==9 || Math.abs(x)==5;
                if (!edge && (x+y)%3!=0) continue;
                cell(out,pose,x*.095f,.14f+y*.093f,edge?0:.04f*(float)Math.sin(t+y),edge?.035f:.018f,color);
            }
            if (workshop) for (int j=0;j<24;j++) {
                double a=Math.PI*j/12+t;
                cell(out,pose,(float)Math.cos(a)*.26f,.62f+.18f*(float)Math.sin(a*2),.32f+.18f*(float)Math.sin(a),.036f,0xffe3a4);
            }
        } else {
            int step=d.kind().equals("node")?2:1;
            for (int y=0;y<22;y++) for (int x=-4;x<=4;x+=step) {
                if (y<9 && (x==0 || Math.abs(x)>2) || y>=16 && Math.abs(x)>2 || y>=9 && y<16 && Math.abs(x)==3) continue;
                float z=.045f*(float)Math.sin(y*.7+t+x);
                cell(out,pose,x*.074f,y*.078f+.12f,z,.031f,y==19 && Math.abs(x)==1?0xffebae:color);
            }
        }
    }
    private static void cell(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float r, int rgb) {
        GrainMesh.solid(out,pose,x,y,z,r,r,r,rgb,255,LightTexture.FULL_BRIGHT);
    }
}
