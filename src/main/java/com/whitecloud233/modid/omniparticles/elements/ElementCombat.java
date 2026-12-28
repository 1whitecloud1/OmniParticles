package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.combat.CombatHit;
import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.List;
import java.util.function.Predicate;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "omniparticles")
public final class ElementCombat {
    private static final Map<ServerLevel, World> LEVELS = new IdentityHashMap<>();
    private ElementCombat() {}

    public static boolean isReaction(net.minecraft.world.damagesource.DamageSource source) {
        return source.is(ReactionEffect.DAMAGE);
    }

    static final class World {
        final Map<UUID, AuraLedger> ledgers = new HashMap<>();
        final ReactionTimeline timeline = new ReactionTimeline();
        final ReactionFields fields = new ReactionFields();
        final ReactionHalos halos = new ReactionHalos();
        final ReactionStatus status = new ReactionStatus();
        final Map<UUID, Long> recentlyFought = new HashMap<>();
        AuraLedger ledger(LivingEntity actor) {
            return ledgers.computeIfAbsent(actor.getUUID(), ignored -> new AuraLedger());
        }
        boolean hasAura(LivingEntity actor, Element element) {
            var row = ledgers.get(actor.getUUID());
            return row != null && row.active(actor.level().getGameTime()*3).contains(element);
        }
    }

    public static boolean catalyst(ServerPlayer p, LivingEntity actor, Element element) {
        World state = LEVELS.get(p.serverLevel());
        if (state == null || element == null || actor == null) return false;
        var row = state.ledgers.get(actor.getUUID());
        return row != null && row.active(p.level().getGameTime()*3).stream().anyMatch(e -> e != element);
    }

    public static boolean wetted(ServerPlayer p, LivingEntity actor) {
        World state = LEVELS.get(p.serverLevel());
        return actor != null && (actor.isInWaterRainOrBubble() || state != null && state.hasAura(actor,Element.WATER));
    }

    @SubscribeEvent
    public static void onHit(CombatHit hit) {
        if (hit.separateContact()) return;
        var player = hit.getAttacker();
        var target = hit.getTarget();
        if (!(hit.getActualDamage() > 0) || !CombatRelations.eligible(player,target,false)
                || MorphSessions.current(player).nativeBody()) return;

        recordHit(player, target, true);
        if (hit.hasCoatingSnapshot()) {
            var recipe = hit.coatingId() == null ? null : Element.byId(hit.coatingId()).orElse(null);
            applyCoat(player,target,hit.getPosition(),recipe,hit.coatingStrength());
        } else {
            afflict(player,target,hit.getPosition());
        }
    }

    private static void recordHit(ServerPlayer player, LivingEntity target, boolean heavy) {
        var level = player.serverLevel();
        var state = LEVELS.computeIfAbsent(level, ignored -> new World());
        if (heavy) state.status.breakCocoon(player,target);
        state.recentlyFought.put(player.getUUID(),level.getGameTime()+40);
        ElementSurplus.confirmedCombat(player);
        CrossFormChain.contact(player);
    }

    public static AuraLedger.Reading reading(LivingEntity target) {
        var state = LEVELS.get(target.level());
        var row = state == null ? null : state.ledgers.get(target.getUUID());
        return row == null ? AuraLedger.Reading.EMPTY : row.reading(target.level().getGameTime() * 3);
    }

    /** An explicitly priced contact. Returns only reactions committed by this transition. */
    public static List<AuraLedger.Trigger> contact(ServerPlayer player, LivingEntity target, net.minecraft.world.phys.Vec3 at,
            Element element, float factor, boolean direct, boolean heavy, Predicate<LivingEntity> movement) {
        if (at == null || MorphSessions.current(player).nativeBody() || !CombatRelations.eligible(player,target,direct))
            return List.of();
        recordHit(player, target, heavy);
        return applyCoat(player, target, at, element, factor, movement);
    }

    /** Element contact from a committed active form action, not from a client-supplied hit. */
    public static void afflict(ServerPlayer player, LivingEntity target, net.minecraft.world.phys.Vec3 at) {
        if (MorphSessions.current(player).nativeBody() || at == null ||
                !CombatRelations.eligible(player,target,false) || player.distanceToSqr(target)>40*40) return;
        applyCoat(player,target,at,ElementLoadout.equipped(player).orElse(null),ElementLoadout.strength(player));
    }

    private static void applyCoat(ServerPlayer player, LivingEntity target, net.minecraft.world.phys.Vec3 at, Element element, float factor) {
        applyCoat(player, target, at, element, factor, ignored -> true);
    }

