package com.whitecloud233.modid.omniparticles.tuning.client;

import com.whitecloud233.modid.omniparticles.tuning.TuningField;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Edit;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Op;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Reply;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.View;
import com.whitecloud233.modid.omniparticles.tuning.TuningRules;
import com.whitecloud233.modid.omniparticles.tuning.TuningSnapshot;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

import static com.whitecloud233.modid.omniparticles.tuning.TuningRules.*;

/** Two local drafts, one outstanding transaction. No GUI objects or world state are retained here. */
final class TuningEditor {
    enum Input { VALUE, LOW, HIGH }
    private record Version(int room, int player) {}
    private record Pending(int id, Edit edit) {}
    private final EnumMap<Scope, TuningRules> drafts = new EnumMap<>(Scope.class);
    private final EnumMap<Scope, Version> bases = new EnumMap<>(Scope.class);
    private Pending pending;
    private View book;
    private Scope scope = Scope.ROOM;
    private String message;

    View book() { return book; }
    Scope scope() { return scope; }
    void select(Scope next) { scope = next; message = null; }
    boolean room() { return scope == Scope.ROOM; }
    boolean waiting() { return pending != null; }
    TuningRules draft() { return drafts.get(scope); }
    String message() { return message; }

    private Version version(Scope page) {
        return new Version(book.room().revision(), page == Scope.PLAYER ? book.player().revision() : 0);
    }

    boolean dirty(Scope page) { return book != null && !book.page(page).current().equals(drafts.get(page)); }
    boolean dirty() { return dirty(scope); }
    boolean stale() { return book != null && !version(scope).equals(bases.get(scope)); }
    boolean readonly() { return book == null || book.room().readonly() || book.page(scope).readonly(); }
    boolean locked() { return waiting() || readonly() || stale() || room() && !book.host(); }

    private void reset(Scope page) {
        drafts.put(page, book.page(page).current());
        bases.put(page, version(page));
    }

    void discard() {
        if (book != null && !waiting()) reset(scope);
        message = null;
    }

    Edit command(Op op, int slot) {
        if (waiting()) return null;
        if (op == Op.READ) return Edit.read();
        if (locked()) return null;
        var base = bases.get(scope);
        return new Edit(scope, base.room, base.player, op, slot, op == Op.APPLY || op == Op.STASH ? draft() : null);
    }

    void sent(int id, Edit edit) { pending = new Pending(id, edit); }

    boolean timeout() {
        boolean refresh = waiting() && pending.edit.op() != Op.READ;
        pending = null;
        message = "timeout";
        return refresh;
    }

    boolean receive(Reply reply) {
        if (reply.request() != 0 && (!waiting() || pending.id != reply.request())) return false;
        var next = reply.view();
        if (book != null && (next.room().revision() < book.room().revision() ||
                next.player().revision() < book.player().revision())) return false;
        var dirtyRoom = dirty(Scope.ROOM);
        var dirtyPlayer = dirty(Scope.PLAYER);
        Edit settled = reply.request() == 0 ? null : pending.edit;
        book = next;
        if (settled != null) {
            pending = null;
            if (reply.error() != null) message = "error." + reply.error().name().toLowerCase(Locale.ROOT);
            else if (settled.op() != Op.READ) {
                var page = settled.scope();
                if (settled.op() == Op.STASH || settled.op() == Op.SAVE) {
                    // A successful slot write increments the revision without replacing the working draft.
                    bases.put(page, version(page));
                    message = "stashed";
                } else {
                    reset(page);
                    message = "applied";
                }
            }
        }
        if (!dirtyRoom || !dirty(Scope.ROOM)) reset(Scope.ROOM);
        if (!dirtyPlayer || !dirty(Scope.PLAYER)) reset(Scope.PLAYER);
        return true;
    }

    TuningSnapshot snapshot() {
        return room() ? new TuningSnapshot(draft(), null) : new TuningSnapshot(book.room().current(), draft());
    }

    Bounds limits(TuningField field) {
        return room() ? Bounds.full(field) : book.room().current().limits(field);
    }

    private Bounds grant(TuningField field) { return draft().grants().getOrDefault(field, Bounds.full(field)); }

    Bounds limits(TuningField field, Input input) {
        return switch (input) {
            case VALUE -> limits(field);
            case LOW -> new Bounds(field.low, grant(field).high());
            case HIGH -> new Bounds(grant(field).low(), field.high);
        };
    }

    double current(TuningField field, Input input) {
        if (input == Input.LOW) return grant(field).low();
        if (input == Input.HIGH) return grant(field).high();
        var snapshot = snapshot();
        if (!field.clock) return snapshot.number(field);
        var timing = snapshot.preview(field);
        return timing.disabled() ? field.base : timing.ticks() / 20.;
    }

    private void update(TuningRules rules) {
        if (!locked()) {
            drafts.put(scope, rules);
            message = null;
        }
    }

    boolean input(TuningField field, Input input, double value) {
        if (locked() || !room() && input != Input.VALUE) return false;
        var bounds = limits(field, input);
        if (bounds == null || !bounds.contains(value) || !field.valid(value)) return false;
        update(switch (input) {
            case VALUE -> draft().set(field, Value.fixed(value));
            case LOW -> draft().grant(field, new Bounds(value, bounds.high()));
            case HIGH -> draft().grant(field, new Bounds(bounds.low(), value));
        });
        return true;
    }

    void step(TuningField field, int delta) {
        var range = limits(field);
        if (locked() || range == null) return;
        double value = field.snap(current(field, Input.VALUE) + field.step * delta);
        input(field, Input.VALUE, Math.max(range.low(), Math.min(range.high(), value)));
    }

    void mode(TuningField field) {
        if (room() && field.clock)
            update(draft().set(field, snapshot().preview(field).mode() == Mode.FOLLOW ? Value.OFF : Value.FOLLOW));
    }

    void inherit(TuningField field) { clear(List.of(field)); }
    void clear(Collection<TuningField> fields) { update(draft().clear(fields)); }
    void preset(Preset preset) { if (room()) update(draft().preset(preset)); }
    void toggle() { if (room()) update(draft().togglePersonal()); }
    void allow(TuningField field, boolean full) {
        if (room()) update(draft().grant(field, full ? Bounds.full(field) : null));
    }
}
