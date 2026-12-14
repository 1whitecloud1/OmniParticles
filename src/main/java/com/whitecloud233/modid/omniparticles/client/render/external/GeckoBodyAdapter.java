package com.whitecloud233.modid.omniparticles.client.render.external;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.whitecloud233.modid.omniparticles.client.render.MobParticleRenderer;
import com.whitecloud233.modid.omniparticles.combat.MobParticleScene.Row;
import com.whitecloud233.modid.omniparticles.render.bedrock.BodyFxFrame;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.whitecloud233.modid.omniparticles.combat.MobParticleScene.*;

/** GeckoLib owns animation and its layers. Only a compatible primary quad draw is borrowed. */
public final class GeckoBodyAdapter {
    private static final PosedQuads QUADS=new PosedQuads();
    private static final NativeBodyCapture CAPTURE=new NativeBodyCapture(QUADS);
    private static Frame active;

    private GeckoBodyAdapter() {}

    public static Matrix4f origin(LivingEntity entity,PoseStack pose) {
        if(MobParticleRenderer.externalRow(entity)==null)return null;
        // Oculus visits the same actor in its shadow map before the world draw. Leave
        // that native silhouette intact and never let it consume the main-frame slot.
        if(BodyFxFrame.shadowPass()){
            var sample=WATCHED.get(entity.getUUID());
            if(sample!=null)sample.shadows++;
            return null;
        }
        var matrix=pose.last().pose();
        float d=matrix.determinant();
        return matrix.isFinite()&&Float.isFinite(d)&&Math.abs(d)>1e-8f?new Matrix4f(matrix):null;
    }

    public static Frame intercept(LivingEntity entity,String renderer,ResourceLocation texture,RenderType material,
            PoseStack pose,Matrix4f origin,VertexConsumer original,int light,int overlay,float partial,float alpha) {
        Row row=MobParticleRenderer.externalRow(entity);
        if(row==null||ExternalMobParticles.alreadyDrawn(row.victim()))return null;
        if(active!=null||origin==null||texture==null||material==null||original==null||alpha<.999f||
                Minecraft.getInstance().shouldEntityAppearGlowing(entity)||
                !ExternalMobParticles.ordinary(material,texture)) {
            ExternalMobParticles.fallback(row,"unsupported-gecko-material:"+texture);
            return null;
        }
        if(row.mode()==PILE||row.mode()==GATHER) {
            var world=new PoseStack();
            world.last().pose().set(origin);
            world.last().normal().set(origin).invert().transpose();
            var shift=row.pos().subtract(entity.getPosition(partial));
            world.translate(shift.x,shift.y,shift.z);
            return ExternalMobParticles.drawFallen(row,world,light,partial)?
                    new Frame(row,renderer,texture,origin,light,overlay,partial,false):null;
        }
        if(row.mode()!=LIVE)return null;
        if(!ExternalMobParticles.canSample(row,texture)||
                !CAPTURE.begin(original,pose.last().pose())) {
            ExternalMobParticles.fallback(row,"unavailable-gecko-skin-or-budget:"+texture);
            return null;
        }
        active=new Frame(row,renderer,texture,origin,light,overlay,partial,true);
        return active;
    }

    public record Frame(Row row,String renderer,ResourceLocation texture,Matrix4f origin,
                        int light,int overlay,float partial,boolean capturing) {
        public VertexConsumer consumer() {return capturing?CAPTURE:DISCARD;}
        public void finish(PoseStack pose) {
            if(this!=active)return;
            try {
                if(CAPTURE.streamed()||!ExternalMobParticles.drawPosed(row,QUADS,renderer,texture,pose.last(),
                        origin,light,overlay,partial)) {
                    CAPTURE.restore();
                    ExternalMobParticles.fallback(row,"unsupported-gecko-surface");
                }
            } finally {CAPTURE.end();active=null;}
        }
    }

    // Opt-in render-thread measurements; no entity, consumer or world is retained.
    public record QaSample(float liveScale,float fallenScale,int shadowSkipCount,
                           int mainCommits,int fallenCommits,int removedCommits) {}
    private static final class Counts {
        float liveScale,fallenScale;
        int shadows,live,fallen,removed;
    }
    private static final Map<UUID,Counts> WATCHED=new HashMap<>();
    public static void watch(UUID id) {
        if(Boolean.getBoolean("omniparticles.nativeQa")&&id!=null&&WATCHED.size()<32)
            WATCHED.computeIfAbsent(id,key->new Counts());
    }
    public static QaSample get(UUID id) {
        var p=WATCHED.get(id);
        return p==null?new QaSample(0,0,0,0,0,0):
                new QaSample(p.liveScale,p.fallenScale,p.shadows,p.live,p.fallen,p.removed);
    }
    static void resetProbes(){WATCHED.clear();}
    static void measure(Row row,Matrix4f toEntity,float grainScale) {
        var p=WATCHED.get(row.victim());if(p==null)return;
        if(row.mode()==LIVE){
            var s=toEntity.getScale(new Vector3f());
            p.liveScale=(s.x+s.y+s.z)/3*grainScale;p.live++;return;
        }
        p.fallenScale=grainScale;p.fallen++;
        var level=Minecraft.getInstance().level;
        var entity=level==null?null:level.getEntity(row.actor());
        if(entity==null||!entity.getUUID().equals(row.victim()))p.removed++;
    }

    private static final VertexConsumer DISCARD=new VertexConsumer(){
        public VertexConsumer vertex(double x,double y,double z){return this;}
        public VertexConsumer color(int r,int g,int b,int a){return this;}
        public VertexConsumer uv(float u,float v){return this;}
        public VertexConsumer overlayCoords(int u,int v){return this;}
        public VertexConsumer uv2(int u,int v){return this;}
        public VertexConsumer normal(float x,float y,float z){return this;}
        public void endVertex(){}
        public void defaultColor(int r,int g,int b,int a){}
        public void unsetDefaultColor(){}
    };
}
