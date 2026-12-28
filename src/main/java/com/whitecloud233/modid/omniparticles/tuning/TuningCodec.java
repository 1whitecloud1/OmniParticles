package com.whitecloud233.modid.omniparticles.tuning;

import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Edit;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Error;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Op;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Page;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Reply;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.View;
import java.util.EnumMap;
import net.minecraft.network.FriendlyByteBuf;

import static com.whitecloud233.modid.omniparticles.tuning.TuningRules.*;

/** Protocol v1 uses one-byte catalogue indices and bounded sparse maps, never arbitrary NBT. */
final class TuningCodec {
    private TuningCodec() {}

    static void writeEdit(Edit edit, FriendlyByteBuf out) {
        out.writeByte(edit.scope().ordinal()).writeInt(edit.roomRevision()).writeInt(edit.playerRevision());
        out.writeByte(edit.op().ordinal()).writeByte(edit.slot());
        if (edit.draft() != null) writeRules(edit.draft(), out);
    }

    static Edit readEdit(FriendlyByteBuf in) {
        Scope scope = Scope.values()[in.readUnsignedByte()];
        int room = in.readInt(), player = in.readInt();
        Op op = Op.values()[in.readUnsignedByte()];
        int slot = in.readUnsignedByte();
        var draft = op == Op.APPLY || op == Op.STASH ? readRules(scope, in) : null;
        var edit = new Edit(scope, room, player, op, slot, draft);
        if (in.isReadable() || !edit.valid()) throw new IllegalArgumentException("Invalid edit");
        return edit;
    }

    static void writeReply(Reply reply, FriendlyByteBuf out) {
        out.writeInt(reply.request()).writeByte(reply.error() == null ? 0 : 1 + reply.error().ordinal());
        out.writeBoolean(reply.view().host());
        writePage(reply.view().room(), out);
        writePage(reply.view().player(), out);
    }

    static Reply readReply(FriendlyByteBuf in) {
        int request = in.readInt(), code = in.readUnsignedByte();
        var view = new View(in.readBoolean(), readPage(Scope.ROOM, in), readPage(Scope.PLAYER, in));
        return new Reply(request, view, code == 0 ? null : Error.values()[code - 1]);
    }

    private static void writePage(Page page, FriendlyByteBuf out) {
        out.writeInt(page.revision()).writeBoolean(page.readonly()).writeBoolean(page.undo()).writeByte(page.slots());
        writeRules(page.current(), out);
    }

    private static Page readPage(Scope scope, FriendlyByteBuf in) {
        int revision = in.readInt();
        boolean readonly = in.readBoolean(), undo = in.readBoolean();
        int slots = in.readUnsignedByte();
        return new Page(readRules(scope, in), revision, readonly, undo, slots);
    }

    private static void writeRules(TuningRules rules, FriendlyByteBuf out) {
        if (rules.scope() == Scope.ROOM) {
            out.writeByte(rules.preset().ordinal()).writeBoolean(rules.personal()).writeByte(rules.grants().size());
            rules.grants().forEach((field, range) -> out.writeByte(field.ordinal()).writeDouble(range.low()).writeDouble(range.high()));
        }
        out.writeByte(rules.values().size());
        rules.values().forEach((field, value) -> {
            out.writeByte(field.ordinal()).writeByte(value.mode().ordinal());
            if (value.mode() == Mode.FIXED) out.writeDouble(value.amount());
        });
    }

    private static int count(FriendlyByteBuf in) {
        int count = in.readUnsignedByte();
        if (count > TuningField.ALL.size()) throw new IllegalArgumentException("Too many fields");
        return count;
    }

    private static TuningRules readRules(Scope scope, FriendlyByteBuf in) {
        var preset = Preset.SURVIVAL;
        boolean personal = false;
        var grants = new EnumMap<TuningField, Bounds>(TuningField.class);
        if (scope == Scope.ROOM) {
            preset = Preset.values()[in.readUnsignedByte()];
            int option = in.readUnsignedByte();
            if (option > 1) throw new IllegalArgumentException("Unknown option");
            personal = option != 0;
            for (int n = count(in); n > 0; n--) {
                var field = TuningField.ALL.get(in.readUnsignedByte());
                if (grants.put(field, new Bounds(in.readDouble(), in.readDouble())) != null)
                    throw new IllegalArgumentException("Duplicate grant");
            }
        }
        var values = new EnumMap<TuningField, Value>(TuningField.class);
        for (int n = count(in); n > 0; n--) {
            var field = TuningField.ALL.get(in.readUnsignedByte());
            var value = switch (Mode.values()[in.readUnsignedByte()]) {
                case FIXED -> Value.fixed(in.readDouble());
                case FOLLOW -> Value.FOLLOW;
                case OFF -> Value.OFF;
            };
            if (values.put(field, value) != null) throw new IllegalArgumentException("Duplicate override");
        }
        return new TuningRules(scope, preset, personal, values, grants);
    }
}
