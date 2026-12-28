package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Later-edition reactions and locomotion traits. No permission, no-clip or player ability changes. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID)
public final class MimicLaterTraits {
    private static final UUID STEP = UUID.fromString("06125267-11b3-4c99-b550-45a2b852edf3");
    private static final UUID SWIM = UUID.fromString("42cbd947-c233-48ae-8906-2b5765b7b080");
    private static final Map<ServerPlayer, Integer> FOOD = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> CURL = new WeakHashMap<>();

    private MimicLaterTraits() {}

    static void body(ServerPlayer p, MimicDefinitions.Species species) {
        String id = species == null ? "" : species.id();
        var step = p.getAttribute(ForgeMod.STEP_HEIGHT_ADDITION.get());
        var swim = p.getAttribute(ForgeMod.SWIM_SPEED.get());
        if (step != null) {
            step.removeModifier(STEP);
            double height = switch (id) {
                case "camel_husk" -> 1.5625;
                case "armadillo", "copper_golem", "creaking", "parched", "bogged" -> 1.0625;
                default -> 0;
            };
            double bonus = height - p.getStepHeight();
            if (bonus > 0) step.addTransientModifier(new AttributeModifier(STEP, "Mimic step", bonus,
                    AttributeModifier.Operation.ADDITION));
        }
        if (swim != null) {
            swim.removeModifier(SWIM);
            if (species != null && species.has("nautilus_ride")) swim.addTransientModifier(
                    new AttributeModifier(SWIM, "Nautilus swim", .43, AttributeModifier.Operation.MULTIPLY_BASE));
        }
    }

    static void clear(ServerPlayer p) {
        FOOD.remove(p);
        CURL.remove(p);
        MimicCopper.clear(p);
        MimicCreaking.clear(p);
        MimicOminousDrop.cancel(p);
    }

    static void tick(ServerPlayer p, MimicDefinitions.Species s, long now) {
        if (p.isSpectator() || p.isRemoved() || p.isChangingDimension()) return;
        var shape = MimicMemory.active(p);
        switch (s.id()) {
            case "armadillo" -> roll(p, shape, now);
            case "creaking" -> MimicCreaking.tick(p, shape, now);
            case "copper_golem" -> MimicCopper.tick(p, shape, now);
            case "camel_husk" -> {
                var food = p.getFoodData();
                int current = food.getFoodLevel();
                int floor = FOOD.getOrDefault(p, current);
                if (current < floor) food.setFoodLevel(floor);
                else FOOD.put(p, current);
            }
            case "bogged" -> {
                if (MimicMemory.traits(p).getBoolean("BogSheared") && !"sheared".equals(MimicAppearance.posture(shape)))
                    MimicMobility.stance(p, shape, "sheared");
            }
            case "parched", "nautilus", "zombie_nautilus", "ghastling", "happy_ghast", "elder_guardian_ghost", "ominous_item_spawner" -> { }
            default -> { return; }
        }
        if (s.has("desert") && now % 20 == 0 && p.level().getBiome(p.blockPosition()).is(Biomes.DESERT))
            MimicHabitat.grant(p, MobEffects.MOVEMENT_SPEED, 40, 0);
        if (s.has("gaze") || s.has("oxidation") || s.has("camel_ride")) {
            if (pinned(p)) {
                anchor(p, s.id());
                return;
            }
            NativeAnchor.release(p);
        }
    }

    static boolean pinned(ServerPlayer p) {
        var shape = MimicMemory.active(p);
        return switch (MimicAppearance.species(shape)) {
            case "creaking" -> MimicCreaking.frozen(p);
            case "copper_golem" -> "shell".equals(MimicAppearance.posture(shape));
            case "camel_husk" -> "rest".equals(MimicAppearance.posture(shape));
            default -> false;
        };
    }

    private static void anchor(ServerPlayer p, String id) {
        if (NativeAnchor.locked(p) || p.isPassenger() || p.isVehicle() || Forms.externalMotion(p)) return;
        var level = p.serverLevel();
        var floor = BlockPos.containing(p.position().add(0, -.02, 0));
        if (level.hasChunkAt(floor) && p.onGround() && NativeAnchor.attach(p,
                new NativeAnchor.Lock(level, id, p.position(), floor, level.getBlockState(floor).getBlock(), null))) return;
        // A disappearing support must not leave the statue suspended in mid-air.
        var velocity = p.getDeltaMovement();
        if (velocity.horizontalDistanceSqr() > .0001 || velocity.y > 0) {
            p.setDeltaMovement(0, Math.min(0, velocity.y), 0);
            p.hurtMarked = true;
        }
    }

    static boolean curl(ServerPlayer p, CompoundTag shape) {
        if ("shell".equals(MimicAppearance.posture(shape))) {
            if (!MimicMobility.stance(p, shape, "")) return false;
            CURL.remove(p);
            return true;
        }
        if (!MimicMobility.stance(p, shape, "shell")) return false;
        CURL.put(p, p.level().getGameTime() + 60);
        MimicMobility.launch(p, p.getLookAngle().multiply(.58, 0, .58).add(0, .08, 0));
        p.playSound(SoundEvents.SHULKER_CLOSE, .55F, 1.45F);
        return true;
    }

    private static void roll(ServerPlayer p, CompoundTag shape, long now) {
        if (!"shell".equals(MimicAppearance.posture(shape))) { CURL.remove(p); return; }
        if (now >= CURL.getOrDefault(p, 0L)) {
            if (MimicMobility.stance(p, shape, "")) CURL.remove(p);
            return;
        }
        if (p.isPassenger() || p.isVehicle() || now % 2 != 0) return;
        Vec3 eye = p.getEyePosition();
        var target = CombatWorld.sweep(p, eye, eye.add(p.getLookAngle().scale(1.7)), .05, false, Set.of()).target();
        if (target != null) MimicEntityCombat.hit(p, target, "curl", 3, .54, p.damageSources().playerAttack(p));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void react(LivingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() <= 0 || p.isPassenger() || p.isVehicle()
                || e.getAmount() >= p.getHealth() || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        var species = MimicHabitat.active(p);
        if (species != null && species.has("armored_roll") && !CURL.containsKey(p)) curl(p, MimicMemory.active(p));
    }

    @SubscribeEvent public static void brace(LivingKnockBackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        var species = MimicHabitat.active(p);
        if (species != null && ((species.has("armored_roll") || species.has("oxidation"))
                && "shell".equals(MimicAppearance.posture(MimicMemory.active(p)))
                || species.has("gaze") && MimicCreaking.frozen(p))) e.setCanceled(true);
    }

    static boolean fatigue(ServerPlayer p) {
        var level = p.serverLevel();
        int victims = 0;
        for (var other : level.players()) {
            if (other.distanceToSqr(p) > 900 || !CombatWorld.canHit(p, other, false)
                    || !CombatWorld.clear(p, p.getEyePosition(), other.getEyePosition())) continue;
            if (other.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 160, 2), p))
                other.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.GUARDIAN_ELDER_EFFECT, 1));
            if (++victims == 64) break;
        }
        p.playSound(SoundEvents.ELDER_GUARDIAN_CURSE, 1F, 1F);
        level.sendParticles(ParticleTypes.ELDER_GUARDIAN, p.getX(), p.getEyeY(), p.getZ(), 1, 0, 0, 0, 0);
        return true;
    }
}
