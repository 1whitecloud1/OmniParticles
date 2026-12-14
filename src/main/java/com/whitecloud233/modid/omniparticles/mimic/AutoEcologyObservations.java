package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.forms.MovementIntent;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import static com.whitecloud233.modid.omniparticles.mimic.AutoEcologyRules.Rule.*;

/** Bounded, loaded-world facts; input is only a short-lived corroborating signal. */
final class AutoEcologyObservations {
    final MovementIntent movement=new MovementIntent();
    long menuUntil,placingUntil,attackUntil,volleyUntil;
    final AutoEcologyMining mining = new AutoEcologyMining();
    private long nextThreats;
    private int threats,waterThreats;
    private Vec3 previous;
    private final Map<UUID,Long> arrows=new HashMap<>();
    void resetMotion(){previous=null;movement.clear();mining.clear();menuUntil=0;}
    AutoEcologyRules.Facts read(ServerPlayer p,AutoEcologyRules.Rule active,long now,boolean explicitDive) {
        var level=p.serverLevel();
        Vec3 foot=p.position(),aim=p.getLookAngle(); BlockPos pos=p.blockPosition();
        var met=EnumSet.noneOf(AutoEcologyRules.Rule.class);
        if(!level.hasChunksAt(pos.offset(-2,-5,-2),pos.offset(2,3,2)))return new AutoEcologyRules.Facts(met,false,false);
        var groundPos=BlockPos.containing(foot.add(0,-.2,0));var ground=level.getBlockState(groundPos);
        var fluid=level.getFluidState(pos);
        boolean submerged=level.getFluidState(BlockPos.containing(foot.add(0,.65,0))).is(FluidTags.WATER);
        boolean dry=!fluid.is(FluidTags.WATER)&&!fluid.is(FluidTags.LAVA);
        boolean onGround=p.onGround()||!level.noCollision(p,new AABB(foot.x-.16,foot.y-.08,foot.z-.16,foot.x+.16,foot.y-.001,foot.z+.16));
        double delta=previous==null?0:foot.subtract(previous).horizontalDistance();
        boolean descending=previous!=null&&foot.y-previous.y<-.05||p.getDeltaMovement().y<-.05;previous=foot;
        int bits=movement.bits(now); boolean forward=(bits&MovementIntent.FORWARD)!=0,jump=(bits&MovementIntent.JUMP)!=0;
        boolean walk=(bits&15)!=0,run=delta>.015&&delta<5&&p.isSprinting(),sneak=p.isShiftKeyDown();
        var hand=p.getMainHandItem();
        var biome=level.getBiome(pos);
        boolean snow=ground.is(BlockTags.SNOW)||ground.is(BlockTags.ICE)||ground.is(Blocks.POWDER_SNOW)||biome.is(AutoEcologyTags.SNOW);
        boolean combatFree=attackUntil<=now&&placingUntil<=now, floor=run&&dry&&!sneak&&combatFree;
        boolean low=!level.getBlockState(pos.above(2)).isAir();
        boolean pick=hand.is(ItemTags.PICKAXES)||hand.canPerformAction(ItemAbilities.PICKAXE_DIG);
        boolean axe=hand.is(ItemTags.AXES)||hand.canPerformAction(ItemAbilities.AXE_DIG);
        var mined=mining.sample(p,now,active==TUNNEL||active==DEMOLISH);
        boolean air=dry&&!onGround&&(active==GLIDE||active==CAVERN||jump);
        if(air&&active!=GLIDE&&active!=CAVERN){
            air=!p.getAbilities().flying;
            for(int i=1;i<=4&&air;i++)air=level.getBlockState(pos.below(i)).isAir();
        }
        boolean wall=false;
        if(dry&&(jump||active==WALL)&&aim.horizontalDistance()>.3){
            Vec3 a=foot.add(aim.x*.8/aim.horizontalDistance(),.1,aim.z*.8/aim.horizontalDistance());
            wall=solid(p,a)&&solid(p,a.add(0,1,0));
        }
        if(now>=nextThreats){nextThreats=now+8;threats=waterThreats=0;
            for(var mob:level.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(4),m->m instanceof Enemy&&m.getTarget()==p&&m.distanceToSqr(p)<=16)){
                if(++threats>16)break;
                String k=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath();
                if(k.equals("drowned")||k.equals("guardian")||k.equals("elder_guardian"))waterThreats++;
            }
        }
        // Record an actual hostile approach once per missile, not one entry on every frame of one arrow.
        if(sneak&&now%2==0){
            arrows.values().removeIf(t->now-t>30);
            for(var shot:level.getEntitiesOfClass(Projectile.class,p.getBoundingBox().inflate(4))){
                if(!(shot.getOwner() instanceof Mob m&&m instanceof Enemy&&m.getTarget()==p)||arrows.containsKey(shot.getUUID()))continue;
                var v=shot.getDeltaMovement();if(v.lengthSqr()<.0002||p.getLookAngle().dot(v.normalize())>=-.05)continue;
                if(p.getBoundingBox().inflate(.12).clip(shot.position(),shot.position().add(v.normalize().scale(3.25))).isEmpty())continue;
                if(!arrows.isEmpty())volleyUntil=now+30;
                arrows.put(shot.getUUID(),now);
            }
        }
        boolean lava=fluid.is(FluidTags.LAVA)||level.getFluidState(groundPos).is(FluidTags.LAVA);
        if(descending&&ground.isAir())lava|=level.getFluidState(BlockPos.containing(foot.add(0,-.8,0))).is(FluidTags.LAVA)
                  ||level.getFluidState(BlockPos.containing(foot.add(0,-1.5,0))).is(FluidTags.LAVA);
        if(lava)met.add(LAVA);
        if(submerged&&(active==DIVE||active==SPINES)&&waterThreats>=2)met.add(SPINES);
        if(explicitDive||submerged&&(active==DIVE||active==SPINES||aim.y<-.35&&(descending||delta>.015&&delta<5)))met.add(DIVE);
        if(wall&&combatFree&&(active==WALL||forward&&jump&&!sneak))met.add(WALL);
        if(sneak&&!walk&&!jump&&placingUntil<=now&&volleyUntil>now)met.add(SHELL);
        if(air)met.add(low?CAVERN:GLIDE);
        if(threats>=3)met.add(SURROUNDED);
        boolean narrow=false;
        if(low&&pick&&forward&&aim.y<.15){var ahead=BlockPos.containing(foot.add(aim.x*.95,.1,aim.z*.95));
            narrow=level.getBlockState(ahead).isAir()&&level.getBlockState(ahead.above()).is(AutoEcologyTags.TUNNEL);}
        if(narrow||mined!=null&&pick&&mined.is(AutoEcologyTags.TUNNEL)&&low)met.add(TUNNEL);
        if(mined!=null&&(pick||axe)&&!low
                &&level.getBlockState(BlockPos.containing(foot.add(0,2.9,0))).isAir()
                &&mined.is(AutoEcologyTags.DEMOLITION))met.add(DEMOLISH);
        if(snow&&jump){var target=MimicSampling.target(p,5,false,e->true);if(target instanceof net.minecraft.world.entity.item.ItemEntity
            ||target instanceof net.minecraft.world.entity.animal.Rabbit||target instanceof net.minecraft.world.entity.animal.Chicken)met.add(SNOW_POUNCE);}
        if(floor&&snow)met.add(SNOW_RUN);
        if(sneak&&level.getMaxLocalRawBrightness(pos)<=5&&combatFree)met.add(STALK);
        if((run||jump||active==STORM)&&combatFree&&level.isThundering()&&level.isRainingAt(pos))met.add(STORM);
        if(floor&&biome.is(AutoEcologyTags.DRY_RUN))met.add(DESERT);
        if(floor&&biome.is(AutoEcologyTags.GALLOP))met.add(GALLOP);
        return new AutoEcologyRules.Facts(met,narrow,explicitDive);
    }
    private static boolean solid(ServerPlayer p,Vec3 v){
        var key=BlockPos.containing(v);var shape=p.level().getBlockState(key).getCollisionShape(p.level(),key);
        for(var box:shape.toAabbs())if(box.move(key).contains(v))return true;return false;
    }
}
