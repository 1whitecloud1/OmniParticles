package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.combat.HealthDamage;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** Saves the balance and online idle age; transient burst receipts never advance while offline. */
@net.neoforged.fml.common.EventBusSubscriber(modid = "omniparticles")
public final class ElementSurplus {
    private static final String BALANCE = "omniparticles.surplus";
    private static final String COMPRESSION = "omniparticles.surplus_compress";
    private static final String IDLE = "omniparticles.surplus_idle";
    private static final Map<ServerPlayer, Surplus> SESSIONS = new WeakHashMap<>();
    private ElementSurplus() {}

    static void clear(ServerPlayer player) {
        SESSIONS.remove(player);
        SurplusVisuals.clear(player);
        var tag=com.whitecloud233.modid.omniparticles.persistence.PlayerRecords.edit(player);
        tag.remove(BALANCE);
        tag.remove(IDLE);
        tag.remove(COMPRESSION);
        if (!player.isRemoved() && player.isAlive()) Forms.requestGrowth(player,1f,false);
    }

    static void toggleCompression(ServerPlayer player) {
        if (MorphSessions.current(player).nativeBody()) return;
        var data = com.whitecloud233.modid.omniparticles.persistence.PlayerRecords.edit(player);
        boolean enabled = !data.getBoolean(COMPRESSION);
        data.putBoolean(COMPRESSION,enabled);
        syncGrowth(player,load(player));
        InfusionActions.notice(player,compressed(player) ? "element.omniparticles.surplus.compressed" : "element.omniparticles.surplus.expanded");
    }

    private static boolean compressed(ServerPlayer player){
        return com.whitecloud233.modid.omniparticles.persistence.PlayerRecords.read(player).getBoolean(COMPRESSION) ^
            com.whitecloud233.modid.omniparticles.settings.AutoPreferences.enabled(player,"compact_swell");
    }

    public static void preferredCompressionChanged(ServerPlayer player){
        com.whitecloud233.modid.omniparticles.persistence.PlayerRecords.edit(player).remove(COMPRESSION);
        if(!MorphSessions.current(player).nativeBody())syncGrowth(player,load(player));
    }

    private static void syncGrowth(ServerPlayer player, Surplus ledger) {
        boolean choice = compressed(player);
        Forms.requestGrowth(player,ledger.requestedMultiplier(),choice);
    }

    public static int stage(ServerPlayer player) { return load(player).stage(); }
    public static int balance(ServerPlayer player) { return load(player).balance(); }

    public static int creditAmbient(ServerPlayer player, int value) {
        if (MorphSessions.current(player).nativeBody()) return 0;
        var ledger = load(player);
        int accepted = ledger.creditAmbient(value, com.whitecloud233.modid.omniparticles.settings.RoomRules.party(player));
        int beforeStage = new Surplus(ledger.balance()-accepted,0).stage();
        if (accepted > 0) { save(player, ledger); syncGrowth(player,ledger); }
        if(ledger.stage()>beforeStage)SurplusVisuals.grow(player,ledger.stage());
        return accepted;
    }

    public static int creditCombat(ServerPlayer player, int value, boolean burst) {
        if (MorphSessions.current(player).nativeBody()) return 0;
        var ledger = load(player);
        int accepted = ledger.creditCombat(player.serverLevel().getServer().getTickCount(), value, burst);
        int previousStage = new Surplus(ledger.balance()-accepted,0).stage();
        if (accepted > 0) {
            save(player, ledger);
            syncGrowth(player,ledger);
            player.displayClientMessage(Component.translatable("element.omniparticles.surplus.gain", accepted, ledger.balance()), true);
            if(ledger.stage()>previousStage)SurplusVisuals.grow(player,ledger.stage());
        }
        return accepted;
    }

    public static boolean spend(ServerPlayer player, int amount) {
        if (amount == 0) return true;
        var ledger = load(player);
        if (!ledger.spend(amount)) return false;
        save(player, ledger);
        syncGrowth(player, ledger);
        return true;
    }

    static int drainForPurge(ServerPlayer player) {
        var ledger = load(player);
        if (ledger.stage() < 4) return 0;
        int previous = ledger.drain();
        SurplusVisuals.clear(player);
        save(player,ledger);
        syncGrowth(player,ledger);
        return previous;
    }

    static void confirmedCombat(ServerPlayer player) {
        var ledger = load(player);
        ledger.confirmedCombat();
    }

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void defend(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) ||
                MorphSessions.current(player).nativeBody() || !player.isAlive()) return;
        var source=event.getSource();
        if (source.is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD) ||
                source.is(net.minecraft.world.damagesource.DamageTypes.STARVE) ||
                source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) return;
        var ledger=load(player);
        if (ledger.stage()<2) return;
        boolean manual=compressed(player);
        int before=ledger.balance();
        float damage=HealthDamage.amount(event), adjusted=ledger.defend(damage,manual);
        if(adjusted<damage) {
            HealthDamage.setAmount(event, adjusted);
            save(player,ledger);syncGrowth(player,ledger);
            if(!SurplusVisuals.shed(player,before-ledger.balance())) {
                var level=player.serverLevel();
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,player.getX(),player.getY()+.8,
                        player.getZ(),12,.48,.45,.48,.12);
            }
        }
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var ledger = SESSIONS.get(player);
        if (ledger == null) {
            if (player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getInt(BALANCE) <= 0) return;
            ledger = load(player);
        }
        if (!player.isAlive()) return;
        int balance = ledger.balance();
        ledger.worldTick(player.serverLevel().getServer().getTickCount(),
                MorphSessions.current(player).nativeBody() || Forms.transiting(player)
                || !com.whitecloud233.modid.omniparticles.settings.RoomRules.decayEnabled(player)
                || com.whitecloud233.modid.omniparticles.settings.AutoPreferences.enabled(player,"lock_swell"));
        if (balance != ledger.balance() || player.serverLevel().getServer().getTickCount() % 10 == 0)
            syncGrowth(player,ledger);
        if (balance != ledger.balance() || player.serverLevel().getServer().getTickCount() % 20 == 0) save(player, ledger);
        if(player.level().getGameTime()%4==0)SurplusVisuals.refresh(player,ledger.stage(),
                compressed(player));
    }

    private static Surplus load(ServerPlayer player) {
        return SESSIONS.computeIfAbsent(player, p -> {
            var tag = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            return new Surplus(tag.getInt(BALANCE), tag.getInt(IDLE));
        });
    }

    private static void save(ServerPlayer player, Surplus ledger) {
        var tag = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        tag.putInt(BALANCE, ledger.balance());
        tag.putInt(IDLE, ledger.idle());
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, tag);
    }
}
