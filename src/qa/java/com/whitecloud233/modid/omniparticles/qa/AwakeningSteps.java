package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.awakening.Awakening;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import com.whitecloud233.modid.omniparticles.study.StudyProgress;
import com.whitecloud233.modid.omniparticles.study.client.StudyScreen;
import com.whitecloud233.modid.omniparticles.study.client.StudyView;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.LoggerFactory;

/** Runs in NativeQaDriver's disposable world. All actions travel through the normal play channel. */
public final class AwakeningSteps {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("OmniAwakeningQA");
    private static final AtomicInteger CHECKS = new AtomicInteger(), FAILURES = new AtomicInteger();
    private static final int START = 36, SPAN = 140;
    private static BlockPos origin;
    private static Mob target;
    private static long serial;

    private AwakeningSteps() {}

    static void check(boolean ok, String path, String key, Object value) {
        CHECKS.incrementAndGet();
        if (!ok) FAILURES.incrementAndGet();
        LOG.info("OMNI_AWAKE_CHECK path={} test={} pass={} value={}", path, key, ok, value);
    }

    static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            if (p == null) throw new IllegalStateException("No test player");
            action.accept(p);
        });
    }

    static void prepare(ServerPlayer p) {
        p.setGameMode(GameType.CREATIVE);
        origin = p.blockPosition().above(6);
        for (var pos : BlockPos.betweenClosed(origin.offset(-12, -1, -12), origin.offset(12, -1, 32)))
            p.serverLevel().setBlock(pos, Blocks.SMOOTH_STONE.defaultBlockState(), 2);
        p.connection.teleport(origin.getX() + .5, origin.getY(), origin.getZ() + .5, 0, 0);
    }

    static void fixture(ServerPlayer p, String id) {
        if (target != null) target.discard();
        // Only demo loadout and time between routes are shortened by the fixture.
        if (!p.isCreative() || !StudyProgress.demo(p)) throw new IllegalStateException("Expected demo mode");
        StudyProgress.data(p).putString("main", id);
        PlayerRecords.edit(p).remove("omniparticles:study_demo_awake");
        double x = origin.getX() + .5, y = origin.getY(), z = origin.getZ() + .5;
        p.connection.teleport(x, y, z, 0, 0);
        target = EntityType.HUSK.create(p.serverLevel());
        target.moveTo(x, y, z + 3, 180, 0);
        target.setNoAi(true);
        target.setPersistenceRequired();
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        target.setHealth(500);
        p.serverLevel().addFreshEntity(target);
    }

    static CompoundTag state(ServerPlayer p) {
        var tag = new CompoundTag();
        Awakening.snapshot(p, tag);
        return tag;
    }

    public static boolean captureAt(int tick) {
        if (tick == 26) return true;
        if (tick < START) return false;
        if (tick >= START + SPAN * 6) return AwakeningMenuSteps.captureAt(tick - START - SPAN * 6);
        int t = (tick - START) % SPAN;
        return t == 29 || t == 54 || t == 70 || t == 93 || t == 94 || t == 95 || t == 97
                || t == 105 || t == 107 || t == 109 || t == 114;
    }

    public static void step(Minecraft mc, int tick) {
        if (tick == 0) server(mc, AwakeningSteps::prepare);
        if (tick == 18) mc.setScreen(new StudyScreen(null, true));
        if (tick == 31) mc.setScreen(null);
        if (tick < START) return;
        int index = (tick - START) / SPAN;
        if (index >= StudyPath.IDS.size()) {
            int relative = tick - START - SPAN * StudyPath.IDS.size();
            if (relative == 0) server(mc, p -> {
                if (target != null) target.discard();
                p.connection.teleport(origin.getX() + .5, origin.getY(), origin.getZ() + .5, 0, 0);
                StudyProgress.data(p).putString("main", "arms");
            });
            AwakeningMenuSteps.step(mc, relative);
            if (relative == 204) server(mc, p ->
                    LOG.info("OMNI_AWAKE_SUMMARY routes=6 checks={} failures={}", CHECKS, FAILURES));
            return;
        }
        String id = StudyPath.IDS.get(index);
        switch ((tick - START) % SPAN) {
            case 0 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, p -> fixture(p, id));
            }
            case 8 -> OmniInput.send("select_base_form", "human", Phase.TAP);
            case 15 -> server(mc, p -> check("human".equals(MorphSessions.current(p).form()), id, "body", MorphSessions.current(p).form()));
            case 17 -> OmniInput.send("awaken", "", Phase.TAP);
            case 31 -> {
                long next = StudyView.data().getLong("serial");
                check(next > serial && id.equals(StudyView.data().getString("cast")), id, "owner-packet", next);
                OmniInput.send("awake_basic", Long.toString(serial), Phase.TAP);
                serial = next;
            }
            case 34 -> server(mc, p -> check(target.getHealth() == 500, id, "stale-input", target.getHealth()));
            case 36 -> OmniInput.send("awake_basic", Long.toString(serial), Phase.PRESS);
            case 37 -> OmniInput.send("awake_basic", Long.toString(serial), Phase.RELEASE);
            case 43 -> server(mc, p -> check(target.getHealth() < 500, id, "basic-hit", target.getHealth()));
            case 47 -> OmniInput.send("secondary", "", Phase.PRESS);
            case 48 -> OmniInput.send("secondary", "", Phase.RELEASE);
            case 52 -> server(mc, p -> {
                var v = state(p);
                // Frost Dash has a four-tick follow-up window. At t+5 the next dash is already enabled.
                boolean used = "motion".equals(id)
                        ? v.getInt("combo") == 1 && "secondary".equals(v.getString("result"))
                        : v.getInt("secondary") > 0;
                check(used && v.getInt("skill") == 0, id, "secondary", v);
            });
            case 54 -> {
                if ("motion".equals(id)) OmniInput.send("secondary", "", Phase.TAP);
            }
            case 58 -> {
                if ("motion".equals(id)) server(mc, p -> {
                    var v = state(p);
                    check(v.getInt("secondary") > 0 && v.getInt("skill") == 0, id, "second-dash", v);
                });
            }
            case 60 -> OmniInput.send("primary", "", Phase.PRESS);
            case 62 -> OmniInput.send("primary", "", Phase.RELEASE);
            case 66 -> server(mc, p -> {
                var v = state(p);
                check(v.getInt("skill") > 0 && v.getInt("ultimate") == 0, id, "primary", v);
            });
            case 78 -> OmniInput.send("primary", "", Phase.PRESS);
            case 94 -> OmniInput.send("primary", "", Phase.RELEASE);
            case 112 -> server(mc, p -> {
                var v = state(p);
                check(v.getInt("ultimate") > 0 && v.getInt("skill") == 0 && v.getInt("remaining") > 0, id, "ultimate", v);
            });
            case 118 -> OmniInput.send("restore", "", Phase.TAP);
            case 129 -> {
                check(!StudyView.casting() && StudyView.left("cooldown") > 0, id, "cooldown", StudyView.left("cooldown"));
                server(mc, p -> check(!Awakening.active(p), id, "exit", MorphSessions.current(p).form()));
            }
        }
    }
}
