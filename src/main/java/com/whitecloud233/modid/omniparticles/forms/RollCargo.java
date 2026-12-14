package com.whitecloud233.modid.omniparticles.forms;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Carries real entities only. Existing stacks, pickup ownership and side effects stay native. */
final class RollCargo {
    private final List<UUID> held = new ArrayList<>();
    private BlockPos last;
    private int grit;

    boolean step(ServerPlayer p, long now, int limit) {
        held.removeIf(id -> !(p.serverLevel().getEntity(id) instanceof ItemEntity stack)
                || stack.distanceToSqr(p) > 16 || !stack.isAlive());
        if (now % 6 == 0 && held.size() < limit) {
            for (ItemEntity stack : p.level().getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(2),
                    actor -> actor.isAlive() && FormPhysics.visible(p,p.getEyePosition(),actor.position()))) {
                if (held.size() >= limit) break;
                if (!held.contains(stack.getUUID())) held.add(stack.getUUID());
            }
        }
        BlockPos floor=BlockPos.containing(p.position().add(0,-.10,0));
        if (!floor.equals(last) && p.level().hasChunkAt(floor)) {
            var block=p.level().getBlockState(floor);
            if(block.is(BlockTags.SAND)||block.is(BlockTags.DIRT)||block.is(BlockTags.SNOW)
                    ||block.is(Blocks.GRAVEL)||block.is(Blocks.STONE)||block.is(Blocks.DEEPSLATE)) {
                grit=Math.min(6,grit+1);
            }
            last=floor;
        }
        int i=0;
        for(UUID id:held){
            if(!(p.serverLevel().getEntity(id) instanceof ItemEntity stack))continue;
            double angle=now*.34+i++*1.05;
            Vec3 rim=p.position().add(Math.cos(angle)*.85,.50+Math.sin(angle)*.33,Math.sin(angle)*.85);
            Vec3 motion=rim.subtract(stack.position()).normalize().scale(.36);
            if(FormPhysics.visible(p,stack.position(),stack.position().add(motion))) {
                stack.setDeltaMovement(motion);
                stack.hurtMarked=true;
            }
        }
        return !held.isEmpty()||grit>=3;
    }

    void unload(ServerPlayer p) {
        for(UUID id:held){
            if(p.serverLevel().getEntity(id) instanceof ItemEntity stack && stack.distanceToSqr(p)<=9)stack.playerTouch(p);
        }
        clear();
    }

    void clear(){held.clear();grit=0;last=null;}
}
