package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class MimicSenses {
    private static final Vec3[] ECHO_RAYS = {
        Vec3.ZERO, new Vec3(.5,0,0), new Vec3(-.5,0,0),
        new Vec3(0,0,.5), new Vec3(0,0,-.5), new Vec3(0,.66,0),
        new Vec3(0,-.66,0), new Vec3(.5,.35,0), new Vec3(-.5,-.35,0)
    };

    private MimicSenses() {}

    static boolean sense(ServerPlayer p, String action) {
        if ("stronghold".equals(action)) {
            if (!p.getMainHandItem().is(Items.ENDER_EYE)) return false;
            // Use vanilla's own search, projectile, item consumption and structure eligibility.
            return Items.ENDER_EYE.use(p.level(),p,InteractionHand.MAIN_HAND).getResult().consumesAction();
        }
        if ("dolphin_sense".equals(action) && !p.isInWater()) return false;
        if ("echo".equals(action)) return echo(p);
        var level=p.serverLevel();
        var recent=level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(8),
            e -> e != p && e.isAlive() && !e.isSpectator() && !e.isInvisibleTo(p)
                    && (!action.equals("alarm")||e instanceof Enemy)).stream().limit(20).toList();
        for (var actor:recent)
            level.sendParticles(p,ParticleTypes.NOTE,false,actor.getX(),actor.getY()+actor.getBbHeight()+.12,actor.getZ(),1,.2,0,0,0);
        p.playSound(switch(action) {
            case "dolphin_sense"->SoundEvents.DOLPHIN_AMBIENT_WATER;
            default->SoundEvents.PARROT_AMBIENT;
        },.85F,1);
        return true;
    }

    /** Bedrock echoes mark surfaces, never advertise hidden players or entity positions. */
    private static boolean echo(ServerPlayer player) {
        var level = player.serverLevel();
        Vec3 origin = player.getEyePosition();
        Vec3 forward = player.getLookAngle();
        var marked = new java.util.HashSet<net.minecraft.core.BlockPos>();
        for (Vec3 offset : ECHO_RAYS) {
            Vec3 end = origin.add(forward.add(offset).normalize().scale(16));
            var hit = level.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.BLOCK || !marked.add(hit.getBlockPos())) continue;
            Vec3 point = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.04));
            level.sendParticles(player, ParticleTypes.NOTE, false, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
        player.playSound(SoundEvents.BAT_AMBIENT,.85F,1);
        return true;
    }
}