    private static List<AuraLedger.Trigger> applyCoat(ServerPlayer player, LivingEntity target, net.minecraft.world.phys.Vec3 at,
                                                      Element element, float factor, Predicate<LivingEntity> movement) {
        if (element == null || !Float.isFinite(factor) || factor<=0) return List.of();
        var level = player.serverLevel();
        var state = LEVELS.computeIfAbsent(level, ignored -> new World());
        var triggers = state.ledger(target).contact(level.getGameTime()*3,player.getUUID(),element);
        if (triggers.isEmpty()) return triggers;
        int extra = 0;
        float reach = Math.min(3,factor);
        float power = reach * CrossFormChain.reactionFactor(player);
        boolean ternary = triggers.size() == 2;
        for (int i=0;i<triggers.size();i++) {
            var trigger = triggers.get(i);
            var cast = ReactionEffect.capture(player,target,at,trigger.reaction(),trigger.strength()*power,reach);
            var electric=cast.reaction()==Reaction.ELECTRO_CONDUCT?ElectricConduct.plan(cast,state):null;
            var visualOrigin=cast.at();
            var visualEnd=i==0?(electric==null?ReactionShader.visualEnd(cast,visualOrigin):electric.tail()):null;
            extra += ReactionEffects.perform(cast,state,i==0,electric,movement);
            if (i==0) {
                Reaction secondary=ternary ? triggers.get(1).reaction() : null;
                ReactionShader.emit(cast,element,secondary,visualOrigin,visualEnd,electric==null?0:electric.rounds());
                ElementPackets.cue(cast,secondary);
                if (ternary) ReactionSounds.ternary(cast);
            }
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new ReactionTriggered(player,target,trigger.reaction()));
        }
        ElementSurplus.creditCombat(player,(ternary ? 180 : 70) + extra,ternary);
        CrossFormChain.reaction(player,ternary);
        return triggers;
    }

    static void surfaceReaction(ReactionEffect cast) {
        var state=LEVELS.computeIfAbsent(cast.level(), ignored -> new World());
        var electric=cast.reaction()==Reaction.ELECTRO_CONDUCT?ElectricConduct.plan(cast,state):null;
        var end=electric==null?ReactionShader.visualEnd(cast,cast.at()):electric.tail();
        ReactionEffects.perform(cast,state,true,electric,ignored -> true);
        ReactionShader.emit(cast,cast.reaction().first(),null,cast.at(),end,electric==null?0:electric.rounds());
        ElementPackets.cue(cast,null);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void modifyHit(LivingHurtEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || MorphSessions.current(player).nativeBody()
                || !CombatRelations.eligible(player,event.getEntity(),false)) return;
        var state = LEVELS.get(player.serverLevel());
        if (state != null) event.setAmount(event.getAmount()*state.status.damageMultiplier(event.getEntity()));
    }

    @SubscribeEvent
    public static void landing(LivingFallEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        var world = LEVELS.get(level);
        if (world != null && world.status.cushioned(event.getEntity())) event.setDistance(0);
    }

    @SubscribeEvent
    public static void afterTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var state = LEVELS.get(level);
        if (state == null) return;
        state.timeline.tick(level);
        state.fields.tick(level);
        state.status.tick(level);
        long now = level.getGameTime();
        if (now % 10 == 0) {
            scanEnvironment(level,state,now);
            state.ledgers.entrySet().removeIf(row -> !(level.getEntity(row.getKey()) instanceof LivingEntity actor)
                    || !actor.isAlive() || row.getValue().expired(now*3));
        }
        if (now % 2 == 0) state.halos.tick(level,state,now);
    }

    private static void scanEnvironment(ServerLevel world, World state, long now) {
        state.recentlyFought.entrySet().removeIf(row -> row.getValue() <= now);
        for (var player : world.players()) {
            if (!state.recentlyFought.containsKey(player.getUUID()) || MorphSessions.current(player).nativeBody()) continue;
            for (var target : world.getEntitiesOfClass(LivingEntity.class,player.getBoundingBox().inflate(8),
                    actor -> CombatRelations.eligible(player,actor,false) && actor.distanceToSqr(player) <= 64)) {
                var current = state.ledgers.get(target.getUUID());
                if (current != null && !current.active(now*3).isEmpty()) continue;
                var coat = environmentalCoat(world,target);
                if (coat != null) state.ledger(target).seed(now*3,player.getUUID(),coat);
            }
        }
    }

    private static Element environmentalCoat(ServerLevel world, LivingEntity actor) {
        if (actor.isOnFire() || actor.isInLava()) return Element.STEAM;
        BlockPos feet = actor.blockPosition();
        for (var point : new BlockPos[]{feet,feet.below()}) {
            if (!world.hasChunkAt(point)) continue;
            var block = world.getBlockState(point);
            if (block.is(Blocks.REDSTONE_BLOCK) || block.is(Blocks.LIGHTNING_ROD)) return Element.STORM;
            if (block.is(Blocks.SLIME_BLOCK)) return Element.PULSE;
            if (block.is(Blocks.HONEY_BLOCK) || block.is(Blocks.AMETHYST_BLOCK) || block.is(Blocks.AMETHYST_CLUSTER)) return Element.AMBER;
            if (block.is(Blocks.MAGMA_BLOCK) || block.is(Blocks.POWDER_SNOW) || block.is(Blocks.FIRE) || block.is(Blocks.SOUL_FIRE)) return Element.STEAM;
            if (block.getBlock() instanceof net.minecraft.world.level.block.FlowerBlock || block.is(Blocks.GLOW_LICHEN)) return Element.LANTERN;
            String id = BuiltInRegistries.BLOCK.getKey(block.getBlock()).getPath();
            if (id.endsWith("_amethyst_bud")) return Element.AMBER;
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            var p = feet.relative(dir);
            if (world.hasChunkAt(p) && (world.getBlockState(p).is(Blocks.REDSTONE_BLOCK) || world.getBlockState(p).is(Blocks.LIGHTNING_ROD))) return Element.STORM;
        }
        if (world.isRainingAt(feet)) return world.isThundering() ? Element.STORM : Element.WATER;
        return actor.isInWater() ? Element.WATER : null;
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }
}
