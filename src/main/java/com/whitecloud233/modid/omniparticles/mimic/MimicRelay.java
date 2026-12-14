package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.RegisterEvent;

/** Short-lived native light/power cell. Never replaces a world block; scheduled tick clears it after save/reload. */
@Mod.EventBusSubscriber(modid="omniparticles",bus=Mod.EventBusSubscriber.Bus.MOD)
public final class MimicRelay extends Block {
    private static MimicRelay RELAY;
    private record Lease(java.util.UUID owner,long expires) {}
    private static final java.util.Map<ServerLevel,java.util.Map<BlockPos,Lease>> LEASES=new java.util.WeakHashMap<>();

    private MimicRelay() {
        super(Properties.of().noCollission().noOcclusion().noLootTable().strength(-1)
            .lightLevel(state->state.getValue(BlockStateProperties.LIT)?12:0));
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.POWER,0).setValue(BlockStateProperties.LIT,false));
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> {
            RELAY=new MimicRelay();
            helper.register(new ResourceLocation("omniparticles","mimic_relay"), RELAY);
        });
    }

    static boolean emit(ServerPlayer owner,int power,boolean light) {
        var level=owner.serverLevel();
        var at=owner.blockPosition();
        if (((power>0||light)&&!com.whitecloud233.modid.omniparticles.settings.RoomRules.editTerrain(owner)) || RELAY==null || !level.hasChunkAt(at) || !level.mayInteract(owner,at)
                || !owner.getAbilities().mayBuild || !level.getWorldBorder().isWithinBounds(at)) return false;
        var old=level.getBlockState(at);
        if (!old.isAir() && !old.is(RELAY)) return false;
        var leases=LEASES.computeIfAbsent(level,k->new java.util.HashMap<>());
        var current=leases.get(at);
        if(current!=null && !current.owner.equals(owner.getUUID()) && current.expires>level.getGameTime())return false;
        if (old.isAir() && ForgeEventFactory.onBlockPlace(owner,
                net.minecraftforge.common.util.BlockSnapshot.create(level.dimension(),level,at),Direction.UP)) return false;
        var state=RELAY.defaultBlockState().setValue(BlockStateProperties.POWER,Math.max(0,Math.min(15,power)))
            .setValue(BlockStateProperties.LIT,light);
        if (power==0&&!light) {
            if (old.is(RELAY)) level.removeBlock(at,false);
            leases.remove(at);
            return true;
        }
        if (!state.equals(old) && !level.setBlock(at,state,Block.UPDATE_ALL)) return false;
        leases.put(at.immutable(),new Lease(owner.getUUID(),level.getGameTime()+12));
        level.scheduleTick(at,RELAY,12);
        return true;
    }

    static boolean isRelay(BlockState state) { return RELAY!=null && state.is(RELAY); }

    static void release(ServerPlayer p) {
        var level=p.serverLevel();
        var rows=LEASES.get(level);
        if(rows==null||RELAY==null)return;
        for(var iterator=rows.entrySet().iterator();iterator.hasNext();) {
            var row=iterator.next();
            if(!row.getValue().owner.equals(p.getUUID()))continue;
            var at=row.getKey();
            if(level.hasChunkAt(at)&&level.getBlockState(at).is(RELAY))level.removeBlock(at,false);
            iterator.remove();
        }
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.POWER,BlockStateProperties.LIT);
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override public boolean isSignalSource(BlockState state) { return true; }
    @Override public int getSignal(BlockState state,BlockGetter level,BlockPos pos,Direction side) {
        return state.getValue(BlockStateProperties.POWER);
    }
    @Override public int getDirectSignal(BlockState state,BlockGetter level,BlockPos pos,Direction side) {
        return getSignal(state,level,pos,side);
    }
    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource randomness) {
        var leases=LEASES.get(level);
        var lease=leases==null?null:leases.get(pos);
        if(lease!=null&&lease.expires>level.getGameTime()){
            level.scheduleTick(pos,this,(int)(lease.expires-level.getGameTime()));
            return;
        }
        if(leases!=null)leases.remove(pos);
        if(level.getBlockState(pos).is(this))level.removeBlock(pos,false);
    }
}
