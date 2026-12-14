package com.whitecloud233.modid.omniparticles.network;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Assigns stable NeoForge payload IDs and connects feature codecs to their play direction. */
public final class PayloadChannel {
    private final String name;
    private final String version;
    private final Map<Class<?>, Slot<?>> slots = new HashMap<>();

    public PayloadChannel(String name, String version) {
        this.name = name;
        this.version = version;
    }

    public <T> void toClient(PayloadRegistrar registrar, int id, Class<T> type,
                             BiConsumer<T, RegistryFriendlyByteBuf> encoder, Function<RegistryFriendlyByteBuf, T> decoder,
                             BiConsumer<T, IPayloadContext> receiver) {
        bind(registrar, id, type, encoder, decoder, receiver, false);
    }

    public <T> void toServer(PayloadRegistrar registrar, int id, Class<T> type,
                             BiConsumer<T, RegistryFriendlyByteBuf> encoder, Function<RegistryFriendlyByteBuf, T> decoder,
                             BiConsumer<T, IPayloadContext> receiver) {
        bind(registrar, id, type, encoder, decoder, receiver, true);
    }

    private <T> void bind(PayloadRegistrar registrar, int id, Class<T> type,
                          BiConsumer<T, RegistryFriendlyByteBuf> encoder, Function<RegistryFriendlyByteBuf, T> decoder,
                          BiConsumer<T, IPayloadContext> receiver, boolean server) {
        var kind = new CustomPacketPayload.Type<Envelope<T>>(
                ResourceLocation.fromNamespaceAndPath("omniparticles", name + "/" + id));
        var codec = new StreamCodec<RegistryFriendlyByteBuf, Envelope<T>>() {
            @Override public Envelope<T> decode(RegistryFriendlyByteBuf input) {
                return new Envelope<>(kind, decoder.apply(input));
            }
            @Override public void encode(RegistryFriendlyByteBuf output, Envelope<T> payload) {
                encoder.accept(payload.data(), output);
            }
        };
        if (slots.putIfAbsent(type, new Slot<>(kind, type, server)) != null)
            throw new IllegalStateException("Duplicate packet in " + name + ": " + type);
        var protocol = registrar.versioned(version);
        if (server) protocol.playToServer(kind, codec, (payload, ctx) -> receiver.accept(payload.data(), ctx));
        else protocol.playToClient(kind, codec, (payload, ctx) -> receiver.accept(payload.data(), ctx));
    }

    public CustomPacketPayload wrap(Object value) { return packet(value, false); }

    public void sendToServer(Object value) {
        PacketDistributor.sendToServer(packet(value, true));
    }

    private CustomPacketPayload packet(Object value, boolean server) {
        var slot = slots.get(value.getClass());
        if (slot == null || slot.server() != server)
            throw new IllegalArgumentException("Invalid packet direction/type in " + name + ": " + value.getClass());
        return slot.wrap(value);
    }

    public static ServerPlayer sender(IPayloadContext ctx) {
        return ctx.player() instanceof ServerPlayer player ? player : null;
    }

    public static void client(Supplier<Runnable> action) {
        if (FMLEnvironment.dist.isClient()) action.get().run();
    }

    private record Envelope<T>(CustomPacketPayload.Type<Envelope<T>> type, T data) implements CustomPacketPayload {}
    private record Slot<T>(CustomPacketPayload.Type<Envelope<T>> kind, Class<T> type, boolean server) {
        CustomPacketPayload wrap(Object value) { return new Envelope<>(kind, type.cast(value)); }
    }
}
