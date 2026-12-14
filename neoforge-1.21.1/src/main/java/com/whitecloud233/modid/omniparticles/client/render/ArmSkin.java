package com.whitecloud233.modid.omniparticles.client.render;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;

/** Skin fit belongs to the person being drawn, not the camera, item hand or texture filename. */
record ArmSkin(boolean slim, boolean leftSleeve, boolean rightSleeve) {
    static ArmSkin of(AbstractClientPlayer player) {
        return new ArmSkin(player.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM,
                player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE),
                player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
    }

    /** Decoys and remains can outlive the client-side player entity. Match their texture fallback. */
    static ArmSkin owner(UUID id) {
        var mc=Minecraft.getInstance();
        if(id!=null && mc.level!=null && mc.level.getPlayerByUUID(id) instanceof AbstractClientPlayer player)
            return of(player);
        var connection=mc.getConnection();
        var info=connection==null || id==null ? null : connection.getPlayerInfo(id);
        var model=(info!=null ? info.getSkin() : DefaultPlayerSkin.get(id==null ? new UUID(0,0) : id)).model();
        return new ArmSkin(model == net.minecraft.client.resources.PlayerSkin.Model.SLIM, false, false);
    }

    void bind(ShaderInstance shader) {
        shader.safeGetUniform("BodyArms").set(slim?3f:4f, leftSleeve?1f:0f, rightSleeve?1f:0f);
    }
}
