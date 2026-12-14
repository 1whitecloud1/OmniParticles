package com.whitecloud233.modid.omniparticles.client.render.external;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import com.whitecloud233.modid.omniparticles.client.render.MobParticleRenderer;
import com.whitecloud233.modid.omniparticles.render.bedrock.BodyFxFrame;
import com.whitecloud233.modid.omniparticles.combat.MobParticleScene.Row;
import static com.whitecloud233.modid.omniparticles.combat.MobParticleScene.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Read-only binding between the server-owned mark and the actual client's ordinary entity body.
 * A third-party namespace is not a mesh. Replacement is committed only after a validated
 * textured draw; unsupported renderers, partial guard hits and failed captures preserve vanilla. */
public final class ExternalMobParticles {
    private static final boolean QA=Boolean.getBoolean("omniparticles.nativeQa");
    private static final ExternalSkinCache SKINS=new ExternalSkinCache();
    private static final PosedQuads QUADS=new PosedQuads();
    private static final NativeBodyCapture CAPTURE=new NativeBodyCapture(QUADS);
    private static final SurfaceGrains.Sampler SAMPLER=new SurfaceGrains.Sampler();
    private static final GrainPass PASS=new GrainPass();
    private static final Map<UUID,SurfaceGrains> BODIES=new HashMap<>();
    private static final Set<UUID> DRAWN=new HashSet<>();
    private static final LinkedHashMap<UUID,Probe> PROBES=new LinkedHashMap<>();
    private static final Set<UUID> REQUESTS=new HashSet<>();
    private static final Matrix4f ROOT=new Matrix4f();
    private static SurfaceGrains scratch=new SurfaceGrains();
    private static UUID pending;
    private ExternalMobParticles(){}
    public record Probe(int mode,String model,String texture,int faces,int grains,int colors,long poseHash,long draws,int samples,boolean replaced,String failure){}
    public static Probe probe(UUID victim){return PROBES.get(victim);}
    public static void requestProbe(UUID victim){if(QA&&victim!=null&&REQUESTS.size()<32)REQUESTS.add(victim);}
    public static void reset(){BODIES.clear();DRAWN.clear();PROBES.clear();REQUESTS.clear();pending=null;if(QA)GeckoBodyAdapter.resetProbes();}
    public static void reload(){reset();SKINS.clear();}
    public static void retain(Set<UUID> victims){
        BODIES.keySet().retainAll(victims);DRAWN.retainAll(victims);
        if(QA)PROBES.replaceAll((id,p)->!victims.contains(id)&&p.mode()!=0?
             new Probe(0,p.model,p.texture,p.faces,p.grains,p.colors,p.poseHash,p.draws,0,false,"unmarked"):p);
    }
    public static void begin(LivingEntity mob,PoseStack pose){pending=mob.getUUID();ROOT.set(pose.last().pose());}
    public static void finishFrame(){DRAWN.clear();pending=null;}
    public static boolean alreadyDrawn(UUID id){return DRAWN.contains(id);}
    static boolean ordinary(RenderType material,ResourceLocation id){
        return material==RenderType.entitySolid(id)||material==RenderType.entityCutout(id)||
               material==RenderType.entityCutoutNoCull(id)||material==RenderType.entityCutoutNoCull(id,false)||
               material==RenderType.entityTranslucent(id)||material==RenderType.entityTranslucent(id,false)||
               material==RenderType.entityTranslucentCull(id)||material==RenderType.entitySmoothCutout(id);
    }
    public static boolean drawBase(LivingEntity mob,EntityModel<?> model,ResourceLocation id,RenderType material,PoseStack pose,VertexConsumer nativeOut,
                                   int light,int overlay,float red,float green,float blue,float alpha,float partial){
        if(pending==null||!pending.equals(mob.getUUID())||BodyFxFrame.shadowPass())return false;
        var row=MobParticleRenderer.externalRow(mob);if(row==null)return false;
        if(row.mode()==LOOSE)return fail(row,"guard-loose");
        if(Minecraft.getInstance().shouldEntityAppearGlowing(mob))return fail(row,"native-outline");
        if(alpha<.999f||id==null||!ordinary(material,id))return fail(row,"unsupported-native-material");
        if(!PASS.available())return fail(row,"particle-pass-unavailable");
        if(row.mode()==PILE||row.mode()==GATHER){
            var origin=new PoseStack();origin.last().pose().set(ROOT);origin.last().normal().set(ROOT).invert().transpose();
            var delta=row.pos().subtract(mob.getPosition(partial));origin.translate(delta.x,delta.y,delta.z);
            return drawFallen(row,origin,light,partial);
        }
        if(row.mode()!=LIVE)return false;
        var skin=SKINS.get(id);if(skin==null)return fail(row,"unavailable-static-skin");
        if(!hasBodySlot(row))return fail(row,"actor-budget");
        float determinant=ROOT.determinant();
        if(!Float.isFinite(determinant)||Math.abs(determinant)<.000001f)return fail(row,"singular-parent");
        if(!CAPTURE.begin(nativeOut,pose.last().pose()))return fail(row,"singular-model");
        try{
            // Called on the original model and original PoseStack after its own setupAnim,
            // only once. The rollback buffer keeps the native data; sampling uses the inverse
            // of the base transform so the observed shape is stable in model-local coordinates.
            try{model.renderToBuffer(pose,CAPTURE,light,overlay,red,green,blue,alpha);}
            catch(ClassCastException consumerSpecific){
                if(CAPTURE.streamed())throw consumerSpecific;
                return fail(row,"requires-native-consumer"); // hand the untouched real consumer back
            }
            if(CAPTURE.streamed()||!QUADS.good()||!SAMPLER.fill(QUADS,skin,scratch,QA)){
                CAPTURE.restore();fail(row,"unsupported-or-empty-quad-surface");return true;
            }
            scratch.toEntity.set(ROOT).invert().mul(pose.last().pose());
            scratch.model=model.getClass().getName();scratch.texture=id.toString();
            int samples=PASS.draw(scratch,row,pose.last(),light,overlay,MobParticleRenderer.sceneTime(partial),false,row.pos(),
                                  QA&&REQUESTS.remove(row.victim()));
            var body=scratch;var previous=BODIES.put(row.victim(),body);scratch=previous==null?new SurfaceGrains():previous;
            commit(row,body,samples);return true;
        }finally{CAPTURE.end();}
    }
    public static boolean drawFallen(Row row,PoseStack origin,int light,float partial){
        if(alreadyDrawn(row.victim()))return true;
        var body=BODIES.get(row.victim());if(body==null)return fail(row,"no-live-pose-snapshot");
        if(!PASS.available())return fail(row,"particle-pass-unavailable");
        var level=Minecraft.getInstance().level;var owner=level==null?null:level.getPlayerByUUID(row.owner());
        Vec3 target=owner==null?(row.via()==null?row.pos():row.via()):owner.getPosition(partial).add(0,1.15,0);
        int samples=PASS.draw(body,row,origin.last(),light,OverlayTexture.NO_OVERLAY,MobParticleRenderer.sceneTime(partial),true,target,
                              QA&&REQUESTS.remove(row.victim()));
        commit(row,body,samples);return true;
    }
    static boolean canSample(Row row,ResourceLocation texture) {
        return PASS.available() && hasBodySlot(row) && SKINS.get(texture)!=null;
    }

