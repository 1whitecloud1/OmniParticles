package com.whitecloud233.modid.omniparticles.qa;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Dev-only real game launcher. No production source references this package. */
@EventBusSubscriber(modid = "omniparticles", value = Dist.CLIENT)
public final class NativeQaDriver {
    private static final Logger LOG = LoggerFactory.getLogger("OmniNativeQA");
    private static final String WORLD = "omni-native-" + Instant.now().toEpochMilli();
    private static final List<Scenario> ALL_SCENARIOS = List.of(
            new Scenario("P1", "P1Steps", 180),
            new Scenario("P2", "FormSteps", 580),
            new Scenario("P3", "MimicSteps", 455),
            new Scenario("P3_NATIVE", "MimicNativeActionsSteps", 320),
            new Scenario("WIND", "WindCompatibilitySteps", 222),
            new Scenario("P4", "CombatSteps", 460),
            new Scenario("P5", "ElementSteps", 1740),
            new Scenario("VARIANTS", "VariantSteps", 470),
            new Scenario("PURGE", "ElementEndgameSteps", 310),
            new Scenario("SHADER_P5", "ReactionShaderSteps", 165),
            new Scenario("SHADER_P4", "CombatShaderSteps", 290),
            new Scenario("SHADER_VARIANTS", "VariantShaderSteps", 1070),
            new Scenario("SHADER_PLATFORM", "PlatformShaderSteps", 655),
            new Scenario("SHADER_PLATFORM_STATIC", "PlatformStaticSteps", 140),
            new Scenario("SHADER_COMBAT_PORT", "CombatPortShaderSteps", 1040),
            new Scenario("SHADER_EYES", "EyeShaderSteps", 145),
            new Scenario("SHADER_ORGANS", "OrganShaderSteps", 775),
            new Scenario("SHADER_P5_PARITY", "P5ParitySteps", 330),
            new Scenario("SHADER_FORMS", "FormShaderSteps", 1560),
            new Scenario("SHADER_BASE", "BaseShaderSteps", 390),
            new Scenario("SHADER_CLOUD", "MimicCloudShaderSteps", 140),
            new Scenario("SHADER_BODY_COATS", "BodyCoatSteps", 1240),
            new Scenario("SHADER_BODY_PUDDLE", "PuddleCoatSteps", 430),
            new Scenario("SHADER_UI_HUD", "UiHudSteps", 190),
            new Scenario("SHADER_UI_EXTRAS", "UiExtrasSteps", 190),
            new Scenario("SHADER_UI_PAGES", "UiPagesSteps", 265),
            new Scenario("SHADER_SCOUT", "ScoutSteps", 375),
            new Scenario("SHADER_DISCRETE_LOADOUT", "DiscreteLoadoutSteps", 230),
            new Scenario("SHADER_ATTACHED", "AttachedOrganSteps", 385),
            new Scenario("SHADER_REMAINS", "RemainsShaderSteps", 360),
            new Scenario("SHADER_BODY_TRAVEL", "BodyTravelSteps", 505),
            new Scenario("SHADER_TRANSFER", "PointTransferSteps", 278),
            new Scenario("SHADER_WOUND_CONTACT", "WoundContactSteps", 178),
            new Scenario("SHADER_REMAINS_CROSS", "CrossRemainsSteps", 456),
            new Scenario("SHADER_ATTACH_FLOW", "AttachmentFlowSteps", 245),
            new Scenario("SHADER_WING_PILOT", "WingPilotSteps", 360),
            new Scenario("SHADER_WING_TRIO", "WingTrioSteps", 160),
            new Scenario("SHADER_MOB_ASSIMILATION", "MobAssimilationSteps", 350),
            new Scenario("SHADER_GRAVITY_ELEMENT_BODY", "GravityElementBodySteps", 850),
            new Scenario("SHADER_DECOY_CAMO", "DecoyCamoSteps", 1116),
            new Scenario("AUTO_MORPH", "AutoMorphSteps", 540),
            new Scenario("SHADER_COMBO", "ComboShaderSteps", 480),
            new Scenario("SHADER_MOB_GUARD", "MobParticleGuardSteps", 220),
            new Scenario("AUTO_FIELD", "AutoFieldSteps", 470),
            new Scenario("AUTO_MINING", "AutoMiningSteps", 570),
            new Scenario("SHADER_DECOY_BEARING", "DecoyBearingSteps", 90),
            new Scenario("SHADER_EXTERNAL_MOB", "ExternalMobVoxelSteps", 300),
            new Scenario("SHADER_VANILLA_POSE", "VanillaPoseSteps", 180),
            new Scenario("SHADER_SLIM_ARMS", "SlimArmsSteps", 120),
            new Scenario("SHADER_OCULUS_LANES", "OculusLaneSteps", 230),
            new Scenario("SHADER_OCULUS_SKILL_DEPTH", "OculusSkillDepthSteps", 197),
            new Scenario("HANDOFF_FOCUS", "MainSkillHandoffSteps", 130),
            new Scenario("AWAKENING", "AwakeningSteps", 1082),
            new Scenario("AWAKE_LENS", "AwakeningLensSteps", AwakeningLensSteps.TICKS),
            new Scenario("AWAKE_DURATION", "AwakeningDurationSteps", AwakeningDurationSteps.TICKS));
    private static final List<Scenario> SCENARIOS = selected();
    private static int titleTicks, playableTicks, phaseIndex, relative = -25;
    private static boolean created, ended, phaseSetUp, unsupported;
    private static Method testStep;

