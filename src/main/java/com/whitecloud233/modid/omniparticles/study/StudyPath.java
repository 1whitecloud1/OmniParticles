package com.whitecloud233.modid.omniparticles.study;

import java.util.Arrays;
import java.util.List;

/** Ordered experiment evidence, independent of the UI and of the Minecraft clock. */
public enum StudyPath {
    ARMS("arms", 20, 272,
            "peel", "armored main_hit", "guard counter", "peel weapon weapon", "break guard retaliate"),
    MOTION("motion", 20, 0,
            "tunnel roll_stop", "soar climb", "second_wall", "trail_paper trail_ribbon trail_ball",
            "soar climb roll_stop retraced"),
    LAW("law", 20, 272,
            "rail_turn", "received", "slide", "incident received slide", "received slide organ_turn"),
    CRAFT("craft", 12, 576,
            "stored withdrawn", "separated", "remote_sort recalled", "clean_sort", "balanced"),
    BIO("bio", 16, 272,
            "watched", "animal animal", "adapted", "recoil adapted adapted", "dry_goal wet_goal high_goal"),
    ECHO("echo", 20, 576,
            "scout_return", "far_swap", "gestured second_mark", "point_return on_mark home",
            "relay_node migrated reclaimed");

    public static final int COOLDOWN_SECONDS = 60;
    public static final List<String> IDS = Arrays.stream(values()).map(StudyPath::id).toList();
    private final String id;
    private final int mass, surplus;
    private final List<List<String>> courses;

    StudyPath(String id, int mass, int surplus, String... stages) {
        this.id = id;
        this.mass = mass;
        this.surplus = surplus;
        this.courses = Arrays.stream(stages).map(s -> List.of(s.split(" "))).toList();
    }

    public String id() { return id; }
    public int mass() { return mass; }
    public int surplus() { return surplus; }
    public List<String> course(int completed) {
        return completed >= 0 && completed < courses.size() ? courses.get(completed) : List.of();
    }
    public int window(int completed) {
        if (this != ARMS) return 1200;
        return switch (completed) { case 1 -> 120; case 2 -> 80; default -> 400; };
    }
    public static StudyPath find(String id) {
        for (StudyPath path : values()) if (path.id.equals(id)) return path;
        return null;
    }
}
