package com.whitecloud233.modid.omniparticles;

import com.whitecloud233.modid.omniparticles.client.render.external.ExternalSurfaceCheck;
import com.whitecloud233.modid.omniparticles.client.render.external.NativeBodyCaptureCheck;
import com.whitecloud233.modid.omniparticles.client.render.external.NativeCaptureCheck;
import com.whitecloud233.modid.omniparticles.combat.GrainPoolCheck;
import com.whitecloud233.modid.omniparticles.combat.MobParticleBudgetCheck;
import com.whitecloud233.modid.omniparticles.elements.ElementRulesCheck;
import com.whitecloud233.modid.omniparticles.elements.client.ReactionContractCheck;
import com.whitecloud233.modid.omniparticles.elements.client.ReactionGeometryCheck;
import com.whitecloud233.modid.omniparticles.mimic.AutoEcologyMiningWindowCheck;
import com.whitecloud233.modid.omniparticles.mimic.AutoEcologyRulesCheck;
import com.whitecloud233.modid.omniparticles.network.DimensionSnapshotBufferCheck;
import com.whitecloud233.modid.omniparticles.settings.BoardingPolicyCheck;

/** Runs the independently usable regression programs in one small JVM. */
public final class OmniRegressionSuite {
    private OmniRegressionSuite() {}

    public static void main(String[] args) {
        OmniConfigBootstrapCheck.main(args);
        ExternalSurfaceCheck.main(args);
        NativeBodyCaptureCheck.main(args);
        NativeCaptureCheck.main(args);
        GrainPoolCheck.main(args);
        MobParticleBudgetCheck.main(args);
        ElementRulesCheck.main(args);
        ReactionContractCheck.main(args);
        ReactionGeometryCheck.main(args);
        AutoEcologyMiningWindowCheck.main(args);
        AutoEcologyRulesCheck.main(args);
        DimensionSnapshotBufferCheck.main(args);
        BoardingPolicyCheck.main(args);
        System.out.println("OmniParticles standalone regressions passed");
    }
}
