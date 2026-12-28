package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

final class MimicCircuits {
    static final Set<String> CONTROLS=Set.of("redstone_block","redstone_lamp","lever","button","pressure_plate",
        "target","observer","sculk_sensor","sculk_shrieker","lightning_rod","daylight_detector",
        "piston","sticky_piston","noteblock","illuminant");
    private static final Map<ServerPlayer,Run> RUN=new WeakHashMap<>();
    private static final class Run {
        long until;
        int power,hash;
        boolean switched;
        BlockPos pulled;
    }
    private MimicCircuits() {}

    static boolean act(ServerPlayer p,String kind,boolean alt) {
        if(!CONTROLS.contains(kind))return false;
        var row=RUN.computeIfAbsent(p,o->new Run());
        long now=p.serverLevel().getGameTime();
        switch(kind) {
            case "lever","redstone_lamp","redstone_block" -> {
                if (!MimicForms.locked(p)) {MimicSampling.notify(p,"mimic.omniparticles.circuit.lock");return true;}
                row.switched=!row.switched;
                p.playSound(SoundEvents.LEVER_CLICK,.8F,row.switched?1F:.75F);
                MimicRelay.emit(p,row.switched&& !kind.equals("redstone_lamp")?15:0,row.switched&&kind.equals("redstone_lamp"));
            }
            case "button","target","sculk_shrieker","daylight_detector" -> {
                if(!MimicForms.locked(p)) {MimicSampling.notify(p,"mimic.omniparticles.circuit.lock");return true;}
                row.until=now+20;
                row.power=kind.equals("daylight_detector")?daylight(p):15;
                if(kind.equals("sculk_shrieker"))p.playSound(SoundEvents.SCULK_SHRIEKER_SHRIEK,.9F,1);
                MimicRelay.emit(p,row.power,false);
            }
            case "piston","sticky_piston" -> {
                if(!push(p,row,kind.equals("sticky_piston"))) MimicSampling.notify(p,"mimic.omniparticles.circuit.push");
            }
            case "noteblock" -> {
                var data=MimicMemory.traits(p);
                int note=data.getInt("Note");
                if(alt)data.putInt("Note",note=(note+1)%25);
                var instrument=p.level().getBlockState(p.blockPosition().below()).instrument();
                if (instrument.hasCustomSound()) instrument=net.minecraft.world.level.block.state.properties.NoteBlockInstrument.HARP;
                p.serverLevel().playSound(null,p.blockPosition(),instrument.getSoundEvent().value(),SoundSource.RECORDS,1,
                    (float)Math.pow(2,(note-12)/12D));
                p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.NOTE,p.getX(),p.getY()+.95,p.getZ(),1,note/24D,0,0,0);
            }
            default -> MimicSampling.notify(p,"mimic.omniparticles.circuit.passive");
        }
        return true;
    }

    static void tick(ServerPlayer p,String kind) {
        if(!CONTROLS.contains(kind))return;
        long now=p.serverLevel().getGameTime();
        if(now%4!=0)return;
        boolean locked=MimicForms.locked(p);
        if(kind.equals("illuminant")) {MimicRelay.emit(p,0,true);return;}
        if(!locked)return;
        var row=RUN.computeIfAbsent(p,o->new Run());
        boolean light=false;
        int signal=row.until>now?row.power:0;
        switch(kind) {
            case "redstone_block","lever" -> signal=kind.equals("redstone_block")||row.switched?15:0;
            case "redstone_lamp" -> light=row.switched||p.level().hasNeighborSignal(p.blockPosition());
            case "pressure_plate" -> {
                var area=p.getBoundingBox().inflate(.2,.25,.2);
                signal=p.level().getEntities(p,area,e->!e.isIgnoringBlockTriggers()).isEmpty()?0:15;
            }
            case "observer" -> {
                var position=p.blockPosition().relative(p.getDirection());
                var state=p.level().getBlockState(position);
                int hash=Block.getId(state)+1;
                if(row.hash!=0&&row.hash!=hash){row.until=now+8;row.power=signal=15;}
                row.hash=hash;
            }
            case "sculk_sensor" -> {
                if (p.level().getEntities(p,p.getBoundingBox().inflate(8),e->!e.isDiscrete()
                    && e.getDeltaMovement().horizontalDistanceSqr()>.012).stream().findAny().isPresent()) {
                    row.until=now+12;row.power=signal=8;
                }
            }
            case "daylight_detector" -> signal=daylight(p);
        }
        if(light||signal>0)MimicRelay.emit(p,signal,light);
    }

    static void receive(ServerPlayer p,int strength) {
        if(!MimicForms.locked(p))return;
        var row=RUN.computeIfAbsent(p,o->new Run());
        row.until=p.serverLevel().getGameTime()+20;row.power=strength;
        MimicRelay.emit(p,strength,false);
    }

    static void release(ServerPlayer p) { RUN.remove(p); MimicRelay.release(p); }

    private static int daylight(ServerPlayer p) {
        var level=p.serverLevel();
        return Math.max(0,level.getBrightness(net.minecraft.world.level.LightLayer.SKY,p.blockPosition())-level.getSkyDarken());
    }

    private static boolean push(ServerPlayer p,Run row,boolean sticky) {
        Direction facing=p.getDirection();
        BlockPos from=p.blockPosition().relative(facing),to=from.relative(facing);
        if(sticky&&to.equals(row.pulled)){var swap=from;from=to;to=swap;}
        var level=p.serverLevel();
        if(!level.hasChunkAt(from)||!level.hasChunkAt(to)||!level.isEmptyBlock(to)||!level.mayInteract(p,to)
                ||!level.getWorldBorder().isWithinBounds(to)||!MimicEntityUtility.mayChange(p,from)) return false;
        var state=level.getBlockState(from);
        if(state.isAir()||state.hasBlockEntity()||state.getDestroySpeed(level,from)<0
                ||state.getPistonPushReaction()!=net.minecraft.world.level.material.PushReaction.NORMAL
                ||!state.canSurvive(level,to)||!level.isUnobstructed(state,to,net.minecraft.world.phys.shapes.CollisionContext.empty()))return false;
        if(net.minecraftforge.event.ForgeEventFactory.onBlockPlace(p,
            net.minecraftforge.common.util.BlockSnapshot.create(level.dimension(),level,to),facing)) return false;
        if(!level.removeBlock(from,true))return false;
        if(!level.setBlock(to,state,Block.UPDATE_ALL)){level.setBlock(from,state,Block.UPDATE_ALL);return false;}
        row.pulled=sticky&&from.equals(p.blockPosition().relative(facing))?to:null;
        p.playSound(row.pulled!=null?SoundEvents.PISTON_EXTEND:SoundEvents.PISTON_CONTRACT,.7F,1);
        return true;
    }
}
