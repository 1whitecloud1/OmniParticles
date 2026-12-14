package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent.ImpactResult;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.LoggerFactory;

/** Isolated Survival test. Only the incoming entities are fixtures. No handoff, effect or impact event is injected. */
@Mod.EventBusSubscriber(modid = "omniparticles", value = Dist.CLIENT)
public final class BallParrySteps {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("OmniBallParryQA");
    private enum Case {
        PLAIN, FRIEND, ENEMY, SPECTRAL, UNOWNED, SNOWBALL, EXPIRED, REENTER, PAPER, ROLL;
        boolean returns() { return this == ENEMY || this == SPECTRAL || this == UNOWNED || this == ROLL; }
        boolean hurts() { return !returns() && this != PAPER && this != SNOWBALL; }
        int reward() { return this == PAPER ? 55 : returns() && this != UNOWNED ? 30 : 0; }
    }

    // The integrated server owns all entity references and observations.
    private static Trial trial;
    private static Vec3 rollStart;
    private static UUID rollSubject;
    private static long enteredRollAt;
    private static int checks, failures;
    private static CameraType previous;
    private static long ballDraws, paperDraws;

    private static final class Trial {
        final Case kind;
        final Projectile shot;
        final Mob source;
        final float health;
        final int surplus;
        int contacts;
        float damage;
        Vec3 incoming, outgoing;
        ImpactResult result;
        boolean sameOwner;

        Trial(Case kind, Projectile shot, Mob source, ServerPlayer p) {
            this.kind = kind;
            this.shot = shot;
            this.source = source;
            this.health = p.getHealth();
            this.surplus = ElementSurplus.balance(p);
        }
    }

    private BallParrySteps() {}

