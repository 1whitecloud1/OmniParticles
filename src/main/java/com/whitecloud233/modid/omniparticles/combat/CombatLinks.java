package com.whitecloud233.modid.omniparticles.combat;

import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Cross-equipment handoffs only. Each provider remains the sole owner of its marks, rounds and leases. */
final class CombatLinks {
    private CombatLinks() {}
    static boolean beamBonus(ServerPlayer p, LivingEntity actor) {
        var halo = SpecialSkills.activeHalo(p);
        return halo != null && halo.consumeMark(p,actor);
    }
    static void spread(ServerPlayer p, List<LivingEntity> paid, CombatTuning coat, long now) {
        var loadout = CombatHooks.equipped(p,"deconstruct");
        if (loadout == null || paid.size()<2) return;
        var beam=loadout.beam();
        if (paid.stream().noneMatch(a -> beam.marked(a.getUUID(),now))) return;
        paid.stream().filter(a -> !beam.marked(a.getUUID(),now) && CombatWorld.canHit(p,a,false))
                .min(Comparator.comparingDouble(p::distanceToSqr)).ifPresent(a -> beam.mark(p,a,coat,now,true));
    }
    static Vec3 steer(ServerPlayer p, Vec3 origin, Vec3 aim, double reach) {
        var halo = SpecialSkills.activeHalo(p);
        return halo == null ? aim : halo.steer(p,origin,aim,reach);
    }
    static void pulled(ServerPlayer p, LivingEntity target) {
        var loadout = CombatHooks.equipped(p,"cannon");
        if (loadout != null && CombatWorld.canHit(p,target,false)) loadout.cannon().hook(target,p.level().getGameTime());
    }
    static boolean steady(ServerPlayer p) {
        var loadout = CombatHooks.equipped(p,"cannon");
        return loadout != null && loadout.steady();
    }
    static Vec3 core(ServerPlayer p) {
        var loadout=CombatHooks.equipped(p,"singularity");
        return loadout == null ? null : loadout.gravity().openCenter();
    }
    static boolean crosses(Vec3 core, Vec3 start, Vec3 end) {
        return nearSegment(core,start,end,1.25);
    }
    static boolean nearSegment(Vec3 core, Vec3 start, Vec3 end, double radius) {
        if (core==null) return false;
        Vec3 leg=end.subtract(start);
        double t=core.subtract(start).dot(leg)/Math.max(1e-8,leg.lengthSqr());
        return t>=0 && t<=1 && start.lerp(end,t).distanceToSqr(core)<=radius*radius;
    }
    static boolean gather(ServerPlayer p, LivingEntity actor, Vec3 center, double strength, boolean slam) {
        if (center==null || actor instanceof Player || actor.getMaxHealth()>=50 || !CombatWorld.canHit(p,actor,false)
                || !CombatWorld.clear(p,center,CombatWorld.center(actor))) return false;
        if (slam) {
            var loadout=CombatHooks.equipped(p,"singularity");
            if (loadout==null) return false;
            double radius=loadout.gravity().radius(p);
            if (p.distanceToSqr(center)>radius*radius || actor.distanceToSqr(center)>radius*radius) return false;
        }
        Vec3 delta=center.subtract(actor.position());
        Vec3 velocity=delta.normalize().scale(Math.min(strength,delta.length()));
        if (slam && velocity.y<.12) velocity=new Vec3(velocity.x,.12,velocity.z);
        SpecialMotion.velocity(actor,velocity);
        return true;
    }
}
