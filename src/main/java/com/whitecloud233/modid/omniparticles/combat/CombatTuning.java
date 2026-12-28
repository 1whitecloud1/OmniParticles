package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementLoadout;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import net.minecraft.server.level.ServerPlayer;

/** Read-only snapshot of the stage and shell/core ports for delayed P4 casts. */
record CombatTuning(Element element, float strength, int stage, double damageScale) {
    private static final float[] POWER = {1f, 1.15f, 1.35f, 1.60f, 1.95f};
    private static final double[] REACH = {1, 1.12, 1.28, 1.48, 1.72};

    static CombatTuning now(ServerPlayer player) {
        return new CombatTuning(ElementLoadout.equipped(player).orElse(null), ElementLoadout.strength(player),
                Math.min(4, Math.max(0, ElementSurplus.stage(player))),
                com.whitecloud233.modid.omniparticles.tuning.Tuning.number(player, "damage"));
    }

    boolean is(Element value) { return element == value; }
    boolean overdrive() { return stage >= 3; }
    // Combat snapshots use zero-based IDs; preserve their original -1..5 wire values.
    int visual() { return element == null ? -1 : element.shaderCode() - 1; }
    float damage(float amount) { return amount * POWER[stage]; }
    double radius(double amount) { return amount * REACH[stage]; }
    int duration(int source) { return SpecialMotion.ticks(Math.max(1, Math.round(source * strength))); }
}