    private NativeQaDriver() {}

    private record Scenario(String phase, String stepClass, int end) {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (ended || !Boolean.getBoolean("omniparticles.nativeQa")) return;
        Minecraft mc = Minecraft.getInstance();
        if (!mc.gameDirectory.toPath().toAbsolutePath().normalize().getFileName().toString().equalsIgnoreCase("omni-qa")) {
            ended = true;
            LOG.error("OMNI_NATIVE_REFUSED wrong game directory");
            return;
        }
        if (!created) {
            if (mc.getOverlay() == null && mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen onboarding) {
                onboarding.onClose(); // Vanilla saves only this isolated instance's first-run preference.
                LOG.info("OMNI_NATIVE_ACCESSIBILITY_DISMISSED isolatedProfile=true");
                return;
            }
            if (mc.getOverlay() != null || !(mc.screen instanceof TitleScreen) || ++titleTicks < 16) return;
            create(mc);
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        var server = mc.getSingleplayerServer();
        if (!WORLD.equals(server.getWorldData().getLevelName())) {
            ended = true;
            LOG.error("OMNI_NATIVE_REFUSED world mismatch");
            return;
        }
        if (++playableTicks < 65) return;
        if (playableTicks == 65) LOG.info("OMNI_NATIVE_WORLD world={} integrated=true renderer={}",
                WORLD, com.mojang.blaze3d.platform.GlUtil.getRenderer());

        if (phaseIndex >= SCENARIOS.size()) {
            ended = true;
            LOG.info("OMNI_NATIVE_FINISHED world={} driverError={} (individual assertion logs hold results)", WORLD, unsupported);
            mc.stop();
            return;
        }
        var scenario = SCENARIOS.get(phaseIndex);
        if (!phaseSetUp) {
            phaseSetUp = true;
            if (!select(scenario)) { advance(); return; }
            int ordinal = ALL_SCENARIOS.indexOf(scenario);
            if (ordinal > 0) moveToFixture(mc, ordinal);
        }
        if (relative >= 0 && relative <= scenario.end) {
            try {
                testStep.invoke(null, mc, relative);
                if (captureAt(scenario.phase, relative)) {
                    int frameTick = relative;
                    String image = WORLD + "-" + scenario.phase.toLowerCase(java.util.Locale.ROOT) + "-" + frameTick + ".png";
                    net.minecraft.client.Screenshot.grab(mc.gameDirectory, image, mc.getMainRenderTarget(),
                            result -> LOG.info("OMNI_NATIVE_SCREEN phase={} tick={} {}", scenario.phase, frameTick, result.getString()));
                }
            } catch (ReflectiveOperationException | RuntimeException error) {
                LOG.error("OMNI_NATIVE_SCENARIO_ERROR phase={} tick={}", scenario.phase, relative, error);
                unsupported = true;
                advance();
                return;
            }
        }
        if (++relative > scenario.end + 5) advance();
    }

    private static List<Scenario> selected() {
        String only=System.getProperty("omniparticles.qa.phases","").trim();
        if(only.isEmpty())return ALL_SCENARIOS.stream().filter(s -> !s.phase.equals("PURGE") && !s.phase.equals("HANDOFF_FOCUS") && !s.phase.equals("AWAKENING") && !s.phase.equals("AWAKE_LENS")
                && !s.phase.equals("AWAKE_DURATION") && !s.phase.equals("AUTO_MORPH")
                && !s.phase.equals("AUTO_FIELD") && !s.phase.startsWith("SHADER_")).toList();
        var names=java.util.Set.copyOf(java.util.Arrays.stream(only.split(","))
                .map(s -> s.trim().toUpperCase(java.util.Locale.ROOT)).filter(s -> !s.isEmpty()).toList());
        var selection=ALL_SCENARIOS.stream().filter(s -> names.contains(s.phase)).toList();
        if(selection.isEmpty()||selection.size()!=names.size())
            throw new IllegalArgumentException("Unrecognized QA phase: "+only);
        return selection;
    }

