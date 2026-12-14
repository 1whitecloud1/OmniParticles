package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.network.PayloadChannel;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;
import com.whitecloud233.modid.omniparticles.mimic.client.MimicView;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/** One owner/tracking-only stream. Never send inventories or the owner's catalog. */
public final class MimicSync {
    public static void register(PayloadRegistrar registrar) {
        CHANNEL.toClient(registrar, 0, Snapshot.class, (msg, buf) -> {
                buf.writeUUID(msg.actor);
                buf.writeVarInt(msg.entity);
                buf.writeResourceLocation(msg.dimension);
                buf.writeNbt(msg.appearance);
            }, buf -> new Snapshot(buf.readUUID(), buf.readVarInt(), buf.readResourceLocation(), buf.readNbt()), (msg, supplier) -> {
                var context = supplier;
                context.enqueueWork(() -> PayloadChannel.client(() ->
                    () -> MimicView.update(msg.actor, msg.entity, msg.dimension, msg.appearance)));

            });
        CHANNEL.toClient(registrar, 1, MimicJournal.Page.class, MimicJournal::write, MimicJournal::read, (msg, supplier) -> {
                var context = supplier;
                context.enqueueWork(() -> PayloadChannel.client(() ->
                    () -> com.whitecloud233.modid.omniparticles.mimic.client.MimicJournalScreen.receive(msg)));

            });
        CHANNEL.toClient(registrar, 2, JournalCargo.View.class, JournalCargo::write, JournalCargo::read, (msg,supplier)->{var ctx = supplier;ctx.enqueueWork(()->PayloadChannel.client(() ->
                ()->com.whitecloud233.modid.omniparticles.mimic.client.JournalCargoScreen.receive(msg)));
                });
    }

    private static final String VERSION = "4";
    private static final PayloadChannel CHANNEL = new PayloadChannel("mimic", VERSION);
    private record Snapshot(UUID actor, int entity, ResourceLocation dimension, CompoundTag appearance) {}

    private MimicSync() {}

    static void cargo(ServerPlayer p,JournalCargo.View v){PacketDistributor.sendToPlayer(p, CHANNEL.wrap(v));}
    static void journal(ServerPlayer viewer, MimicJournal.Page page) {
        PacketDistributor.sendToPlayer(viewer, CHANNEL.wrap(page));
    }

    static CompoundTag local(Player player) {
        return MimicView.sample(player);
    }

    static void to(ServerPlayer viewer, ServerPlayer target) {
        PacketDistributor.sendToPlayer(viewer, CHANNEL.wrap(snapshot(target, MimicMemory.active(target))));
    }

    static void hide(ServerPlayer viewer, ServerPlayer target) {
        PacketDistributor.sendToPlayer(viewer, CHANNEL.wrap(snapshot(target, new CompoundTag())));
    }

    static void publish(ServerPlayer player, CompoundTag appearance) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, CHANNEL.wrap(snapshot(player, appearance)));
    }

    private static Snapshot snapshot(ServerPlayer player, CompoundTag appearance) {
        var visible = appearance.copy();
        MimicVisitorArmor.decorate(player, visible);
        return new Snapshot(player.getUUID(), player.getId(), player.level().dimension().location(), visible);
    }
}
