package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.study.EchoStudies;
import com.whitecloud233.modid.omniparticles.tuning.Tuning;
import com.whitecloud233.modid.omniparticles.tuning.TuningSnapshot.Timing;
import java.util.BitSet;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;

/** Odd-grain decoy with capped native health, bounded lure and a single validated swap receipt. */
final class Decoy {
    private static final String LEASE = "combat:decoy";
    private static final Set<EntityType<?>> LURE = Set.of(EntityType.ZOMBIE, EntityType.HUSK,
            EntityType.DROWNED, EntityType.ZOMBIE_VILLAGER, EntityType.VINDICATOR, EntityType.PILLAGER,
            EntityType.SKELETON, EntityType.STRAY, EntityType.SPIDER, EntityType.CAVE_SPIDER);
    private final Set<Mob> lured = new HashSet<>();
    private final CombatCooldowns cooldowns = new CombatCooldowns();
    private GrainDecoy body;
    private BitSet grainClaim=new BitSet();
    private long until, swapAt = -1;
    private float damageShared, shareRatio;
    private double lureRange, swapRange;
    private Timing breakDelay, swapDelay;

    private long alertUntil;
    private int alertBearing=-1;
    DisguiseWire.State view(long now){
        if(active())return new DisguiseWire.State(5,1,body.getId(),until-600,until,Math.max(0,swapAt),0,body.position(),grainClaim);
        if(now<alertUntil)return new DisguiseWire.State(5,8,-1,0,alertUntil,0,0,Vec3.ZERO,new BitSet(),alertBearing);
        return DisguiseWire.State.OFF;
    }
    boolean active() { return body != null; }
    HudSync.Buttons hud(ServerPlayer p) {
        int cd=cooldowns.remainingTicks(p,"decoy"), total=cooldowns.totalTicks(p,"decoy",300);
        return new HudSync.Buttons(!active()?"ready":swapAt>=0?"swap":"live",active()?0:cd,active()?cd:0,total,total);
    }

    void deploy(ServerPlayer p, long now) {
        if (active() || p.isPassenger() || !cooldowns.ready(p, "decoy") || !p.onGround()) return;
        var candidate = GrainDecoy.type().create(p.serverLevel());
        if (candidate == null) return;
        candidate.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
        var bounds = candidate.getBoundingBox().deflate(.0001);
        var before=DetachedGrains.claims(p);
        if (!loaded(p, bounds) || p.level().getBlockCollisions(candidate, bounds).iterator().hasNext()
                || !p.level().getEntities(p, bounds, entity -> entity.isAlive() && entity.isPickable()).isEmpty()
                || !p.level().getWorldBorder().isWithinBounds(bounds)
                || MorphResources.borrowRegion(p, LEASE, GrainRegions.DECOY, 864) <= 0) {
            CombatCooldowns.notice(p, "combat.omniparticles.decoy.needs_space");
            return;
        }
        var actual=DetachedGrains.acquired(p,before);
        candidate.bind(p,now,actual);
        double hp = Tuning.number(p, "decoy_hp");
        candidate.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        candidate.setHealth((float) hp);
        if (!p.serverLevel().addFreshEntity(candidate)) {
            MorphResources.release(p, LEASE);
            return;
        }
        body = candidate;
        grainClaim=actual;alertUntil=0;
        until = now + 600;
        damageShared = 0;
        shareRatio = (float) (Tuning.number(p, "decoy_share") / 100);
        lureRange = Tuning.number(p, "decoy_lure");
        breakDelay = Tuning.timing(p, "decoy", 300);
        EchoStudies.deployed(p,body);
        lure(p);
        CombatFx.sound(p, body.position(), SoundEvents.ARMOR_STAND_PLACE, .9f, .85f);
    }

    void swap(ServerPlayer player, long now) {
        if (swapAt >= 0 || !active() || !cooldowns.ready(player, "decoy")) return;
        swapRange = Tuning.number(player, "decoy_reach");
        if (!destination(player)) return;
        swapDelay = Tuning.timing(player, "decoy", 300);
        swapAt = now + 8;
        body.swapBy(swapAt);
    }

    void cancelSwap() { swapAt = -1; if(body!=null)body.swapBy(0); }

