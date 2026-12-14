package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import com.whitecloud233.modid.omniparticles.elements.client.ElementPalette;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;

/** Body appearance, not on-cast FX. Actual wheel-equivalent input; stable same-view shots. */
public final class BodyCoatSteps {
    static final int WINDOW=19;
    static final String[] FORMS={"human","cube","ball","swarm","puddle","ribbon","paper","sand","shell"};
    static final String[] ELEMENTS={"clear","steam","storm","pulse","lantern","water","amber"};
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniBodyCoatQA");
    private static long prior;
    private static int good,preset,neutral;
    private static CameraType camera;
    private BodyCoatSteps(){}
    public static void step(Minecraft mc,int tick) {
        int start=28, end=start+WINDOW*FORMS.length*ELEMENTS.length;
        if(tick==0) {
            camera=mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            good=preset=neutral=0;
            OmniInput.send("restore","",Phase.TAP);
            server(mc,p->{
                p.getInventory().clearContent();
                p.getInventory().selected=8;
                var materials=new net.minecraft.world.item.Item[]{Items.POWDER_SNOW_BUCKET,Items.MAGMA_BLOCK,
                    Items.OBSIDIAN,Items.LIGHTNING_ROD,Items.SLIME_BLOCK,Items.REDSTONE_BLOCK,Items.OAK_LEAVES,
                    Items.GLOWSTONE,Items.SPONGE,Items.SEA_LANTERN,Items.HONEY_BLOCK,Items.AMETHYST_BLOCK};
                for(int i=0;i<materials.length;i++)p.getInventory().setItem(9+i,new ItemStack(materials[i]));
                p.connection.teleport(p.getX(),p.getY(),p.getZ(),-32f,12f);
            });
        } else if(tick==4) {
            net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket select=
                new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(8);
            mc.player.getInventory().selected=8;
            mc.player.connection.send(select);
        }
        if(tick>=start&&tick<end) {
            int slot=(tick-start)/WINDOW, part=(tick-start)%WINDOW;
            int e=slot%ELEMENTS.length;
            String form=FORMS[slot/ELEMENTS.length], element=ELEMENTS[e];
            if(part==0&&e==0)OmniInput.send("select_base_form",form,Phase.TAP);
            if(part==6) {
                prior=MorphRenderer.bodyShaderDraws(mc.player);
                OmniInput.send("equip_element",element,Phase.TAP);
            }
            if(part==17) {
                String got=ClientMorphs.current(mc.player).form();
                int coat=ElementPalette.coatCode(mc.player);
                long draws=MorphRenderer.bodyShaderDraws(mc.player)-prior;
                boolean input=form.equals(got)&&coat==e;
                boolean result=input&&draws>0;
                if(result) {good++;if(e>0)preset++;else neutral++;}
                LOG.info("OMNI_BODY_COAT form={} coat={} selected={} originalBodyDraws={} pass={}",form,element,input,draws,result);
                String world=mc.getSingleplayerServer().getWorldData().getLevelName();
                Screenshot.grab(mc.gameDirectory,String.format(Locale.ROOT,"%s-body-coat-%s-%s.png",world,form,element),
                    mc.getMainRenderTarget(),msg->LOG.info("OMNI_BODY_COAT_FRAME {} {} {}",form,element,msg.getString()));
            }
        }
        if(tick==end+7) {
            LOG.info("OMNI_BODY_COAT_RESULT routes={}/63 presets={}/54 neutral={}/9 physics=false realInput=true",good,preset,neutral);
            OmniInput.send("restore","",Phase.TAP);
            if(camera!=null)mc.options.setCameraType(camera);
        }
    }
    private static void server(Minecraft mc,java.util.function.Consumer<ServerPlayer> fn) {
        if(mc.player==null||mc.getSingleplayerServer()==null)return;
        UUID id=mc.player.getUUID();
        var integrated=mc.getSingleplayerServer();
        integrated.execute(()->{
            var player=integrated.getPlayerList().getPlayer(id);
            if(player!=null)fn.accept(player);
        });
    }
}
