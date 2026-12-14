package com.whitecloud233.modid.omniparticles.elements;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.Event;

/** Emitted after the authoritative reaction has applied immediate work and queued any later beats. */
public final class ReactionTriggered extends Event {
    private final ServerPlayer owner;
    private final LivingEntity target;
    private final Reaction reaction;
    ReactionTriggered(ServerPlayer owner, LivingEntity target, Reaction reaction) {
        this.owner=owner; this.target=target; this.reaction=reaction;
    }
    public ServerPlayer owner() { return owner; }
    public LivingEntity target() { return target; }
    public Reaction reaction() { return reaction; }
}
