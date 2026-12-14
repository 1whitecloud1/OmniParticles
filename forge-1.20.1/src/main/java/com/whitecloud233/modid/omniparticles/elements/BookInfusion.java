package com.whitecloud233.modid.omniparticles.elements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;

/** The journal resolves a server-issued sample handle before reaching this resolver. */
public final class BookInfusion {
    private BookInfusion(){}
    public static String draft(ServerPlayer p,boolean shell){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getString(shell?"omniparticles.element_shell":"omniparticles.element_core");}
    public static void sample(ServerPlayer p,boolean shell,String id){
        var key=ResourceLocation.tryParse(id);
        if(key==null)return;
        var block=BuiltInRegistries.BLOCK.getOptional(key);
        if(block.isEmpty()||block.get().defaultBlockState().getDestroySpeed(p.serverLevel(),p.blockPosition())<0)return;
        if(!LoadoutInfusion.maySample(p,block.get().defaultBlockState(),id)){p.displayClientMessage(Component.literal("请先获得或解锁这种功能方块"),true);return;}
        if(ElementLoadout.setSample(p,shell,id)){InfusionActions.reset(p);ElementPackets.changed(p);}
    }
    static void free(ServerPlayer p){
        if(draft(p,true).isEmpty()||draft(p,false).isEmpty()){p.displayClientMessage(Component.literal("请先采样外皮和内核"),true);return;}
        if(!com.whitecloud233.modid.omniparticles.combat.DiscreteLoadout.prepareCoat(p))return;
        var data=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);data.putString("omniparticles.element","free");
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG,data);InfusionActions.reset(p);ElementPackets.changed(p);
        com.whitecloud233.modid.omniparticles.combat.SpecialSkills.appliedMixture(p,true);
    }
}