    @SubscribeEvent
    public static void observeRoll(TickEvent.PlayerTickEvent tick) {
        if (tick.phase != TickEvent.Phase.END || !(tick.player instanceof ServerPlayer p)
                || !p.getUUID().equals(rollSubject) || enteredRollAt >= 0) return;
        var body = MorphSessions.current(p);
        if ("ball".equals(body.form()) && "rolling".equals(body.style())) enteredRollAt = p.level().getGameTime();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void before(ProjectileImpactEvent event) {
        if (ours(event)) {
            trial.contacts++;
            trial.incoming = event.getProjectile().getDeltaMovement();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void after(ProjectileImpactEvent event) {
        if (ours(event)) {
            trial.result = event.getImpactResult();
            trial.outgoing = event.getProjectile().getDeltaMovement();
            trial.sameOwner = event.getProjectile().getOwner() == trial.source;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damaged(net.minecraftforge.event.entity.living.LivingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer && trial != null && e.getSource().getDirectEntity() == trial.shot)
            trial.damage += e.getAmount();
    }

    private static boolean ours(ProjectileImpactEvent event) {
        return event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof ServerPlayer
                && trial != null && trial.shot == event.getProjectile();
    }

    public static boolean captureAt(int t) {
        return switch (t) {
            case 70, 72, 87, 89, 104, 106, 219, 220, 254, 256 -> true;
            default -> false;
        };
    }

    public static void step(Minecraft mc, int t) {
        switch (t) {
            case 0 -> {
                previous = mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                tap("restore");
                server(mc,p -> {
                    checks = failures = 0;
                    check("survival", p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, p.gameMode.getGameModeForPlayer());
                    p.connection.teleport(p.getX(),p.getY(),p.getZ(),0,12);
                });
            }
            case 6, 42, 165, 176 -> select("ball");
            case 12 -> launch(mc, Case.PLAIN);
            case 30, 155, 171, 231 -> tap("become_cube");
            case 35, 159, 236 -> tap("posture");
            case 40, 163, 240 -> server(mc,p -> {
                var body = MorphSessions.current(p);
                if (t == 240) {
                    rollStart = p.position();
                    rollSubject = p.getUUID();
                    enteredRollAt = -1;
                }
                check("supported-brace", body.form().equals("cube") && body.style().equals("braced"), body);
            });
            case 48 -> launch(mc, Case.FRIEND);
            case 65 -> launch(mc, Case.ENEMY);
            case 82 -> launch(mc, Case.SPECTRAL);
            case 99 -> launch(mc, Case.UNOWNED);
            case 116 -> launch(mc, Case.SNOWBALL);
            case 138 -> launch(mc, Case.EXPIRED);
            case 183 -> launch(mc, Case.REENTER);
            case 201 -> select("paper");
            case 207 -> tap("secondary");
            case 214 -> launch(mc, Case.PAPER);
            case 242 -> {
                OmniInput.send("primary","",Phase.PRESS);
                OmniInput.send("primary","",Phase.RELEASE);
            }
            case 249 -> launch(mc, Case.ROLL);
            case 25, 60, 77, 94, 111, 128, 150, 195, 226, 262 -> {
                long ball = BedrockFxRenderer.drawnCount(31,22) - ballDraws;
                long paper = BedrockFxRenderer.drawnCount(31,23) - paperDraws;
                server(mc,p -> evaluate(p,ball,paper));
            }
            case 268 -> {
                server(mc,p -> {
                    int expected = 4 + 4 * Case.values().length;
                    LOG.info("OMNI_BALL_PARRY_RESULT pass={} checks={} failed={} expected={} world={} directCues=false",
                            checks == expected && failures == 0, checks, failures, expected,
                            p.serverLevel().getServer().getWorldData().getLevelName());
                });
                tap("restore");
                mc.options.setCameraType(previous);
            }
            default -> {}
        }
    }

    private static void launch(Minecraft mc, Case kind) {
        ballDraws = BedrockFxRenderer.drawnCount(31,22);
        paperDraws = BedrockFxRenderer.drawnCount(31,23);
        server(mc,p -> {
            var level = p.serverLevel();
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            var body = MorphSessions.current(p);
            long age = level.getGameTime() - body.since();
            // SolidMotion.roll changes rolling to laden after three grit cells or collecting an item.
            double travel = kind == Case.ROLL && rollStart != null ? p.position().subtract(rollStart).horizontalDistance() : 0;
            boolean rolling = enteredRollAt >= 0 && travel > .5
                    && (body.style().equals("rolling") || body.style().equals("laden"));
            if (kind == Case.ROLL) rollSubject = null;
            boolean matching = kind == Case.PAPER ? body.form().equals("paper") && body.style().equals("edge")
                    : body.form().equals("ball") && (kind != Case.ROLL || rolling)
                    && (kind == Case.EXPIRED ? age >= 80 : age < 80);
            check(kind + "/entry", matching, body + " age=" + age
                    + (kind == Case.ROLL ? " rollingTick=" + enteredRollAt + " rollTravel=" + travel : ""));
            Mob source = kind == Case.UNOWNED ? null : kind == Case.FRIEND
                    ? EntityType.WOLF.create(level) : EntityType.HUSK.create(level);
            if (source != null) {
                source.moveTo(p.getX()+6,p.getY(),p.getZ()+5,0,0);
                source.setNoAi(true);
                source.setSilent(true);
                if (source instanceof Wolf wolf) wolf.tame(p);
                level.addFreshEntity(source);
            }
            Projectile shot = kind == Case.SPECTRAL ? EntityType.SPECTRAL_ARROW.create(level)
                    : kind == Case.SNOWBALL ? EntityType.SNOWBALL.create(level) : EntityType.ARROW.create(level);
            if (shot instanceof AbstractArrow arrow) arrow.setBaseDamage(1.5);
            shot.setPos(p.getX()-.18, p.getY()+p.getBbHeight()*.68, p.getZ()+2.45);
            shot.setNoGravity(true);
            if (source != null) shot.setOwner(source);
            shot.setDeltaMovement(.07,-.04,-.92);
            trial = new Trial(kind,shot,source,p);
            level.addFreshEntity(shot);
        });
    }

    private static void evaluate(ServerPlayer p, long ball, long paper) {
        Trial s = trial;
        trial = null;
        if (s == null) { check("missing", false, "no trial"); return; }
        boolean bounced = s.kind.returns();
        boolean skip = bounced || s.kind == Case.PAPER;
        Vec3 v = s.incoming;
        boolean trajectory = s.outgoing != null && v != null && (bounced
                ? s.outgoing.distanceToSqr(new Vec3(-v.x, Math.abs(v.y)+.25, -v.z)) < 1e-10
                    && s.shot.isAlive() && s.shot.getDeltaMovement().z > 0 && s.shot.getZ() > p.getZ()
                : s.outgoing.equals(v));
        check(s.kind + "/contact", s.contacts == 1 && s.sameOwner && trajectory
                        && s.result == (skip ? ImpactResult.SKIP_ENTITY : ImpactResult.DEFAULT),
                "contacts=" + s.contacts + " owner=" + s.sameOwner + " impact=" + s.result + " v=" + v + " -> " + s.outgoing);
        int credit = ElementSurplus.balance(p) - s.surplus;
        check(s.kind + "/health-credit", (s.kind.hurts() ? s.damage > 0 && p.getHealth() < s.health
                        : s.damage == 0 && p.getHealth() >= s.health)
                && credit == s.kind.reward(), "damage=" + s.damage + " hp=" + s.health + " -> " + p.getHealth() + " surplusDelta=" + credit);
        check(s.kind + "/render", (ball > 0) == bounced && (paper > 0) == (s.kind == Case.PAPER),
                "ball=" + ball + " paper=" + paper);
        s.shot.discard();
        if (s.source != null) s.source.discard();
    }

    private static void check(String key, boolean pass, Object info) {
        checks++;
        if (!pass) failures++;
        LOG.info("OMNI_BALL_PARRY_CHECK {} {} {}", pass ? "PASS" : "FAIL", key, info);
    }
    private static void tap(String intent) { OmniInput.send(intent, "", Phase.TAP); }
    private static void select(String form) { OmniInput.send("select_base_form", form, Phase.TAP); }
    private static void server(Minecraft mc, Consumer<ServerPlayer> run) {
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            if (p != null) run.accept(p);
        });
    }
}
