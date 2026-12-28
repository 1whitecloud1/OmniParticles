package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.Event;

/**
 * Server-only post-settlement notice. Never a request to cause or replay damage.
 * Only an accepted hit with a measured health/absorption loss is published.
 */
public final class CombatHit extends Event {
    private final ServerPlayer attacker;
    private final LivingEntity target;
    private final String skill;
    private final float actualDamage;
    private final Vec3 position;
    private final CombatTuning coating;
    private final boolean separateContact;

    CombatHit(ServerPlayer attacker, LivingEntity target, String skill, float actualDamage, Vec3 position) {
        this(attacker, target, skill, actualDamage, position, null, false);
    }

    CombatHit(ServerPlayer attacker, LivingEntity target, String skill, float actualDamage, Vec3 position,
              CombatTuning coating, boolean separateContact) {
        this.attacker = attacker;
        this.target = target;
        this.skill = skill;
        this.actualDamage = actualDamage;
        this.position = position;
        this.coating = coating;
        this.separateContact = separateContact;
    }

    /** For other gameplay modules after both native acceptance and a measured loss. */
    public static void report(ServerPlayer owner, LivingEntity target, String skill, float actualDamage, Vec3 at) {
        if (actualDamage > 0 && Float.isFinite(actualDamage) && owner.level() == target.level())
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                    new CombatHit(owner, target, skill, actualDamage, at));
    }

    public ServerPlayer getAttacker() { return attacker; }
    public LivingEntity getTarget() { return target; }
    public String getSkill() {
        return switch (skill) { case "cannon_meteor" -> "cannon"; case "decon_shatter" -> "deconstruct"; default -> skill; };
    }
    String action() { return skill; }
    public float getActualDamage() { return actualDamage; }
    public Vec3 getPosition() { return position; }
    /** A multi-hit skill can settle its element once after several independently paid segments. */
    public boolean separateContact() { return separateContact; }

    /** Null ID with a present snapshot deliberately means no element at cast time. */
    public boolean hasCoatingSnapshot() { return coating != null; }
    public String coatingId() { return coating == null || coating.element() == null ? null : coating.element().id(); }
    public float coatingStrength() { return coating == null ? 1f : coating.strength(); }
}
