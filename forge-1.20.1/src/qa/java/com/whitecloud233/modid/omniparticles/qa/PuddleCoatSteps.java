package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.client.ElementPalette;
import com.whitecloud233.modid.omniparticles.forms.PuddleMaterial;
import com.whitecloud233.modid.omniparticles.forms.client.PuddleDraw;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Six Survival coat selections plus expand/collapse through the actual J-key packet.
 * No shader packet is sent by this fixture. */
public final class PuddleCoatSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private static final int START=12,LENGTH=68;
    private static final PuddleMaterial[] MATERIALS={PuddleMaterial.WATER,PuddleMaterial.STORM,PuddleMaterial.PULSE,
            PuddleMaterial.WATER,PuddleMaterial.WATER,PuddleMaterial.AMBER};
    private static int passes,closed,materialSeen;
    private static long before, beforeFx;
    private static CameraType priorCamera;
    private PuddleCoatSteps(){}

    public static boolean captureAt(int tick){return tick>=48 && tick<=48+5*LENGTH && (tick-48)%LENGTH==0;}

    public static void step(Minecraft mc,int tick) {
        if(mc.player==null || mc.getSingleplayerServer()==null)return;
        if(tick==0) {
            priorCamera=mc.options.getCameraType(); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            passes=closed=materialSeen=0;
            var server=mc.getSingleplayerServer();var id=mc.player.getUUID();
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);
                if(p==null)return;
                for(var item:new net.minecraft.world.item.Item[]{Items.POWDER_SNOW_BUCKET,Items.MAGMA_BLOCK,
                        Items.OBSIDIAN,Items.LIGHTNING_ROD,Items.SLIME_BLOCK,Items.REDSTONE_BLOCK,Items.OAK_LEAVES,
                        Items.GLOWSTONE,Items.SPONGE,Items.SEA_LANTERN,Items.HONEY_BLOCK,Items.AMETHYST_BLOCK})
                    p.getInventory().add(new ItemStack(item));
                BlockPos origin=p.blockPosition().below();
                for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++){
                    var here=origin.offset(x,0,z);
                    if(p.serverLevel().hasChunkAt(here))p.serverLevel().setBlock(here,Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
                }
                p.connection.teleport(p.getX(),p.getY(),p.getZ(),-30,33);
            });
        }
        if(tick==5) send("select_base_form","puddle");
        if(tick==424) {
            LOG.info("OMNI_QA_BODY_PUDDLE_RESULT materials={}/6 verified={}/6 collapsed={}/6 pass={}",
                    materialSeen,passes,closed,passes==6&&closed==6);
            if(priorCamera!=null)mc.options.setCameraType(priorCamera);
            send("equip_element","clear");
            send("restore","");
        }
        int slot=(tick-START)/LENGTH;
        if(tick<START || slot<0 || slot>=MATERIALS.length)return;
        var material=MATERIALS[slot];
        var element=Element.values()[slot];
        int coat=slot+1;
        switch((tick-START)%LENGTH) {
            case 0 -> {
                before=PuddleDraw.drawnQuads(material);
                beforeFx=BedrockFxRenderer.drawnCount(16);
                send("equip_element",element.id());
            }
            case 7 -> send("secondary","");
            case 35 -> {
                boolean form="puddle".equals(ClientMorphs.current(mc.player).form()) &&
                        "spread".equals(ClientMorphs.current(mc.player).style()) && PuddleDraw.liveFootprint(mc.player);
                boolean equipped=ElementPalette.coatCode(mc.player)==coat;
                boolean palette=PuddleDraw.activeMaterial(mc.player)==material;
                if(palette)materialSeen++;
                long quads=PuddleDraw.drawnQuads(material)-before;
                boolean authored=false;
                for(int radius=0;radius<=4;radius++){
                    var active=BedrockFxRenderer.activeCues(16,coat+radius*8);
                    authored|=active.stream().anyMatch(c->mc.player.getUUID().equals(c.owner()));
                }
                boolean shader=authored && BedrockFxRenderer.drawnCount(16)>beforeFx;
                boolean ok=form&&equipped&&palette&&quads>0&&shader;
                if(ok)passes++;
                LOG.info("OMNI_QA_BODY_PUDDLE coat={} palette={} form={} equipped={} resolved={} quads={} mode16={} pass={}",
                        element,material,form,equipped,palette,quads,shader,ok);
            }
            case 41 -> send("secondary","");
            case 54 -> {
                if(ClientMorphs.current(mc.player).form().equals("puddle") &&
                        !ClientMorphs.current(mc.player).style().equals("spread") && !PuddleDraw.liveFootprint(mc.player))closed++;
            }
            default -> {}
        }
    }

    private static void send(String action,String arg){OmniInput.send(action,arg,Phase.TAP);}
}
