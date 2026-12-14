package com.whitecloud233.modid.omniparticles.qa;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import com.whitecloud233.modid.omniparticles.client.ui.GuideScreen;
import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.guide.GuideItems;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import java.nio.file.Path;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Single-client port smoke, never loaded by a normal installation. */
@EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT)
public final class PortSmoke {
    private static final String WORLD = "omni-1211-smoke-" + System.currentTimeMillis();
    private static int frames, phase, elapsed;
    private static boolean created, done;
    private static volatile boolean serverCube;

    private PortSmoke() {}

    @SubscribeEvent
    public static void step(ClientTickEvent.Post event) {
        if (done || !Boolean.getBoolean("omniparticles.nativeQa")) return;
        var mc = Minecraft.getInstance();
        if (!mc.gameDirectory.toPath().toAbsolutePath().normalize().endsWith(Path.of("run", "omni-qa"))) {
            finish(mc, false, "wrong run directory");
            return;
        }
        if (++frames > 4200) { finish(mc, false, "timeout phase " + phase); return; }
        if (!created) {
            if (mc.getOverlay() == null && mc.screen instanceof AccessibilityOnboardingScreen s) s.onClose();
            if (mc.getOverlay() != null || !(mc.screen instanceof TitleScreen)) return;
            created = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(6);
            mc.options.simulationDistance().set(5);
            mc.options.framerateLimit().set(60);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            var settings = new LevelSettings(WORLD, GameType.SURVIVAL, false, Difficulty.NORMAL, false, rules,
                    WorldDataConfiguration.DEFAULT);
            LogUtils.getLogger().info("OMNI_121_SMOKE_CREATE {}", WORLD);
            mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(724599L, false, false),
                    WorldPresets::createNormalWorldDimensions, mc.screen);
            return;
        }
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null || mc.level == null || mc.gameMode == null || mc.getOverlay() != null) return;
        if (!WORLD.equals(server.getWorldData().getLevelName())) { finish(mc, false, "wrong world"); return; }
        if (++elapsed > 220) { finish(mc, false, "phase timeout " + phase); return; }
        switch (phase) {
            case 0 -> {
                if (elapsed < 35 || mc.screen != null) return;
                for (int i = 0; i < 9; i++) {
                    if (!mc.player.getInventory().getItem(i).is(GuideItems.HANDBOOK.get())) continue;
                    mc.player.getInventory().selected = i;
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    advance("world joined, registered handbook received and used");
                    return;
                }
            }
            case 1 -> {
                if (!(mc.screen instanceof GuideScreen guide) || !guide.viewId().equals("HOME/0/0/0") || elapsed < 8) return;
                mc.setScreen(new MorphWheel());
                advance("handbook opened by server response");
            }
            case 2 -> {
                if (!(mc.screen instanceof MorphWheel) || elapsed < 15) return;
                mc.setScreen(null);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                OmniInput.send("select_base_form", "cube", Phase.TAP);
                advance("wheel opened, sent production form packet");
            }
            case 3 -> {
                if (!ClientMorphs.current(mc.player).form().equals("cube")) return;
                var id = mc.player.getUUID();
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    if (p != null) serverCube = MorphSessions.current(p).form().equals("cube");
                });
                if (!serverCube || !MorphRenderer.lastDrawn(mc.player).equals("cube")
                        || MorphRenderer.bodyShaderDraws(mc.player) == 0 || elapsed < 20) return;
                Screenshot.grab(mc.gameDirectory, WORLD + "-cube.png", mc.getMainRenderTarget(), c ->
                        LogUtils.getLogger().info("OMNI_121_SMOKE_CAPTURE {}", c.getString()));
                OmniInput.send("restore", "", Phase.TAP);
                advance("real server form sync and authored third-person particle shader draw, sent restore");
            }
            case 4 -> {
                if (elapsed >= 20 && ClientMorphs.current(mc.player).nativeBody())
                    finish(mc, true, "handbook, wheel, form payload, rendered cube, restore");
            }
            default -> throw new IllegalStateException("Bad phase " + phase);
        }
    }

    private static void advance(String observation) {
        LogUtils.getLogger().info("OMNI_121_SMOKE_PASS phase={} {}", phase, observation);
        phase++;
        elapsed = 0;
    }

    private static void finish(Minecraft mc, boolean pass, String result) {
        done = true;
        LogUtils.getLogger().info("OMNI_121_SMOKE_RESULT pass={} world={} {}", pass, WORLD, result);
        mc.stop();
    }
}
