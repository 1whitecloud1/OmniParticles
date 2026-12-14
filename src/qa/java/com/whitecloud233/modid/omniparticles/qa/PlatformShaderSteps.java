package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.FirstPersonGrains;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Independent renderer evidence for the existing real-game form route. Not a source parity driver. */
public final class PlatformShaderSteps {
    private static final Logger LOG=LoggerFactory.getLogger("OmniNativeQA");
    private record Sample(String id,String form,String style) {}
    private static final Map<Integer,Sample> SAMPLES=Map.ofEntries(
            row(9,"human","human",null),
            row(17,"cube","cube",null),
            row(42,"charged_ball","ball",null),
            row(51,"swarm","swarm",null),
            row(72,"puddle","puddle",null),
            row(83,"ribbon","ribbon",null),
            row(93,"paper","paper",null),
            row(101,"paper_edge","paper","edge"),
            row(111,"sand","sand",null),
            row(119,"shell","shell","core"),
            row(128,"shell_small","shell","core"),
            row(137,"shell_large","shell","core"),
            row(146,"vanilla_restore","native",null),
            row(165,"boat","boat",null),
            row(207,"squeeze","human","squeeze"),
            row(366,"spread","puddle","spread"),
            row(412,"grow","human",null));
    private static int checks,passed;
    private static CameraType original;
    private PlatformShaderSteps() {}

    private static Map.Entry<Integer,Sample> row(int tick,String id,String form,String style) {
        return Map.entry(tick,new Sample(id,form,style));
    }

    public static boolean captureAt(int tick) {
        return SAMPLES.containsKey(tick) || tick==13 || tick==76 || tick==611
                || tick==625 || tick==641;
    }

    public static void step(Minecraft mc,int tick) {
        if(tick==0){checks=passed=0;original=mc.options.getCameraType();}
        if(tick<=580)FormSteps.step(mc,tick);
        if(SAMPLES.containsKey(tick))checkDraw(mc,SAMPLES.get(tick));
        if(tick==13||tick==76){
            var state=ClientMorphs.current(mc.player);
            LOG.info("OMNI_PLATFORM_TRANSITION age={}/tick={} actual={} drawn={}",
                    mc.level.getGameTime()-state.since(),tick,state.form(),MorphRenderer.lastDrawn(mc.player));
        }
        switch(tick){
            case 582 -> tap("restore");
            case 589 -> server(mc,p-> {
                p.getInventory().selected=0;
                p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            });
            case 592 -> {
                mc.player.getInventory().selected=0;
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                tap("become_human");
            }
            case 611 -> verify("empty_first_person_grains",ClientMorphs.current(mc.player).form().equals("human")
                    && mc.player.getMainHandItem().isEmpty() && FirstPersonGrains.drewRecently(mc.player));
            case 613 -> server(mc,p->p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD)));
            case 625 -> verify("held_item_requested_with_morph",ClientMorphs.current(mc.player).form().equals("human")
                    && mc.player.getMainHandItem().is(Items.IRON_SWORD));
            case 629 -> tap("restore");
            case 635 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 641 -> verify("normal_view_after_first_person",ClientMorphs.current(mc.player).nativeBody());
            case 650 -> {
                mc.options.setCameraType(original);
                LOG.info("OMNI_PLATFORM_SHADER_RESULT renderChecks={}/{} scope=Forge-native-equivalent-not-Bedrock-shader",
                        passed,checks);
            }
            default -> {}
        }
    }

    private static void checkDraw(Minecraft mc,Sample sample) {
        var state=ClientMorphs.current(mc.player);
        var drawn=MorphRenderer.lastDrawn(mc.player);
        boolean match=state.form().equals(sample.form())
                && (sample.style()==null||sample.style().equals(state.style()));
        // The ordinary vanilla body deliberately bypasses the custom render listener.
        boolean ok=match && (state.nativeBody() || state.form().equals(drawn));
        LOG.info("OMNI_PLATFORM_FRAME id={} desired={} active={} style={} scale={} age={} customDraw={}",
                sample.id(),sample.form(),state.form(),state.style(),state.scale(),
                mc.level.getGameTime()-state.since(),drawn);
        verify(sample.id(),ok);
    }

    private static void verify(String test,boolean result) {
        checks++;
        if(result)passed++;
        LOG.info("OMNI_PLATFORM_SHADER_CASE id={} pass={}",test,result);
    }

    private static void tap(String name){OmniInput.send(name,"",Phase.TAP);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> action) {
        var server=mc.getSingleplayerServer();var id=mc.player.getUUID();
        server.execute(()->{
            var player=server.getPlayerList().getPlayer(id);
            if(player!=null)action.accept(player);
        });
    }
}
