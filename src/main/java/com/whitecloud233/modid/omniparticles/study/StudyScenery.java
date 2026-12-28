package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.client.render.StudyDeviceRenderer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Only public geometry is shared. Training devices are visible to the operator alone. */
public final class StudyScenery {
    public record Shape(String kind, Vec3 point, Vec3 heading, long until, boolean paused) {}
    public record Scene(UUID owner, ResourceLocation dimension, boolean practice, List<Shape> shapes) {}
    private static final Map<ServerPlayer,List<Shape>> PUBLIC = new WeakHashMap<>(), PRIVATE = new WeakHashMap<>();
    private static SimpleChannel channel;
    private StudyScenery() {}

    static void install(SimpleChannel bus) {
        channel = bus;
        bus.messageBuilder(Scene.class,1,NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StudyScenery::write).decoder(StudyScenery::read).consumerMainThread((msg,ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT,() -> () -> StudyDeviceRenderer.receive(msg));
                    ctx.get().setPacketHandled(true);
                }).add();
    }
    private static void write(Scene scene, FriendlyByteBuf out) {
        out.writeUUID(scene.owner); out.writeResourceLocation(scene.dimension); out.writeBoolean(scene.practice);
        out.writeByte(scene.shapes.size());
        for (var d : scene.shapes) {
            out.writeUtf(d.kind,12); out.writeDouble(d.point.x); out.writeDouble(d.point.y); out.writeDouble(d.point.z);
            out.writeFloat((float)d.heading.x); out.writeFloat((float)d.heading.z);
            out.writeVarLong(d.until); out.writeBoolean(d.paused);
        }
    }
    private static Scene read(FriendlyByteBuf in) {
        var owner=in.readUUID(); var dimension=in.readResourceLocation(); boolean practice=in.readBoolean();
        int size=in.readUnsignedByte();
        if (size>3) throw new IllegalArgumentException("Invalid study device count");
        var shapes=new ArrayList<Shape>(size);
        for (int i=0;i<size;i++) shapes.add(new Shape(in.readUtf(12),new Vec3(in.readDouble(),in.readDouble(),in.readDouble()),
                new Vec3(in.readFloat(),0,in.readFloat()),in.readVarLong(),in.readBoolean()));
        return new Scene(owner,dimension,practice,List.copyOf(shapes));
    }
    static void tick(ServerPlayer p) {
        var rows=StudyDevices.current(p);
        if (rows.isEmpty() && !PUBLIC.containsKey(p) && !PRIVATE.containsKey(p)) return;
        send(p,rows,false); send(p,rows,true);
    }
    private static void send(ServerPlayer p, List<StudyDevices.Device> rows, boolean practice) {
        var shapes = rows.stream().filter(d -> d.practice==practice)
                .map(d -> new Shape(d.kind,d.pos,d.direction,d.until,d.paused)).toList();
        var cache = practice ? PRIVATE : PUBLIC;
        if (shapes.isEmpty() ? cache.remove(p)==null : shapes.equals(cache.put(p,shapes)) && p.tickCount%20!=0) return;
        var target = practice ? PacketDistributor.PLAYER.with(() -> p) : PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p);
        channel.send(target,new Scene(p.getUUID(),p.level().dimension().location(),practice,shapes));
    }
    static void forget(ServerPlayer p) {
        if (p.connection!=null && !p.isRemoved() && !p.serverLevel().getServer().isStopped()) {
            send(p,List.of(),true); send(p,List.of(),false);
        }
        PRIVATE.remove(p); PUBLIC.remove(p);
    }
}
