package com.whitecloud233.modid.omniparticles.tuning;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.whitecloud233.modid.omniparticles.tuning.TuningField.Group.*;

/** Stable IDs for saves and gameplay. Only clock fields can be explicitly followed or disabled. */
public enum TuningField {
    DAMAGE("damage", GENERAL, 1, 0, 3, .05, "scale"),
    COOLDOWN("cooldown", GENERAL, 1, 0, 3, .05, "scale"),

    DECON_SHATTER("decon_shatter", COMBAT, 4),
    CANNON_METEOR("cannon_meteor", COMBAT, 4),
    CANNON_DEVOUR("cannon_devour", COMBAT, 5),
    SINGULARITY_CAST("singularity_cast", COMBAT, 6),
    MIXTURE_BURST("mixture_burst", COMBAT, 3),

    FEATHER_BURST("feather_burst", WINGS, .6),
    FEATHER_BARRAGE("feather_barrage", WINGS, 4),
    WING_GUST("wing_gust", WINGS, 1.5),
    FEATHER_RECALL("feather_recall", WINGS, 1),
    WING_RAIN("wing_rain", WINGS, 18),
    GUST_DAMAGE("gust_damage", WINGS, 2, 0, 12, .5, "points"),
    GUST_RADIUS("gust_radius", WINGS, 4.5, 1, 6, .5, "blocks"),
    RAIN_RANGE("rain_range", WINGS, 24, 6, 24, 1, "blocks"),

    PRISM_MARK("prism_mark", ORGANS, 2),
    PRISM_VOLLEY("prism_volley", ORGANS, 5),
    TOGGLE_MODE("toggle_mode", ORGANS, 10 / 30.),
    DEPLOY_RING("deploy_ring", ORGANS, 4),
    CLAW_SWEEP("claw_sweep", ORGANS, .8),
    CLAW_SLAM("claw_slam", ORGANS, 4),
    CLAW_SECONDARY("claw_secondary", ORGANS, 2),

    CAMO("camo", MOVEMENT, 8),
    DECOY("decoy", MOVEMENT, 15),
    SCOUT_RECALL("scout.recall", MOVEMENT, 4),
    SCOUT_TRANSFER("scout.transfer", MOVEMENT, 25),
    DECOY_HP("decoy_hp", MOVEMENT, 24, 1, 60, 1, "points"),
    DECOY_LURE("decoy_lure", MOVEMENT, 20, 4, 24, .5, "blocks"),
    DECOY_REACH("decoy_reach", MOVEMENT, 96, 8, 96, 1, "blocks"),
    DECOY_SHARE("decoy_share", MOVEMENT, 50, 0, 75, 5, "percent"),
    SCOUT_REACH("scout_reach", MOVEMENT, 96, 16, 96, 1, "blocks"),
    SCOUT_TIME("scout_time", MOVEMENT, 45, 5, 90, 1, "seconds"),
    TETHER_REACH("tether_reach", MOVEMENT, 96, 8, 96, 1, "blocks"),

    STUDY_AWAKE("study_awake", STUDY, 60),
    STUDY_RELAY("study_relay", STUDY, 15),
    STUDY_MOVE("study_move", STUDY, .8),
    AWAKE_ARMS("awake.arms", STUDY, STUDY_AWAKE.base),
    AWAKE_MOTION("awake.motion", STUDY, STUDY_AWAKE.base),
    AWAKE_LAW("awake.law", STUDY, STUDY_AWAKE.base),
    AWAKE_CRAFT("awake.craft", STUDY, STUDY_AWAKE.base),
    AWAKE_BIO("awake.bio", STUDY, STUDY_AWAKE.base),
    AWAKE_ECHO("awake.echo", STUDY, STUDY_AWAKE.base);

    public enum Group { GENERAL, COMBAT, WINGS, ORGANS, MOVEMENT, STUDY }

    public static final List<TuningField> ALL = List.of(values());
    private static final Map<String,TuningField> IDS = ALL.stream()
            .collect(Collectors.toUnmodifiableMap(f -> f.id, Function.identity()));
    public final String id, unit;
    public final Group group;
    public final double base, low, high, step;
    public final boolean clock;

    TuningField(String id, Group group, double seconds) {
        this(id, group, seconds, 0, 300, .1, "seconds", true);
    }

    TuningField(String id, Group group, double base, double low, double high, double step, String unit) {
        this(id, group, base, low, high, step, unit, false);
    }

    TuningField(String id, Group group, double base, double low, double high, double step, String unit, boolean clock) {
        this.id = id;
        this.group = group;
        this.base = base;
        this.low = low;
        this.high = high;
        this.step = step;
        this.unit = unit;
        this.clock = clock;
    }

    public boolean cooldownPage() { return clock || this == COOLDOWN; }
    public boolean awakening() { return id.startsWith("awake."); }
    public String label() { return (awakening() ? "study.omniparticles." : "tuning.omniparticles.field.") + id; }
    public int baseTicks() { return (int) Math.ceil(base * 20 - 1e-7); }

    public boolean valid(double value) {
        if (!Double.isFinite(value) || value < low || value > high) return false;
        double steps = (value - low) / step;
        return Math.abs(steps - Math.round(steps)) < 1e-6;
    }

    /** Only local +/- controls snap arbitrary input; wire values must already be on the grid. */
    public double snap(double value) {
        return Math.round((low + Math.round((value - low) / step) * step) * 10000) / 10000.;
    }

    double checked(double value) {
        if (!valid(value)) throw new IllegalArgumentException(id);
        return snap(value);
    }

    public static TuningField byId(String id) {
        TuningField field = IDS.get(id);
        if (field == null) throw new IllegalArgumentException(id);
        return field;
    }

    /** Java keeps the old deadline names; neither variant may get an independent scout timer. */
    public static TuningField action(String id, int baseTicks) {
        return switch (id) {
            case "halo_mode" -> TOGGLE_MODE;
            case "scout" -> baseTicks == SCOUT_TRANSFER.baseTicks() ? SCOUT_TRANSFER : SCOUT_RECALL;
            case "study_demo" -> STUDY_AWAKE;
            default -> IDS.get(id);
        };
    }
}
