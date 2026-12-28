package com.whitecloud233.modid.omniparticles.tuning;

import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Edit;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.View;
import com.whitecloud233.modid.omniparticles.tuning.TuningRules.Scope;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/** Room authority is dimension-independent. Personal pages follow the Forge persisted player tag. */
final class TuningData extends SavedData {
    private static final String WORLD = "omniparticles_tuning";
    private static final String PERSONAL = "omniparticles:tuning";
    private TuningRecord room;
    private final CompoundTag unreadable;
    private TuningSnapshot shared;
    private final Map<ServerPlayer, Personal> players = new WeakHashMap<>();

    private static final class Personal {
        TuningRecord record;
        TuningSnapshot snapshot;

        Personal(ServerPlayer owner) {
            record = TuningTags.read(PlayerRecords.read(owner).get(PERSONAL), Scope.PLAYER);
        }
    }

    static TuningData of(ServerPlayer player) {
        return player.serverLevel().getServer().overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(() -> new TuningData(null), (tag, registries) -> new TuningData(tag), null), WORLD);
    }

    TuningData(CompoundTag tag) {
        room = TuningTags.read(tag, Scope.ROOM);
        unreadable = room.readonly() ? tag.copy() : null;
        shared = new TuningSnapshot(room.current(), null);
    }

    @Override public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        return tag.merge(unreadable != null ? unreadable : TuningTags.write(room));
    }

    private Personal personal(ServerPlayer player) { return players.computeIfAbsent(player, Personal::new); }

    TuningSnapshot snapshot(ServerPlayer player) {
        if (!room.current().personal()) return shared;
        var data = personal(player);
        if (data.snapshot == null) data.snapshot = new TuningSnapshot(room.current(), data.record.current());
        return data.snapshot;
    }

    View view(ServerPlayer player) {
        boolean host = RoomRules.host(player);
        return new View(host, room.page(host), personal(player).record.page(true));
    }

    TuningRecord.Result change(ServerPlayer player, Edit edit) {
        var data = personal(player);
        var result = TuningRecord.edit(room, data.record, RoomRules.host(player), edit);
        if (result.changed() == null) return result;
        if (edit.scope() == Scope.ROOM) {
            room = result.changed();
            shared = new TuningSnapshot(room.current(), null);
            players.values().forEach(p -> p.snapshot = null);
            setDirty();
        } else {
            PlayerRecords.edit(player).put(PERSONAL, TuningTags.write(result.changed()));
            data.record = result.changed();
            data.snapshot = null;
        }
        return result;
    }
}
