package com.whitecloud233.modid.omniparticles.client.ui;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.TransferPresentation;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Bedrock separates touch B (cancel) from the keyboard J preview shortcut (confirm).
 * Keep this adapter local to the real owner preview; neither the mouse nor a HUD key
 * sends a landing coordinate. Controls captured by one session cannot confirm the next. */
@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class TransferControls {
    public static boolean aiming(){return TransferPresentation.aiming();}
    public static boolean travelling(){return TransferPresentation.travelling();}
    public static double distance(){return TransferPresentation.distance();}
    public static long session(){return TransferPresentation.session();}
    public static void finish(boolean accept,long session){
        if(session<=0||!aiming()||TransferPresentation.session()!=session)return;
        if(accept)TransferPresentation.confirm();else TransferPresentation.cancel(); // server rechecks even a missing/changed target
    }
    /** Keyboard J enters aiming only on unoccupied human (never tramples base, mimic or active combat actions). */
    public static boolean keyboardOpen(String input){
        var p=Minecraft.getInstance().player;
        if(com.whitecloud233.modid.omniparticles.study.client.StudyView.controls())return false;
        if (p==null || !"secondary".equals(input) || !HudStatus.client().focus().isEmpty() || travelling()) return false;
        String form = ClientMorphs.current(p).form();
        return "human".equals(form) || "swarm".equals(form);
    }
    public static boolean start(){return OmniInput.send("transfer_aim","",Phase.TAP);}
    @SubscribeEvent public static void worldMouse(InputEvent.InteractionKeyMappingTriggered e){
        var mc=Minecraft.getInstance();
        if(!aiming()||mc.screen!=null||!mc.isWindowActive()||!(e.isAttack()||e.isUseItem()))return;
        e.setCanceled(true);e.setSwingHand(false);
        if(e.isAttack()||e.getHand()==InteractionHand.MAIN_HAND)finish(!e.isAttack(),session());
    }
    private TransferControls(){}
}
