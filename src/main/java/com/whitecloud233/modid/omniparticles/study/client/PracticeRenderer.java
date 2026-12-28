package com.whitecloud233.modid.omniparticles.study.client;

import com.whitecloud233.modid.omniparticles.client.render.MobParticleRenderer;
import com.whitecloud233.modid.omniparticles.combat.MobParticleScene;
import com.whitecloud233.modid.omniparticles.combat.MobParticleSpecies;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** A private target uses the same 1,728-grain rig as a real victim without spawning a mob. */
@net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class PracticeRenderer {
    private PracticeRenderer() {}
    @SubscribeEvent public static void practiceFrame(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || !StudyView.data().contains("target")) return;
        var p = Minecraft.getInstance().player;
        if (p==null) return;
        var t = StudyView.data().getCompound("target");
        if (!t.hasUUID("id")) return;
        Vec3 pos = new Vec3(t.getDouble("x"),t.getDouble("y"),t.getDouble("z"));
        boolean elite = t.getBoolean("elite");
        long last = t.getLong("hit");
        int mode = !t.getBoolean("pile") ? MobParticleScene.LIVE : t.getLong("gather")>=0 ? MobParticleScene.GATHER : MobParticleScene.PILE;
        var row = new MobParticleScene.Row(t.getUUID("id"),-1,p.getUUID(),mode,MobParticleSpecies.slot(elite?"iron_golem":"zombie"),
                t.getBoolean("shard")?.32f:1,false,pos,180,elite?1.4f:.6f,elite?2.7f:1.95f,
                t.getLong("born"),t.getLong("until"),last,last,.55f,new Vec3(0,.3,.1),null,t.getInt("layers")/5f,
                pos.y,t.getLong("gather"),null,0);
        MobParticleRenderer.drawPractice(event,row,StudyView.now()+event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }
}
