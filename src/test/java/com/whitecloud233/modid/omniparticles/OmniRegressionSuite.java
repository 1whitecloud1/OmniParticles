package com.whitecloud233.modid.omniparticles;

import com.whitecloud233.modid.omniparticles.awakening.AwakeningCheck;
import com.whitecloud233.modid.omniparticles.awakening.AwakeningResourcesCheck;
import com.whitecloud233.modid.omniparticles.awakening.AwakeningRulesCheck;
import com.whitecloud233.modid.omniparticles.awakening.client.AwakeningPoseCheck;
import com.whitecloud233.modid.omniparticles.awakening.client.AwakeningScoreCheck;
import com.whitecloud233.modid.omniparticles.client.render.external.ExternalSurfaceCheck;
import com.whitecloud233.modid.omniparticles.client.render.external.NativeBodyCaptureCheck;
import com.whitecloud233.modid.omniparticles.client.render.external.NativeCaptureCheck;
import com.whitecloud233.modid.omniparticles.combat.GrainPoolCheck;
import com.whitecloud233.modid.omniparticles.combat.MobParticleBudgetCheck;
import com.whitecloud233.modid.omniparticles.combat.WingRainRulesCheck;
import com.whitecloud233.modid.omniparticles.elements.ElementRulesCheck;
import com.whitecloud233.modid.omniparticles.elements.client.ReactionContractCheck;
import com.whitecloud233.modid.omniparticles.elements.client.ReactionGeometryCheck;
import com.whitecloud233.modid.omniparticles.growth.GrowthRulesCheck;
import com.whitecloud233.modid.omniparticles.mimic.AutoEcologyMiningWindowCheck;
import com.whitecloud233.modid.omniparticles.mimic.AutoEcologyRulesCheck;
import com.whitecloud233.modid.omniparticles.mimic.MimicGrowthCheck;
import com.whitecloud233.modid.omniparticles.network.DimensionSnapshotBufferCheck;
import com.whitecloud233.modid.omniparticles.settings.BoardingPolicyCheck;
import com.whitecloud233.modid.omniparticles.settings.PreferenceCheck;
import com.whitecloud233.modid.omniparticles.study.CraftStudiesCheck;
import com.whitecloud233.modid.omniparticles.study.MotionBioCheck;
import com.whitecloud233.modid.omniparticles.study.ResearchCheck;
import com.whitecloud233.modid.omniparticles.tuning.TuningCodecCheck;
import com.whitecloud233.modid.omniparticles.tuning.TuningRulesCheck;
import com.whitecloud233.modid.omniparticles.tuning.client.TuningEditorCheck;

/** Runs the independently usable regression programs in one small JVM. */
public final class OmniRegressionSuite {
    private OmniRegressionSuite() {}

    public static void main(String[] args) {
        OmniConfigBootstrapCheck.main(args);
        AwakeningCheck.main(args);
        AwakeningResourcesCheck.main(args);
        AwakeningRulesCheck.main(args);
        AwakeningPoseCheck.main(args);
        AwakeningScoreCheck.main(args);
        ExternalSurfaceCheck.main(args);
        NativeBodyCaptureCheck.main(args);
        NativeCaptureCheck.main(args);
        GrainPoolCheck.main(args);
        MobParticleBudgetCheck.main(args);
        WingRainRulesCheck.main(args);
        ElementRulesCheck.main(args);
        ReactionContractCheck.main(args);
        ReactionGeometryCheck.main(args);
        GrowthRulesCheck.main(args);
        AutoEcologyMiningWindowCheck.main(args);
        AutoEcologyRulesCheck.main(args);
        MimicGrowthCheck.main(args);
        DimensionSnapshotBufferCheck.main(args);
        BoardingPolicyCheck.main(args);
        PreferenceCheck.main(args);
        CraftStudiesCheck.main(args);
        MotionBioCheck.main(args);
        ResearchCheck.main(args);
        TuningCodecCheck.main(args);
        TuningRulesCheck.main(args);
        TuningEditorCheck.main(args);
        System.out.println("OmniParticles standalone regressions passed");
    }
}
