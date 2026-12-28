package com.whitecloud233.modid.omniparticles.study;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Deterministic trajectory checks at 20 TPS; no world, networking or client required. */
public final class MotionBioCheck {
    private static final Vec3 O = Vec3.ZERO;
    private static int checks;

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
        checks++;
    }

    private static Vec3 point(double x, double y) { return new Vec3(x, y, 0); }

    private static void route() {
        var path = new MotionRoute();
        check(path.observe("cube", O, 1, false) == null, "no instant tunnel");
        check(path.observe("cube", point(1.99, 0), 2, false) == null, "short tunnel");
        check("tunnel".equals(path.observe("cube", point(2, 0), 3, false)), "two-block tunnel");
        path.observe("paper", O, 4, true);
        check(path.observe("paper", point(2.5, 0), 5, true) == null, "short glide");
        path.observe("", point(3, 0), 6, true);
        check(path.observe("paper", point(4, 0), 7, true) == null, "interrupted glide");
        check(path.observe("paper", point(9, 0), 8, true) == null, "large discontinuity");
        check(path.observe("paper", O, 15, true) == null, "tick gap resets measurement");
        Vec3 glide = point(4, 0), climb = point(4, 3);
        check("soar".equals(path.observe("paper", glide, 16, true)), "four-block glide");
        path.observe("ribbon", glide, 17, true);
        check(path.observe("ribbon", point(4, 2.99), 18, true) == null, "short climb");
        check("climb".equals(path.observe("ribbon", climb, 19, true)), "three-block climb");
        path.roll(true, climb, 20, false);
        path.roll(true, point(7, 3), 21, false);
        path.roll(true, point(5, 3), 22, false);
        check(!path.roll(false, point(6, 3), 23, false), "must land to stop");
        check(path.roll(false, point(6, 3), 24, true), "six blocks along bent route");
        check(!path.roll(false, point(6, 3), 25, true), "stop consumed once");
        check(path.remaining() == 3 && path.next().equals(climb), "reverse starts at climb");
        check(!path.visit(glide, true) && path.remaining() == 3, "cannot skip climb");
        check(!path.visit(point(5.5, 3), false) && path.next().equals(glide), "inclusive 1.5-block marker");
        check(!path.visit(glide, false) && path.next().equals(O), "glide before start");
        check(!path.visit(O, false) && path.remaining() == 1, "airborne return rejected");
        check(path.visit(O, true) && path.next() == null && !path.visit(O, true), "one grounded return");
        path.observe("paper", O, 30, true);
        path.observe("paper", glide, 31, true);
        path.observe("paper", point(8, 0), 32, true);
        check(!path.expire(1230) && path.expire(1231), "second glide cannot refresh original 60 s");
        path.roll(true, O, 1300, false);
        path.roll(true, point(5, 0), 1301, false);
        check(!path.roll(false, point(5.99, 0), 1302, true), "short roll rejected");
        path.roll(true, O, 1310, false);
        path.roll(true, point(4, 0), 1311, false);
        check(!path.roll(false, point(6, 0), 1322, true), "landing too late");
        path.roll(true, O, 1400, false);
        path.roll(true, point(8, 0), 1401, false);
        check(!path.roll(false, point(9, 0), 1402, true), "jumped roll rejected");
    }

    private static void trailAndGrip() {
        var track = new MotionRoute();
        var marks = List.of(O, point(3, 0), point(6, 0));
        check(track.trail(marks, "human", O) == null, "wrong body");
        check(track.trail(marks, "paper", point(1.31, 0)) == null, "outside marker");
        check("trail_paper".equals(track.trail(marks, "paper", O)), "first marker");
        check(track.trail(marks, "ribbon", O) == null, "cannot switch body on same marker");
        check("trail_ribbon".equals(track.trail(marks, "ribbon", point(3, 0))), "second marker");
        check("trail_ball".equals(track.trail(marks, "ball", point(6, 0))), "third marker");
        check(track.trail(List.of(), "paper", O) == null, "drill ended");
        check("trail_paper".equals(track.trail(marks, "paper", O)), "new placement can be used");
        var grip = new MotionGrip();
        check(!grip.contact(Direction.NORTH, O, true, 3), "first contact");
        check(!grip.contact(Direction.NORTH, point(1, 0), true, 4), "same wall");
        check(!grip.contact(Direction.WEST, point(1, 0), false, 5), "new wall not settled");
        check(grip.contact(Direction.WEST, point(1, 0), true, 6) && !grip.available(6), "stable second wall");
        check(!grip.contact(Direction.WEST, point(1, 0), true, 7), "settle only once");
        grip = new MotionGrip();
        grip.contact(Direction.NORTH, O, true, 10);
        check(!grip.contact(Direction.EAST, point(.6, 0), true, 11), "corner requires over 0.6 blocks");
        check(grip.available(110) && !grip.available(111), "five-second grip deadline");
        check(!grip.contact(Direction.SOUTH, point(2, 0), true, 111), "late wall");
    }

    private static void terrain() {
        var run = new BioCourse(O, 7, true);
        check(run.practicing(1206) && !run.practicing(1207), "manual course deadline");
        check(!new BioCourse(O, 7, false).practicing(8), "automatic course leaves shore preference alone");
        check(run.advance(point(3, 0), true, false) == null, "land first");
        check(run.advance(point(2.99, 0), false, true) == null, "short walk");
        check("dry_goal".equals(run.advance(point(3, 0), false, true)), "three blocks on land");
        run.advance(point(8, 0), false, true);
        check(run.advance(point(9.99, 0), true, false) == null, "bank resets swim start");
        check("wet_goal".equals(run.advance(point(10, 0), true, false)), "two-block swim");
        check(run.advance(point(11, 1), false, false) == null, "must land after swimming");
        check(run.advance(point(11, .99), false, true) == null, "height threshold");
        check("high_goal".equals(run.advance(point(11, -1), false, true)), "downward step counts");
        check(run.advance(point(11, 1), false, true) == null, "finished once");
    }

    private static void animals() {
        for (String key : List.of("chicken", "parrot")) check(Trait.source(key) == Trait.GLIDE, key);
        for (String key : List.of("rabbit", "frog", "goat")) check(Trait.source(key) == Trait.LEAP, key);
        for (String key : List.of("cod", "salmon", "tropicalfish", "tropical_fish", "pufferfish", "dolphin", "turtle", "axolotl"))
            check(Trait.source(key) == Trait.SWIM, key);
        for (String key : List.of("cow", "pig", "sheep", "cat", "wolf", "horse", "donkey", "bee", "fox"))
            check(Trait.observable(key) && Trait.source(key) == null, "watch only: " + key);
        check(!Trait.observable("player") && !Trait.observable(null) && !Trait.observable("other:chicken"), "no unknown animals");
        check(Trait.find("soar") == null && Trait.find("swim") == Trait.SWIM, "only organ names are selectable");
    }

    private static void traitMovement() {
        var m = new TraitMotion(Trait.GLIDE, O);
        check(!m.reproduced(point(0, 1), false, false, 1), "gain height before gliding");
        check(!m.reproduced(point(0, .46), false, false, -.54), "glide short of mark");
        check(!m.reproduced(point(0, .4), false, false, .05), "ascending cannot prove glide");
        check(m.reproduced(point(0, .4), false, false, -.1), "measure glide from apex");
        check(!m.reproduced(point(0, 0), false, true, -.4), "cannot reproduce on ground");
        m = new TraitMotion(Trait.LEAP, O);
        check(!m.reproduced(point(0, 2), false, true, 2), "step not an animal jump");
        check(!m.reproduced(point(0, 2.54), false, false, .54), "animal jump too low");
        check(m.reproduced(point(0, 2.56), false, false, .02), "leap from last grounded position");
        m = new TraitMotion(Trait.SWIM, O);
        check(!m.reproduced(point(5, 2), false, true, 0), "dry walking is not swimming");
        check(!m.reproduced(point(6.74, 4), true, false, 2), "water depth does not count as distance");
        check(m.reproduced(point(6.75, 4), true, false, 0), "1.75-block animal swim");
        m = new TraitMotion(Trait.SWIM, O);
        check(!m.adapted(point(1.5, 0), false, true) && !m.adapted(point(1.49, 0), true, false), "grafted swim needs water and 1.5 blocks");
        check(m.adapted(point(1.5, 0), true, false), "grafted swim");
        m = new TraitMotion(Trait.GLIDE, O);
        check(!m.adapted(point(0, -.55), false, false), "grafted glide must land");
        check(m.adapted(point(0, -.55), false, true), "grafted glide landing");
        m = new TraitMotion(Trait.LEAP, O);
        check(!m.adapted(point(2, .69), false, false) && !m.adapted(point(2, 0), false, true), "must rise .7 for leap");
        check(!m.adapted(point(2, .7), false, false), "no midair leap completion");
        check(!m.adapted(point(1.49, .49), false, true), "requires distance or height");
        check(m.adapted(point(1.5, 0), false, true) && m.adapted(point(0, .5), false, true), "two valid landings");
        Vec3 forward = point(1, 0), falling = new Vec3(.12, -.7, .23);
        check(TraitMotion.velocity(Trait.LEAP, forward, O, false).equals(point(.32, .55)), "ordinary leap");
        check(TraitMotion.velocity(Trait.LEAP, forward, O, true).equals(point(.32, .66)), "boosted leap");
        check(TraitMotion.velocity(Trait.SWIM, forward, O, false).equals(point(.42, 0)), "ordinary swim");
        check(TraitMotion.velocity(Trait.SWIM, forward, O, true).equals(point(.55, 0)), "boosted swim");
        check(TraitMotion.velocity(Trait.GLIDE, O, falling, false).equals(new Vec3(.12, -.11, .23)), "preserve horizontal glide velocity");
        check(TraitMotion.velocity(Trait.GLIDE, O, falling, true).equals(new Vec3(.12, -.07, .23)), "boosted glide");
        check(TraitMotion.velocity(Trait.GLIDE, O, point(0, -.06), true).equals(point(0, -.06)), "never accelerate a slow fall");
    }

    public static void main(String[] args) {
        route();
        trailAndGrip();
        terrain();
        animals();
        traitMovement();
        System.out.println("MotionBioCheck passed: " + checks + " assertions");
    }
}
