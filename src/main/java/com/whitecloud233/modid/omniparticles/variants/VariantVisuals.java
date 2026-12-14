package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Source variant_fx.py's BURST=7, BURST_VARIANT=4 ABI. Every coefficient in the
 * actual pictures is in the vendored voxel_morph_variant_fx and sand_fx includes. */
public final class VariantVisuals {
    public enum Motif {
        GEYSER_PILLAR(0,1.1f), CHAIN_ARC(1,.65f), ELASTIC_WAVE(2,.8f), SPORE_BLOOM(3,1.2f),
        HYDRO_VORTEX(4,.95f), CRYSTAL_CHIME(5,1f), WHIP_SLASH(6,.5f), PRISM_TALISMAN(7,1f),
        SAND_SURGE(8,.9f), SHELL_VENT(9,.75f), LOTUS_LANTERN(10,1.3f), THERMAL_FLASH(11,.85f);

        private final int code;
        private final float seconds;

        Motif(int code, float seconds) { this.code = code; this.seconds = seconds; }
        public int code() { return code; }
        public float seconds() { return seconds; }
    }

    public static final int MODE = 7;
    public static final float PARAMETER = 4;
    private VariantVisuals() {}

    public static boolean burst(ServerPlayer owner, Element recipe, Motif motif, Vec3 origin, Vec3 end,
                                double radius, double power, boolean aimed) {
        if (!owner.isAlive() || owner.isSpectator() || !finite(origin)
                || end != null && (!finite(end) || end.distanceToSqr(origin) > 48*48)
                || !owner.level().hasChunkAt(BlockPos.containing(origin))) return false;
        float scale = MorphSessions.current(owner).scale();
        var frame = encode(recipe,motif,origin,end,scale,radius,power,aimed);
        if (frame == null) return false;
        return BedrockFxWire.send(owner,MODE,PARAMETER,origin,frame.a,frame.b,frame.c,motif.seconds(),true);
    }

    /** Model pixels, relative to the proxy. Bedrock reverses the Z component at
     * the aimed-cast branch, not when submitting the packet. World camera work
     * stays in the renderer; the fixture can verify these values independently. */
    public static Frame encode(Element recipe, Motif motif, Vec3 origin, Vec3 end,
                               double scale, double radius, double power, boolean aimed) {
        if (recipe == null || motif == null || !finite(origin) || end != null && !finite(end)
                || !Double.isFinite(scale) || !Double.isFinite(radius) || !Double.isFinite(power)) return null;
        boolean contact = aimed && end != null;
        Vec3 offset = (end == null ? Vec3.ZERO : end.subtract(origin)).scale(16);
        if (!finite(offset)) return null;
        return new Frame(new float[]{(float)offset.x,(float)offset.y,(float)-offset.z,(float)(16*clamp(radius*scale,.25,12))},
                new float[]{motif.code,motif.seconds,(float)clamp(power,0,1),contact ? 1 : 0},
                new float[]{coatCode(recipe),0,0,0});
    }

    public record Frame(float[] a, float[] b, float[] c) {}

    public static int coatCode(Element recipe) {
        return switch (recipe) {
            case STEAM -> 1; case STORM -> 2; case PULSE -> 3;
            case LANTERN -> 4; case WATER -> 5; case AMBER -> 6;
        };
    }

    private static double clamp(double value,double low,double high) { return Math.min(high,Math.max(low,value)); }

    private static boolean finite(Vec3 value) { return value != null && Double.isFinite(value.lengthSqr()); }
}
