package com.whitecloud233.modid.omniparticles.forms;

import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Crop work follows loaded block facts, a real sight ray and normal permission events. */
final class WorkerFields {
    private WorkerFields() {}

    static int use(ServerPlayer p, boolean manual) {
        ItemStack tool=p.getMainHandItem();
        boolean sow=manual&&seed(tool);
        if(!manual&&seed(tool))return 0;
        Set<BlockPos> order=new LinkedHashSet<>();
        Vec3 eye=p.getEyePosition();
        if(manual){
            var hit=p.level().clip(new ClipContext(eye,eye.add(p.getLookAngle().scale(5)),
                    ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
            if(hit.getType()==HitResult.Type.BLOCK)order.add(hit.getBlockPos());
        }
        BlockPos start=p.blockPosition();
        for(int y:new int[]{0,-1,-2,1}){
            BlockPos base=start.offset(0,y,0);
            order.add(base);
            for(Direction d:Direction.Plane.HORIZONTAL)order.add(base.relative(d));
        }
        int count=0;
        for(BlockPos at:order){
            if(!p.level().hasChunkAt(at))continue;
            Vec3 plant=Vec3.atBottomCenterOf(at).add(0,.20,0);
            var solid=FormPhysics.clip(p,eye,plant);
            if(solid.getType()==HitResult.Type.BLOCK&&!solid.getBlockPos().equals(at))continue;
            if(pick(p,at,sow)&&++count>=4)break;
        }
        if(sow&&count>0&&!p.isCreative()&&p.getMainHandItem()==tool)tool.shrink(1);
        return count;
    }

    private static boolean seed(ItemStack item) {
        return item.is(Items.BONE_MEAL)||item.is(Items.WHEAT_SEEDS)||item.is(Items.BEETROOT_SEEDS);
    }

    private static boolean pick(ServerPlayer p,BlockPos at,boolean sow){
        var world=p.level();
        var state=world.getBlockState(at);
        if(state.getBlock() instanceof CropBlock crop){
            if(sow&&crop.isMaxAge(state)||!sow&&!crop.isMaxAge(state)||!FormPhysics.mayEdit(p,at,state))return false;
            if (!sow) return world.destroyBlock(at,true,p);
            if (!world.setBlock(at,crop.getStateForAge(crop.getAge(state)+1),Block.UPDATE_ALL)) return false;
            com.whitecloud233.modid.omniparticles.study.StudyHarvest.accelerated(p.serverLevel(),at);
            return true;
        }
        if(state.is(Blocks.SWEET_BERRY_BUSH)){
            int age=state.getValue(SweetBerryBushBlock.AGE);
            if(sow?age>=3:age<2)return false;
            if(!FormPhysics.mayEdit(p,at,state))return false;
            if(!world.setBlock(at,state.setValue(SweetBerryBushBlock.AGE,sow?age+1:1),Block.UPDATE_ALL))return false;
            if(!sow)Block.popResource(world,at,new ItemStack(Items.SWEET_BERRIES,age-1));
            return true;
        }
        if(sow)return false;
        if(state.is(Blocks.SUGAR_CANE)&&world.getBlockState(at.below()).is(Blocks.SUGAR_CANE)
                &&!world.getBlockState(at.above()).is(Blocks.SUGAR_CANE)&&FormPhysics.mayEdit(p,at,state))return world.destroyBlock(at,true,p);
        if((state.is(Blocks.OAK_LEAVES)||state.is(Blocks.DARK_OAK_LEAVES))&&!state.getValue(LeavesBlock.PERSISTENT)
                &&Math.floorMod(13*at.getX()+7*at.getY()+5*at.getZ(),16)==0&&FormPhysics.mayEdit(p,at,state)
                &&world.removeBlock(at,false)){
            Block.popResource(world,at,new ItemStack(Items.APPLE));
            return true;
        }
        return false;
    }
}
