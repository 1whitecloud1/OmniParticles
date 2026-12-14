package com.whitecloud233.modid.omniparticles.forms;

import java.util.Arrays;
import java.util.List;

public enum BaseForm {
    HUMAN("human", .6f, 1.8f, 1.62f),
    CUBE("cube", .85f, .85f, .78f),
    SWARM("swarm", .50f, .50f, .53f),
    PUDDLE("puddle", .66f, .30f, .23f),
    RIBBON("ribbon", .25f, .25f, .21f),
    BALL("ball", .78f, .78f, .63f),
    PAPER("paper", .28f, 1.55f, 1.32f),
    SAND("sand", .62f, .44f, .32f),
    SHELL("shell", .60f, 1.30f, 1.05f);

    public static final List<Float> MANUAL_SIZES = BodySizePreset.CYCLE.stream().map(BodySizePreset::scale).toList();
    public static final List<String> IDS = Arrays.stream(values()).map(BaseForm::id).toList();

    private final String id;
    private final float width;
    private final float height;
    private final float eye;

    BaseForm(String id, float width, float height, float eye) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.eye = eye;
    }

    public String id() { return id; }
    public String initialStyle() { return this == SHELL ? "core" : ""; }

    public static BaseForm byId(String id) {
        for (BaseForm form : values()) if (form.id.equals(id)) return form;
        return null;
    }

    public boolean acceptsStyle(String style) {
        if ("".equals(style) || "idle".equals(style)) return true;
        return switch (this) {
            case HUMAN, SWARM -> "squeeze".equals(style);
            case CUBE -> "braced".equals(style);
            case BALL -> "laden".equals(style) || "rolling".equals(style);
            case PUDDLE -> "spread".equals(style) || "surf".equals(style);
            case RIBBON -> "climb".equals(style) || "ceiling".equals(style);
            case PAPER -> "wall".equals(style) || "edge".equals(style) || "glide".equals(style);
            case SAND -> "buried".equals(style) || "cascade".equals(style);
            case SHELL -> switch (style) {
                case "core", "stone", "ice", "obsidian", "magma", "wood", "metal" -> true;
                default -> false;
            };
            default -> false;
        };
    }

    Body shape(String style) {
        if (this == SHELL && ("core".equals(style) || style.isEmpty() || "idle".equals(style))) return new Body(.38f, .82f, .68f);
        if (this == PAPER && "edge".equals(style)) return new Body(.12f, height, eye);
        if (this == BALL && "laden".equals(style)) return new Body(.90f, .90f, .68f);
        return new Body(width, height, eye);
    }

    record Body(float width, float height, float eye) {}
}
