package com.whitecloud233.modid.omniparticles.tuning.client;

import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Error;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Op;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Page;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Reply;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.View;
import com.whitecloud233.modid.omniparticles.tuning.TuningRules;
import com.whitecloud233.modid.omniparticles.tuning.client.TuningEditor.Input;
import java.util.List;

import static com.whitecloud233.modid.omniparticles.tuning.TuningField.*;
import static com.whitecloud233.modid.omniparticles.tuning.TuningRules.*;

/** Exercise UI draft handling without a Minecraft client. */
public final class TuningEditorCheck {
    private static final TuningRules EMPTY = empty(Scope.ROOM);

    public static void main(String[] args) {
        var editor = new TuningEditor();
        expect(editor.locked() && editor.command(Op.APPLY,0) == null, "wait for initial read");
        editor.sent(1, editor.command(Op.READ,0));
        expect(editor.receive(reply(1, EMPTY, 0, true)), "initial read");
        editor.step(DAMAGE, 1);
        editor.mode(WING_GUST);
        expect(editor.snapshot().number(DAMAGE) == 1.05 && !editor.snapshot().enabled("wing_gust"), "one draft for both pages");
        editor.mode(WING_GUST);
        expect(editor.snapshot().enabled("wing_gust"), "follow after off");
        expect(editor.input(WING_GUST,Input.VALUE,0) && !editor.input(WING_GUST,Input.VALUE,.15), "fixed zero; bad step");
        editor.clear(List.of(DAMAGE));
        expect(editor.snapshot().preview(WING_GUST).fixed() && editor.snapshot().number(DAMAGE) == 1, "group clear");
        editor.inherit(WING_GUST);
        expect(!editor.dirty(), "inherit");
        editor.input(DAMAGE,Input.HIGH,.8);
        expect(editor.draft().personal() && !editor.input(DAMAGE,Input.LOW,.85), "auto enable; prevent inversion");
        editor.input(DAMAGE,Input.LOW,.5);
        var room = editor.draft();
        var stash = editor.command(Op.STASH, 1);
        editor.sent(2, stash);
        editor.step(DAMAGE, 1);
        expect(editor.draft().equals(room) && editor.locked(), "pending freeze");
        expect(!editor.receive(reply(99, EMPTY, 1, true)), "ignore another request");
        editor.receive(reply(2, EMPTY, 1, true));
        expect(editor.dirty() && !editor.stale() && editor.command(Op.APPLY,0).roomRevision() == 1, "stash preserves draft, rebases version");
        editor.sent(3, editor.command(Op.APPLY,0));
        editor.receive(reply(3, room, 2, true));
        expect(!editor.dirty() && !editor.stale(), "applied draft");
        editor.select(Scope.PLAYER);
        expect(!editor.input(DECOY_HP,Input.VALUE,20) && !editor.input(DAMAGE,Input.VALUE,.95), "denied");
        editor.step(DAMAGE, -1);
        expect(editor.snapshot().number(DAMAGE) == .8 && editor.dirty(), "clamp into grant");
        editor.select(Scope.ROOM);
        editor.preset(Preset.REDUCED);
        editor.select(Scope.PLAYER);
        expect(editor.snapshot().number(DAMAGE) == .8 && editor.dirty(Scope.ROOM), "independent scopes");
        editor.receive(reply(0, room.togglePersonal(), 3, false));
        expect(editor.dirty() && editor.stale() && editor.command(Op.APPLY,0) == null, "concurrent revocation");
        expect(editor.snapshot().number(DAMAGE) == 1, "masked stale grant");
        expect(!editor.receive(reply(0, room, 2, true)), "ignore older broadcast");
        editor.discard();
        editor.select(Scope.ROOM);
        editor.discard();
        expect(editor.locked() && !editor.dirty(), "non-host room read-only");
        editor.receive(reply(0,room,4,true));
        editor.step(COOLDOWN, 1);
        editor.sent(4,editor.command(Op.APPLY,0));
        expect(editor.timeout() && editor.dirty() && !editor.waiting(), "timeout retains draft");
        editor.sent(5,editor.command(Op.APPLY,0));
        var view = reply(5,room,4,true).view();
        editor.receive(new Reply(5, view, Error.INVALID));
        expect(editor.dirty() && !editor.waiting() && "error.invalid".equals(editor.message()), "negative receipt retains draft");
        System.out.println("Tuning editor drafts and acknowledgement checks passed");
    }

    private static Reply reply(int id, TuningRules room, int revision, boolean host) {
        return new Reply(id, new View(host, new Page(room,revision,false,false,0),
                new Page(empty(Scope.PLAYER),0,false,false,0)), null);
    }
    private static void expect(boolean pass, String detail) { if (!pass) throw new AssertionError(detail); }
}
