package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.combat.CombatCooldowns;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.tuning.Tuning;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Player-local shell/core charge, dispatch and lifecycle. Rendering is a separate concern. */
@Mod.EventBusSubscriber(modid="omniparticles")
public final class InfusionActions {
    private static final Map<ServerPlayer, Charge> CHARGE = new WeakHashMap<>();
    // Changing the shell resets charge, never an already committed burst clock.
    private static final Map<ServerPlayer, CombatCooldowns> BURST_CLOCKS = new WeakHashMap<>();
    private static final String BURST = "mixture_burst";
    private static CombatCooldowns clock(ServerPlayer p) {
        return BURST_CLOCKS.computeIfAbsent(p, ignored -> new CombatCooldowns());
    }
    private static final class Charge {
        Element element;
        float value;
        double fallSpeed;
        long opened, lastLand = -100;
    }

    private InfusionActions() {}

    static void install() {
        MorphSessions.listen(change -> {
            var player=change.player();
            if (!change.before().nativeBody() && change.after().nativeBody()
                    && com.whitecloud233.modid.omniparticles.persistence.MorphRecord.read(player).nativeBody()) {
                ElementSurplus.clear(player);
                ElementLoadout.clear(player);
                reset(player);
                if (!player.isRemoved()) ElementPackets.changed(player);
            }
        });
        com.whitecloud233.modid.omniparticles.forms.Forms.bindSurplus((p,n,combat) -> {
            if (combat) ElementSurplus.creditCombat(p,n,false);
            else ElementSurplus.creditAmbient(p,n);
        });
        OmniIntents.register("element_burst", (player,arg,phase) -> {
            if (phase == OmniIntents.Phase.TAP || phase == OmniIntents.Phase.PRESS) burst(player);
        });
        OmniIntents.register("swell_compress", (player,arg,phase) -> {
            if (phase == OmniIntents.Phase.TAP || phase == OmniIntents.Phase.PRESS) ElementSurplus.toggleCompression(player);
        });
        OmniIntents.register("swell_purge", (player,arg,phase) -> {
            if (phase == OmniIntents.Phase.TAP || phase == OmniIntents.Phase.PRESS) SurplusPurge.cast(player);
        });
    }

    private static Charge row(ServerPlayer player, Element element) {
        var row = CHARGE.computeIfAbsent(player, p -> new Charge());
        if (row.element != element) {
            row.element = element;
            row.value = 0;
            row.opened = 0;
        }
        return row;
    }

    static void reset(ServerPlayer player) { CHARGE.remove(player); }

    public static float charge(ServerPlayer player) {
        return ElementLoadout.equipped(player).map(e -> row(player,e).value).orElse(0f);
    }

    public static void addCharge(ServerPlayer player, float amount) {
        if (!Float.isFinite(amount)) return;
        ElementLoadout.equipped(player).ifPresent(e -> {
            var row = row(player,e);
            row.value = Math.max(0,Math.min(e == Element.WATER ? 1f : 3f,row.value+amount));
        });
    }

    public static boolean spend(ServerPlayer player, float required, float pay) {
        if (!Float.isFinite(required) || !Float.isFinite(pay) || required < 0 || pay < 0) return false;
        if (charge(player)<Math.max(required,pay)) return false;
        addCharge(player,-pay);
        return true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        if (!p.isAlive() || MorphSessions.current(p).nativeBody()) { reset(p); return; }
        ElementLoadout.equipped(p).ifPresent(element -> tickCoat(p,element));
    }

