package com.whitecloud233.modid.omniparticles.tuning;

import com.whitecloud233.modid.omniparticles.tuning.TuningRules.Scope;

/** Editor protocol. Clients receive slot occupancy, never anyone else's drafts or saved pages. */
public final class TuningProtocol {
    private TuningProtocol() {}

    public enum Op { READ, APPLY, STASH, SAVE, LOAD, UNDO }
    public enum Error { INVALID, HOST, GRANT, STALE, READONLY, NO_UNDO, EMPTY }

    public record Edit(Scope scope, int roomRevision, int playerRevision, Op op, int slot, TuningRules draft) {
        public static Edit read() { return new Edit(Scope.ROOM, 0, 0, Op.READ, 0, null); }

        boolean valid() {
            if (scope == null || op == null || !revision(roomRevision) || !revision(playerRevision)) return false;
            if (op == Op.LOAD || op == Op.STASH || op == Op.SAVE) {
                if (!validSlot(slot)) return false;
            } else if (slot != 0) return false;
            if (op == Op.APPLY || op == Op.STASH) return draft != null && draft.scope() == scope;
            return draft == null;
        }
    }

    static boolean validSlot(int slot) { return slot >= 1 && slot <= 3; }
    static boolean revision(int revision) { return revision >= 0 && revision < Integer.MAX_VALUE; }

    public record Page(TuningRules current, int revision, boolean readonly, boolean undo, int slots) {
        public boolean saved(int slot) { return (slots & 1 << (slot - 1)) != 0; }
    }

    public record View(boolean host, Page room, Page player) {
        public Page page(Scope scope) { return scope == Scope.ROOM ? room : player; }
    }

    /** Request zero is an unsolicited room update. */
    public record Reply(int request, View view, Error error) {}
}
