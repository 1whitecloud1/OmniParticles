package com.whitecloud233.modid.omniparticles.forms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.forms.PuddleFlow;
import com.whitecloud233.modid.omniparticles.forms.PuddleMaterial;
import com.whitecloud233.modid.omniparticles.forms.PuddleWire;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** Bedrock water-surface palette on authoritative, temporary Java footprint cells.
 * Uses this client's animated native fluid/glass/ice textures, without putting a block in the world. */
@net.neoforged.fml.common.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT)
public final class PuddleDraw {
    private static final ResourceLocation FLOW=ResourceLocation.fromNamespaceAndPath("minecraft","block/water_flow");
    private static final RenderType SURFACE=RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
    private static final Map<Key,Sheet> SHEETS=new HashMap<>();
    private static final Map<PuddleMaterial,Long> QA_QUADS=new java.util.EnumMap<>(PuddleMaterial.class);
    private static final int ALPHA=191; // source block geometry opacity .75
    private static final int STAGES=6,STEP=2; // 3 NetEase 30-Hz ticks per reveal stage
    private record Key(UUID owner,int slot,net.minecraft.resources.ResourceLocation dimension) {}
    private record Sheet(PuddleWire.Field field,Map<BlockPos,PuddleFlow.Cell> cells,int lastArrival,
                         long retractAt,int retractStart) {
        int stage(long time) {
            return retractAt>=0 ? retractStart-1-(int)((time-retractAt)/STEP) :
                    Math.max(0,Math.min(STAGES-1,(int)((time-field.since())/STEP)));
        }
        int threshold(int stage){return lastArrival*stage/(STAGES-1);}
        PuddleFlow.Cell shown(BlockPos at,int until) {
            var cell=cells.get(at);
            return cell!=null&&cell.arrival()<=until?cell:null;
        }
    }

    private PuddleDraw() {}

    public static boolean liveFootprint(Player p) {
        var sheet=SHEETS.get(new Key(p.getUUID(),0,p.level().dimension().location()));
        long now=p.level().getGameTime();
        return sheet!=null && sheet.field.dimension().equals(p.level().dimension().location()) &&
                now<=sheet.field.expires() && sheet.retractAt<0;
    }

    public static PuddleMaterial activeMaterial(Player p) {
        return liveFootprint(p)?PuddleMaterial.decode(SHEETS.get(new Key(p.getUUID(),0,p.level().dimension().location())).field.tint()):null;
    }

    public static long drawnQuads(PuddleMaterial material) { return QA_QUADS.getOrDefault(material,0L); }

