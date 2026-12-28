package com.whitecloud233.modid.omniparticles.growth;

import com.whitecloud233.modid.omniparticles.combat.Mobility;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.combat.PointTransfer;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.mimic.MimicGrowth;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** The only transient preview state is the shown amount. Refused orders never keep a debit. */
final class GrowthOrders {
    private record Offer(int price, long until) {}
    private final GrowthProfile profile;
    private final Map<String, Offer> shown = new HashMap<>();
    private String relay = "";
    private long relayUntil, nextAuto;
    private boolean inMimic;

    GrowthOrders(GrowthProfile profile) { this.profile = profile; }

    void relay(String form, long now) {
        relay = form;
        relayUntil = now + GrowthRules.RELAY_TICKS;
    }

    void changed() {
        relay = "";
        relayUntil = 0;
        shown.clear();
    }

    private int body(ServerPlayer p, MorphState old, String form) {
        if (old.form().equals(form)) return 0;
        if (form.equals("puddle") && p.level().dimension() == Level.NETHER) return -1;
        return GrowthRules.body(form, profile.slots().contains(form), form.equals("puddle") && !Forms.freePuddle(p),
                old.form().equals(relay) && p.level().getGameTime() < relayUntil);
    }

    int preview(ServerPlayer p, String form) {
        if (!profile.known(form)) return -1;
        int value = body(p, MorphSessions.current(p), form);
        if (value > 0 && GrowthRules.BODIES.contains(form)) shown.put(form, new Offer(value, p.level().getGameTime() + 100));
        return value;
    }

    boolean resize(ServerPlayer p, float scale) {
        return available(p, GrowthRules.resize(MorphSessions.current(p).scale(), scale), false);
    }

    boolean preflight(ServerPlayer p, String form, boolean coating) {
        if (BaseForm.byId(form) == null || !Growth.require(p, form)) return false;
        var old = MorphSessions.current(p);
        float scale = BaseForm.byId(old.form()) != null ? old.scale() : 1f;
        if (scale != 1f && !Growth.require(p, scale < 1f ? "small" : "big")) return false;
        int amount = body(p, old, form);
        return quote(p, form, amount, coating ? GrowthRules.COATING : 0);
    }

    private boolean quote(ServerPlayer p, String form, int amount, int extra) {
        if (amount < 0) { Growth.tell(p, "hot"); return false; }
        var offer = shown.get(form);
        if (offer != null && amount > offer.price && p.level().getGameTime() < offer.until) {
            shown.remove(form);
            Growth.tell(p, "changed", amount + extra);
            return false;
        }
        return available(p, amount + extra, false);
    }

    boolean change(ServerPlayer p, MorphState old, MorphState next, BooleanSupplier apply) {
        String form = next.form();
        if (!Growth.require(p, form) || next.scale() != 1f && !Growth.require(p, next.scale() < 1f ? "small" : "big")) return false;
        int amount = body(p, old, form), resize = GrowthRules.resize(old.scale(), next.scale());
        if (!quote(p, form, amount, resize)) return false;
        if (!pay(p, amount + resize, apply, () -> MorphSessions.current(p).samePose(next))) return false;
        if (old.scale() != next.scale()) {
            if (next.scale() == 2f) profile.record(p, "enlarged");
            if (old.scale() == 2f && next.scale() == 1f && profile.known("enlarged")) profile.record(p, "large");
        }
        return true;
    }

    boolean coat(ServerPlayer p, String pair, BooleanSupplier apply) {
        if (!available(p, GrowthRules.COATING, false) || !pay(p, GrowthRules.COATING, apply, () -> false)) return false;
        if (!profile.known("halo")) {
            String old = profile.data.getString("first_pair");
            if (old.isEmpty()) profile.data.putString("first_pair", pair);
            else if (!pair.equals(old)) profile.record(p, "halo");
        }
        return true;
    }

    boolean allowAuto(ServerPlayer p, String target, int price) {
        return target != null && !target.isEmpty() && GrowthRules.auto(profile.data.getBoolean("allow_auto"),
                profile.slots().contains(target), p.level().getGameTime(), nextAuto, MorphResources.mass(p),
                profile.data.getInt("reserve"), price);
    }

    void spendAuto(ServerPlayer p, String target) {
        if (target != null && !target.isEmpty() && profile.slots().contains(target))
            nextAuto = p.level().getGameTime() + GrowthRules.AUTO_INTERVAL;
    }

    boolean mimic(ServerPlayer p, String target, String kind, boolean automatic, BooleanSupplier apply) {
        if (inMimic || !GrowthRules.validMimic(target, kind)) return false;
        String missing = profile.missing(target, kind);
        if (!missing.isEmpty()) {
            if (!automatic) Growth.tell(p, "require." + missing);
            return false;
        }
        var before = MorphSessions.current(p);
        String oldTarget = before.form(), oldKind = oldTarget;
        if (oldTarget.equals("block") || oldTarget.equals("entity")) {
            var look = MimicGrowth.active(p);
            oldTarget = MimicGrowth.target(look);
            oldKind = MimicGrowth.kind(look);
        }
        int amount = GrowthRules.mimic(oldTarget, oldKind, target, kind, profile.slots().contains(target));
        if (automatic && !allowAuto(p, target, amount) || !available(p, amount, automatic)) return false;
        inMimic = true;
        try {
            // The mimic adapter installs its look inside apply, after we have read the true old identity.
            if (!pay(p, amount, apply, () -> MorphSessions.current(p) != before)) return false;
            if (amount > 0 || !target.equals(oldTarget)) {
                changed();
                if (automatic) spendAuto(p, target);
            }
            return true;
        } finally {
            inMimic = false;
        }
    }

    private static boolean available(ServerPlayer p, int amount, boolean quiet) {
        if (amount == 0) return true;
        if (Mobility.scoutTransferring(p) || PointTransfer.flying(p)) {
            if (!quiet) Growth.tell(p, "busy");
            return false;
        }
        int shortfall = amount - MorphResources.mass(p);
        if (shortfall <= 0) return true;
        if (!quiet) Growth.tell(p, "short", shortfall);
        return false;
    }

    private static boolean pay(ServerPlayer p, int price, BooleanSupplier apply, BooleanSupplier committed) {
        if (price == 0) return apply.getAsBoolean();
        if (!MorphResources.spend(p, price)) return false;
        boolean ok = false;
        try {
            ok = apply.getAsBoolean();
        } catch (RuntimeException failure) {
            // A downstream listener throwing after the authoritative body was written isn't a refund.
            ok = committed.getAsBoolean();
            throw failure;
        } finally {
            if (!ok) MorphResources.refund(p, price);
        }
        if (ok) Growth.tell(p, "paid", price, MorphResources.mass(p));
        return ok;
    }
}