    private static boolean captureAt(String phase, int tick) {
        return switch (phase) {
            case "P1" -> tick == 32;
            case "P2" -> tick == 54 || tick == 110 || tick == 165 || tick == 207 || tick == 366 || tick == 411;
            case "P3" -> tick == 25 || tick == 98 || tick == 124 || tick == 198 || tick == 269 || tick == 355 || tick == 371 || tick == 431;
            case "P3_NATIVE" -> tick == 65 || tick == 263 || tick == 299;
            case "WIND" -> tick == 35 || tick == 105 || tick == 164;
            case "P4" -> tick == 36 || tick == 81 || tick == 111 || tick == 162;
            case "PURGE" -> tick == 287;
            case "P5" -> tick == 49 || tick == 1659 || tick == 1729 || tick >= 141 && tick < 1360 && (tick - 141) % 84 == 0;
            case "VARIANTS" -> tick == 45 || tick == 205 || tick == 340;
            case "SHADER_VARIANTS" -> VariantShaderSteps.captureAt(tick);
            case "SHADER_PLATFORM" -> PlatformShaderSteps.captureAt(tick);
            case "SHADER_PLATFORM_STATIC" -> PlatformStaticSteps.captureAt(tick);
            case "SHADER_EYES" -> tick==13 || tick==30 || tick==44 || tick==62 || tick==91 || tick==126 || tick==132 || tick==141;
            case "AWAKENING", "AWAKE_LENS", "AWAKE_DURATION", "SHADER_FORMS" -> phaseCapture(tick);
            case "SHADER_P5_PARITY" -> phaseCapture(tick);
            case "SHADER_UI_HUD" -> phaseCapture(tick);
            case "SHADER_UI_PAGES" -> phaseCapture(tick);
            case "SHADER_SCOUT" -> phaseCapture(tick);
            case "SHADER_REMAINS" -> phaseCapture(tick);
            case "SHADER_REMAINS_CROSS" -> phaseCapture(tick);
            case "SHADER_ATTACH_FLOW" -> false; // The fixture saves actual measured frames.
            case "SHADER_WING_PILOT" -> phaseCapture(tick);
            case "SHADER_WING_TRIO" -> phaseCapture(tick);
            case "SHADER_MOB_ASSIMILATION", "SHADER_GRAVITY_ELEMENT_BODY" -> false; // Record measured draw frames.
            case "SHADER_MOB_GUARD", "SHADER_EXTERNAL_MOB" -> false;
            case "SHADER_DECOY_CAMO", "AUTO_MORPH", "AUTO_FIELD", "SHADER_DECOY_BEARING" -> phaseCapture(tick);
            case "SHADER_BODY_TRAVEL" -> phaseCapture(tick);
            case "SHADER_TRANSFER" -> phaseCapture(tick);
            case "SHADER_WOUND_CONTACT" -> phaseCapture(tick);
            case "SHADER_DISCRETE_LOADOUT" -> tick==50 || tick==110 || tick==154;
            case "HANDOFF_FOCUS" -> tick==25 || tick==45 || tick==78 || tick==110;
            case "SHADER_UI_EXTRAS" -> tick==36 || tick==83 || tick==151;
            case "SHADER_BODY_PUDDLE" -> tick>=48&&tick<=388&&(tick-48)%68==0;
            case "SHADER_CLOUD" -> tick==55 || tick==69;
            case "SHADER_COMBO" -> tick>=63 && tick<=383 && (tick-63)%40==0;
            default -> false;
        };
    }

    private static boolean phaseCapture(int tick) {
        try {
            return Boolean.TRUE.equals(testStep.getDeclaringClass().getMethod("captureAt",int.class).invoke(null,tick));
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Could not sample the form fixture",ex);
        }
    }


    private static void create(Minecraft mc) {
        created = true;
        mc.options.pauseOnLostFocus = false; // only this assertion instance's in-memory option
        mc.options.renderDistance().set(8);
        mc.options.simulationDistance().set(6);
        mc.options.framerateLimit().set(60);
        var rules = new GameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        var settings = new LevelSettings(WORLD, GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules,
                WorldDataConfiguration.DEFAULT);
        LOG.info("OMNI_NATIVE_BEGIN world={} gameDir={}", WORLD, mc.gameDirectory.getName());
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(724599L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                        .value().createWorldDimensions(), mc.screen);
    }

    private static boolean select(Scenario scenario) {
        try {
            testStep = Class.forName(NativeQaDriver.class.getPackageName() + "." + scenario.stepClass)
                    .getMethod("step", Minecraft.class, int.class);
            LOG.info("OMNI_NATIVE_SCENARIO_BEGIN phase={}", scenario.phase);
            return true;
        } catch (ReflectiveOperationException error) {
            LOG.error("OMNI_NATIVE_NO_SCENARIO phase={}", scenario.phase, error);
            unsupported = true;
            return false;
        }
    }

    private static void advance() {
        phaseIndex++;
        relative = -25;
        phaseSetUp = false;
    }

    private static void moveToFixture(Minecraft mc, int number) {
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(id);
            if (player == null) return;
            var level = player.serverLevel();
            var spawn = level.getSharedSpawnPos();
            int x = spawn.getX() + 16 * (number % 8);
            int z = spawn.getZ() + 8 + 18 * (number / 8);
            if (!level.hasChunkAt(new net.minecraft.core.BlockPos(x, spawn.getY(), z))) {
                LOG.warn("OMNI_NATIVE_FIXTURE_MOVE_SKIPPED phase={} unloaded", number + 1);
                return;
            }
            double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            player.connection.teleport(x + .5, y, z + .5, 0f, 0f);
        });
    }
}
