package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.awakening.client.AwakeningPresentation;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Public appearance only. The owner HUD, progression and cast decisions never use this channel. */
public final class AwakeningFx {
    private static final String VERSION = "2";
    private static SimpleChannel channel;
    private static final int MAX_POINTS = 24, MAX_RANGE = 96;

    private AwakeningFx() {}

    public static void install() {
        if (channel != null) return;
        channel = NetworkRegistry.newSimpleChannel(ResourceLocation.fromNamespaceAndPath(Omniparticles.MODID, "awakening_fx"),
                () -> VERSION, VERSION::equals, VERSION::equals);
        channel.messageBuilder(Cue.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Cue::write).decoder(Cue::read).consumerMainThread((cue, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> AwakeningPresentation.accept(cue));
                    context.get().setPacketHandled(true);
                }).add();
    }

    public static void passive(ServerPlayer p, String path) {
        emit(p, path, "passive", null, null, null, 0, false);
    }

    public static void emit(ServerPlayer p, String path, String phase, Vec3 origin, Vec3 goal,
                            List<Vec3> points, int load, boolean split) {
        emit(p, path, phase, origin, goal, points, load, split, null, List.of());
    }

    static void emit(ServerPlayer p, String path, String phase, Vec3 origin, Vec3 goal,
                     List<Vec3> points, int load, boolean split, StrikeFeedback feedback, List<Trace> traces) {
        if (channel == null || p == null || p.connection == null || p.isRemoved()) return;
        StudyPath route = StudyPath.find(path);
        Phase action = Phase.parse(phase);
        if (route == null || action == null) return;
        var level = p.serverLevel();
        Vec3 base = origin == null ? p.position() : origin;
        if (!valid(base) || !(p.distanceToSqr(base) <= MAX_RANGE * MAX_RANGE)) return;
        if (!near(goal, base)) goal = base;
        var anchors = new ArrayList<Vec3>();
        if (points != null) {
            for (Vec3 point : points) {
                // These are ordered slots (pairs / cores followed by bolts). Never shift a bad slot.
                if (anchors.size() == MAX_POINTS || !near(point, base)) break;
                anchors.add(point);
            }
        }
        var cue = new Cue(level.dimension().location(), p.getUUID(), p.getId(), level.getGameTime(),
                route, action, base, goal, List.copyOf(anchors), Math.max(0, Math.min(255, load)), split,
                Impact.capture(base, feedback, traces));
        channel.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), cue);
    }

    private static boolean valid(Vec3 v) {
        return v != null && Math.abs(v.x) <= 3.1e7 && Math.abs(v.y) <= 3.1e7 && Math.abs(v.z) <= 3.1e7;
    }

    private static boolean near(Vec3 v, Vec3 origin) {
        return v != null && v.distanceToSqr(origin) <= MAX_RANGE * MAX_RANGE;
    }

    public enum Phase {
        PASSIVE, BEGIN, LIVE, PRIMARY, SECONDARY, REPEAT, BASIC, FINISH, STRIKE, SKIP, CANCEL;

        static Phase parse(String name) {
            return switch (name == null ? "" : name) {
                case "passive" -> PASSIVE;
                case "begin" -> BEGIN;
                case "live" -> LIVE;
                case "primary" -> PRIMARY;
                case "secondary" -> SECONDARY;
                case "repeat" -> REPEAT;
                case "basic" -> BASIC;
                case "finish", "ult", "ultimate" -> FINISH;
                case "strike" -> STRIKE;
                case "skip" -> SKIP;
                case "cancel", "end" -> CANCEL;
                default -> null;
            };
        }
    }

    public record Trace(Vec3 start, Vec3 end, int ticks) {}

    public record Impact(boolean heavy, boolean burst, int hand, List<Vec3> contacts, List<Vec3> lines, List<Trace> traces) {
        static final Impact EMPTY = new Impact(false, false, 0, List.of(), List.of(), List.of());

        static Impact capture(Vec3 base, StrikeFeedback f, List<Trace> traces) {
            if (f == null) return EMPTY;
            var contacts = f.contacts().stream().filter(v -> near(v, base)).toList();
            var lines = f.lines();
            if (lines.stream().anyMatch(v -> !near(v, base))) lines = List.of();
            var active = traces.stream().filter(t -> t.ticks > 0 && t.ticks <= 255
                    && near(t.start, base) && near(t.end, base)).limit(StrikeFeedback.LIMIT).toList();
            return new Impact(f.heavy, f.burst, f.hand, contacts, lines, active);
        }
    }

    /** A single double-precision origin and bounded signed 1/256-block offsets. */
    public record Cue(ResourceLocation dimension, UUID owner, int entity, long tick, StudyPath route,
                      Phase phase, Vec3 origin, Vec3 goal, List<Vec3> points, int load, boolean split, Impact impact) {
        void write(FriendlyByteBuf out) {
            out.writeResourceLocation(dimension);
            out.writeUUID(owner);
            out.writeVarInt(entity);
            out.writeVarLong(tick);
            out.writeEnum(route);
            out.writeEnum(phase);
            if (phase == Phase.PASSIVE || phase == Phase.CANCEL || phase == Phase.SKIP) return;
            out.writeDouble(origin.x).writeDouble(origin.y).writeDouble(origin.z);
            offset(out, goal);
            out.writeByte(load);
            out.writeByte(points.size() | (split ? 128 : 0));
            for (Vec3 point : points) offset(out, point);
            out.writeByte((impact.heavy ? 1 : 0) | (impact.burst ? 2 : 0)).writeByte(impact.hand);
            out.writeByte(impact.contacts.size()).writeByte(impact.lines.size() / 2).writeByte(impact.traces.size());
            for (Vec3 point : impact.contacts) offset(out, point);
            for (Vec3 point : impact.lines) offset(out, point);
            for (var t : impact.traces) {
                offset(out, t.start);
                offset(out, t.end);
                out.writeByte(t.ticks);
            }
        }

        private void offset(FriendlyByteBuf out, Vec3 point) {
            out.writeShort((int)Math.round((point.x - origin.x) * 256));
            out.writeShort((int)Math.round((point.y - origin.y) * 256));
            out.writeShort((int)Math.round((point.z - origin.z) * 256));
        }

        static Cue read(FriendlyByteBuf in) {
            var dim = in.readResourceLocation();
            var id = in.readUUID();
            int entity = in.readVarInt();
            long stamp = in.readVarLong();
            var route = in.readEnum(StudyPath.class);
            var phase = in.readEnum(Phase.class);
            if (phase == Phase.PASSIVE || phase == Phase.CANCEL || phase == Phase.SKIP)
                return new Cue(dim, id, entity, stamp, route, phase, Vec3.ZERO, Vec3.ZERO, List.of(), 0, false, Impact.EMPTY);
            Vec3 origin = new Vec3(in.readDouble(), in.readDouble(), in.readDouble());
            if (!valid(origin)) throw new IllegalArgumentException("Invalid awakening origin");
            Vec3 goal = readOffset(in, origin);
            int load = in.readUnsignedByte(), flags = in.readUnsignedByte(), size = flags & 127;
            if (size > MAX_POINTS) throw new IllegalArgumentException("Too many awakening anchors");
            var points = new ArrayList<Vec3>(size);
            for (int i = 0; i < size; ++i) points.add(readOffset(in, origin));
            int weight = in.readUnsignedByte();
            int hand = in.readByte(), hits = in.readUnsignedByte(), edges = in.readUnsignedByte(), marks = in.readUnsignedByte();
            if (weight > 3 || Math.abs(hand) > 1 || Math.max(hits, Math.max(edges, marks)) > StrikeFeedback.LIMIT)
                throw new IllegalArgumentException("Invalid awakening impact");
            var contacts = new ArrayList<Vec3>(hits);
            var lines = new ArrayList<Vec3>(edges * 2);
            var traces = new ArrayList<Trace>(marks);
            for (int i = 0; i < hits; ++i) contacts.add(readOffset(in, origin));
            for (int i = 0; i < edges * 2; ++i) lines.add(readOffset(in, origin));
            for (int i = 0; i < marks; ++i)
                traces.add(new Trace(readOffset(in, origin), readOffset(in, origin), in.readUnsignedByte()));
            var impact = new Impact((weight & 1) != 0, (weight & 2) != 0, hand,
                    List.copyOf(contacts), List.copyOf(lines), List.copyOf(traces));
            return new Cue(dim, id, entity, stamp, route, phase, origin, goal, List.copyOf(points), load, flags >= 128, impact);
        }

        private static Vec3 readOffset(FriendlyByteBuf in, Vec3 origin) {
            var v = origin.add(in.readShort() / 256d, in.readShort() / 256d, in.readShort() / 256d);
            if (v.distanceToSqr(origin) > (MAX_RANGE + .01) * (MAX_RANGE + .01))
                throw new IllegalArgumentException("Awakening anchor out of range");
            return v;
        }
    }
}
