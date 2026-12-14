package com.whitecloud233.modid.omniparticles.elements;

import java.util.Arrays;
import java.util.Optional;

public enum Element {
    STEAM(1, "steam", "powder_snow", "magma_block", 0x80CCFF),
    STORM(2, "storm", "obsidian", "lightning_rod", 0xA370FF),
    PULSE(3, "pulse", "slime_block", "redstone_block", 0x38E699),
    LANTERN(4, "lantern", "leaves", "glowstone", 0xC7E652),
    WATER(5, "water", "sponge", "sea_lantern", 0x1F99F5),
    AMBER(6, "amber", "honey_block", "amethyst_block", 0xFFA31F);

    private final String id, shell, core;
    private final int rgb, shaderCode;
    private static final Element[] BY_CODE = new Element[values().length + 1];
    static {
        for (Element e : values()) {
            if (e.shaderCode < 1 || e.shaderCode >= BY_CODE.length || BY_CODE[e.shaderCode] != null)
                throw new IllegalStateException("Invalid element shader code: " + e.shaderCode);
            BY_CODE[e.shaderCode] = e;
        }
    }

    Element(int shaderCode, String id, String shell, String core, int rgb) {
        this.shaderCode = shaderCode;
        this.id = id; this.shell = shell; this.core = core; this.rgb = rgb;
    }

    /** 1..6 are the fixed base-phase/actor codes; no preset (0) and free coat (7) are not elements. */
    public int shaderCode() { return shaderCode; }
    public static Element byShaderCode(int code) {
        return code > 0 && code < BY_CODE.length ? BY_CODE[code] : null;
    }
    public String id() { return id; }
    public String shell() { return shell; }
    public String core() { return core; }
    public int rgb() { return rgb; }
    public static Optional<Element> byId(String id) {
        return Arrays.stream(values()).filter(element -> element.id.equals(id)).findFirst();
    }
    public static String materialFamily(String id) {
        if (!id.startsWith("minecraft:")) return id;
        String name = id.substring(10);
        if (name.endsWith("_leaves")) return "leaves";
        return switch (name) {
            case "powder_snow_bucket" -> "powder_snow";
            case "wet_sponge" -> "sponge";
            case "copper_block" -> "lightning_rod";
            case "conduit" -> "sea_lantern";
            default -> name;
        };
    }
}
