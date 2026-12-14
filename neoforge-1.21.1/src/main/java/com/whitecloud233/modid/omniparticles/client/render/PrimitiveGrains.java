package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.math.Axis;
import com.whitecloud233.modid.omniparticles.form.GrainBodyLayout;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/** Batched visual envelopes of the nine base poses. All gameplay boxes come from Forms. */
final class PrimitiveGrains {
    private static final int SIDE = 12;
    private static final double TURN = 2.399963229728653;

    private PrimitiveGrains() {}

    static boolean draw(RenderPlayerEvent.Pre event, MorphState state, AbstractClientPlayer player, int tint) {
        var stack = event.getPoseStack();
        String form = state.form(), style = state.style();
        float pt = event.getPartialTick();
        float age = player.tickCount + pt;
        float yaw = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
        float run = (float) player.getDeltaMovement().horizontalDistance();
        float size = state.scale();
        boolean water = form.equals("puddle");
        var buffer = event.getMultiBufferSource().getBuffer(water
                ? RenderType.entityTranslucent(GrainMesh.WHITE) : RenderType.entityCutoutNoCull(GrainMesh.WHITE));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180f - yaw));
        stack.scale(size,size,size);
        if (form.equals("boat")) stack.translate(0, -.32, 0);
        if (form.equals("ball")) {
            float radius = style.equals("laden") ? .45f : .39f;
            stack.translate(0,radius,0);
            stack.mulPose(Axis.XP.rotation(age * (style.equals("rolling") ? .18f : run * .35f)));
            stack.translate(0,-radius,0);
        }
        var pose = stack.last();
        float phase = Mth.clamp((player.level().getGameTime()-state.since()+pt)/9f,0,1);
        float drift = (1-phase)*.035f;
        var motion = BodyMotion.get(player);
        if (motion != null) drift += motion.spread(pt)*.15f;
        int light = event.getPackedLight();
        for (int i=0; i<GrainBodyLayout.SIZE; i++) {
            if (!MorphRenderer.grainVisible(player,i)) continue;
            float ax = ((i%SIDE)+.5f)/SIDE-.5f;
            float az = (((i/SIDE)%SIDE)+.5f)/SIDE-.5f;
            float ay = ((i/(SIDE*SIDE))+.5f)/SIDE;
            float n = HumanGrains.random(i+64);
            float x, y, z, half;
            int color;
            switch (form) {
                case "cube" -> {
                    x=ax*.85f; y=ay*.85f; z=az*.85f; half=.027f;
                    color = style.equals("braced") ? 0x7c87ad : 0xa4bdc7;
                }
                case "swarm" -> {
                    float a=i*.25f+age*(.05f+n*.018f);
                    x=ax*.69f+Mth.sin(a)*.16f; y=.28f+ay*.44f+Mth.cos(a*1.4f)*.10f;
                    z=az*.69f+Mth.sin(a+.7f)*.16f; half=.010f;
                    color=(i/6)%3==0 ? 0x2b211a : 0xe7ab53;
                }
                case "puddle" -> {
                    float expansion=style.equals("spread") ? 2.35f : .74f;
                    float r=(float) Math.sqrt((i+.5f)/GrainBodyLayout.SIZE);
                    x=(float) Math.cos(i*TURN)*r*expansion*.5f;
                    z=(float) Math.sin(i*TURN)*r*expansion*.5f;
                    y=.035f+ay*.035f+Mth.sin(age*.1f+r*6)*.016f;
                    half=style.equals("spread") ? .017f : .009f;
                    color=0x3b93ea;
                }
                case "ribbon" -> {
                    float t=(i+.5f)/GrainBodyLayout.SIZE;
                    x=Mth.sin(t*8.8f-age*.17f)*t*.34f+ax*.12f;
                    y=.12f+ay*.14f+Mth.sin(t*6-age*.15f)*t*.07f;
                    z=t*.87f+az*.12f; half=.012f; color=0xbacbe1;
                }
                case "ball" -> {
                    float r=(float) Math.cbrt((i+.5)/GrainBodyLayout.SIZE)*
                            (style.equals("laden") ? .45f : .39f);
                    float dir=HumanGrains.random(i*9+43);
                    float s=(float) Math.sqrt(Math.max(0,1-dir*dir));
                    x=(float)Math.sin(i*TURN)*s*r; z=(float)Math.cos(i*TURN)*s*r;
                    y=(style.equals("laden") ? .45f : .39f)+dir*r;
                    half=.021f; color=i%7<2 ? 0x6974aa : 0xb2b8db;
                }
                case "paper" -> {
                    float silhouette = (ay<.47f ? .54f : ay<.78f ? .94f : .51f);
                    x=ax*silhouette; y=ay*1.55f; z=az*.024f+Mth.sin(age*.19f+x*7f)*.011f;
                    if (style.equals("edge")) { float temp=x; x=z; z=temp; }
                    half=.010f; color=i%11<2 ? 0xd7a875 : 0xf2e8cd;
                }
                case "sand" -> {
                    x=ax*.70f; z=az*.70f;
                    y=ay*Math.max(.02f,1-(ax*ax+az*az)*2.65f)*(style.equals("buried") ? .12f : .39f);
                    half=.016f; color=i%5<2 ? 0xbb904e : 0xe1c280;
                }
                case "shell" -> {
                    boolean core=style.isEmpty()||style.equals("core");
                    x=ax*(core?.38f:.59f); y=ay*(core?.80f:1.30f); z=az*(core?.38f:.56f);
                    half=core?.019f:.023f;
                    color=style.contains("ice") ? 0x80b6e9 : style.contains("magma") ? 0xe65532
                            : style.contains("wood") ? 0x986437 : style.contains("metal") ? 0xaeb1ac
                            : i%13<2 ? 0xc296b2 : 0x524b64;
                }
                case "boat" -> {
                    float t=(ax+.5f)*6.2831853f;
                    float depth=(float) Math.sin(t);
                    x=(float) Math.cos(t)*(.53f+ay*.10f); z=depth*(.72f+ay*.16f)+az*.15f;
                    y=ay*.22f+.05f; half=.019f; color=ay>.72f ? 0xd7bb70 : 0x6b849c;
                }
                default -> { stack.popPose(); return false; }
            }
            color=GrainMesh.mix(color,tint,.52f);
            color=GrainMesh.mix(color,n<0 ? 0x242227 : 0xe7f7ff,.13f*Math.abs(n));
            GrainMesh.solid(buffer,pose,x+n*drift,y+Math.abs(n)*drift,z+n*.764f*drift,
                    half,water?half*.7f:half,half,color,water?175:255,light);
        }
        stack.popPose();
        return true;
    }
}
