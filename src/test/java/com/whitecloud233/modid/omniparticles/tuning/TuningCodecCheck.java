package com.whitecloud233.modid.omniparticles.tuning;

import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Edit;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Error;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Op;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Reply;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.View;
import io.netty.buffer.Unpooled;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;

import static com.whitecloud233.modid.omniparticles.tuning.TuningField.*;
import static com.whitecloud233.modid.omniparticles.tuning.TuningRules.*;

/** Standalone on the mapped Forge classpath. No world, registry bootstrap or network connection. */
public final class TuningCodecCheck {
    public static void main(String[] args) {
        var room = empty(Scope.ROOM).preset(Preset.PRACTICE);
        var player = empty(Scope.PLAYER);
        for (var field : ALL) {
            room = room.grant(field,Bounds.full(field)).set(field,Value.fixed(field.high));
            player = player.set(field,Value.fixed(field.low));
        }
        room = room.set(WING_RAIN,Value.OFF).set(AWAKE_ARMS,Value.FOLLOW);
        var roomRecord = new TuningRecord(41,room,empty(Scope.ROOM),Map.of(1,room,3,room.togglePersonal()),false);
        var playerRecord = new TuningRecord(4,player,null,Map.of(2,player),false);
        for (var record : new TuningRecord[]{roomRecord,playerRecord}) {
            var scope = record.current().scope();
            var tag = TuningTags.write(record);
            expect(record.equals(TuningTags.read(tag,scope)), "round-trip: " + scope);
            var bad = tag.copy();
            bad.getCompound("current").getCompound("values").putDouble("damage",Double.NaN);
            expect(TuningTags.read(bad,scope).readonly(), "non-finite");
            expect(TuningTags.read(tag, scope == Scope.ROOM ? Scope.PLAYER : Scope.ROOM).readonly(), "scope mismatch");
            bad = tag.copy();
            bad.getCompound("saved").put("4",tag.getCompound("current"));
            expect(TuningTags.read(bad,scope).readonly(), "unknown slot");
            bad = tag.copy();
            bad.putInt("schema", 2);
            expect(TuningTags.read(bad,scope).readonly(), "future schema");
            if (scope == Scope.ROOM) {
                var unreadable = new TuningData(bad);
                expect(!unreadable.isDirty() && unreadable.save(new net.minecraft.nbt.CompoundTag(), null).equals(bad),
                        "unreadable world data retained verbatim");
                expect(new TuningData(tag).save(new net.minecraft.nbt.CompoundTag(), null).equals(tag), "world save round-trip");
            }
            bad = tag.copy();
            bad.getCompound("current").getCompound("values").putString("unknown_key","follow");
            expect(TuningTags.read(bad,scope).readonly(), "unknown key");
            bad = tag.copy();
            bad.getCompound("current").getCompound("values").putInt("damage", 0);
            expect(TuningTags.read(bad,scope).readonly(), "wrong tag type");
        }
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (var edit : new Edit[]{Edit.read(),new Edit(Scope.ROOM,41,0,Op.STASH,3,room),
                    new Edit(Scope.PLAYER,41,4,Op.APPLY,0,player), new Edit(Scope.PLAYER,41,4,Op.LOAD,2,null)}) {
                TuningCodec.writeEdit(edit,buf);
                expect(buf.readableBytes() < 1300 && edit.equals(TuningCodec.readEdit(buf)), "bounded request");
            }
            var reply = new Reply(84,new View(true,roomRecord.page(true),playerRecord.page(true)), Error.STALE);
            TuningCodec.writeReply(reply,buf);
            expect(reply.equals(TuningCodec.readReply(buf)) && !buf.isReadable(), "reply round-trip");
            TuningCodec.writeEdit(Edit.read(),buf);
            buf.writeByte(1);
            reject(buf);
            // Write deliberately untrusted drafts directly instead of going through the checked page constructor.
            header(buf, 2);
            for (int i = 0; i < 2; i++) buf.writeByte(DAMAGE.ordinal()).writeByte(Mode.FIXED.ordinal()).writeDouble(1);
            reject(buf);
            header(buf, 1);
            buf.writeByte(DECOY.ordinal()).writeByte(Mode.OFF.ordinal());
            reject(buf);
            header(buf, 1);
            buf.writeByte(DECOY.ordinal()).writeByte(Mode.FIXED.ordinal()).writeDouble(.01);
            reject(buf);
            header(buf, 1);
            buf.writeByte(255);
            reject(buf);
            header(buf, 255);
            reject(buf);
        } finally { buf.release(); }
        System.out.println("Tuning NBT and packet checks passed");
    }

    private static void header(FriendlyByteBuf buf, int count) {
        buf.writeByte(Scope.PLAYER.ordinal()).writeInt(41).writeInt(4).writeByte(Op.APPLY.ordinal()).writeByte(0).writeByte(count);
    }
    private static void reject(FriendlyByteBuf buf) {
        try { TuningCodec.readEdit(buf); } catch (IllegalArgumentException | IndexOutOfBoundsException expected) {
            buf.clear();
            return;
        }
        throw new AssertionError("Invalid edit was accepted");
    }
    private static void expect(boolean pass, String detail) { if (!pass) throw new AssertionError(detail); }
}