    void tick(ServerPlayer p, long now) {
        if (!active()) return;
        if (!body.isAlive()) {
            if (body.isDeadOrDying() && body.level() == p.level()) broken(p);
            else clear(p);
            return;
        }
        if (p.level() != body.level() || now >= until || !p.level().hasChunkAt(body.blockPosition())) {
            clear(p);
            return;
        }
        if (now % 10 == 0) lure(p);
        if (now % 16 == 0) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20, 0, false, false));
        if (swapAt < 0 || now < swapAt) return;
        cancelSwap();
        if (!destination(p)) {
            CombatCooldowns.notice(p, "combat.omniparticles.decoy.swap_blocked");
            return;
        }
        if (!MorphResources.spend(p, 25)) {
            CombatCooldowns.notice(p, "combat.omniparticles.decoy.swap_mass");
            return;
        }
        Vec3 at = body.position();
        double previousDistance = p.position().distanceTo(at);
        var actorUuid = body.getUUID();
        BitSet used=grainClaim;
        remove(p,false);
        p.connection.teleport(at.x, at.y, at.z, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        cooldowns.startResolved(p, "decoy", swapDelay);
        EchoStudies.swapped(p,at,previousDistance,actorUuid);
        GrainHomeVisual.returnTo(p,at.add(0,1,0),DetachedGrains.CHEST,used,false);
    }

    private boolean destination(ServerPlayer p) {
        if (!active() || !body.isAlive() || body.level() != p.level() || p.isPassenger()
                || p.isChangingDimension() || p.distanceToSqr(body) > swapRange * swapRange
                || !p.level().hasChunkAt(body.blockPosition())) return false;
        var box = p.getBoundingBox().move(body.position().subtract(p.position())).deflate(.0001);
        var floor = box.move(0, -.08, 0);
        return loaded(p, box) && p.level().getWorldBorder().isWithinBounds(box)
                && p.level().getBlockCollisions(p, floor).iterator().hasNext()
                && !p.level().getBlockCollisions(p, box).iterator().hasNext()
                && !p.level().containsAnyLiquid(box)
                && p.level().getEntities(p, box, e -> e != body && e.isAlive() && e.isPickable()).isEmpty();
    }

    private static boolean loaded(ServerPlayer p, AABB box) {
        return CombatWorld.loaded(p, new Vec3(box.minX, box.minY, box.minZ),
                new Vec3(box.maxX, box.maxY, box.maxZ));
    }

    private void lure(ServerPlayer p) {
        // Don't redirect explosives, world-editing bosses, or arbitrary modded mobs.
        var actors = p.level().getEntitiesOfClass(Mob.class, body.getBoundingBox().inflate(lureRange),
                mob -> LURE.contains(mob.getType()) && mob.distanceToSqr(body) <= lureRange * lureRange
                        && (mob.getTarget() == p || mob.getTarget() == null) && CombatWorld.canHit(p, mob, false));
        for (int i = 0; i < Math.min(40, actors.size()) && lured.size() < 48; i++) {
            var mob = actors.get(i);
            mob.setTarget(body);
            if (mob.getTarget() == body) lured.add(mob);
        }
        lured.removeIf(actor -> !actor.isAlive() || actor.getTarget() != body);
    }

    float share(ServerPlayer p, DamageSource source, float amount) {
        if (!active() || !body.isAlive() || body.level() != p.level() || source.getEntity() == null
                || !(source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO))) return amount;
        float paid = Math.min(body.getHealth(), amount * shareRatio);
        if (!(paid > 0)) return amount;
        body.setHealth(body.getHealth() - paid);
        com.whitecloud233.modid.omniparticles.growth.Growth.unlock(p,"halo");
        damageShared += paid;
        if (body.getHealth() <= 0) broken(p);
        return amount - paid;
    }

    void recall(ServerPlayer p) {
        if (!active()) return;
        float heal = Math.min(2, damageShared * .2f);
        clear(p);
        if (heal > 0) p.heal(heal);
    }

    private void broken(ServerPlayer p) {
        Vec3 at=body.position();
        BitSet used=grainClaim;
        remove(p,false);
        alertBearing=DecoyCompass.capture(at.x-p.getX(),at.z-p.getZ());alertUntil=p.level().getGameTime()+37;
        GrainHomeVisual.shatter(p,at,used);
        cooldowns.startResolved(p, "decoy", breakDelay);
        for (var target : CombatWorld.enemies(p, at, 3)) {
            target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40), p);
            CombatWorld.push(target, at, .48, .05);
        }
        CombatFx.sound(p, at, SoundEvents.ARMOR_STAND_BREAK, .8f, .9f);
    }

    void clear(ServerPlayer p) { remove(p,true); }

    private void remove(ServerPlayer p,boolean returnGrains) {
        if (!active()) return;
        var removed = body;
        var used=grainClaim;
        body = null;
        grainClaim=new BitSet();
        if(returnGrains&&removed.level()==p.level())
            GrainHomeVisual.returnTo(p,removed.position().add(0,1,0),DetachedGrains.CHEST,used,false);
        swapAt = -1;
        damageShared = 0;
        for (Mob mob : lured) if (mob.getTarget() == removed) mob.setTarget(null);
        lured.clear();
        removed.discard();
        MorphResources.release(p, LEASE);
    }
}
