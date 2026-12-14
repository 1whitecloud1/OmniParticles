package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.network.PayloadChannel;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;
import com.whitecloud233.modid.omniparticles.elements.client.ElementPalette;
import com.whitecloud233.modid.omniparticles.elements.client.ReactionVisuals;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class ElementPackets {
    public static void register(PayloadRegistrar registrar) {
        CHANNEL.toClient(registrar, 0, Palette.class, (message, buffer) -> {
                buffer.writeUUID(message.player); buffer.writeVarInt(message.entity); buffer.writeResourceLocation(message.dimension);
                buffer.writeUtf(message.element,16); buffer.writeBoolean(message.free);
                buffer.writeUtf(message.shell,128); buffer.writeUtf(message.core,128);
            }, buffer -> new Palette(buffer.readUUID(),buffer.readVarInt(),buffer.readResourceLocation(),
                    buffer.readUtf(16),buffer.readBoolean(),buffer.readUtf(128),buffer.readUtf(128)), (message, supplier) -> {
                var context = supplier;
                context.enqueueWork(() -> PayloadChannel.client(() -> () -> ElementPalette.update(message.player,message.entity,message.dimension,
                            message.element,message.free,message.shell,message.core)));

            });
        CHANNEL.toClient(registrar, 1, ReactionDrawCue.class, ReactionDrawCue::encode, ReactionDrawCue::decode, (message,supplier) -> {
                var context = supplier;
                context.enqueueWork(() -> PayloadChannel.client(() -> () -> ReactionVisuals.accept(message)));

            });
    }

    private static final String PROTOCOL = "4";
    private static final PayloadChannel CHANNEL = new PayloadChannel("elements", PROTOCOL);

    record Palette(UUID player,int entity,ResourceLocation dimension,String element,boolean free,String shell,String core) {}

    private ElementPackets() {}

    static void cue(ReactionEffect effect,Reaction secondary) {
        var at=effect.target().position();
        var cue=new ReactionDrawCue(effect.level().dimension().location(),effect.reaction().name(),
                secondary==null?"":secondary.name(),at,effect.aim(),(float)Math.min(14,effect.radius()),
                effect.strength(),effect.target().getBbHeight(),effect.target().getId(),effect.target().getUUID(),effect.level().getGameTime());
        PacketDistributor.sendToPlayersNear(effect.level(), null, at.x, at.y, at.z, 48, CHANNEL.wrap(cue));
    }

    static void changed(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, CHANNEL.wrap(message(player)));
    }

    static void initial(ServerPlayer observer, ServerPlayer subject) {
        PacketDistributor.sendToPlayer(observer, CHANNEL.wrap(message(subject)));
    }

    static void stopped(ServerPlayer observer, ServerPlayer subject) {
        PacketDistributor.sendToPlayer(observer, CHANNEL.wrap(new Palette(subject.getUUID(),subject.getId(),
                observer.level().dimension().location(),"",false,"","")));
    }

    private static Palette message(ServerPlayer player) {
        Element coat=ElementLoadout.equipped(player).orElse(null);
        var dim=player.level().dimension().location();
        if(coat==null)return new Palette(player.getUUID(),player.getId(),dim,"",false,"","");
        return new Palette(player.getUUID(),player.getId(),dim,coat.id(),ElementLoadout.free(player),
            visibleMaterial(ElementLoadout.visualMaterial(player,coat,true)),visibleMaterial(ElementLoadout.visualMaterial(player,coat,false)));
    }

    private static String visibleMaterial(String id) {
        return id!=null&&id.length()<=128&&ResourceLocation.tryParse(id)!=null?id:"";
    }
}
