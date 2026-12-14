package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import java.util.Set;

/** Read-only by default. Natural sources only, current state and all protection checks repeated at mutation. */
final class MatterSourcePermission {
    private static final Set<String> NATURAL=Set.of("grass","grass_block","short_grass","tall_grass","dirt","coarse_dirt","mud",
        "sand","red_sand","gravel","snow","snow_block","powder_snow","stone","cobblestone","deepslate","cobbled_deepslate","granite",
        "andesite","diorite","tuff","calcite","sandstone","red_sandstone","basalt","end_stone","amethyst_block","ice","packed_ice",
        "blue_ice","frosted_ice","netherrack","blackstone","oak_wood","clay","glass","glass_pane");
    static boolean consume(ServerPlayer p,BlockPos pos,BlockState state){
        var l=p.serverLevel();if(!RoomRules.of(p).absorb()||!RoomRules.editTerrain(p)||!p.mayBuild()||p.isSpectator()
                ||!l.hasChunkAt(pos)||!l.getWorldBorder().isWithinBounds(pos)||!l.mayInteract(p,pos)||l.getBlockState(pos)!=state
                ||state.hasBlockEntity()||state.getDestroySpeed(l,pos)<0)return false;
        var k=BuiltInRegistries.BLOCK.getKey(state.getBlock());String n=k.getPath();
        if(!k.getNamespace().equals("minecraft")||!com.whitecloud233.modid.omniparticles.mimic.MimicBlockKinds.of(state).isEmpty()||!(NATURAL.contains(n)||n.endsWith("_leaves")||n.endsWith("_log")||n.endsWith("_ore")))return false;
        if(!EventHooks.canEntityGrief(l,p)||CommonHooks.fireBlockBreak(l,p.gameMode.getGameModeForPlayer(),p,pos,state).isCanceled()||l.getBlockState(pos)!=state)return false;
        return l.removeBlock(pos,false);
    }
    private MatterSourcePermission(){}
}
