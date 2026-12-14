package com.whitecloud233.modid.omniparticles.forms;

import java.util.List;

/** Stable manual size IDs used by saved quick slots and server intents. */
public enum BodySizePreset {
    SMALL("0.35", .35f), NORMAL("1.0", 1f), LARGE("2.0", 2f);

    public static final List<BodySizePreset> CYCLE = List.of(NORMAL, SMALL, LARGE);
    public static final List<BodySizePreset> ASCENDING = List.of(SMALL, NORMAL, LARGE);
    private final String id;
    private final float scale;

    BodySizePreset(String id, float scale) {
        this.id = id;
        this.scale = scale;
    }

    public String id() { return id; }
    public float scale() { return scale; }

    public static BodySizePreset byId(String id) {
        for (BodySizePreset preset : values()) if (preset.id.equals(id)) return preset;
        return null;
    }
}
