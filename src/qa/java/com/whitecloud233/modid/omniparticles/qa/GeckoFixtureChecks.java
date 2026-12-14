package com.whitecloud233.modid.omniparticles.qa;

/** The QA profile must prove actual runtime pipeline selection, not just a Gradle flag. */
final class GeckoFixtureChecks {
    private GeckoFixtureChecks() {}
    static String mode() {return System.getProperty("omniparticles.geckoFixture.shaders","");}
    record Result(boolean pass,String evidence) {}
    static Result shaderMode() {
        String mode=mode();
        try {
            var iris=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var api=iris.getMethod("getInstance").invoke(null);
            boolean active=(boolean)iris.getMethod("isShaderPackInUse").invoke(api);
            Object pack=Class.forName("net.irisshaders.iris.Iris").getMethod("getCurrentPackName").invoke(null);
            return new Result(mode.equals("on") && active && "photon_v1.3b.zip".equals(pack)
                    || mode.equals("off") && !active, "wanted="+mode+" active="+active+" pack="+pack);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return new Result(false,"Iris API validation failed: "+e);
        }
    }
}
