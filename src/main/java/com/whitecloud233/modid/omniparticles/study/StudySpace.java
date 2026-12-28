package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.combat.ScoutTravel;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.combat.Mobility;
import com.whitecloud233.modid.omniparticles.combat.PointTransfer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class StudySpace {
    private StudySpace() {}

    static boolean clear(ServerPlayer p, AABB box) {
        var level = p.serverLevel();
        return box.minY >= level.getMinBuildHeight() && box.maxY <= level.getMaxBuildHeight()
                && level.getWorldBorder().isWithinBounds(box)
                && CombatWorld.loaded(p,new Vec3(box.minX,box.minY,box.minZ),new Vec3(box.maxX,box.maxY,box.maxZ))
                && level.noCollision(p,box.deflate(.0001));
    }
    static boolean busy(ServerPlayer p) {
        return p.isPassenger() || p.isVehicle() || p.isSleeping() || p.isChangingDimension() || p.containerMenu != p.inventoryMenu
                || Forms.transiting(p) || PointTransfer.aiming(p) || PointTransfer.flying(p) || Mobility.scouting(p);
    }
    static boolean micro(ServerPlayer p) {
        var pose = MorphSessions.current(p);
        return BaseForm.byId(pose.form()) != null && !pose.style().equals("braced") && !busy(p);
    }
    static boolean stable(ServerPlayer p) {
        var pose = MorphSessions.current(p);
        return (pose.nativeBody() || pose.form().equals("human") && pose.scale() == 1f) && !busy(p)
                && p.onGround() && !p.isInWaterOrBubble() && !p.isInLava() && !p.isFallFlying()
                && ScoutTravel.ground(p,p.position(),.25) != null;
    }
}
