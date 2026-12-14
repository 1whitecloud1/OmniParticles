package com.whitecloud233.modid.omniparticles.qa;

import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import com.whitecloud233.modid.omniparticles.settings.PlayerRelations;
import java.util.UUID;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;

/** Server-side decision assertions with two connected Survival players, not hit/render evidence. */
final class ObserverRelationsQa {
    private static final String GOLD = "vm_team_omni_qa_gold";
    private static final String BLUE = "vm_team_omni_qa_blue";
    private static volatile String outcome = "pending";
    private ObserverRelationsQa() {}

    static String outcome() { return outcome; }

    static void run(IntegratedServer server, UUID owner, UUID witness) {
        server.execute(() -> {
            ServerPlayer actor=server.getPlayerList().getPlayer(owner);
            ServerPlayer guest=server.getPlayerList().getPlayer(witness);
            if(actor==null || guest==null) { outcome="players missing"; return; }
            if(actor.getTags().stream().anyMatch(t->t.startsWith("vm_team_"))
                    ||guest.getTags().stream().anyMatch(t->t.startsWith("vm_team_"))) {
                outcome="pre-existing teams"; return;
            }
            boolean previousPvp=server.isPvpAllowed();
            try {
                server.setPvpAllowed(true);
                check(actor,guest,true,false,"unassigned");
                actor.addTag(GOLD); guest.addTag(GOLD);
                check(actor,guest,true,false,"same team");
                guest.removeTag(GOLD); guest.addTag(BLUE);
                check(actor,guest,false,true,"opposed teams");
                server.setPvpAllowed(false);
                check(actor,guest,false,false,"PvP disabled");
                outcome="passed";
                LogUtils.getLogger().info("OMNI_OBSERVE_RELATIONS pass=true checked=unassigned,sameTeam,opposingTeams,pvpDisabled scope=server_predicates");
            } catch (IllegalStateException failed) {
                outcome=failed.getMessage();
                LogUtils.getLogger().error("OMNI_OBSERVE_RELATIONS pass=false {}",outcome);
            } finally {
                actor.removeTag(GOLD);
                guest.removeTag(GOLD); guest.removeTag(BLUE);
                server.setPvpAllowed(previousPvp);
            }
        });
    }

    private static void check(ServerPlayer a,ServerPlayer b,boolean friendly,boolean target,String cue) {
        if(PlayerRelations.friendly(a,b)!=friendly||PlayerRelations.friendly(b,a)!=friendly||
                CombatRelations.eligible(a,b,true)!=target||CombatRelations.eligible(a,b,false)!=target||
                CombatRelations.eligible(b,a,true)!=target||CombatRelations.eligible(b,a,false)!=target)
            throw new IllegalStateException(cue);
    }
}