    private static boolean hasBodySlot(Row row) {
        return BODIES.containsKey(row.victim()) || BODIES.size()<LIMIT;
    }

    /** Shared particle submission; the geometry producer owns animation traversal and rollback. */
    static boolean drawPosed(Row row, PosedQuads quads, String model, ResourceLocation id,
            PoseStack.Pose pose, Matrix4f root, int light, int overlay, float partial) {
        var skin=SKINS.get(id);
        if (skin==null || !quads.good() || !SAMPLER.fill(quads,skin,scratch,QA)) return false;
        // root precedes GeckoLib preRender. Its inverse removes only the world/camera
        // transform; keep the renderer's own scale when the actor is later unloaded.
        scratch.toEntity.set(root).invert().mul(pose.pose());
        if(!scratch.toEntity.isFinite())return false;
        scratch.model=model;scratch.texture=id.toString();
        int samples=PASS.draw(scratch,row,pose,light,overlay,MobParticleRenderer.sceneTime(partial),false,row.pos(),
                              QA&&REQUESTS.remove(row.victim()));
        var body=scratch;var previous=BODIES.put(row.victim(),body);scratch=previous==null?new SurfaceGrains():previous;
        commit(row,body,samples);
        return true;
    }
    private static void commit(Row row,SurfaceGrains body,int samples){
        DRAWN.add(row.victim());
        if(QA){
            GeckoBodyAdapter.measure(row,body.toEntity,PASS.lastMeanScale());
            var p=probe(row.victim());
            if(samples<0&&p!=null&&p.mode==row.mode()&&p.replaced)samples=p.samples;
            put(row.victim(),new Probe(row.mode(),body.model,body.texture,body.faces,body.count,body.distinct,body.poseHash,
                                     p==null?1:p.draws+1,samples,true,""));
        }
    }
    public static void fallback(Row row,String reason){if(!alreadyDrawn(row.victim()))fail(row,reason);}
    private static boolean fail(Row row,String reason){
        if(row.mode()==LIVE)BODIES.remove(row.victim()); // a changed/incompatible skin must not freeze a stale body later
        if(QA){var p=probe(row.victim());put(row.victim(),new Probe(row.mode(),"","",0,0,0,0,p==null?0:p.draws,0,false,reason));}
        return false;
    }
    private static void put(UUID id,Probe p){
        PROBES.put(id,p);while(PROBES.size()>32){var i=PROBES.keySet().iterator();i.next();i.remove();}
    }
}
