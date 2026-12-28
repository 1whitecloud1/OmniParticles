package com.whitecloud233.modid.omniparticles.awakening.client;

import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.awakening.AwakeningFx.Cue;
import com.whitecloud233.modid.omniparticles.awakening.AwakeningFx.Phase;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.render.BodyRemains;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.client.render.DisguiseRenderer;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.render.bedrock.BodyFxFrame;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Public world cues. The local player has a reserved slot; active casts outrank resident signs. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT)
public final class AwakeningPresentation {
    private static final int OTHERS = 3;
    private static final Map<UUID, AwakeningCast> ACTORS = new LinkedHashMap<>();
    private static ClientLevel level;
    private static long clock;

    private AwakeningPresentation() {}

    public static void accept(Cue cue) {
        var mc = Minecraft.getInstance();
        scope(mc.level);
        if (level == null || mc.player == null || !cue.dimension().equals(level.dimension().location())
                || !(level.getEntity(cue.entity()) instanceof AbstractClientPlayer p)
                || !cue.owner().equals(p.getUUID())) return;
        var phase = cue.phase();
        var old = ACTORS.get(cue.owner());
        if (old != null && old.entity != p.getId()) old = null;
        if (old != null && cue.tick() < old.stamp) return;
        boolean own = mc.player == p;
        if (phase == Phase.SKIP || phase == Phase.CANCEL) {
            if (old != null && old.route == cue.route() && !old.passive) {
                if (own) AwakeningReplay.interrupt();
                if (phase == Phase.CANCEL) old.update(cue, clock, p.getYRot());
            }
            return;
        }
        if (!p.isAlive() || p.isSpectator()) return;
        if (own && phase == Phase.PASSIVE) AwakeningReplay.interrupt();
        if (old != null && old.ending >= 0 && phase != Phase.BEGIN && phase != Phase.PASSIVE) return;
        if (old != null && old.route == cue.route() && phase == Phase.BEGIN && old.stamp == cue.tick()
                && old.ending < 0 && !old.passive) return;
        boolean sign = phase == Phase.PASSIVE;
        if (old == null || old.route != cue.route() || old.passive != sign || old.ending >= 0 || phase == Phase.BEGIN) {
            if (phase == Phase.STRIKE || phase == Phase.BASIC || phase == Phase.REPEAT) return;
            if (!own && !admit(mc, p, sign)) return;
            old = new AwakeningCast(cue, clock, p.getYRot());
            ACTORS.put(cue.owner(), old);
        }
        old.update(cue, clock, p.getYRot());
        if (own) {
            if (phase == Phase.BEGIN) AwakeningReplay.begin(cue.route());
            else if (!sign && phase != Phase.LIVE && phase != Phase.REPEAT && phase != Phase.STRIKE)
                AwakeningReplay.interrupt();
        }
        if (!sign && visible(p) && (own || mc.player.distanceToSqr(p) <= 48 * 48)) sound(old, cue);
    }

    private static boolean admit(Minecraft mc, AbstractClientPlayer p, boolean sign) {
        double distance = mc.player.distanceToSqr(p);
        if (distance > (sign ? 32 * 32 : 48 * 48)) return false;
        if (ACTORS.containsKey(p.getUUID())) return true;
        int others = 0;
        UUID replace = null;
        double worst = distance + (sign ? 4096 : 0);
        for (var row : ACTORS.entrySet()) {
            if (row.getKey().equals(mc.player.getUUID())) continue;
            ++others;
            var actor = level.getEntity(row.getValue().entity);
            double rank = actor == null || row.getValue().ending >= 0 ? Double.MAX_VALUE
                    : mc.player.distanceToSqr(actor) + (row.getValue().passive ? 4096 : 0);
            if (rank > worst) { replace = row.getKey(); worst = rank; }
        }
        if (others < OTHERS) return true;
        if (replace == null) return false;
        ACTORS.remove(replace);
        return true;
    }

    static AwakeningCast cast(AbstractClientPlayer p) {
        var actor = ACTORS.get(p.getUUID());
        return actor != null && !actor.passive && actor.entity == p.getId() && p.level() == level ? actor : null;
    }

    static boolean visible(AbstractClientPlayer p) {
        if (!p.isAlive() || p.isInvisible() || p.isSpectator() || p.isRemoved() || BodyRemains.phase(p) != null
                || DisguiseRenderer.active(p) || BaseForm.byId(ClientMorphs.current(p).form()) == null) return false;
        var gear = CombatAppearance.look(p);
        return gear == null || !gear.camouflaged();
    }

    static double now(float partial) { return clock + (double)partial; }

    static void returned(AbstractClientPlayer player) {
        var actor = cast(player);
        if (actor != null) actor.returned(clock);
    }

