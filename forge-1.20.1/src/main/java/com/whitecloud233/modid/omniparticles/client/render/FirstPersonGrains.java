package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.form.GrainBodyLayout.Part;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.WeakHashMap;

/** Replaces only the arm callback. Held item/map passes remain vanilla. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT)
public final class FirstPersonGrains {
    private static final WeakHashMap<Player, Integer> DRAWN = new WeakHashMap<>();

    private FirstPersonGrains() {}

    public static boolean drewRecently(Player player) {
        return player.tickCount-DRAWN.getOrDefault(player,-1000) < 8;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void arm(RenderArmEvent event) {
        var player = event.getPlayer();
        var mc = Minecraft.getInstance();
        if (mc.level == null || player != mc.player || player.isInvisible() || player.isSpectator() ||
                !mc.options.getCameraType().isFirstPerson() ||
                !"human".equals(ClientMorphs.current(player).form())) return;
        if(DisguiseRenderer.active(player)){event.setCanceled(true);return;}
        boolean left=event.getArm() == HumanoidArm.LEFT;
        boolean slim=player.getModelName().equals("slim");
        Part part=left ? Part.LEFT_ARM : Part.RIGHT_ARM;
        var skin=BodyMaterial.skin(player);
        var stack=event.getPoseStack();
        int tint=MorphRenderer.tint(player);
        stack.pushPose();
        stack.translate((left?5f:-5f)/16f,(slim?2.5f:2f)/16f,0);
        for (boolean armorPass : new boolean[] {false, true}) {
            var consumer=event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(
                    armorPass ? GrainMesh.WHITE : skin));
            HumanGrains.drawPart(stack.last(),consumer,armorPass,part,player,tint,slim,
                    event.getPackedLight(),0f,null,0f);
        }
        stack.popPose();
        event.setCanceled(true);
        if (Boolean.getBoolean("omniparticles.qa")) {
            if (!drewRecently(player)) LogUtils.getLogger().info("OMNI_P1_ARM rendered arm={} grains=192",event.getArm());
            DRAWN.put(player,player.tickCount);
        }
    }
}