    private static void tickCoat(ServerPlayer p, Element element) {
        var row = row(p,element);
        var world = p.serverLevel();
        long now = world.getGameTime();
        if (!p.onGround()) row.fallSpeed = Math.max(row.fallSpeed,-p.getDeltaMovement().y);
        if (now % 4 != 0) return;
        boolean preset = !ElementLoadout.free(p), wet = p.isInWaterOrRain();
        switch (element) {
            case STORM -> { if (wet) addCharge(p,preset ? .14f : .08f); }
            case WATER -> {
                addCharge(p, wet ? (preset ? .18f : .10f) : (preset ? .05f : .03f));
                if (ElementLoadout.shellFamily(p).equals("sponge") && p.isInWater()) p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,40,0,true,false));
            }
            case LANTERN -> {
                if (now%20==0 && (row.opened>now || world.getMaxLocalRawBrightness(p.blockPosition())<=8 ||
                        (world.getDayTime()%24000>=13000 && world.getDayTime()%24000<23000))) {
                    int reach = preset ? 8 : 4;
                    for (var ally : world.players()) if (ally.isAlive() && ally.distanceToSqr(p)<=reach*reach && ReactionFields.friendly(p,ally))
                        ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION,40,0));
                    world.sendParticles(ParticleTypes.GLOW,p.getX(),p.getY()+.9,p.getZ(),14,.5,.7,.5,.03);
                }
            }
            default -> { }
        }
        if (ElementLoadout.shellFamily(p).equals("honey_block") && p.horizontalCollision && p.getDeltaMovement().y < -.07) {
            var d = p.getDeltaMovement();
            p.setDeltaMovement(d.x,Math.max(d.y,preset ? -.06 : -.13),d.z);
            p.hurtMarked = true;
        }
    }

    @SubscribeEvent
    public static void landing(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || MorphSessions.current(p).nativeBody()
                || !ElementLoadout.shellFamily(p).equals("slime_block")) return;
        var element = ElementLoadout.equipped(p).orElse(null);
        if (element == null) return;
        var row = row(p,element);
        long now = p.serverLevel().getGameTime();
        double fall = row.fallSpeed;
        row.fallSpeed = 0;
        boolean pulse = !ElementLoadout.free(p) && element == Element.PULSE;
        if (fall < (pulse ? .35 : .45) || now < row.lastLand + 4 || p.isShiftKeyDown()) return;
        row.lastLand = now;
        double impulse = Math.min(1.2, fall*(pulse ? .94 : .56));
        p.setDeltaMovement(0,impulse,0); p.hurtMarked = true;
        if (pulse) ElementBurstEffects.rebound(p,impulse);
    }

    @SubscribeEvent
    public static void shield(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || MorphSessions.current(p).nativeBody()) return;
        var element = ElementLoadout.equipped(p).orElse(null);
        if (element == null) return;
        var source = event.getSource();
        boolean free = ElementLoadout.free(p);
        String shell = ElementLoadout.shellFamily(p);
        boolean explode = source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.LIGHTNING_BOLT);
        float multiplier = 1;
        if (shell.equals("powder_snow") && (source.is(DamageTypes.FREEZE) || !free && element == Element.STEAM && source.is(DamageTypeTags.IS_FIRE))
                || shell.equals("slime_block") && source.is(DamageTypes.FALL)) multiplier = free ? .4f : 0;
        else if (shell.equals("obsidian") && (explode || source.is(DamageTypes.FALL) || source.is(DamageTypes.FLY_INTO_WALL)))
            multiplier = free ? .56f : .28f;
        else if (free && !java.util.Set.of("powder_snow","slime_block","obsidian","leaves","sponge","honey_block").contains(shell))
            multiplier = .94f;
        event.setAmount(event.getAmount()*multiplier);
        if (element == Element.STORM && explode) addCharge(p,1);
        if (shell.equals("honey_block") && event.getSource().getDirectEntity() instanceof LivingEntity a
                && com.whitecloud233.modid.omniparticles.combat.CombatRelations.eligible(p,a,false))
            a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,!free && element==Element.AMBER ? 40 : 20,1));
    }

    public static int cooldownTicks(ServerPlayer p) { return clock(p).remainingTicks(p, BURST); }
    public static int cooldownTotal(ServerPlayer p) { return clock(p).totalTicks(p, BURST, 60); }
    public static void burst(ServerPlayer p) {
        if (!MorphSessions.current(p).form().equals("human")) {
            notice(p,"element.omniparticles.burst.human"); return;
        }
        var element = ElementLoadout.equipped(p).orElse(null);
        if (element == null) { notice(p,"element.omniparticles.burst.coat"); return; }
        if (!Tuning.require(p, BURST)) return;
        if (cooldownTicks(p) > 0) { notice(p,"element.omniparticles.burst.cooldown"); return; }
        var row = row(p,element);
        var now = p.serverLevel().getGameTime();
        boolean preset = !ElementLoadout.free(p);
        if (preset && (element == Element.STORM || element == Element.WATER) && row.value < .999f) {
            notice(p,"element.omniparticles.burst.charging"); return;
        }
        if (!MorphResources.spend(p,4)) { notice(p,"element.omniparticles.burst.mass"); return; }
        float captured = row.value;
        row.value = 0; row.opened = now + (element == Element.LANTERN && preset ? 100 : 14);
        clock(p).startTicks(p, BURST, 60);
        MixtureBurstVisual.emit(p,element,preset);
        ElementBurstEffects.cast(p,element,preset,captured);
    }

    static void notice(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable(key), true);
    }
}