    public static void accept(PuddleWire.Field message) {
        var key=new Key(message.owner(),message.slot(),message.dimension());
        var old=SHEETS.get(key);
        if(old!=null && old.field.dimension().equals(message.dimension()) &&
                Math.max(old.field.stamp(),old.retractAt)>message.stamp())return;
        if(message.cells().isEmpty()) {
            if(old!=null&&old.field.dimension().equals(message.dimension())&&old.retractAt<0)
                SHEETS.put(key,new Sheet(old.field,old.cells,old.lastArrival,message.stamp(),old.stage(message.stamp())));
            return;
        }
        var cells=new HashMap<BlockPos,PuddleFlow.Cell>();
        int max=0;
        for(var row:message.cells()){cells.put(row.pos(),row);max=Math.max(max,row.arrival());}
        SHEETS.put(key,new Sheet(message,Map.copyOf(cells),max,-1,0));
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || SHEETS.isEmpty())return;
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        long time=mc.level.getGameTime();
        var dimension=mc.level.dimension().location();
        SHEETS.values().removeIf(sheet->sheet.retractAt>=0?sheet.stage(time)<0:time>sheet.field.expires());
        if(SHEETS.isEmpty())return;
        var resources=mc.renderBuffers().bufferSource();
        var out=resources.getBuffer(SURFACE);
        var camera=event.getCamera().getPosition();
        var atlas=mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
        var stack=event.getPoseStack();
        if(stack==null)stack=new PoseStack();
        stack.pushPose();
        stack.translate(-camera.x,-camera.y,-camera.z);
        var pose=stack.last();
        int budget=2600;
        for(var sheet:SHEETS.values()) {
            if(!sheet.field.dimension().equals(dimension))continue;
            if(Vec3.atCenterOf(sheet.field.anchor()).distanceToSqr(camera)>90*90)continue;
            int threshold=sheet.threshold(sheet.stage(time));
            var material=PuddleMaterial.decode(sheet.field.tint());
            var still=atlas.apply(material.sprite());
            var flow=material.fluid()?atlas.apply(FLOW):still;
            int quads=0;
            for(var row:sheet.field.cells()) {
                if(budget<=0)break;
                var at=row.pos();
                if(row.arrival()>threshold || Vec3.atCenterOf(at).distanceToSqr(camera)>72*72 ||
                        !mc.level.hasChunkAt(at))continue;
                if(!mc.level.getBlockState(at).getCollisionShape(mc.level,at).isEmpty()
                        && mc.level.getFluidState(at).isEmpty())continue;
                budget--;
                int ink=material.fluid()?BiomeColors.getAverageWaterColor(mc.level,at):0xffffff;
                int light=LevelRenderer.getLightColor(mc.level,at);
                boolean top=sheet.shown(at.above(),threshold)==null;
                double nw=1,ne=1,sw=1,se=1;
                if(material.fluid()&&top) {
                    nw=corner(sheet,at,threshold,-1,-1);
                    ne=corner(sheet,at,threshold,1,-1);
                    sw=corner(sheet,at,threshold,-1,1);
                    se=corner(sheet,at,threshold,1,1);
                }
                double x=at.getX(),y=at.getY(),z=at.getZ();
                if(top) {
                    var tex=material.fluid() && (row.depth()>0 || se!=nw || ne!=sw)?flow:still;
                    quad(out,pose,tex,new double[]{x,y+nw,z,x,y+sw,z+1,x+1,y+se,z+1,x+1,y+ne,z},
                            ink,light,0,1,0,false);
                    quads++;
                }
                for(var dir:Direction.Plane.HORIZONTAL) if(sheet.shown(at.relative(dir),threshold)==null){
                    double[] side=switch(dir) {
                        case NORTH -> new double[]{x+1,y,z,x,y,z,x,y+nw,z,x+1,y+ne,z};
                        case SOUTH -> new double[]{x,y,z+1,x+1,y,z+1,x+1,y+se,z+1,x,y+sw,z+1};
                        case WEST -> new double[]{x,y,z,x,y,z+1,x,y+sw,z+1,x,y+nw,z};
                        case EAST -> new double[]{x+1,y,z+1,x+1,y,z,x+1,y+ne,z,x+1,y+se,z+1};
                        default -> throw new IllegalArgumentException("horizontal face");
                    };
                    quad(out,pose,flow,side,ink,light,dir.getStepX(),0,dir.getStepZ(),true);
                    quads++;
                }
                if(sheet.shown(at.below(),threshold)==null &&
                        mc.level.getBlockState(at.below()).getCollisionShape(mc.level,at.below()).isEmpty()) {
                    quad(out,pose,still,new double[]{x,y,z,x+1,y,z,x+1,y,z+1,x,y,z+1},ink,light,0,-1,0,false);
                    quads++;
                }
            }
            if(quads>0 && Boolean.getBoolean("omniparticles.nativeQa")) QA_QUADS.merge(material,(long)quads,Long::sum);
        }
        stack.popPose();
        resources.endBatch(SURFACE);
    }

    private static double corner(Sheet sheet,BlockPos at,int threshold,int dx,int dz) {
        double sum=0,weight=0;
        for(var p:new BlockPos[]{at,at.offset(dx,0,0),at.offset(0,0,dz),at.offset(dx,0,dz)}) {
            var cell=sheet.shown(p,threshold);
            if(cell==null)continue;
            if(sheet.shown(p.above(),threshold)!=null)return 1.;
            double h=cell.depth()==8?1.:(8-cell.depth())/9.;
            double w=h>=.8?10:1;
            sum+=w*h;
            weight+=w;
        }
        return weight>0 ? sum/weight : 8./9.;
    }

    private static void quad(VertexConsumer out,PoseStack.Pose pose,TextureAtlasSprite sprite,
                             double[] q,int rgb,int light,float nx,float ny,float nz,boolean side) {
        for(int i=0;i<4;i++) {
            int pos=i*3;
            float u=(side?(i==1||i==2):(i>=2))?1:0;
            float v=(side?(i<2):(i==1||i==2))?1:0;
            out.addVertex(pose.pose(),(float)q[pos],(float)q[pos+1],(float)q[pos+2])
                    .setColor(rgb>>16&255,rgb>>8&255,rgb&255,ALPHA).setUv(sprite.getU(u),sprite.getV(v))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,nx,ny,nz);
        }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){SHEETS.clear();}
}
