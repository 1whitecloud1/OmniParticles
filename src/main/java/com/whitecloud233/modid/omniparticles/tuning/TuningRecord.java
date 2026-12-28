package com.whitecloud233.modid.omniparticles.tuning;

import java.util.HashMap;
import java.util.Map;

import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Edit;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Error;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Op;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Page;
import com.whitecloud233.modid.omniparticles.tuning.TuningRules.Scope;

/** A single atomic change to one page, its three slots and its one-step rollback. */
record TuningRecord(int revision, TuningRules current, TuningRules previous,
                    Map<Integer, TuningRules> slots, boolean readonly) {
    TuningRecord {
        if (!TuningProtocol.revision(revision) || previous != null && previous.scope() != current.scope())
            throw new IllegalArgumentException("Bad revision or scope");
        slots.forEach((slot, page) -> {
            if (!TuningProtocol.validSlot(slot) || page.scope() != current.scope())
                throw new IllegalArgumentException("Bad tuning slot");
        });
        slots = Map.copyOf(slots);
    }

    static TuningRecord empty(Scope scope, boolean readonly) {
        return new TuningRecord(0, TuningRules.empty(scope), null, Map.of(), readonly);
    }

    Page page(boolean owner) {
        int mask = 0;
        if (owner) for (int slot : slots.keySet()) mask |= 1 << (slot - 1);
        return new Page(current, revision, readonly, owner && current.scope() == Scope.ROOM && previous != null, mask);
    }

    record Result(TuningRecord changed, Error error) {
        static Result denied(Error error) { return new Result(null, error); }
    }

    static Result edit(TuningRecord room, TuningRecord player, boolean host, Edit edit) {
        if (edit == null || !edit.valid()) return Result.denied(Error.INVALID);
        if (edit.op() == Op.READ) return new Result(null, null);
        boolean shared = edit.scope() == Scope.ROOM;
        if (shared && !host) return Result.denied(Error.HOST);
        TuningRecord target = shared ? room : player;
        if (room.readonly || target.readonly) return Result.denied(Error.READONLY);
        if (edit.roomRevision() != room.revision || !shared && edit.playerRevision() != player.revision)
            return Result.denied(Error.STALE);
        if (edit.op() == Op.UNDO && (!shared || target.previous == null)) return Result.denied(Error.NO_UNDO);
        TuningRules proposed = switch (edit.op()) {
            case LOAD -> target.slots.get(edit.slot());
            case UNDO -> target.previous;
            case APPLY, STASH -> edit.draft();
            default -> target.current;
        };
        if (proposed == null) return Result.denied(Error.EMPTY);
        if (!shared && !room.current.permits(target.current, proposed)) return Result.denied(Error.GRANT);
        var slots = new HashMap<>(target.slots);
        if (edit.op() == Op.STASH || edit.op() == Op.SAVE) {
            slots.put(edit.slot(), proposed);
            proposed = target.current;
        }
        boolean same = proposed.equals(target.current);
        if (same && slots.equals(target.slots)) return new Result(null, null);
        if (!TuningProtocol.revision(target.revision + 1)) return Result.denied(Error.INVALID);
        return new Result(new TuningRecord(target.revision + 1, proposed, same ? target.previous : target.current,
                slots, false), null);
    }
}
