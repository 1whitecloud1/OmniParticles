package com.whitecloud233.modid.omniparticles.qa;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import com.whitecloud233.modid.omniparticles.mimic.MimicAppearance;
import com.whitecloud233.modid.omniparticles.mimic.client.MimicView;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Optional interaction fixture, running only after the connected observer's base test. */
final class ObserverSheepQa {
    private static volatile boolean ready;
    private static boolean attempted;
    private static int originalWool;
    private static int shearedFrames;
    private static UUID sheepId;
    private static int sheepStart=-1;

    private ObserverSheepQa() {}

    static void host(Minecraft mc, UUID witness, int elapsed) {
        var server=mc.getSingleplayerServer();
        if(server==null)return;
        UUID own=mc.player.getUUID();
        if(sheepStart<0) sheepStart=elapsed;
        int step=elapsed-sheepStart;
        switch(step){
            case 70 -> {
                OmniInput.send("restore","",Phase.TAP);
                server.execute(()->{
                    ServerPlayer actor=server.getPlayerList().getPlayer(own);
                    ServerPlayer guest=server.getPlayerList().getPlayer(witness);
                    if(actor==null||guest==null)return;
                    var sample=EntityType.SHEEP.create(actor.serverLevel());
                    if(sample==null)return;
                    sample.setColor(DyeColor.RED);sample.setNoAi(true);sample.setSilent(true);
                    sample.moveTo(actor.getX(),actor.getY(),actor.getZ()+2.5,180,0);
                    if(!actor.serverLevel().addFreshEntity(sample))return;
                    sheepId=sample.getUUID();
                    guest.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.SHEARS));
                    guest.connection.teleport(actor.getX(),actor.getY(),actor.getZ()-2.75,0,19f);
                    actor.connection.teleport(actor.getX(),actor.getY(),actor.getZ(),0,22f);
                    ready=true;
                });
            }
            case 90 -> {if(ready)OmniInput.send("mimic_scan","",Phase.PRESS);}
            case 113 -> {if(ready)OmniInput.send("mimic_scan","",Phase.RELEASE);}
            case 132 -> server.execute(()->{
                var actor=server.getPlayerList().getPlayer(own);
                if(actor==null||sheepId==null)return;
                var sample=actor.serverLevel().getEntity(sheepId);
                if(sample!=null)sample.discard();
            });
            default -> { }
        }
    }

    static boolean guest(Minecraft mc, Player owner) {
        var tag=MimicView.sample(owner);
        if(tag==null||MimicAppearance.type(tag)!=EntityType.SHEEP||
                tag.getInt("Wool")!=DyeColor.RED.getId()||!"entity".equals(MorphRenderer.lastDrawn(owner))){
            shearedFrames=0;
            return false;
        }
        int wool=mc.player.getInventory().countItem(Items.RED_WOOL);
        if(!attempted&&!tag.getBoolean("Sheared")&&mc.player.getMainHandItem().is(Items.SHEARS)) {
            shot(mc,"red-sheep-remote-before");
            originalWool=wool;
            attempted=true;
            mc.gameMode.interact(mc.player,owner,InteractionHand.MAIN_HAND);
        } else if(attempted&&tag.getBoolean("Sheared")&&wool==originalWool+1) {
            if(++shearedFrames<5)return false;
            shot(mc,"red-sheep-remote-after");
            LogUtils.getLogger().info("OMNI_OBSERVE_RED_SHEEP pass=true remoteProxySheared=true receivedRedWool={}",wool-originalWool);
            return true;
        } else shearedFrames=0;
        return false;
    }

    private static void shot(Minecraft mc,String name) {
        Screenshot.grab(mc.gameDirectory,"omni-loopback-"+name+".png",mc.getMainRenderTarget(),
                msg->LogUtils.getLogger().info("OMNI_OBSERVE_CAPTURE {}",msg.getString()));
    }
}
