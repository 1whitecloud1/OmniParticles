package com.whitecloud233.modid.omniparticles.tuning;

import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Edit;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Error;
import com.whitecloud233.modid.omniparticles.tuning.TuningProtocol.Op;
import java.util.List;
import java.util.Map;

import static com.whitecloud233.modid.omniparticles.tuning.TuningField.*;
import static com.whitecloud233.modid.omniparticles.tuning.TuningRules.*;
import static com.whitecloud233.modid.omniparticles.tuning.TuningRules.Value.*;

/** Standalone, no game bootstrap or test framework. */
public final class TuningRulesCheck {
    private static final TuningRules ROOM = empty(Scope.ROOM), PLAYER = empty(Scope.PLAYER);

    public static void main(String[] args) {
        expect(ALL.size() == 42 && ALL.stream().filter(f -> f.clock).count() == 30, "catalogue");
        for (var field : ALL) {
            expect(byId(field.id) == field && field.valid(field.low) && field.valid(field.high), field.id);
            reject(() -> ROOM.set(field, fixed(field.low - field.step)));
            reject(() -> ROOM.set(field, fixed(field.high + field.step)));
            reject(() -> ROOM.set(field, fixed(field.low + field.step / 2)));
            reject(() -> ROOM.set(field, fixed(Double.NaN)));
            reject(() -> ROOM.grant(field, new Bounds(field.high, field.low)));
            reject(() -> PLAYER.set(field, OFF));
            reject(() -> PLAYER.set(field, FOLLOW));
            if (!field.clock) reject(() -> ROOM.set(field, OFF));
        }
        reject(() -> byId("retired"));
        reject(() -> ROOM.set(COOLDOWN, fixed(Double.POSITIVE_INFINITY)));
        reject(() -> PLAYER.grant(DAMAGE, Bounds.full(DAMAGE)));
        reject(() -> PLAYER.preset(Preset.PRACTICE));
        expect(ROOM.set(DAMAGE, fixed(.1 + .2)).values().get(DAMAGE).equals(fixed(.3)), "canonical decimal");
        timing();
        grants();
        transactions();
        System.out.println("Tuning catalogue, resolution and transactions passed");
    }

    private static void timing() {
        var defaults = new TuningSnapshot(ROOM, null);
        expect(defaults.number(DECOY_SHARE) == 50 && defaults.number(SCOUT_REACH) == 96, "defaults");
        expect(defaults.preview(TOGGLE_MODE).ticks() == 7, "30 to 20 Hz");
        expect(defaults.timing("mixture_burst", 60, .85f).ticks() == 51, "whole combo without float drift");
        for (var field : List.of(DECON_SHATTER, CANNON_METEOR, SINGULARITY_CAST, FEATHER_BARRAGE, PRISM_VOLLEY, CLAW_SLAM))
            expect(defaults.timing(field.id, 80, .55f).ticks() == 62, "half combo: " + field.id);
        expect(defaults.timing("cannon_devour", 100, .55f).ticks() == 100, "non-ultimate");
        var reduced = new TuningSnapshot(ROOM.preset(Preset.REDUCED).set(COOLDOWN, fixed(.55)), null);
        expect(reduced.number(DAMAGE) == .75 && reduced.timing("feather_burst", 12, 1).ticks() == 7, "round up");
        expect(reduced.timing("safe_exit", 50, .55f).ticks() == 50, "untimed move not scaled");
        var practice = new TuningSnapshot(ROOM.preset(Preset.PRACTICE).set(CANNON_METEOR, fixed(9.1))
                .set(CLAW_SLAM, fixed(0)).set(TOGGLE_MODE, OFF), null);
        expect(practice.number(DAMAGE) == 0 && practice.preview(CAMO).ticks() == 0, "practice");
        var fixed = practice.timing("cannon_meteor", 80, .55f);
        expect(fixed.ticks() == 182 && fixed.fixed(), "fixed ignores scales");
        expect(practice.preview(CLAW_SLAM).fixed() && practice.preview(CLAW_SLAM).ticks() == 0 && practice.enabled("claw_slam"), "zero is not off");
        expect(!practice.enabled("halo_mode") && practice.timing("halo_mode", 7, 1).ticks() == -1, "halo alias");
        var custom = ROOM.set(SCOUT_RECALL, OFF).set(SCOUT_TRANSFER, fixed(12)).set(STUDY_AWAKE, fixed(17))
                .set(AWAKE_BIO, fixed(1)).set(AWAKE_CRAFT, FOLLOW).set(COOLDOWN, fixed(3));
        var snap = new TuningSnapshot(custom, null);
        expect(!snap.enabled("scout") && snap.timing("scout", 500, 1).ticks() == 240, "scout variants");
        expect(snap.timing("study_demo", 1200, 1).ticks() == 340 && snap.preview(AWAKE_ECHO).fixed(), "shared fixed");
        expect(snap.preview(AWAKE_BIO).ticks() == 20 && snap.preview(AWAKE_CRAFT).ticks() == 3600, "override and explicit follow");
        expect(snap.timing("study_move", 3000, 1).ticks() == 6000, "duration cap");
        var blocked = new TuningSnapshot(custom.set(STUDY_AWAKE, OFF), null);
        for (var f : ALL) if (f.awakening()) expect(!blocked.enabled(f.id) && blocked.preview(f).disabled(), "shared veto");
        expect(snap.preview(AWAKE_ECHO).ticks() == 340, "live cast snapshot survives edits");
    }

