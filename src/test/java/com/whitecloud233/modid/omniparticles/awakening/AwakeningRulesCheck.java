package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.awakening.AwakeningElements.Coat;
import com.whitecloud233.modid.omniparticles.awakening.AwakeningFx.*;
import com.whitecloud233.modid.omniparticles.elements.AuraLedger;
import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.Reaction;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import static com.whitecloud233.modid.omniparticles.awakening.CastClock.Action.*;
import static com.whitecloud233.modid.omniparticles.elements.Element.*;

public final class AwakeningRulesCheck {
    private static final UUID OWNER = new UUID(5, 7);
    private static int checks;

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Awakening rules check " + (checks + 1));
        checks++;
    }

    private static void elements(StudyPath path, Element j, Element h, Element fallback) {
        var rules = AwakeningElements.forPath(path);
        var empty = new Coat(null, 0);
        check(rules.select(BASIC, empty, List.of()) == empty);
        check(rules.select(SECONDARY, empty, List.of()).equals(new Coat(j, 1)));
        check(rules.select(PRIMARY, empty, List.of()).equals(new Coat(h, 1)));
        check(rules.select(FINISH, empty, List.of()).equals(new Coat(fallback, 1)));
        for (var element : Element.values()) {
            var free = new Coat(element, .7f);
            check(rules.select(BASIC, free, List.of(j, h)) == free);
            check(rules.select(FINISH, free, List.of(element)) == free);
            check(rules.select(FINISH, free, List.of(j, h)).equals(
                    element == j || element == h ? new Coat(fallback, 1) : free));
        }
    }

    private static void aura() {
        var a = new AuraLedger();
        check(a.reading(0).equals(AuraLedger.Reading.EMPTY));
        a.contact(0, OWNER, STORM);
        check(a.reading(1).until() == 300);
        a.contact(10, OWNER, WATER);
        var pair = a.reading(11);
        check(pair.slots().equals(List.of(STORM, WATER)) && pair.recovery() == 50 && pair.until() > 50);
        check(a.contact(49, OWNER, PULSE).isEmpty() && a.reading(49).equals(pair));
        check(a.contact(50, OWNER, PULSE).size() == 2);
        check(a.reading(50).equals(AuraLedger.Reading.EMPTY) && pair.slots().size() == 2);
    }

    private static void tilt() {
        var home = new Vec3(2, 2, 3);
        var axis = new Vec3(1, 0, 0);
        var tilt = new LatticeTilt(0, Vec3.ZERO, axis, home, null, null);
        check(tilt.point(0).equals(home) && tilt.point(6).y > home.y);
        var face = tilt.point(LatticeTilt.CONTACT);
        check(face.distanceTo(new Vec3(5.55, 2, 3)) < 1e-6);
        check(!tilt.advance(5, tilt.point(5), false) && tilt.advance(9, face, false));
        check(!tilt.advance(10, face, false) && tilt.point(30).equals(face));
        check(tilt.point(40).x < face.x && tilt.point(48).equals(home));
        var next = new LatticeTilt(20, Vec3.ZERO, axis.reverse(), face, tilt, null);
        var wall = new Vec3(1, 2, 3);
        check(next.advance(4, wall, true) && !next.advance(5, wall, true));
        check(next.point(23).equals(wall) && next.point(48).equals(home));
    }

    private static void forecast() {
        var arms = AwakeningElements.forPath(StudyPath.ARMS);
        var first = AwakeningForecast.suggest(arms, null, List.of(WATER), 10, 10, 80, 24);
        check(first.size() == 2 && first.get(0).reaction() == Reaction.ELECTRO_CONDUCT
                && first.get(1).reaction() == Reaction.HYDRO_HAMMER);
        var pair = List.of(STORM, WATER);
        var doubleHit = AwakeningForecast.suggest(arms, WATER, pair, 10, 24, 80, 24);
        check(doubleHit.stream().map(AwakeningForecast.Option::key).toList().equals(
                List.of(AwakeningForecast.Key.PRIMARY, AwakeningForecast.Key.FINISH)));
        check(AwakeningForecast.suggest(arms, STEAM, pair, 10, 25, 80, 24).size() == 2);
        check(AwakeningForecast.suggest(arms, WATER, pair, 10, 24, 80, 80).size() == 1);
        check(AwakeningForecast.suggest(arms, STEAM, pair, 80, 24, 80, -1).isEmpty());
        check(AwakeningForecast.suggest(AwakeningElements.forPath(StudyPath.ECHO), null, pair, 10, 20, 80, 36).isEmpty());
    }

    private static void packet() {
        Vec3 base = new Vec3(-2.5e7, 1024.125, 2.2e7);
        var feedback = new StrikeFeedback();
        feedback.hand = -1;
        feedback.heavy = true;
        feedback.burst = true;
        for (int i = 0; i < 9; i++) {
            var pos = base.add(i / 2, 0, 1);
            feedback.hit(pos);
            feedback.line(base, pos);
        }
        check(feedback.count() == 9 && feedback.contacts().size() == 4 && feedback.lines().size() == 8);
        var trace = new Trace(base, base.add(96, 0, 0), 255);
        var impact = Impact.capture(base, feedback, List.of(trace, new Trace(base, base.add(96, 0, 1), 4)));
        check(impact.traces().equals(List.of(trace)));
        var dimension = ResourceLocation.tryParse("minecraft:overworld");
        var out = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (var phase : Phase.values()) {
                var cue = new Cue(dimension, OWNER, 18, 1099483, StudyPath.LAW, phase, base, base.add(1.31, -1, .5),
                        List.of(base, trace.end()), 255, true, impact);
                cue.write(out);
                var received = Cue.read(out);
                check(!out.isReadable() && received.owner().equals(OWNER) && received.phase() == phase);
                if (phase == Phase.PASSIVE || phase == Phase.SKIP || phase == Phase.CANCEL) {
                    check(received.impact().equals(Impact.EMPTY));
                } else {
                    check(received.impact().equals(impact) && received.split() && received.load() == 255);
                    check(received.points().equals(cue.points()) && received.goal().distanceTo(cue.goal()) < .002);
                }
                out.clear();
            }
            new Cue(dimension, OWNER, 0, 0, StudyPath.ARMS, Phase.STRIKE, base, base,
                    List.of(), 0, false, Impact.EMPTY).write(out);
            out.setByte(out.writerIndex() - 3, 5);
            try {
                Cue.read(out);
                throw new AssertionError("Oversized contact list accepted");
            } catch (IllegalArgumentException expected) {
                check(expected.getMessage().contains("impact"));
            }
        } finally {
            out.release();
        }
        feedback.clear();
        check(feedback.count() == 0 && feedback.first() == null && !feedback.hasLines() && !feedback.heavy && !feedback.burst);
    }

    public static void main(String[] args) {
        elements(StudyPath.ARMS, STORM, PULSE, PULSE);
        elements(StudyPath.MOTION, WATER, STEAM, STEAM);
        elements(StudyPath.LAW, PULSE, AMBER, PULSE);
        elements(StudyPath.CRAFT, AMBER, STORM, STORM);
        elements(StudyPath.BIO, LANTERN, WATER, WATER);
        elements(StudyPath.ECHO, STORM, WATER, WATER);
        aura();
        forecast();
        tilt();
        packet();
        System.out.println("AwakeningRulesCheck OK: " + checks + " checks");
    }
}
