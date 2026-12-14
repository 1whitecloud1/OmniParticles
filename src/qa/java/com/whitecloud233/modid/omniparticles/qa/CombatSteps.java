package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.combat.CombatHit;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;
import java.util.function.Consumer;

/** Isolated integrated-client scenario; no production registration or test-only gameplay shortcut. */
public final class CombatSteps {
    private static final Logger LOG = LoggerFactory.getLogger("OmniNativeQA");
    private static UUID actor, target;
    private static Vec3 anchor;
    private static int checks, failures, ray, cannon, core, availableBefore;
    private static boolean listening;
    private static float start, afterBeam, afterBurst, afterProjectile, afterPull, beforeMeteor, novaDamage;

    private CombatSteps() {}

    public static void step(Minecraft mc, int tick) {
        if (tick > 185) {
            CombatExtensionSteps.step(mc,tick-185);
            return;
        }
        switch (tick) {
            case 0 -> OmniInput.send("select_form", "human", Phase.TAP);
            case 3 -> server(mc, CombatSteps::spawn);
            case 8 -> select("deconstruct");
            case 12 -> {
                primary(Phase.PRESS);
                primary(Phase.CANCEL);
            }
            case 17 -> server(mc, p -> check(p, "cancel", health(p) == start && ray == 0));
            case 20 -> primary(Phase.PRESS);
            case 47 -> primary(Phase.RELEASE);
            case 51 -> server(mc, p -> {
                afterBeam = health(p);
                check(p, "beam", ray >= 5 && afterBeam < start);
            });
            case 60 -> secondary();
            case 64 -> server(mc, p -> {
                afterBurst = health(p);
                check(p, "shatter", afterBurst < afterBeam && ray >= 6);
                resetTarget(p);
            });
            case 68 -> select("cannon");
            case 71 -> primary(Phase.TAP);
            case 74 -> server(mc, p -> check(p, "empty", cannon == 0 && health(p) == afterBurst));
            case 77 -> secondary();
            case 80 -> primary(Phase.TAP);
            case 89 -> server(mc, p -> {
                afterProjectile = health(p);
                check(p, "single", cannon == 1 && afterProjectile < afterBurst);
                resetTarget(p);
                availableBefore = MorphResources.available(p);
            });
            case 93 -> select("singularity");
            case 98 -> primary(Phase.TAP);
            case 107 -> server(mc, p -> check(p, "loan", availableBefore - MorphResources.available(p) == 240));
            case 120 -> server(mc, p -> {
                afterPull = health(p);
                check(p, "pull", core > 0 && afterPull < afterProjectile
                        && p.serverLevel().getEntity(target) instanceof Vindicator mob && mob.invulnerableTime <= 10);
            });
            case 125 -> secondary();
            case 130 -> server(mc, p -> check(p, "nova", core >= 2 && health(p) < afterPull
                    && Math.abs(novaDamage - 8.5f) < .01f && MorphResources.available(p) == availableBefore));
            case 132 -> primary(Phase.TAP);
            case 136 -> server(mc, p -> {
                check(p, "cooldown", MorphResources.available(p) == availableBefore);
                resetTarget(p);
                beforeMeteor = health(p);
            });
            case 140 -> select("cannon");
            case 144, 148 -> secondary();
            case 152 -> primary(Phase.PRESS);
            case 166 -> primary(Phase.RELEASE);
            case 175 -> server(mc, p -> check(p, "meteor", cannon == 2 && health(p) < beforeMeteor));
            case 180 -> select("off");
            case 185 -> server(mc, CombatSteps::finish);
            default -> { }
        }
    }

    private static void spawn(ServerPlayer p) {
        if (!listening) {
            MinecraftForge.EVENT_BUS.addListener(CombatSteps::receipt);
            listening = true;
        }
        actor = p.getUUID();
        target = null;
        checks = failures = ray = cannon = core = 0;
        novaDamage = 0;
        anchor = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(4));
        p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
        var level = p.serverLevel();
        Vindicator mob = EntityType.VINDICATOR.create(level);
        if (mob == null) {
            LOG.warn("OMNI_P4_FIXTURE_REJECTED reason=create");
            return;
        }
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setSilent(true);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.setHealth(200);
        mob.moveTo(anchor.x, anchor.y, anchor.z, 0, 0);
        if (!level.noCollision(mob, mob.getBoundingBox()) || !level.addFreshEntity(mob)) {
            LOG.warn("OMNI_P4_FIXTURE_REJECTED reason=space at={}", anchor);
            return;
        }
        target = mob.getUUID();
        start = mob.getHealth();
        LOG.info("OMNI_P4_FIXTURE pos={} owner={} health={} mode={}", anchor, p.position(),
                start, p.gameMode.getGameModeForPlayer());
    }

    private static void receipt(CombatHit event) {
        if (!event.getAttacker().getUUID().equals(actor) || !event.getTarget().getUUID().equals(target)) return;
        switch (event.getSkill()) {
            case "deconstruct" -> ray++;
            case "cannon" -> cannon++;
            case "singularity" -> core++;
            case "singularity_nova" -> { core++; novaDamage = event.getActualDamage(); }
        }
        LOG.info("OMNI_P4_APPLIED skill={} delta={} health={}", event.getSkill(),
                event.getActualDamage(), event.getTarget().getHealth());
    }

    private static float health(ServerPlayer p) {
        return target != null && p.serverLevel().getEntity(target) instanceof Vindicator mob
                ? mob.getHealth() : Float.NaN;
    }

    private static void resetTarget(ServerPlayer p) {
        if (target != null && p.serverLevel().getEntity(target) instanceof Vindicator mob) {
            mob.setDeltaMovement(Vec3.ZERO);
            mob.teleportTo(anchor.x, anchor.y, anchor.z);
        }
    }

    private static void check(ServerPlayer p, String name, boolean passed) {
        checks++;
        if (!passed) failures++;
        LOG.info("OMNI_P4_{} pass={} health={} ray={} cannon={} core={} available={}", name, passed,
                health(p), ray, cannon, core, MorphResources.available(p));
    }

    private static void finish(ServerPlayer p) {
        LOG.info("OMNI_P4_RESULT pass={} checks={} failures={} beamHits={} cannonHits={} coreHits={}",
                checks == 10 && failures == 0 && target != null, checks, failures, ray, cannon, core);
        if (target != null && p.serverLevel().getEntity(target) instanceof Vindicator mob) mob.discard();
        target = actor = null;
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> work) {
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return;
        UUID id = mc.player.getUUID();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            if (p != null) work.accept(p);
        });
    }

    private static void select(String id) { OmniInput.send("combat", id, Phase.TAP); }
    private static void primary(Phase phase) { OmniInput.send("primary", "", phase); }
    private static void secondary() { OmniInput.send("secondary", "", Phase.TAP); }
}
