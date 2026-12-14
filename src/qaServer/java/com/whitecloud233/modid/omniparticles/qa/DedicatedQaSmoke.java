package com.whitecloud233.modid.omniparticles.qa;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

/** Exercises a dedicated JVM and datapack/runtime registries, without using client classes. */
@EventBusSubscriber(modid = Omniparticles.MODID)
public final class DedicatedQaSmoke {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int QA_TICKS = 60;
    private static final String WORLD = "omni-dedicated-smoke-world";
    private static MinecraftServer running;
    private static List<String> failures;
    private static int ticks;

    private DedicatedQaSmoke() {}

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!Boolean.getBoolean("omniparticles.dedicatedQa")) return;
        MinecraftServer server = event.getServer();
        failures = new ArrayList<>();
        ticks = 0;
        running = server;
        if (!(server instanceof DedicatedServer dedicated)) {
            failures.add("not a physical dedicated server");
        } else {
            var config = dedicated.getProperties();
            if (!"127.0.0.1".equals(config.serverIp) || config.serverPort != 25949) failures.add("non-QA bind settings");
            if (!WORLD.equals(config.levelName)) failures.add("non-QA world");
        }
        if (server.overworld() == null) failures.add("missing overworld");
        if (!BuiltInRegistries.ITEM.containsKey(id("handbook"))) failures.add("handbook is not registered");
        if (!BuiltInRegistries.ITEM.containsKey(id("wind_charge"))) failures.add("wind_charge is not registered");
        if (!BuiltInRegistries.BLOCK.containsKey(id("mimic_relay"))) failures.add("mimic_relay is not registered");
        for (String recipe : List.of("handbook", "wind_charge")) {
            if (server.getRecipeManager().byKey(id(recipe)).isEmpty()) failures.add("missing recipe " + recipe);
        }
        var damageTypes = server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        for (String damageType : List.of("deconstruct", "organ_segment", "reaction")) {
            if (!damageTypes.containsKey(id(damageType))) failures.add("missing damage type " + damageType);
        }
        LOG.info("OMNI_DEDICATED_QA_STARTED class={} failures={}", server.getClass().getSimpleName(), failures);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Omniparticles.MODID, path);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer() != running || ++ticks < QA_TICKS) return;
        MinecraftServer server = running;
        running = null;
        LOG.info("OMNI_DEDICATED_QA_RESULT pass={} ticks={} failures={}", failures.isEmpty(), ticks, failures);
        // Stop one isolated JVM, including when assertions fail; require pass=true in the log.
        server.halt(false);
    }
}
