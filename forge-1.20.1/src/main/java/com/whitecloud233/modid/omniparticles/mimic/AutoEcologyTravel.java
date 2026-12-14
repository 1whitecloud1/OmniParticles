package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.forms.MovementIntent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import static com.whitecloud233.modid.omniparticles.mimic.AutoEcologyRules.Rule.*;

final class AutoEcologyTravel {
    private float exhaustion=-1;
    void clear(){exhaustion=-1;}
    void tick(ServerPlayer p,AutoEcologyRules.Rule r,int bits,long now){
        if((r==GALLOP||r==DESERT||r==SNOW_RUN)&&p.isSprinting()){
            if(now%10==0)MimicHabitat.grant(p,MobEffects.MOVEMENT_SPEED,40,2);
            if(r==GALLOP){var f=p.getFoodData();float next=f.getExhaustionLevel();
                if(exhaustion>=0&&next>exhaustion){next=exhaustion+(next-exhaustion)*.5f;f.setExhaustion(next);}exhaustion=next;}
        }else if(r==DIVE||r==SPINES){
            var pos=BlockPos.containing(p.position().add(0,.2,0));if(!p.level().getFluidState(pos).is(FluidTags.WATER))return;
            var state=p.level().getBlockState(p.blockPosition());
            if(state.is(Blocks.KELP)||state.is(Blocks.BUBBLE_COLUMN))p.setAirSupply(p.getMaxAirSupply());
            else if(now%10==0)p.setAirSupply(Math.min(p.getAirSupply()+5,p.getMaxAirSupply()));
            if(now%10==0){MimicHabitat.grant(p,MobEffects.DOLPHINS_GRACE,40,0);MimicHabitat.grant(p,MobEffects.NIGHT_VISION,240,0);}
        }else if(r==GLIDE&&(bits&MovementIntent.FORWARD)!=0&&(bits&MovementIntent.JUMP)==0&&!p.isShiftKeyDown()){
            var aim=p.getLookAngle();double h=aim.horizontalDistance();if(h<.05)return;
            boolean hot=false;for(int i=1;i<=6;i++){var pos=p.blockPosition().below(i);var b=p.level().getBlockState(pos);
                if(p.level().getFluidState(pos).is(FluidTags.LAVA)||b.is(Blocks.FIRE)||b.is(Blocks.SOUL_FIRE)||b.is(Blocks.CAMPFIRE)||b.is(Blocks.SOUL_CAMPFIRE)){hot=true;break;}}
            double speed=.55+Math.max(0,-aim.y)*.22;p.setDeltaMovement(new Vec3(aim.x/h*speed,hot?.15:Math.max(-.38,Math.min(-.055,aim.y*.32)),aim.z/h*speed));p.hurtMarked=true;
        }else if((r==TUNNEL||r==DEMOLISH)&&now%10==0)MimicHabitat.grant(p,MobEffects.DIG_SPEED,40,1);
    }
}
