package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.mimic.client.MimicView;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.UUID;

/** One owner/tracking-only stream. Never send inventories or the owner's catalog. */
final class MimicSync {
    private static final String VERSION = "5";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation("omniparticles", "mimic"), () -> VERSION, VERSION::equals, VERSION::equals);
    private record Snapshot(UUID actor, int entity, ResourceLocation dimension, CompoundTag appearance) {}

    private MimicSync() {}

    static void install() {
        CHANNEL.registerMessage(0, Snapshot.class,
            (msg, buf) -> {
                buf.writeUUID(msg.actor);
                buf.writeVarInt(msg.entity);
                buf.writeResourceLocation(msg.dimension);
                buf.writeNbt(msg.appearance);
            }, buf -> new Snapshot(buf.readUUID(), buf.readVarInt(), buf.readResourceLocation(), buf.readNbt()),
            (msg, supplier) -> {
                var context = supplier.get();
                context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () ->
                    () -> MimicView.update(msg.actor, msg.entity, msg.dimension, msg.appearance)));
                context.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1, MimicJournal.Page.class, MimicJournal::write, MimicJournal::read,
            (msg, supplier) -> {
                var context = supplier.get();
                context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () ->
                    () -> com.whitecloud233.modid.omniparticles.mimic.client.MimicJournalScreen.receive(msg)));
                context.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2,JournalCargo.View.class,JournalCargo::write,JournalCargo::read,
            (msg,supplier)->{var ctx=supplier.get();ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->
                ()->com.whitecloud233.modid.omniparticles.mimic.client.JournalCargoScreen.receive(msg)));
                ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    static void cargo(ServerPlayer p,JournalCargo.View v){CHANNEL.send(PacketDistributor.PLAYER.with(()->p),v);}
    static void journal(ServerPlayer viewer, MimicJournal.Page page) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), page);
    }

    static CompoundTag local(Player player) {
        return MimicView.sample(player);
    }

    static void to(ServerPlayer viewer, ServerPlayer target) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), snapshot(target, MimicMemory.active(target)));
    }

    static void hide(ServerPlayer viewer, ServerPlayer target) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), snapshot(target, new CompoundTag()));
    }

    static void publish(ServerPlayer player, CompoundTag appearance) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), snapshot(player, appearance));
    }

    private static Snapshot snapshot(ServerPlayer player, CompoundTag appearance) {
        var visible = appearance.copy();
        NativePoses.decorate(player, visible);
        MimicVisitorArmor.decorate(player, visible);
        return new Snapshot(player.getUUID(), player.getId(), player.level().dimension().location(), visible);
    }
}
