package com.whitecloud233.modid.omniparticles.combat;

import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Converts NeoForge's mutable pre-absorption amount to the health-only value used by combat skills. */
public final class HealthDamage {
    private HealthDamage() {}

    public static float amount(LivingDamageEvent.Pre event) {
        return Math.max(0f, event.getNewDamage() - event.getEntity().getAbsorptionAmount());
    }

    public static void setAmount(LivingDamageEvent.Pre event, float healthDamage) {
        float absorbed = Math.min(Math.max(0f, event.getNewDamage()), event.getEntity().getAbsorptionAmount());
        event.setNewDamage(absorbed + Math.max(0f, healthDamage));
    }
}
