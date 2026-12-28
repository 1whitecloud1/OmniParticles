package com.whitecloud233.modid.omniparticles.study;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class StudyMessages {
    public static final String PREFIX = "study.omniparticles.";
    private StudyMessages() {}

    public static Component text(String suffix, Object... args) {
        return Component.translatable(PREFIX + suffix, args);
    }

    public static void tell(ServerPlayer p, String suffix, Object... args) {
        p.displayClientMessage(text(suffix, args), true);
    }
}
