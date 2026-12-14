package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.whitecloud233.modid.omniparticles.form.GrainBodyLayout;
import com.whitecloud233.modid.omniparticles.form.GrainBodyLayout.Part;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

final class HumanGrains {
    private HumanGrains() {}

    static boolean draw(RenderPlayerEvent.Pre event, MorphState state, AbstractClientPlayer player, int tint) {
        PoseStack stack = event.getPoseStack();
        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
        float partial = event.getPartialTick();
        var pose = VanillaBodyPose.capture(event, player, false);
        var buffers = event.getMultiBufferSource();
        var texture = BodyMaterial.skin(player);
        boolean slim = player.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        var motion = BodyMotion.get(player);
        float phase = Mth.clamp((player.level().getGameTime() - state.since() + partial) / 9f, 0, 1);
        float ease = 1f - phase;
        stack.pushPose();
        pose.rotate(stack);
        float squeezeT=Mth.clamp((player.level().getGameTime()-state.since()+partial)/24f,0f,1f);
        float squeezed=state.style().equals("squeeze") ? Mth.sin(squeezeT*Mth.PI) : 0f;
        stack.scale(-state.scale()*.9375f*(1f-.36f*squeezed),-state.scale()*.9375f*(1f-.47f*squeezed),state.scale()*.9375f);
        stack.translate(0,-1.501d,0);
        int light = event.getPackedLight();
        for (boolean armorPass : new boolean[] {false, true}) {
            // A BufferSource may share its builder across these render types. Finish
            // all vertices from one pass before requesting another consumer.
            var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(armorPass ? GrainMesh.WHITE : texture));
            for (Part part : Part.values()) {
                stack.pushPose();
                modelPart(model, part).translateAndRotate(stack);
                drawPart(stack.last(),vertices,armorPass,part,player,tint,slim,light,ease,motion,partial);
                stack.popPose();
            }
        }
        handItem(stack,event,model,player,HumanoidArm.LEFT);
        handItem(stack,event,model,player,HumanoidArm.RIGHT);
        stack.popPose();
        return true;
    }

    /** Render from the exact PlayerModel sampled by the shader, without running setupAnim twice.
     * The authored body is 32 model pixels (not vanilla's 0.9375 global scale). */
    static void drawHeldItems(RenderPlayerEvent.Pre event,float size,AbstractClientPlayer player,VanillaBodyPose pose) {
        if(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty())return;
        var stack=event.getPoseStack();
        var model=event.getRenderer().getModel();
        stack.pushPose();
        pose.rotate(stack);
        stack.scale(-size,-size,size);
        stack.translate(0,-1.5d,0);
        handItem(stack,event,model,player,HumanoidArm.LEFT);
        handItem(stack,event,model,player,HumanoidArm.RIGHT);
        stack.popPose();
    }

    private static void handItem(PoseStack stack, RenderPlayerEvent.Pre event, PlayerModel<AbstractClientPlayer> model,
                                 AbstractClientPlayer player, HumanoidArm arm) {
        boolean left = arm == HumanoidArm.LEFT;
        var item = arm == player.getMainArm() ? player.getMainHandItem() : player.getOffhandItem();
        if (item.isEmpty()) return;
        stack.pushPose();
        model.translateToHand(arm, stack);
        stack.mulPose(Axis.XP.rotationDegrees(-90));
        stack.mulPose(Axis.YP.rotationDegrees(180));
        stack.translate((left ? -1d : 1d) / 16, .125d, -.625d);
        var context = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        Minecraft.getInstance().getItemRenderer().renderStatic(player, item, context, left, stack,
                event.getMultiBufferSource(), player.level(), event.getPackedLight(), OverlayTexture.NO_OVERLAY, player.getId());
        stack.popPose();
    }

    static ModelPart modelPart(PlayerModel<AbstractClientPlayer> model, Part part) {
        return switch (part) {
            case HEAD -> model.head;
            case BODY -> model.body;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_LEG -> model.leftLeg;
            case RIGHT_LEG -> model.rightLeg;
        };
    }

    static void drawPart(PoseStack.Pose pose, VertexConsumer vertices, boolean armorPass, Part part,
                                 AbstractClientPlayer p, int tint, boolean slim, int light, float ease,
                                 BodyMotion.Trail motion, float partial) {
        boolean arm = part == Part.LEFT_ARM || part == Part.RIGHT_ARM;
        int width = part == Part.HEAD || part == Part.BODY ? 8 : slim && arm ? 3 : 4;
        int length = part == Part.HEAD ? 8 : 12;
        int depth = part == Part.HEAD ? 8 : 4;
        float minX = arm ? (part == Part.LEFT_ARM ? -1f : 1f-width) : width/(-2f);
        float minY = part == Part.HEAD ? -8f : arm ? -2f : 0f;
        float dx = width / (float) part.columns() * .427f / 16;
        float dy = length / (float) part.rows() * .427f / 16;
        float dz = depth / (float) part.layers() * .427f / 16;
        boolean outside = BodyMaterial.outer(p, part);
        float spread = motion == null ? 0 : motion.spread(partial);
        float fly = motion == null ? 0 : motion.airborne();
        float flowX = motion == null ? 0 : (float) motion.direction().x;
        float flowZ = motion == null ? 0 : (float) motion.direction().z;
        for (var cell : GrainBodyLayout.cells(part)) {
            int armor = BodyMaterial.armor(p, part, cell.v());
            if ((armor >= 0) != armorPass || !MorphRenderer.grainVisible(p,cell.id())) continue;
            float noiseX = random(cell.id()*3+1);
            float noiseY = random(cell.id()*3+2);
            float noiseZ = random(cell.id()*3+3);
            float movement = spread * (.18f+Math.max(0,(noiseY*.5f+.5f))*.58f);
            float x = (minX+width*cell.u())/16f+noiseX*(ease*.17f+movement)+flowX*movement;
            float y = (minY+length*cell.v())/16f+(ease*.23f)*noiseY
                    -movement*(motion == null ? 0 : motion.up()+.08f)-Math.max(0,noiseY)*fly*.18f;
            float z = (depth*(cell.w()-.5f))/16f+noiseZ*(ease*.17f+movement)+flowZ*movement;
            if (armorPass) {
                GrainMesh.solid(vertices,pose,x,y,z,dx,dy,dz,GrainMesh.mix(armor,tint,.21f),255,light);
                continue;
            }
            int color = GrainMesh.mix(0xffffff,tint,.40f);
            for (int face=0;face<6;face++) {
                int uv = BodyMaterial.uv(part,false,face,cell.u(),cell.v(),cell.w(),width,length,depth);
                GrainMesh.face(vertices,pose,x,y,z,dx,dy,dz,face,((uv&63)+.5f)/64f,((uv/64)+.5f)/64f,color,255,light);
                if (outside && boundary(cell,face)) {
                    int over = BodyMaterial.uv(part,true,face,cell.u(),cell.v(),cell.w(),width,length,depth);
                    GrainMesh.face(vertices,pose,x,y,z,dx+.002f,dy+.002f,dz+.002f,face,
                            ((over&63)+.5f)/64f,((over/64)+.5f)/64f,color,255,light);
                }
            }
        }
    }

    private static boolean boundary(GrainBodyLayout.Cell c,int face) {
        return switch (face) {
            case 0 -> c.z()==0;
            case 1 -> c.z()==c.part().layers()-1;
            case 2 -> c.x()==0;
            case 3 -> c.x()==c.part().columns()-1;
            case 4 -> c.y()==0;
            default -> c.y()==c.part().rows()-1;
        };
    }

    static float random(int value) {
        int n=value*0x9e3779b9;
        n=(n^(n>>>16))*0x7feb352d;
        n=(n^(n>>>15))*0x846ca68b;
        return ((n^(n>>>16))&1023)/511.5f-1f;
    }
}
