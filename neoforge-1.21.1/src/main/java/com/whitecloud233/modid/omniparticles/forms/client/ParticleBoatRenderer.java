package com.whitecloud233.modid.omniparticles.forms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import com.whitecloud233.modid.omniparticles.forms.ParticleBoat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Boat-local numbered hull, rim, floor and paddle grains. Native seat steers the yaw. */
final class ParticleBoatRenderer extends EntityRenderer<ParticleBoat> {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(Omniparticles.MODID, "textures/grains/white.png");
    private static final int[][] FACES = {
            {3,2,0,1}, {6,7,5,4}, {2,6,4,0}, {7,3,1,5}, {1,0,4,5}, {2,3,7,6}
    };
    private static final Vec3[] NORMALS = {
            new Vec3(0,0,-1), new Vec3(0,0,1), new Vec3(-1,0,0), new Vec3(1,0,0),
            new Vec3(0,-1,0), new Vec3(0,1,0)
    };
    private static final List<Cell> HULL = fixedCells();

    ParticleBoatRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .62f;
    }

    private record Cell(Vec3[] corners, EquipmentSlot slot, int fallback) {}

    @Override
    public void render(ParticleBoat boat, float yaw, float partial, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        var owner = boat.owner().map(boat.level()::getPlayerByUUID).orElse(null);
        double age = boat.tickCount + partial;
        double seconds = age / 20;
        double speed = Math.min(1, boat.getDeltaMovement().horizontalDistance() * 4.8);
        float assembly = (float)Math.min(1, age / 17.0);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(0, -.16 + Math.sin(seconds * 2.45) * .01125, 0);
        stack.mulPose(Axis.XP.rotation((float)(Math.sin(seconds * 2.45) * (.012 + .017 * speed))));
        stack.mulPose(Axis.ZP.rotation((float)(Math.sin(seconds * 3.1 + .7) * .019)));
        var pose = stack.last();
        int index = 0;
        for (Cell cell : HULL) {
            emit(out, pose, cell.corners, shade(owner, cell.slot, cell.fallback, index), light, assembly, index);
            index++;
        }
        for (int side : new int[] {1, -1}) {
            double t = boat.getRowingTime(side > 0 ? 0 : 1, partial);
            double swing = (.24 + .65 * speed) * Math.sin(t * .75);
            double dip = -.05 - (.12 + .34 * speed) * Math.cos(t * .75);
            Vec3 shaft = new Vec3(side * Math.cos(swing) * Math.cos(dip), Math.sin(dip), Math.sin(swing) * Math.cos(dip));
            Vec3 lateral = new Vec3(-side * Math.sin(swing), 0, Math.cos(swing));
            for (int grain = 0; grain < 192; grain++) {
                double along = (grain / 12 + .5) / 16.;
                double blade = Mth.clamp((along - .47) / (.81 - .47), 0, 1);
                blade = blade * blade * (3 - 2 * blade);
                double across = grain % 6 - 2.5;
                double layer = (grain / 6 % 2) - .5;
                Vec3 center = new Vec3(side * 10.3, 7.4, 1.2).add(shaft.scale(along * 10.4))
                        .add(lateral.scale(across * (.14 + .54 * blade))).add(0, layer * .60, 0).scale(1 / 16.);
                double wide = (.09 + (.35 - .09) * blade) / 16.;
                Vec3[] points = new Vec3[8];
                for (int i = 0; i < 8; i++) {
                    points[i] = center.add(shaft.scale(sign(i,0) * .38 / 16.))
                            .add(0, sign(i,1) * .31 / 16., 0).add(lateral.scale(sign(i,2) * wide));
                }
                emit(out, pose, points, shade(owner, EquipmentSlot.FEET, 0xb7c2c7, index), light, assembly, index++);
            }
        }
        stack.popPose();
    }

    private static List<Cell> fixedCells() {
        List<Cell> cells = new ArrayList<>(1344);
        for (int row = 0; row < 7; row++) for (int edge = 0; edge < 64; edge++) {
            cells.add(panel(edge,row,0,1,EquipmentSlot.CHEST,0x556674));
        }
        for (int row = 7; row < 9; row++) for (int split = 0; split < 4; split++) for (int edge = 0; edge < 64; edge++) {
            cells.add(panel(edge,row,split,4,EquipmentSlot.HEAD,0xcdac59));
        }
        for (int i = 0; i < 384; i++) {
            Vec3[] corners = new Vec3[8];
            int x = i % 16, z = i / 16;
            for (int mask = 0; mask < 8; mask++) {
                double u = (x + .5 + sign(mask,0) * .5) / 8 - 1;
                double v = (z + .5 + sign(mask,2) * .5) / 12 - 1;
                corners[mask] = hull(u,v,4.8 + .7 * sign(mask,1), .35);
            }
            cells.add(new Cell(corners, EquipmentSlot.LEGS, 0x71989b));
        }
        if (cells.size() + 384 != 1728) throw new IllegalStateException("Invalid hull lattice");
        return List.copyOf(cells);
    }

    private static Cell panel(int segment, int row, int strip, int count, EquipmentSlot slot, int color) {
        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double[] edge = edge(i % 2 == 0 ? segment : segment + 1);
            double depth = (strip + .5 - .5 * sign(i,2)) / count;
            corners[i] = hull(edge[0], edge[1], row + .5 + .5 * sign(i,1), depth);
        }
        return new Cell(corners,slot,color);
    }

    private static int sign(int mask, int bit) { return (mask & 1 << bit) == 0 ? -1 : 1; }

    private static double[] edge(int index) {
        int i = index % 64;
        if (i < 24) return new double[] {1,i / 12. - 1};
        if (i < 32) return new double[] {1 - (i - 24) * .25,1};
        if (i < 56) return new double[] {-1,(44 - i) / 12.};
        return new double[] {(i - 56) * .25 - 1,-1};
    }

    private static Vec3 hull(double u, double v, double tier, double depth) {
        double flare = Math.min(tier/7.,1), bow = Math.max(-v,0), end = Math.pow(v,4);
        double width = 8.70 + .86*flare + 1.90*depth - (.58+.72*bow)*end;
        double length = 14.65 + .65*flare + 1.90*depth;
        double y = .20 + .91*tier + (.50+.86*bow)*end;
        return new Vec3(u*width,y,v*length).scale(1/16.);
    }

    private static int shade(Player owner, EquipmentSlot slot, int fallback, int index) {
        int packed = owner == null ? -1 : MorphRenderer.armorColor(owner,slot);
        int base = packed < 0 ? fallback : packed;
        double contrast = .88 + ((index * 317) % 97) / 560.;
        return (Math.min(255,(int)((base >> 16 & 255)*contrast)) << 16)
                | (Math.min(255,(int)((base >> 8 & 255)*contrast)) << 8)
                | Math.min(255,(int)((base & 255)*contrast));
    }

    private static void emit(VertexConsumer out, PoseStack.Pose pose, Vec3[] points, int color,
                             int light, float assembly, int index) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        double lerp = Math.min(1, Math.max(0, assembly * 1.6 - ((index * 37) % 251) / 418.));
        Vec3 start = new Vec3(((index%13)-6)*.016,.48+((index%31)-15)*.018,
                ((index%7)-3)*.021);
        for (int f = 0; f < 6; f++) {
            var face = FACES[f];
            Vec3 n = points[face[1]].subtract(points[face[0]])
                    .cross(points[face[2]].subtract(points[face[0]])).normalize();
            if (n.lengthSqr() < .1) n = NORMALS[f];
            for (int vertex : face) {
                Vec3 p = start.lerp(points[vertex],lerp);
                out.addVertex(pose.pose(),(float)p.x,(float)p.y,(float)p.z).setColor(r,g,b,255)
                        .setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                        .setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
            }
        }
    }

    @Override public ResourceLocation getTextureLocation(ParticleBoat boat) { return WHITE; }
}
