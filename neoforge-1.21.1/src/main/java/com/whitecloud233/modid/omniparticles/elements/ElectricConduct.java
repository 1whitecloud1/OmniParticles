package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.forms.Forms;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Snapshot the authored first strike once: the fourth pulse and visible tail
 * come from the same server contact facts as the damage. Later pulses resample. */
final class ElectricConduct {
    private ElectricConduct() {}

    record Plan(int rounds, List<LivingEntity> first, Vec3 tail) {}

    static Plan plan(ReactionEffect cast, ElementCombat.World world) {
        var targets=targets(cast,world);
        return new Plan(wet(cast,cast.at()) ? 4 : 3,targets,
                targets.isEmpty()?null:targets.get(targets.size()-1).position());
    }

    static void perform(ReactionEffect cast, ElementCombat.World world, Plan plan) {
        strike(cast,plan.first());
        for(int i=1;i<plan.rounds();i++)
            world.timeline.after(cast,i*4,next->strike(next,targets(next,world)));
    }

    static boolean wet(ReactionEffect cast,Vec3 point) {
        var level=cast.level();
        var cell=BlockPos.containing(point);
        return level.hasChunkAt(cell) &&
                (level.isRainingAt(cell) || level.getFluidState(cell).is(FluidTags.WATER) || Forms.virtualPuddleAt(level,point));
    }

    private static List<LivingEntity> targets(ReactionEffect cast,ElementCombat.World world) {
        Vec3 center=cast.target().position();
        double radius=cast.radius(),radius2=radius*radius;
        return cast.level().getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(radius),
                        mob->cast.enemy(mob) && gap(center,mob.getBoundingBox())<=radius2).stream()
                .sorted(Comparator.<LivingEntity>comparingDouble(mob->gap(center,mob.getBoundingBox()))
                        .thenComparingInt(LivingEntity::getId))
                .limit(48)
                .filter(mob->mob==cast.target() || wet(cast,mob.position()) || world.hasAura(mob,Element.WATER)).toList();
    }

    private static double gap(Vec3 point,AABB b) {
        double x=Math.max(0,Math.max(b.minX-point.x,point.x-b.maxX));
        double y=Math.max(0,Math.max(b.minY-point.y,point.y-b.maxY));
        double z=Math.max(0,Math.max(b.minZ-point.z,point.z-b.maxZ));
        return x*x+y*y+z*z;
    }

    private static void strike(ReactionEffect cast,List<LivingEntity> targets) {
        for(var mob:targets) if(cast.enemy(mob)) {
            cast.hit(mob,2f);
            ReactionStatus.stun(mob);
        }
    }
}
