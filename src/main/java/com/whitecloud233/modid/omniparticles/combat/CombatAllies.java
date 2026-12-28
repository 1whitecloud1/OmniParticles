package com.whitecloud233.modid.omniparticles.combat;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class CombatAllies {
    private CombatAllies() {}
    static List<LivingEntity> near(ServerPlayer p, Vec3 point, double radius) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(point,point).inflate(radius),
                a -> a.isAlive() && !a.isSpectator() && OrganArsenal.friendly(p,a) && a.distanceToSqr(point)<=radius*radius
                        && CombatWorld.clear(p,point,CombatWorld.center(a))).stream().limit(24).toList();
    }
}
