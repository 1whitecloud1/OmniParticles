package com.whitecloud233.modid.omniparticles.settings;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server relationship facts for cooperation, buffs and skill selection. Not a grant of inventory access
 * or permission to deal damage: callers still enforce proximity, consent and vanilla PvP rules. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class PlayerRelations {
    private static final String TEAM = "vm_team_";
    private static final int REVEAL_TICKS = 20 * 20; // entity/balance.py: REVEAL_ATTACK = tick(20)
    private record Pair(UUID first, UUID second) {
        static Pair of(Player a, Player b) {
            UUID x=a.getUUID(), y=b.getUUID();
            return x.compareTo(y)<0 ? new Pair(x,y) : new Pair(y,x);
        }
    }
    private static final Map<Pair,Long> RIVALS = new HashMap<>();
    private PlayerRelations() {}

    private static boolean tagged(Player p) {
        for (String tag:p.getTags()) if (tag.startsWith(TEAM)) return true;
        return false;
    }

    public static boolean sameTeam(Player a, Player b) {
        if (a.isAlliedTo(b) || b.isAlliedTo(a)) return true;
        for (String tag:a.getTags()) if (tag.startsWith(TEAM) && b.getTags().contains(tag)) return true;
        return false;
    }

    /** An unassigned player starts friendly. Only actual PvP involving a mimic establishes rivalry. */
    public static boolean friendly(Player a, Player b) {
        if (a==b) return true;
        if (a.level()!=b.level()) return false;
        if (sameTeam(a,b)) return true;
        if (a.getTeam()!=null && b.getTeam()!=null || tagged(a) && tagged(b)) return false;
        if (!(a instanceof ServerPlayer owner) || !(b instanceof ServerPlayer) || RIVALS.isEmpty()) return true;
        return RIVALS.getOrDefault(Pair.of(a,b),-1L)<=owner.serverLevel().getServer().overworld().getGameTime();
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damaged(LivingDamageEvent event) {
        if (event.getAmount()<=0 || event.isCanceled() || !(event.getEntity() instanceof ServerPlayer b)
                || !(event.getSource().getEntity() instanceof ServerPlayer a)
                || a==b || a.level()!=b.level() || sameTeam(a,b)
                || !a.serverLevel().getServer().isPvpAllowed() || !a.canHarmPlayer(b)) return;
        if ("entity".equals(MorphSessions.current(a).form()) || "entity".equals(MorphSessions.current(b).form()))
            RIVALS.put(Pair.of(a,b), a.serverLevel().getServer().overworld().getGameTime()+REVEAL_TICKS);
    }
    @SubscribeEvent public static void prune(TickEvent.ServerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || RIVALS.isEmpty() || e.getServer().getTickCount()%20!=0) return;
        long now=e.getServer().overworld().getGameTime();
        RIVALS.values().removeIf(until->until<=now);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            RIVALS.keySet().removeIf(k->k.first().equals(p.getUUID()) || k.second().equals(p.getUUID()));
    }
    @SubscribeEvent public static void stop(ServerStoppingEvent e) { RIVALS.clear(); }
}
