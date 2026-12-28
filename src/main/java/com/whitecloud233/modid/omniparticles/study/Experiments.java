package com.whitecloud233.modid.omniparticles.study;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Objects;
import net.minecraft.world.phys.Vec3;

/** One owner's in-flight sequences. A later step cannot extend the original deadline. */
final class Experiments {
    record Fact(String event, String subject, String technique, Vec3 position, Vec3 direction, boolean practice) {}
    record Progress(int step, long until) {
        static final Progress EMPTY = new Progress(0, 0);
    }
    private record Attempt(int rank, long until, ArrayList<Fact> facts) {}
    private final EnumMap<StudyPath, Attempt> attempts = new EnumMap<>(StudyPath.class);

    void reset(StudyPath path) { attempts.remove(path); }

    private Attempt current(StudyPath path, int rank, long now) {
        var row = attempts.get(path);
        if (row != null && (row.until <= now || row.rank != rank)) {
            reset(path);
            return null;
        }
        return row;
    }

    Progress progress(StudyPath path, int rank, long now) {
        var row = current(path, rank, now);
        return row == null ? Progress.EMPTY : new Progress(row.facts.size(), row.until);
    }

    boolean accept(StudyPath path, int rank, boolean main, Fact fact, long now) {
        if (rank >= 3 && !main) return false;
        var course = path.course(rank);
        if (!course.contains(fact.event)) return false;
        var row = current(path, rank, now);
        String first = course.get(0);
        if (row != null) {
            int step = row.facts.size();
            if (fact.event.equals(course.get(step))) {
                if (!compatible(path, rank, row.facts, fact)) return false;
            } else {
                if (!fact.event.equals(first) || first.equals("incident") || first.equals("soar")) return false;
                if (path == StudyPath.ARMS && step > 1 && Objects.equals(row.facts.get(0).subject, fact.subject)) return false;
                row = null;
            }
        }
        if (row == null) {
            if (!fact.event.equals(first)) return false;
            row = new Attempt(rank, now + path.window(rank), new ArrayList<>(course.size()));
            attempts.put(path, row);
        }
        row.facts.add(fact);
        if (row.facts.size() != course.size()) return false;
        reset(path);
        return true;
    }

    private static boolean compatible(StudyPath path, int rank, ArrayList<Fact> facts, Fact next) {
        Fact last = facts.get(facts.size() - 1);
        return switch (path) {
            case ECHO, CRAFT -> !last.subject.isEmpty() && last.subject.equals(next.subject);
            case BIO -> !last.event.equals(next.event) || !last.technique.equals(next.technique);
            case LAW -> {
                Vec3 start = facts.get(0).position;
                if (start == null || next.position == null || last.position == null) yield false;
                double d = last.position.distanceToSqr(next.position);
                yield rank == 3 && facts.size() == 2 ? d >= .16 && d <= 64 : start.distanceToSqr(next.position) <= 144;
            }
            case ARMS -> {
                if (rank == 1) yield true;
                if (last.practice != next.practice || next.practice && !last.subject.equals(next.subject)) yield false;
                if (facts.size() != 2) yield true;
                if (last.direction == null || next.direction == null) yield false;
                double dot = last.direction.dot(next.direction);
                yield rank == 3 ? !last.technique.equals(next.technique) && dot < .75 : dot > .45;
            }
            default -> true;
        };
    }
}