    private static void grants() {
        var host = ROOM.grant(DAMAGE, new Bounds(.5, .8)).grant(DECOY, Bounds.full(DECOY)).set(DECOY, OFF);
        var personal = PLAYER.set(DAMAGE, fixed(.8)).set(DECOY, fixed(0));
        var effective = new TuningSnapshot(host, personal);
        expect(effective.number(DAMAGE) == .8 && !effective.enabled("decoy"), "inclusive grant and veto");
        expect(!host.permits(PLAYER, personal), "off blocks player grant");
        expect(host.permits(personal, personal.clear(List.of(DAMAGE))), "dormant entries may be unchanged");
        expect(!host.permits(personal, personal.set(DAMAGE, fixed(.85))), "out of grant");
        expect(new TuningSnapshot(host.togglePersonal(), personal).number(DAMAGE) == 1, "personal disabled");
        expect(new TuningSnapshot(host.grant(DAMAGE, new Bounds(.5,.75)), personal).number(DAMAGE) == 1, "narrowing masks");
        expect(host.preset(Preset.REDUCED).grants().equals(host.grants()), "preset keeps permissions");
    }

    private static void transactions() {
        var room = TuningRecord.empty(Scope.ROOM, false);
        var player = TuningRecord.empty(Scope.PLAYER, false);
        var page = ROOM.grant(DAMAGE, new Bounds(.5, 1));
        var apply = new Edit(Scope.ROOM, 0, 0, Op.APPLY, 0, page);
        expect(TuningRecord.edit(room, player, false, apply).error() == Error.HOST, "not host");
        expect(TuningRecord.edit(TuningRecord.empty(Scope.ROOM,true), player, true, apply).error() == Error.READONLY, "unreadable");
        room = TuningRecord.edit(room, player, true, apply).changed();
        expect(room.revision() == 1 && room.previous().equals(ROOM), "atomic apply");
        expect(TuningRecord.edit(room, player, true, apply).error() == Error.STALE, "stale room");
        var personal = PLAYER.set(DAMAGE, fixed(.5));
        var save = new Edit(Scope.PLAYER, 1, 0, Op.STASH, 3, personal);
        player = TuningRecord.edit(room, player, false, save).changed();
        expect(player.current().equals(PLAYER) && player.page(true).saved(3) && player.previous() == null, "stash not apply");
        expect(TuningRecord.edit(room, player, false, save).error() == Error.STALE, "stale personal");
        var load = new Edit(Scope.PLAYER, 1, 1, Op.LOAD, 3, null);
        var loaded = TuningRecord.edit(room, player, false, load).changed();
        expect(loaded.current().equals(personal), "load");
        expect(TuningRecord.edit(room, loaded, true, new Edit(Scope.PLAYER,1,2,Op.UNDO,0,null)).error() == Error.NO_UNDO, "no player undo");
        var stash = new Edit(Scope.ROOM, 1, 0, Op.STASH, 1, page.preset(Preset.PRACTICE));
        room = TuningRecord.edit(room, player, true, stash).changed();
        expect(room.page(false).slots() == 0 && room.page(true).saved(1) && room.previous().equals(ROOM), "slot privacy and undo history");
        expect(TuningRecord.edit(room, player, false, load).error() == Error.STALE, "room protects player writes");
        room = TuningRecord.edit(room, player, true, new Edit(Scope.ROOM,2,0,Op.UNDO,0,null)).changed();
        expect(room.current().equals(ROOM) && room.slots().size() == 1, "rollback");
        expect(TuningRecord.edit(room, player, false, new Edit(Scope.PLAYER,3,1,Op.LOAD,3,null)).error() == Error.GRANT, "revalidate old slots");
        expect(TuningRecord.edit(room, player, false, new Edit(Scope.PLAYER,3,1,Op.STASH,2,personal)).error() == Error.GRANT, "revalidate stash");
        expect(TuningRecord.edit(room, player, true, new Edit(Scope.ROOM,3,0,Op.LOAD,2,null)).error() == Error.EMPTY, "empty slot");
        expect(TuningRecord.edit(room, player, true, new Edit(Scope.ROOM,3,0,Op.SAVE,4,null)).error() == Error.INVALID, "unknown slot");
        expect(TuningRecord.edit(room, player, true, new Edit(Scope.ROOM,3,0,Op.APPLY,0,ROOM)).changed() == null, "no-op");
        var full = new TuningRecord(Integer.MAX_VALUE - 1, ROOM, null, Map.of(), false);
        expect(TuningRecord.edit(full, player, true, new Edit(Scope.ROOM,full.revision(),0,Op.APPLY,0,page)).error() == Error.INVALID, "revision overflow");
    }

    private static void reject(Runnable op) {
        try { op.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Invalid value was accepted");
    }
    private static void expect(boolean pass, String detail) { if (!pass) throw new AssertionError(detail); }
}
