package com.whitecloud233.modid.omniparticles.settings.client;

import com.mojang.math.Axis;
import com.whitecloud233.modid.omniparticles.mimic.MimicAppearance;
import com.whitecloud233.modid.omniparticles.mimic.client.MimicView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import java.util.Optional;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** Forge counterpart of the external NetEase mini_map_wrapper. Only local cartography-table
 * mimics display it, independent of their portable crafting screen. No map item, extra chunk
 * load, saved map data, or access to undiscovered server terrain is needed. */
@net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class CartographyOverlay {
    private static final int SIZE=92,INSET=8,INTERVAL=5;
    private static final double ZOOM=.2;
    private static final MapDecoration POINTER=new MapDecoration(MapDecorationTypes.PLAYER,(byte)0,(byte)0,(byte)0,Optional.empty());
    private static DynamicTexture tile;private static ResourceLocation id;private static ClientLevel world;
    private static int cx,cz,scanX,scanZ,scanRow;
    private static final int[] frame=new int[SIZE*SIZE],heightRow=new int[SIZE];
    private CartographyOverlay(){}
    public static boolean active(){
        var p=Minecraft.getInstance().player;if(p==null)return false;
        var sample=MimicView.sample(p);return sample!=null&&MimicAppearance.form(sample).equals("block")
                &&!sample.getBoolean("AppearanceOnly")&&MimicAppearance.block(sample,false).is(Blocks.CARTOGRAPHY_TABLE);
    }
    private static void close(){
        if(id!=null)Minecraft.getInstance().getTextureManager().release(id);
        tile=null;id=null;world=null;scanRow=0;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){close();}
    private static void start(int x,int z){scanX=x;scanZ=z;scanRow=0;java.util.Arrays.fill(heightRow,Integer.MIN_VALUE);}
    private static void scan(int count){
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        for(int n=0;n<count&&scanRow<SIZE;n++,scanRow++){
            int z=scanZ+(int)Math.floor((scanRow-SIZE/2.)/ZOOM);
            for(int i=0;i<SIZE;i++){
                int x=scanX+(int)Math.floor((i-SIZE/2.)/ZOOM);
                int col=0x990f1113;int h=Integer.MIN_VALUE;
                if(world.hasChunk(x>>4,z>>4)){
                    int surface=world.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)-1;
                    if(surface>=world.getMinBuildHeight()){
                        pos.set(x,surface,z);var state=world.getBlockState(pos);MapColor map=state.getMapColor(world,pos);
                        h=surface;
                        int slope=heightRow[i]==Integer.MIN_VALUE?0:surface-heightRow[i];
                        var bright=slope>0?MapColor.Brightness.HIGH:slope<0?MapColor.Brightness.LOW:MapColor.Brightness.NORMAL;
                        if(map!=MapColor.NONE)col=map.calculateRGBColor(bright);
                    }
                }
                frame[scanRow*SIZE+i]=col;heightRow[i]=h;
            }
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.level==null||!active()){if(tile!=null)close();return;}
        if(world!=mc.level||tile==null){
            close();world=mc.level;tile=new DynamicTexture(SIZE,SIZE,true);id=mc.getTextureManager().register("omniparticles_cartography",tile);
            start(mc.player.getBlockX(),mc.player.getBlockZ());scan(SIZE);
        }else {
            if(scanRow>=SIZE)start(mc.player.getBlockX(),mc.player.getBlockZ());
            scan((SIZE+INTERVAL-1)/INTERVAL);
        }
        if(scanRow==SIZE){
            var image=tile.getPixels();if(image!=null){for(int z=0;z<SIZE;z++)for(int x=0;x<SIZE;x++)image.setPixelRGBA(x,z,frame[z*SIZE+x]);tile.upload();}
            cx=scanX;cz=scanZ;
        }
    }
    @SubscribeEvent public static void draw(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.options.hideGui||id==null||world!=mc.level||!active())return;
        var gui=event.getGuiGraphics();int x=gui.guiWidth()-INSET-SIZE,y=INSET;
        gui.blit(id,x,y,SIZE,SIZE,0,0,SIZE,SIZE,SIZE,SIZE);
        var pose=gui.pose();pose.pushPose();
        pose.translate(x+SIZE*.5+(mc.player.getX()-cx)*ZOOM,y+SIZE*.5+(mc.player.getZ()-cz)*ZOOM,1);
        pose.mulPose(Axis.ZP.rotationDegrees(mc.player.getYRot()+180f));
        gui.blit(-4,-4,0,8,8,mc.getMapDecorationTextures().get(POINTER));pose.popPose();
    }
}
