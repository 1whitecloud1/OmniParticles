package com.whitecloud233.modid.omniparticles.elements.client;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.Reaction;

/** Frozen 1.0.8 shader slots and timings; independent of the declaration order of both enums. */
public final class ReactionContractCheck {
    private static void expect(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void effect(String name, int slot, double cpuSeconds, float wireSeconds) {
        var reaction = Reaction.valueOf(name);
        var visual = reaction.visual();
        expect(visual.id() == slot, name + " shader/atlas slot");
        expect(ReactionGeometry.span(reaction) == cpuSeconds, name + " fallback timing");
        expect((float) visual.seconds() == wireSeconds, name + " shader timing");
    }

    private static void element(String id, int code) {
        var element = Element.byId(id).orElseThrow();
        expect(element.shaderCode() == code && Element.byShaderCode(code) == element, id + " actor code");
    }

    public static void main(String[] args) {
        expect(Reaction.values().length == 15 && Element.values().length == 6, "catalog changed; review the shader ABI");
        effect("FLASH_BOIL", 0, 1.1, 1.1f);
        effect("OVERLOAD_ARC", 1, .85, .85f);
        effect("PISTON_BURST", 2, .75, .75f);
        effect("PYRO_SPORE", 3, 1.35, 1.35f);
        effect("THERMAL_SHATTER", 4, 1.0, 1.0f);
        effect("ELECTRO_CONDUCT", 5, .8, .8f);
        effect("HYDRO_HAMMER", 6, .9, .9f);
        effect("VERDANT_BLOOM", 7, 1.05, 1.05f);
        effect("QUICKSAND_FREEZE", 8, 1.0, 1.0f);
        effect("RAILGUN_BOOST", 9, .7, .7f);
        effect("CATALYZE_SURGE", 10, .95, .95f);
        effect("PIEZOELECTRIC", 11, 2.45, 2.45f);
        effect("SPORE_SCATTER", 12, .95, .95f);
        effect("CRYSTAL_SHATTER", 13, 1.05, 1.05f);
        effect("GILDED_COCOON", 14, 1.1, 1.1f);

        element("steam", 1);
        element("storm", 2);
        element("pulse", 3);
        element("lantern", 4);
        element("water", 5);
        element("amber", 6);
        expect(Element.byShaderCode(-1) == null && Element.byShaderCode(0) == null
                && Element.byShaderCode(7) == null, "sentinels must not be decoded as elements");
        System.out.println("ReactionContractCheck passed: 15 visual IDs and CPU/GPU timings, 6 actor codes, sentinels");
    }
}
