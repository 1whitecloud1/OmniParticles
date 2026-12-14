package com.whitecloud233.modid.omniparticles.qa;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

/** The QA profile must prove actual runtime pipeline selection, not just a Gradle flag. */
final class GeckoFixtureChecks {
    private GeckoFixtureChecks() {}
    static String mode() {return System.getProperty("omniparticles.geckoFixture.shaders","");}
    record Result(boolean pass,String evidence) {}
    static Result creatureRenderers(Minecraft game, LivingEntity first, LivingEntity second) {
        if (first == null || second == null) return new Result(false, "real sample actors not loaded");
        var mods = ModList.get();
        var geckoVersion = mods.getModContainerById("geckolib")
                .map(c -> c.getModInfo().getVersion().toString()).orElse("missing");
        var creaturesVersion = mods.getModContainerById("crittersandcompanions")
                .map(c -> c.getModInfo().getVersion().toString()).orElse("missing");
        try {
            var base = Class.forName("software.bernie.geckolib.renderer.GeoEntityRenderer");
            var a = game.getEntityRenderDispatcher().getRenderer(first);
            var b = game.getEntityRenderDispatcher().getRenderer(second);
            return new Result(base.isInstance(a) && base.isInstance(b) && a.getClass() != b.getClass()
                    && "4.7.6".equals(geckoVersion) && creaturesVersion.endsWith("2.3.3"),
                    "versions=" + geckoVersion + "/" + creaturesVersion + " actualRenderers="
                            + a.getClass().getName() + ", " + b.getClass().getName());
        } catch (ReflectiveOperationException | LinkageError failure) {
            return new Result(false, "Gecko renderer unavailable: " + failure);
        }
    }

    static Result shaderMode() {
        String mode=mode();
        try {
            var iris=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var api=iris.getMethod("getInstance").invoke(null);
            boolean active=(boolean)iris.getMethod("isShaderPackInUse").invoke(api);
            Object pack=Class.forName("net.irisshaders.iris.Iris").getMethod("getCurrentPackName").invoke(null);
            var expected = System.getProperty("omniparticles.geckoFixture.pack", "");
            return new Result(mode.equals("on") && active && expected.equals(pack)
                    || (mode.equals("off") || mode.equals("standalone")) && !active,
                    "wanted="+mode+" expected="+expected+" active="+active+" pack="+pack);
        } catch (ClassNotFoundException e) {
            return new Result(mode.equals("standalone"), "wanted="+mode+" Iris absent: "+e.getMessage());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return new Result(false,"Iris API validation failed: "+e);
        }
    }
}
