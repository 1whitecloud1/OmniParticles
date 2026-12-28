package com.whitecloud233.modid.omniparticles.awakening;

import java.util.UUID;
import static com.whitecloud233.modid.omniparticles.awakening.CastClock.Action.*;

/** Standalone JDK 17 checks for the actual server input/timer and player hit ledgers. */
public final class AwakeningCheck {
    private static int checks;
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Awakening check " + (checks + 1));
        checks++;
    }

    private static void edges() {
        var c = new CastClock(100, false);
        check(c.finishDelay() == 14 && new CastClock(100, true).finishDelay() == 26);
        check(c.remaining(100) == 2400 && c.ultimateLeft(100) == 0 && c.skillLeft(100) == 0);
        check(c.release(100, true, false) == NONE);
        check(c.press(100, true) == NONE && c.press(105, true) == NONE);
        check(c.held(107) == NONE && c.release(107, true, false) == PRIMARY);
        check(c.release(107, true, false) == NONE && c.skillLeft(107) == 12);
        check(c.tap(118, true) == NONE && c.tap(119, true) == PRIMARY);
        c.refundSkill();
        check(c.skillLeft(119) == 0 && c.tap(119, true) == PRIMARY);
        check(c.press(120, true) == NONE && c.release(128, true, true) == NONE && c.held(129) == NONE);
        check(c.press(130, true) == NONE && c.tap(130, true) == NONE);
        check(c.release(138, true, false) == FINISH && c.held(138) == NONE);
        check(c.ultimateLeft(138) == 200 && c.windupAge(143) == 5 && !c.settle(143));
        check(c.settle(144) && !c.settle(144) && c.ultimateLeft(144) == 194);
        check(c.press(145, true) == NONE && c.held(153) == NONE && c.held(338) == NONE);
        check(c.release(338, true, false) == NONE && c.skillLeft(338) == 0);
        check(c.press(338, true) == NONE && c.held(346) == FINISH && c.held(347) == NONE);
        check(c.release(347, true, false) == NONE && c.settle(352) && c.skillLeft(352) == 0);
    }

    private static void basics() {
        var c = new CastClock(0, true);
        check(c.press(0, false) == SECONDARY && c.release(1, false, false) == NONE);
        check(c.tap(1, true) == PRIMARY && c.secondaryLeft(1) == 11 && c.skillLeft(1) == 12);
        check(c.basic(1, true) == BASIC && c.held(8) == NONE && c.held(9) == NONE);
        check(c.tap(11, false) == NONE && c.tap(12, false) == SECONDARY);
        c.refundSecondary();
        check(c.tap(12, false) == SECONDARY && c.tap(12, true) == NONE);
        c.followUpDash(12);
        check(c.secondaryLeft(12) == 4 && c.tap(15, false) == NONE && c.tap(16, false) == SECONDARY);
        for (int i = 16; i <= 48; i++) {
            var action = i % 4 == 0 ? c.basic(i, true) : c.held(i);
            check(action == (i % 8 == 0 ? BASIC : NONE));
            check(c.held(i) == NONE);
        }
        check(c.basic(52, true) == NONE && c.basic(53, false) == NONE && c.held(56) == NONE);
        check(c.basic(60, true) == BASIC && c.press(60, true) == NONE);
        check(c.basic(64, true) == NONE);
        check(c.held(68) == FINISH && c.held(68) == NONE);
        check(c.release(69, true, false) == NONE && c.press(70, false) == NONE && c.tap(71, true) == NONE);
        check(c.windupAge(85) == 17 && !c.settle(85) && c.settle(86) && c.held(86) == NONE);
        check(c.tap(86, true) == PRIMARY && c.tap(86, false) == SECONDARY && c.basic(86, true) == BASIC);
        c.frenzy(87);
        check(c.combo(87) && c.skillLeft(87) == 0 && c.tap(87, true) == PRIMARY && c.skillLeft(87) == 6);
        check(c.secondaryLeft(87) == 11 && c.basic(87, true) == BASIC && c.held(90) == NONE && c.held(91) == BASIC);
        check(c.held(95) == NONE && c.held(96) == NONE);
        check(c.hunting(186) && !c.combo(187) && !c.hunting(187));
        check(c.tap(187, true) == PRIMARY && c.skillLeft(187) == 12);
    }

    private static void duration(boolean rite) {
        long start = 100, end = start + 2400;
        var clock = new CastClock(start, rite);
        check(clock.advance(start) && !clock.advance(start));
        check(clock.until == end && clock.remaining(start + 600) == 1800 && !clock.expired(start + 600));
        check(clock.basic(start + 1500, true) == BASIC);
        check(clock.remaining(end - 1) == 1 && !clock.expired(end - 1));
        check(clock.remaining(end) == 0 && clock.expired(end) && clock.basic(end, true) == NONE);

        // A confirmed finisher may settle once past expiry. A hold reaching its threshold at expiry cannot start.
        var late = new CastClock(start, rite);
        long hit = end - 1 + (rite ? 18 : 6);
        check(late.press(end - 9, true) == NONE && late.held(end - 1) == FINISH);
        check(late.remaining(end) == hit - end && !late.expired(end) && late.tap(end, false) == NONE);
        check(!late.settle(hit - 1) && late.settle(hit) && late.expired(hit) && !late.settle(hit));
        check(late.remaining(hit) == 0 && late.tap(hit + 1, true) == NONE);
        var tooLate = new CastClock(start, rite);
        check(tooLate.press(end - 8, true) == NONE && tooLate.held(end) == NONE && tooLate.expired(end));

        var repeated = new CastClock(start, rite);
        for (int i = 0; i < 12; i++) {
            long press = start + 200L * i;
            check(repeated.press(press, true) == NONE && repeated.held(press + 7) == NONE);
            check(repeated.held(press + 8) == FINISH && repeated.ultimateLeft(press + 8) == 200);
            check(repeated.release(press + 9, true, false) == NONE && repeated.settle(press + (rite ? 26 : 14)));
        }
        check(repeated.expired(end));
    }

    private static void timing() {
        int steps = 0;
        for (int i = 1; i <= CastClock.LENGTH; i++) steps += CastClock.steps(i);
        check(steps == 3600 && CastClock.ticks(7) == 5);
        int[] delays = {2, 5, 7, 10};
        for (int i = 0; i < 4; i++) check(CastClock.echoDelay(i) == delays[i]);
        check(CastClock.beat(5) == 3 && CastClock.beat(10) == 7 && CastClock.beat(15) == 10 && CastClock.beat(20) == 13);
    }

    private static void playerBudget() {
        var a = new UUID(0, 1);
        var b = new UUID(0, 2);
        var budget = new StrikeBudget(7);
        check(Math.abs(budget.amount(null, 25) - 33) < .001);
        check(budget.amount(a, 48) == 16 && budget.amount(a, 48) == 16); // failed hit doesn't reserve
        float first = budget.amount(a, 8);
        budget.confirm(a, first);
        float second = budget.amount(a, 8);
        check(Math.abs(first + second - 16) < .001 && second < first);
        budget.confirm(a, second);
        check(budget.amount(a, 44) == 0 && budget.amount(b, 44) == 16);
        check(budget.reaction(a, 12) == 0 && budget.reaction(b, 6) == 6 && budget.amount(b, 20) == 10);
        check(budget.reaction(b, Float.NaN) == 0 && budget.reaction(b, -4) == 0 && budget.reaction(b, 18) == 10);
        check(budget.amount(b, 1) == 0 && budget.reaction(b, 2) == 0);
        check(budget.control(a) && !budget.control(a) && budget.control(b));
        check(budget.control(null) && budget.control(null));
        check(new StrikeBudget(-1).amount(null, 48) == 48);
        var exposed = new StrikeBudget(0);
        check(exposed.amount(a, Float.NaN) == 0 && exposed.amount(a, -1) == 0);
        check(exposed.limit(a, 9 * 1.35f) > 12 && exposed.limit(a, 24) == 16);
        exposed.confirm(a, exposed.limit(a, 9 * 1.35f));
        check(Math.abs(exposed.limit(a, 12) - 3.85f) < .001);
        exposed.confirm(a, 23);
        check(exposed.amount(a, 18) == 0 && exposed.reaction(a, 4) == 0);
    }

    public static void main(String[] args) {
        edges();
        basics();
        duration(false);
        duration(true);
        timing();
        playerBudget();
        System.out.println("AwakeningCheck OK: " + checks + " checks");
    }
}
