package com.whitecloud233.modid.omniparticles.elements;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import static com.whitecloud233.modid.omniparticles.elements.Element.*;

public enum Reaction {
    FLASH_BOIL(STEAM, WATER, 4f, 4f, 0, new Visual(0, 1.1)),
    OVERLOAD_ARC(STEAM, STORM, 4.5f, 3.5f, 0, new Visual(1, .85)),
    PISTON_BURST(STEAM, PULSE, 3.5f, 1f, 0, new Visual(2, .75)),
    PYRO_SPORE(STEAM, LANTERN, 2.5f, 3.5f, 0, new Visual(3, 1.35)),
    THERMAL_SHATTER(STEAM, AMBER, 5f, 3f, 0, new Visual(4, 1.0)),
    ELECTRO_CONDUCT(WATER, STORM, 2f, 6f, 90, new Visual(5, .8)),
    HYDRO_HAMMER(WATER, PULSE, 3f, 5f, 0, new Visual(6, .9)),
    VERDANT_BLOOM(WATER, LANTERN, 2.5f, 3f, 0, new Visual(7, 1.05)),
    QUICKSAND_FREEZE(WATER, AMBER, 0f, 2.5f, 60, new Visual(8, 1.0)),
    RAILGUN_BOOST(STORM, PULSE, 3.5f, 6f, 0, new Visual(9, .7)),
    CATALYZE_SURGE(STORM, LANTERN, 0f, 1f, 90, new Visual(10, .95)),
    PIEZOELECTRIC(STORM, AMBER, 1.8f, 4f, 0, new Visual(11, 2.45)),
    SPORE_SCATTER(PULSE, LANTERN, 1.5f, 6f, 0, new Visual(12, .95)),
    CRYSTAL_SHATTER(PULSE, AMBER, 5.5f, 3f, 0, new Visual(13, 1.05)),
    GILDED_COCOON(LANTERN, AMBER, 0f, 6f, 60, new Visual(14, 1.1));

    /** Shared visual contract only. IDs select the Bedrock shader and atlas, not enum positions.
     * Keep double timing for the CPU fallback; quantize only at the float wire boundary. */
    public record Visual(int id, double seconds) {
        public Visual {
            if (id < 0 || !Double.isFinite(seconds) || seconds <= 0)
                throw new IllegalArgumentException("Invalid reaction visual");
        }
    }

    private static final Map<Element, Map<Element, Reaction>> TABLE = new EnumMap<>(Element.class);
    static {
        var visualIds = new java.util.HashSet<Integer>();
        for (Element element : Element.values()) TABLE.put(element, new EnumMap<>(Element.class));
        for (Reaction reaction : values()) {
            if (!visualIds.add(reaction.visual.id()))
                throw new IllegalStateException("Duplicate reaction visual ID: " + reaction.visual.id());
            TABLE.get(reaction.first).put(reaction.second, reaction);
            TABLE.get(reaction.second).put(reaction.first, reaction);
        }
    }
    private final Element first, second;
    private final float power, radius;
    private final int coexist;
    private final Visual visual;
    Reaction(Element first, Element second, float power, float radius, int coexist, Visual visual) {
        this.first = first; this.second = second; this.power = power; this.radius = radius; this.coexist = coexist;
        this.visual = visual;
    }
    public Visual visual() { return visual; }
    public Element first() { return first; }
    public Element other(Element element) { return first==element?second:first; }
    public float power() { return power; }
    public float radius() { return radius; }
    public int coexist() { return coexist; }
    public static Optional<Reaction> of(Element first, Element second) {
        return Optional.ofNullable(TABLE.get(first).get(second));
    }
}
