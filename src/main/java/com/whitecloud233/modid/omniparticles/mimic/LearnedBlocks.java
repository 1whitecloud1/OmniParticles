package com.whitecloud233.modid.omniparticles.mimic;

import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;

/** Read-only bridge to real learned block samples, not locked journal placeholders. */
public final class LearnedBlocks {
    private LearnedBlocks() {}
    public static String first(ServerPlayer player, Predicate<String> test) {
        var catalog=MimicMemory.catalog(player);
        for(int i=0;i<catalog.size();i++) {
            var t=catalog.getCompound(i);
            if(!MimicAppearance.BLOCK.equals(MimicAppearance.form(t)) || !MimicAppearance.usable(t))continue;
            String id=BuiltInRegistries.BLOCK.getKey(MimicAppearance.block(t,false).getBlock()).toString();
            if(test.test(id))return id;
        }
        return "";
    }
}