    @SubscribeEvent public static void renderAwakening(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            if (!BodyFxFrame.shadowPass()) AwakeningPost.finish();
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || ACTORS.isEmpty() || BodyFxFrame.shadowPass()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != level || mc.player == null || AwakeningReplay.showing()) return;
        var eye = event.getCamera().getPosition();
        for (var actor : ACTORS.values()) {
            if (!(level.getEntity(actor.entity) instanceof AbstractClientPlayer p) || !visible(p)) continue;
            boolean first = mc.player == p && event.getCamera().getEntity() == p && mc.options.getCameraType().isFirstPerson();
            if (actor.ending >= 0) {
                if (first && !actor.passive) AwakeningBody.sleeves(event, p, actor);
                continue;
            }
            if (first && (actor.passive || Config.FIRST_PERSON_EFFECTS.get() == Config.OwnEffects.OFF)) continue;
            double range = actor.passive ? 32 : 48;
            if (p.distanceToSqr(eye) > range * range) continue;
            AwakeningRenderer.field(event, p, actor, first, ACTORS.size());
        }
    }

    @SubscribeEvent public static void advanceAwakening(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        scope(mc.level);
        if (level == null || mc.player == null || mc.isPaused()) return;
        ++clock;
        ACTORS.entrySet().removeIf(entry -> {
            var actor = entry.getValue();
            actor.tick(clock);
            return actor.expired(clock) || !(level.getEntity(actor.entity) instanceof AbstractClientPlayer p)
                    || p.isRemoved() || !p.isAlive() || !p.getUUID().equals(entry.getKey());
        });
        AwakeningReplay.tickIntro(mc);
    }

    private static void scope(ClientLevel next) {
        if (level == next) return;
        ACTORS.clear();
        AwakeningPost.release();
        AwakeningReplay.clear();
        clock = 0;
        level = next;
    }

    @SubscribeEvent public static void untrackAwakening(EntityLeaveLevelEvent event) {
        if (event.getLevel() != level || !(event.getEntity() instanceof AbstractClientPlayer p)) return;
        if (p == Minecraft.getInstance().player) { ACTORS.clear(); AwakeningReplay.clear(); }
        else ACTORS.computeIfPresent(p.getUUID(), (id, a) -> a.entity == p.getId() ? null : a);
    }
    @SubscribeEvent public static void unloadAwakening(LevelEvent.Unload event) {
        if (event.getLevel() == level) scope(null);
    }
    @SubscribeEvent public static void disconnectAwakening(ClientPlayerNetworkEvent.LoggingOut event) {
        scope(null);
        AwakeningRenderer.release();
    }

    private static void sound(AwakeningCast actor, Cue cue) {
        boolean hit = cue.phase() == Phase.STRIKE || !cue.impact().contacts().isEmpty();
        if (hit && clock - actor.lastSound < 2) return;
        SoundEvent sound = switch (hit ? Phase.STRIKE : cue.phase()) {
            case FINISH -> SoundEvents.RESPAWN_ANCHOR_CHARGE;
            case BASIC -> switch (cue.route()) {
                case ARMS -> SoundEvents.TRIDENT_THROW;
                case MOTION -> SoundEvents.TRIDENT_RIPTIDE_2;
                case LAW -> SoundEvents.ENDER_DRAGON_FLAP;
                case CRAFT -> SoundEvents.PISTON_EXTEND;
                case BIO -> SoundEvents.SLIME_JUMP;
                case ECHO -> SoundEvents.ARROW_SHOOT;
            };
            case PRIMARY, SECONDARY -> switch (cue.route()) {
                case ARMS -> SoundEvents.PISTON_CONTRACT;
                case MOTION -> SoundEvents.AMETHYST_BLOCK_CHIME;
                case LAW -> SoundEvents.PISTON_EXTEND;
                case CRAFT -> SoundEvents.BEACON_POWER_SELECT;
                case BIO -> SoundEvents.RAVAGER_ROAR;
                case ECHO -> SoundEvents.ENDERMAN_TELEPORT;
            };
            case STRIKE -> switch (cue.route()) {
                case ARMS -> SoundEvents.ANVIL_LAND;
                case MOTION -> SoundEvents.GLASS_BREAK;
                case LAW -> SoundEvents.WITHER_BREAK_BLOCK;
                case CRAFT -> SoundEvents.ANVIL_USE;
                case BIO -> SoundEvents.SLIME_ATTACK;
                case ECHO -> SoundEvents.TRIDENT_RETURN;
            };
            default -> null;
        };
        if (sound == null) return;
        var at = !cue.impact().contacts().isEmpty() ? cue.impact().contacts().get(0) : hit ? cue.goal() : cue.origin();
        boolean heavy = hit && (cue.impact().heavy() || cue.impact().burst());
        boolean basic = cue.phase() == Phase.BASIC;
        if (hit) actor.lastSound = clock;
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, heavy ? .68f : basic ? .36f : .48f,
                heavy ? .82f : basic ? 1.22f : hit ? 1.15f : cue.phase() == Phase.FINISH ? .76f : .94f, false);
    }
}
