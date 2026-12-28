package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod.EventBusSubscriber(modid = "omniparticles", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CrossFormChain {
    private static final java.util.List<String> FORMS = ComboShader.FORMS;
    private static final Map<ServerPlayer, Chain> CHAIN = new WeakHashMap<>();
    private static final int[] SURPLUS = {0,20,35,55,80,120};
    private static final float[] POWER = {1,1,1,1.1f,1.2f,1.2f};
    private static final float[] COOLDOWN = {1,1,.85f,.75f,.65f,.55f};

    private CrossFormChain() {}
    private static final class Chain {
        int rank;
        long until, combatUntil, maxEffect, maxSurplus, nextEntry;
        String last = "", pending = "";
        long lastHit = -1;
    }

    private static long now(ServerPlayer player) { return player.serverLevel().getServer().getTickCount(); }
    public static int rank(ServerPlayer player) {
        var chain = CHAIN.get(player);
        return chain == null || chain.until <= now(player) ? 0 : chain.rank;
    }
    public static int remaining(ServerPlayer player){var row=CHAIN.get(player);return row==null?0:(int)Math.max(0,Math.min(80,row.until-now(player)));}

    public static float reactionFactor(ServerPlayer player) { return POWER[rank(player)]; }
    public static float cooldownFactor(ServerPlayer player) { return COOLDOWN[rank(player)]; }

    @SubscribeEvent
    public static void install(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> MorphSessions.listen(change -> {
            var p = change.player();
            var row = CHAIN.get(p);
            if (row == null || change.before().form().equals(change.after().form())) return;
            String from = change.before().form(), to = change.after().form();
            if (!FORMS.contains(to)) {
                CHAIN.remove(p);
            } else if (FORMS.contains(from) && row.combatUntil > now(p)) {
                row.pending = to;
                long time=now(p);
                if(time>=row.nextEntry && ComboShader.entry(p,to)) row.nextEntry=time+30;
            }
        }));
    }

    static void contact(ServerPlayer player) {
        String form = MorphSessions.current(player).form();
        if (!FORMS.contains(form)) return;
        var row = CHAIN.computeIfAbsent(player, p -> new Chain());
        long time = now(player);
        if (row.lastHit == time && form.equals(row.last)) return;
        if (row.pending.equals(form) && !form.equals(row.last) && row.combatUntil > time) {
            advance(player,row,1);
            com.whitecloud233.modid.omniparticles.growth.Growth.relay(player, form);
            ElementSurplus.creditCombat(player,25,false);
        }
        row.pending = "";
        row.last = form;
        row.lastHit = time;
        row.combatUntil = time + 40;
    }

    static void reaction(ServerPlayer player, boolean ternary) {
        advance(player,CHAIN.computeIfAbsent(player,p -> new Chain()),ternary ? 3 : 2);
    }

    private static void advance(ServerPlayer player, Chain row, int amount) {
        long time = now(player);
        int before = rank(player);
        int current = Math.min(5,before + amount);
        row.rank = current;
        row.until = time + 80;
        if (amount != 1) {
            if (before == 5 && time >= row.maxSurplus) {
                row.maxSurplus = time + 40;
                ElementSurplus.creditCombat(player,120,false);
            } else if (before > 0 && before < 5) {
                ElementSurplus.creditCombat(player,SURPLUS[before],false);
            }
        }
        if (before != current) player.displayClientMessage(Component.translatable("element.omniparticles.chain." + current),true);
        if (current == 5 && before < 5 && time >= row.maxEffect) {
            row.maxEffect = time + 160;
            var level = player.serverLevel();
            level.players().stream().filter(p -> p.isAlive() && p.distanceToSqr(player) <= 9
                    && ReactionFields.friendly(player,p)).forEach(p -> p.heal(2f));
            for (var mob : level.getEntitiesOfClass(LivingEntity.class,player.getBoundingBox().inflate(3),
                    e -> CombatRelations.eligible(player,e,false) && player.distanceToSqr(e) <= 9)) {
                var delta = mob.position().subtract(player.position());
                if (delta.lengthSqr() > .01) {
                    var dir = delta.multiply(1,0,1).normalize();
                    mob.push(dir.x,.25,dir.z);
                }
            }
            if(!ComboShader.climax(player)) level.sendParticles(ParticleTypes.ENCHANT,player.getX(),player.getY()+.6,player.getZ(),55,1.1,.33,1.1,.2);
        }
    }
}
